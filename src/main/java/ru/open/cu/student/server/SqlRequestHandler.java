package ru.open.cu.student.server;

import ru.open.cu.student.catalog.manager.CatalogManager;
import ru.open.cu.student.catalog.operation.DefaultOperationManager;
import ru.open.cu.student.catalog.operation.OperationManager;
import ru.open.cu.student.execution.ExecutorFactory;
import ru.open.cu.student.execution.ExecutorFactoryImpl;
import ru.open.cu.student.execution.QueryExecutionEngine;
import ru.open.cu.student.execution.QueryExecutionEngineImpl;
import ru.open.cu.student.error.SqlException;
import ru.open.cu.student.index.IndexManager;
import ru.open.cu.student.lexer.DefaultLexer;
import ru.open.cu.student.lexer.Lexer;
import ru.open.cu.student.memory.buffer.BufferPoolManager;
import ru.open.cu.student.catalog.manager.PagedCatalogManager;
import ru.open.cu.student.memory.buffer.DefaultBufferPoolManager;
import ru.open.cu.student.memory.manager.HeapPageFileManager;
import ru.open.cu.student.memory.manager.PageFileManager;
import ru.open.cu.student.memory.replacer.LRUReplacer;
import ru.open.cu.student.memory.replacer.Replacer;
import ru.open.cu.student.net.ProtocolConstants;
import ru.open.cu.student.net.Request;
import ru.open.cu.student.net.Response;
import ru.open.cu.student.optimizer.Optimizer;
import ru.open.cu.student.optimizer.OptimizerImpl;
import ru.open.cu.student.parser.DefaultParser;
import ru.open.cu.student.parser.Parser;
import ru.open.cu.student.planner.Planner;
import ru.open.cu.student.planner.PlannerImpl;
import ru.open.cu.student.semantic.DefaultSemanticAnalyzer;
import ru.open.cu.student.semantic.SemanticAnalyzer;
import ru.open.cu.student.storage.TableStorageManager;

import java.nio.file.Path;
import java.util.List;

public class SqlRequestHandler implements RequestHandler {
    private final SqlPipelineRunner pipelineRunner;

    public SqlRequestHandler() {
        this(Path.of("data"));
    }

    public SqlRequestHandler(Path dataDir) {
        BufferPoolManager catalogBufferPool = createCatalogBufferPool(dataDir);
        CatalogManager catalogManager = new PagedCatalogManager(catalogBufferPool);
        Lexer lexer = new DefaultLexer();
        Parser parser = new DefaultParser();
        SemanticAnalyzer semanticAnalyzer = new DefaultSemanticAnalyzer();
        Optimizer optimizer = new OptimizerImpl(catalogManager);
        QueryExecutionEngine executionEngine = new QueryExecutionEngineImpl();

        TableStorageManager storageManager = new TableStorageManager(dataDir, 32);
        IndexManager indexManager = new IndexManager(catalogManager, storageManager, dataDir);
        OperationManager operationManager = new DefaultOperationManager(catalogManager, storageManager, indexManager);
        Planner planner = new PlannerImpl(catalogManager);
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
    }

    @Override
    public Response handle(Request request, RequestContext context) {
        if (request == null) {
            return Response.error(ProtocolConstants.RESPONSE_TYPE_ACK,
                    errorPayload("SERVER", "Null request"));
        }
        if (request.getType() != ProtocolConstants.REQUEST_TYPE_SQL) {
            return Response.error(ProtocolConstants.RESPONSE_TYPE_ACK,
                    errorPayload("SERVER", "Unsupported request type: " + request.getType()));
        }
        String sql = request.getPayload();
        if (sql == null || sql.isBlank()) {
            return Response.error(ProtocolConstants.RESPONSE_TYPE_ACK,
                    errorPayload("SERVER", "Empty SQL payload"));
        }

        SqlPipelineRunner.Result result;
        try {
            result = pipelineRunner.execute(sql, context);
        } catch (SqlException exception) {
            return errorResponse(exception, context);
        }

        if (result.isSelect()) {
            return Response.ok(ProtocolConstants.RESPONSE_TYPE_RESULTSET,
                    serializeRows(result.rows()));
        }
        return Response.ok(ProtocolConstants.RESPONSE_TYPE_ACK, "OK");
    }

    private BufferPoolManager createCatalogBufferPool(Path dataDir) {
        int poolSize = 16;
        PageFileManager fileManager = new HeapPageFileManager();
        Replacer replacer = new LRUReplacer();
        Path dbPath = dataDir.resolve("catalog").resolve("catalog.db");
        return new DefaultBufferPoolManager(poolSize, fileManager, replacer, dbPath);
    }

    private String serializeRows(List<Object> rows) {
        if (rows == null) {
            return "[]";
        }
        StringBuilder sb = new StringBuilder();
        sb.append('[');
        for (int i = 0; i < rows.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(serializeValue(rows.get(i)));
        }
        sb.append(']');
        return sb.toString();
    }

    private String serializeValue(Object value) {
        if (value == null) {
            return "null";
        }
        if (value instanceof List<?> list) {
            StringBuilder sb = new StringBuilder();
            sb.append('[');
            for (int i = 0; i < list.size(); i++) {
                if (i > 0) {
                    sb.append(',');
                }
                sb.append(serializeValue(list.get(i)));
            }
            sb.append(']');
            return sb.toString();
        }
        if (value instanceof Number || value instanceof Boolean) {
            return value.toString();
        }
        return "\"" + escape(value.toString()) + "\"";
    }

    private String errorPayload(String stage, String message) {
        return "{\"stage\":\"" + escape(stage) + "\",\"message\":\"" + escape(message) + "\"}";
    }

    private String errorPayload(SqlException exception) {
        if (exception == null) {
            return errorPayload("SERVER", "Unknown error");
        }
        StringBuilder sb = new StringBuilder();
        sb.append("{\"stage\":\"").append(escape(exception.getStage().name())).append("\"");
        sb.append(",\"message\":\"").append(escape(exception.getMessage())).append("\"");
        if (exception.getDetails() != null) {
            sb.append(",\"details\":\"").append(escape(exception.getDetails())).append("\"");
        }
        sb.append('}');
        return sb.toString();
    }

    private Response errorResponse(SqlException exception, RequestContext context) {
        logError(context, exception.getStage(), exception.getMessage());
        return Response.error(ProtocolConstants.RESPONSE_TYPE_ACK, errorPayload(exception));
    }

    private void logError(RequestContext context, SqlException.Stage stage, String message) {
        String prefix = logPrefix(context, stage);
        System.err.println(prefix + " ERROR " + message);
    }

    private String logPrefix(RequestContext context, SqlException.Stage stage) {
        String session = context == null ? "session=unknown" : "session=" + context.getSessionId();
        String connection = context == null ? "connection=unknown" : "connection=" + context.getConnectionId();
        return "[" + session + " " + connection + " stage=" + stage + "]";
    }

    private String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
