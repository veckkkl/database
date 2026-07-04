package ru.open.cu.student;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.open.cu.student.catalog.manager.CatalogManager;
import ru.open.cu.student.catalog.manager.PagedCatalogManager;
import ru.open.cu.student.catalog.operation.DefaultOperationManager;
import ru.open.cu.student.catalog.operation.OperationManager;
import ru.open.cu.student.execution.ExecutorFactory;
import ru.open.cu.student.execution.ExecutorFactoryImpl;
import ru.open.cu.student.execution.QueryExecutionEngine;
import ru.open.cu.student.execution.QueryExecutionEngineImpl;
import ru.open.cu.student.execution.executors.Executor;
import ru.open.cu.student.index.IndexManager;
import ru.open.cu.student.lexer.DefaultLexer;
import ru.open.cu.student.lexer.Lexer;
import ru.open.cu.student.lexer.Token;
import ru.open.cu.student.memory.buffer.BufferPoolManager;
import ru.open.cu.student.memory.buffer.DefaultBufferPoolManager;
import ru.open.cu.student.memory.manager.HeapPageFileManager;
import ru.open.cu.student.memory.manager.PageFileManager;
import ru.open.cu.student.memory.replacer.LRUReplacer;
import ru.open.cu.student.memory.replacer.Replacer;
import ru.open.cu.student.optimizer.Optimizer;
import ru.open.cu.student.optimizer.OptimizerImpl;
import ru.open.cu.student.optimizer.node.PhysicalPlanNode;
import ru.open.cu.student.parser.DefaultParser;
import ru.open.cu.student.parser.Parser;
import ru.open.cu.student.parser.nodes.AstNode;
import ru.open.cu.student.planner.Planner;
import ru.open.cu.student.planner.PlannerImpl;
import ru.open.cu.student.planner.node.LogicalPlanNode;
import ru.open.cu.student.semantic.DefaultSemanticAnalyzer;
import ru.open.cu.student.semantic.QueryTree;
import ru.open.cu.student.semantic.SemanticAnalyzer;
import ru.open.cu.student.semantic.SemanticToAstConverter;
import ru.open.cu.student.storage.TableStorageManager;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class SqlRestartIntegrationTest {

    @Test
    void createInsertSelectAfterRestart(@TempDir Path tempDir) {
        Path dataDir = tempDir.resolve("data");

        Pipeline pipeline = new Pipeline(dataDir);
        pipeline.execute("CREATE TABLE users (id INT, name TEXT);");
        pipeline.execute("INSERT INTO users (id, name) VALUES (1, 'Ann');");
        pipeline.flush();

        Pipeline restarted = new Pipeline(dataDir);
        List<Object> rows = restarted.execute("SELECT * FROM users;");

        assertNotNull(rows);
        assertEquals(1, rows.size());
        Object row = rows.get(0);
        assertTrue(row instanceof List);
        List<?> rowList = (List<?>) row;
        assertEquals(2, rowList.size());
        assertEquals(1L, rowList.get(0));
        assertEquals("Ann", rowList.get(1));
    }

    @Test
    void selectWithWhereFiltersRows(@TempDir Path tempDir) {
        Path dataDir = tempDir.resolve("data");
        Pipeline pipeline = new Pipeline(dataDir);

        pipeline.execute("CREATE TABLE users (id INT, name TEXT, age INT);");
        pipeline.execute("INSERT INTO users (id, name, age) VALUES (1, 'Alice', 22);");
        pipeline.execute("INSERT INTO users (id, name, age) VALUES (2, 'Bob', 18);");
        pipeline.execute("INSERT INTO users (id, name, age) VALUES (3, 'Carol', 17);");
        pipeline.execute("INSERT INTO users (id, name, age) VALUES (4, 'Dave', 25);");

        List<Object> rows = pipeline.execute("SELECT name, age FROM users WHERE age > 18;");

        assertNotNull(rows);
        assertEquals(2, rows.size());
        assertEquals(List.of("Alice", 22L), rows.get(0));
        assertEquals(List.of("Dave", 25L), rows.get(1));
    }

    @Test
    void selectProjectionReturnsOnlyRequestedColumns(@TempDir Path tempDir) {
        Path dataDir = tempDir.resolve("data");
        Pipeline pipeline = new Pipeline(dataDir);

        pipeline.execute("CREATE TABLE users (id INT, name TEXT, age INT);");
        pipeline.execute("INSERT INTO users (id, name, age) VALUES (1, 'Alice', 22);");
        pipeline.execute("INSERT INTO users (id, name, age) VALUES (2, 'Bob', 18);");

        List<Object> rows = pipeline.execute("SELECT name FROM users WHERE id = 2;");

        assertNotNull(rows);
        assertEquals(1, rows.size());
        assertEquals(List.of("Bob"), rows.get(0));
    }

    @Test
    void indexPersistsAndFetchesRowsByTid(@TempDir Path tempDir) {
        Path dataDir = tempDir.resolve("data");
        Pipeline pipeline = new Pipeline(dataDir);

        pipeline.execute("CREATE TABLE users (id INT, name TEXT);");
        pipeline.execute("INSERT INTO users (id, name) VALUES (1, 'Ann');");
        pipeline.execute("INSERT INTO users (id, name) VALUES (2, 'Bob');");
        pipeline.execute("CREATE INDEX idx_users_id ON users USING HASH (id);");
        pipeline.flush();

        Pipeline restarted = new Pipeline(dataDir);
        ru.open.cu.student.index.hash.HashIndex index =
                (ru.open.cu.student.index.hash.HashIndex) restarted.getIndexManager().getIndex("idx_users_id");
        assertNotNull(index);

        var table = restarted.getCatalogManager().getTable("users");
        var exec = new ru.open.cu.student.execution.executors.HashIndexScanExecutor(
                index,
                2L,
                tid -> restarted.getOperationManager().fetchByTid(table, tid)
        );

        exec.open();
        Object row = exec.next();
        exec.close();

        assertEquals(List.of(2L, "Bob"), row);
    }

    private static class Pipeline {
        private final Lexer lexer;
        private final Parser parser;
        private final SemanticAnalyzer semanticAnalyzer;
        private final Planner planner;
        private final Optimizer optimizer;
        private final ExecutorFactory executorFactory;
        private final QueryExecutionEngine executionEngine;
        private final OperationManager operationManager;
        private final BufferPoolManager catalogBufferPool;
        private final CatalogManager catalogManager;
        private final IndexManager indexManager;

        Pipeline(Path dataDir) {
            PageFileManager fileManager = new HeapPageFileManager();
            Replacer replacer = new LRUReplacer();
            this.catalogBufferPool = new DefaultBufferPoolManager(
                    16,
                    fileManager,
                    replacer,
                    dataDir.resolve("catalog").resolve("catalog.db")
            );
            this.catalogManager = new PagedCatalogManager(catalogBufferPool);
            TableStorageManager storageManager = new TableStorageManager(dataDir, 16);

            this.indexManager = new IndexManager(catalogManager, storageManager, dataDir);
            this.operationManager = new DefaultOperationManager(catalogManager, storageManager, indexManager);
            this.lexer = new DefaultLexer();
            this.parser = new DefaultParser();
            this.semanticAnalyzer = new DefaultSemanticAnalyzer();
            this.planner = new PlannerImpl(catalogManager);
            this.optimizer = new OptimizerImpl(catalogManager);
            this.executionEngine = new QueryExecutionEngineImpl();
            this.executorFactory = new ExecutorFactoryImpl(catalogManager, operationManager, indexManager);
        }

        List<Object> execute(String sql) {
            List<Token> tokens = lexer.tokenize(sql);
            AstNode ast = parser.parse(tokens);
            QueryTree semanticTree = semanticAnalyzer.analyze(ast, catalogManager);
            ru.open.cu.student.ast.QueryTree planInput = SemanticToAstConverter.toAstQueryTree(semanticTree);
            LogicalPlanNode logicalPlan = planner.plan(planInput);
            PhysicalPlanNode physicalPlan = optimizer.optimize(logicalPlan);
            Executor executor = executorFactory.createExecutor(physicalPlan);
            return executionEngine.execute(executor);
        }

        void flush() {
            operationManager.flushAll();
            catalogBufferPool.flushAllPages();
        }

        IndexManager getIndexManager() {
            return indexManager;
        }

        OperationManager getOperationManager() {
            return operationManager;
        }

        CatalogManager getCatalogManager() {
            return catalogManager;
        }

    }
}
