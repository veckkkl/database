package ru.open.cu.student;

import ru.open.cu.student.catalog.manager.CatalogManager;
import ru.open.cu.student.catalog.manager.PagedCatalogManager;
import ru.open.cu.student.catalog.operation.DefaultOperationManager;
import ru.open.cu.student.catalog.operation.OperationManager;
import ru.open.cu.student.execution.ExecutionStats;
import ru.open.cu.student.execution.ExecutorFactory;
import ru.open.cu.student.execution.ExecutorFactoryImpl;
import ru.open.cu.student.execution.QueryExecutionEngine;
import ru.open.cu.student.execution.QueryExecutionEngineImpl;
import ru.open.cu.student.error.SqlException;
import ru.open.cu.student.index.IndexManager;
import ru.open.cu.student.lexer.DefaultLexer;
import ru.open.cu.student.lexer.Lexer;
import ru.open.cu.student.memory.buffer.BufferPoolManager;
import ru.open.cu.student.memory.buffer.DefaultBufferPoolManager;
import ru.open.cu.student.memory.manager.HeapPageFileManager;
import ru.open.cu.student.memory.manager.PageFileManager;
import ru.open.cu.student.memory.replacer.LRUReplacer;
import ru.open.cu.student.memory.replacer.Replacer;
import ru.open.cu.student.optimizer.Optimizer;
import ru.open.cu.student.optimizer.OptimizerImpl;
import ru.open.cu.student.optimizer.node.PhysicalCreateIndexNode;
import ru.open.cu.student.optimizer.node.PhysicalCreateNode;
import ru.open.cu.student.optimizer.node.PhysicalInsertNode;
import ru.open.cu.student.optimizer.node.PhysicalPlanNode;
import ru.open.cu.student.parser.DefaultParser;
import ru.open.cu.student.parser.Parser;
import ru.open.cu.student.planner.Planner;
import ru.open.cu.student.planner.PlannerImpl;
import ru.open.cu.student.semantic.DefaultSemanticAnalyzer;
import ru.open.cu.student.semantic.SemanticAnalyzer;
import ru.open.cu.student.server.RequestContext;
import ru.open.cu.student.server.SqlPipelineRunner;
import ru.open.cu.student.storage.TableStorageManager;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class SqlProcessor {
    private static final String DEFAULT_DATA_DIR = "data";

    private final SqlPipelineRunner pipelineRunner;
    private final RequestContext context;

    public SqlProcessor() {
        this(Path.of(DEFAULT_DATA_DIR), new RequestContext(1L, "stdin"));
    }

    public SqlProcessor(Path dataDir) {
        this(dataDir, new RequestContext(1L, "stdin"));
    }

    public SqlProcessor(Path dataDir, RequestContext context) {
        if (dataDir == null) {
            throw new IllegalArgumentException("dataDir is null");
        }
        BufferPoolManager catalogBufferPool = createCatalogBufferPool(dataDir);
        CatalogManager catalogManager = new PagedCatalogManager(catalogBufferPool);
        TableStorageManager storageManager = new TableStorageManager(dataDir, 32);
        IndexManager indexManager = new IndexManager(catalogManager, storageManager, dataDir);
        OperationManager operationManager = new DefaultOperationManager(catalogManager, storageManager, indexManager);
        Lexer lexer = new DefaultLexer();
        Parser parser = new DefaultParser();
        SemanticAnalyzer semanticAnalyzer = new DefaultSemanticAnalyzer();
        Planner planner = new PlannerImpl(catalogManager);
        Optimizer optimizer = new OptimizerImpl(catalogManager);
        QueryExecutionEngine executionEngine = new QueryExecutionEngineImpl();
        ExecutorFactory executorFactory = new ExecutorFactoryImpl(catalogManager, operationManager, indexManager);
        this.pipelineRunner = new SqlPipelineRunner(
                lexer,
                parser,
                semanticAnalyzer,
                planner,
                optimizer,
                executorFactory,
                executionEngine,
                catalogManager,
                operationManager
        );
        this.context = context == null ? new RequestContext(1L, "stdin") : context;
    }

    public SqlPipelineRunner.Result process(String sql) {
        if (sql == null || sql.isBlank()) {
            throw new IllegalArgumentException("SQL is empty");
        }
        return pipelineRunner.execute(sql, context);
    }

    public void runInteractive() throws IOException {
        runInteractive(System.out, System.err);
    }

    public void runInteractive(PrintStream out, PrintStream err) throws IOException {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8))) {
            out.print("> ");
            String line;
            while ((line = reader.readLine()) != null) {
                String sql = line.trim();
                if (sql.isEmpty()) {
                    out.print("> ");
                    continue;
                }
                if ("exit".equalsIgnoreCase(sql) || "quit".equalsIgnoreCase(sql)) {
                    break;
                }
                try {
                    SqlPipelineRunner.Result result = process(sql);
                    if (result.isSelect()) {
                        printTable(result.outputColumns(), result.rows(), out);
                        printPhysicalPlan(result.physicalPlan(), out);
                        printExecutionStats(out);
                    } else {
                        printOkDetails(result.physicalPlan(), out);
                    }
                } catch (SqlException e) {
                    printError(err, e);
                } catch (Exception e) {
                    String message = e.getMessage();
                    if (message == null || message.isBlank()) {
                        message = e.getClass().getSimpleName();
                    }
                    err.println("ERROR [SERVER]: " + message);
                }
                out.print("> ");
            }
        }
    }

    public static void main(String[] args) throws IOException {
        Path dataDir = Path.of(DEFAULT_DATA_DIR);
        if (args != null && args.length > 0 && !args[0].isBlank()) {
            dataDir = Path.of(args[0]);
        }
        SqlProcessor processor = new SqlProcessor(dataDir, new RequestContext(1L, "stdin"));
        processor.runInteractive();
    }

    private BufferPoolManager createCatalogBufferPool(Path dataDir) {
        int poolSize = 16;
        PageFileManager fileManager = new HeapPageFileManager();
        Replacer replacer = new LRUReplacer();
        Path dbPath = dataDir.resolve("catalog").resolve("catalog.db");
        return new DefaultBufferPoolManager(poolSize, fileManager, replacer, dbPath);
    }

    private void printExecutionStats(PrintStream out) {
        out.println("ExecutionStats: seqScanRows=" + ExecutionStats.getSeqScanRows()
                + " indexScanRows=" + ExecutionStats.getIndexScanRows()
                + " indexScanTids=" + ExecutionStats.getIndexScanTids());
    }

    private void printPhysicalPlan(PhysicalPlanNode plan, PrintStream out) {
        if (plan == null) {
            return;
        }
        String pretty = plan.prettyPrint("").trim();
        if (!pretty.isEmpty()) {
            out.println("PhysicalPlan:");
            out.println(pretty);
        }
    }

    private void printOkDetails(PhysicalPlanNode plan, PrintStream out) {
        if (plan instanceof PhysicalCreateNode create) {
            out.println("OK (created table " + create.getTableDefinition().getName() + ")");
            return;
        }
        if (plan instanceof PhysicalInsertNode insert) {
            out.println("OK (inserted 1 row into " + insert.getTableDefinition().getName() + ")");
            return;
        }
        if (plan instanceof PhysicalCreateIndexNode createIndex) {
            out.println("OK (created index " + createIndex.getIndexName() + " on " +
                    createIndex.getTable().getName() + "." + createIndex.getColumn().getName() +
                    " type=" + createIndex.getIndexType() + ")");
            return;
        }
        out.println("OK");
    }

    private void printError(PrintStream err, SqlException exception) {
        err.println("ERROR [" + exception.getStage() + "]: " + exception.getMessage());
        if (exception.getDetails() != null && !exception.getDetails().isBlank()) {
            err.println("DETAILS: " + exception.getDetails());
        }
    }

    private void printTable(List<String> columns, List<Object> rows, PrintStream out) {
        List<String> header = columns == null ? new ArrayList<>() : new ArrayList<>(columns);
        List<List<String>> rendered = new ArrayList<>();
        int columnCount = header.size();

        if (rows != null) {
            for (Object row : rows) {
                List<String> cells = renderRow(row);
                if (columnCount == 0) {
                    columnCount = cells.size();
                    if (header.isEmpty()) {
                        header = generateHeaders(columnCount);
                    }
                } else if (cells.size() > columnCount) {
                    if (header.size() < cells.size()) {
                        header = generateHeaders(cells.size());
                    }
                    columnCount = cells.size();
                }
                while (cells.size() < columnCount) {
                    cells.add("");
                }
                rendered.add(cells);
            }
        }

        if (columnCount == 0) {
            out.println("(0 rows)");
            return;
        }
        while (header.size() < columnCount) {
            header.add("col" + (header.size() + 1));
        }

        int[] widths = new int[columnCount];
        for (int i = 0; i < columnCount; i++) {
            String name = header.get(i);
            widths[i] = name == null ? 0 : name.length();
        }
        for (List<String> row : rendered) {
            for (int i = 0; i < columnCount && i < row.size(); i++) {
                String cell = row.get(i);
                if (cell != null && cell.length() > widths[i]) {
                    widths[i] = cell.length();
                }
            }
        }

        printSeparator(widths, out);
        printRow(header, widths, out);
        printSeparator(widths, out);
        for (List<String> row : rendered) {
            printRow(row, widths, out);
        }
        printSeparator(widths, out);
        if (rows == null || rows.isEmpty()) {
            out.println("(0 rows)");
        }
    }

    private List<String> renderRow(Object row) {
        List<String> cells = new ArrayList<>();
        if (row instanceof List<?> list) {
            for (Object value : list) {
                cells.add(formatCell(value));
            }
            return cells;
        }
        cells.add(formatCell(row));
        return cells;
    }

    private List<String> generateHeaders(int count) {
        List<String> headers = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            headers.add("col" + (i + 1));
        }
        return headers;
    }

    private String formatCell(Object value) {
        if (value == null) {
            return "null";
        }
        return value.toString();
    }

    private void printSeparator(int[] widths, PrintStream out) {
        StringBuilder sb = new StringBuilder();
        sb.append('+');
        for (int width : widths) {
            sb.append("-".repeat(width + 2)).append('+');
        }
        out.println(sb);
    }

    private void printRow(List<String> cells, int[] widths, PrintStream out) {
        StringBuilder sb = new StringBuilder();
        sb.append('|');
        for (int i = 0; i < widths.length; i++) {
            String cell = i < cells.size() ? cells.get(i) : "";
            sb.append(' ').append(padRight(cell, widths[i])).append(' ').append('|');
        }
        out.println(sb);
    }

    private String padRight(String value, int width) {
        String safe = value == null ? "" : value;
        int padding = width - safe.length();
        if (padding <= 0) {
            return safe;
        }
        return safe + " ".repeat(padding);
    }
}
