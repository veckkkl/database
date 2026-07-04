package ru.open.cu.student.server;

import ru.open.cu.student.catalog.manager.CatalogManager;
import ru.open.cu.student.catalog.operation.OperationManager;
import ru.open.cu.student.execution.ExecutionStats;
import ru.open.cu.student.execution.ExecutorFactory;
import ru.open.cu.student.execution.QueryExecutionEngine;
import ru.open.cu.student.execution.executors.Executor;
import ru.open.cu.student.error.SqlException;
import ru.open.cu.student.lexer.Lexer;
import ru.open.cu.student.lexer.Token;
import ru.open.cu.student.optimizer.Optimizer;
import ru.open.cu.student.optimizer.node.PhysicalPlanNode;
import ru.open.cu.student.parser.Parser;
import ru.open.cu.student.parser.nodes.AstNode;
import ru.open.cu.student.parser.nodes.SelectStmt;
import ru.open.cu.student.planner.Planner;
import ru.open.cu.student.planner.node.LogicalPlanNode;
import ru.open.cu.student.semantic.QueryTree;
import ru.open.cu.student.semantic.SemanticAnalyzer;
import ru.open.cu.student.semantic.SemanticToAstConverter;

import java.util.List;

public class SqlPipelineRunner {
    private final Lexer lexer;
    private final Parser parser;
    private final SemanticAnalyzer semanticAnalyzer;
    private final Planner planner;
    private final Optimizer optimizer;
    private final ExecutorFactory executorFactory;
    private final QueryExecutionEngine executionEngine;
    private final CatalogManager catalogManager;
    private final OperationManager operationManager;

    public SqlPipelineRunner(Lexer lexer,
                             Parser parser,
                             SemanticAnalyzer semanticAnalyzer,
                             Planner planner,
                             Optimizer optimizer,
                             ExecutorFactory executorFactory,
                             QueryExecutionEngine executionEngine,
                             CatalogManager catalogManager,
                             OperationManager operationManager) {
        this.lexer = lexer;
        this.parser = parser;
        this.semanticAnalyzer = semanticAnalyzer;
        this.planner = planner;
        this.optimizer = optimizer;
        this.executorFactory = executorFactory;
        this.executionEngine = executionEngine;
        this.catalogManager = catalogManager;
        this.operationManager = operationManager;
    }

    public Result execute(String sql, RequestContext context) {
        List<Token> tokens;
        try {
            logInfo(context, SqlException.Stage.LEXER, "input sql=" + sql);
            tokens = lexer.tokenize(sql);
            logInfo(context, SqlException.Stage.LEXER, "output tokens=" + tokens);
        } catch (Exception e) {
            throw wrap(e, SqlException.Stage.LEXER);
        }

        AstNode ast;
        try {
            logInfo(context, SqlException.Stage.PARSER, "input tokens=" + tokens);
            ast = parser.parse(tokens);
            logInfo(context, SqlException.Stage.PARSER, "output ast=" + ast);
        } catch (Exception e) {
            throw wrap(e, SqlException.Stage.PARSER);
        }

        QueryTree semanticTree;
        try {
            logInfo(context, SqlException.Stage.SEMANTIC, "input ast=" + ast);
            semanticTree = semanticAnalyzer.analyze(ast, catalogManager);
            logInfo(context, SqlException.Stage.SEMANTIC, "output tree=" + semanticTree);
        } catch (Exception e) {
            throw wrap(e, SqlException.Stage.SEMANTIC);
        }

        LogicalPlanNode logicalPlan;
        try {
            ru.open.cu.student.ast.QueryTree planInput = SemanticToAstConverter.toAstQueryTree(semanticTree);
            logInfo(context, SqlException.Stage.PLANNER, "input tree=" + planInput);
            logicalPlan = planner.plan(planInput);
            logInfo(context, SqlException.Stage.PLANNER, "output plan=" + logicalPlan.prettyPrint(""));
        } catch (Exception e) {
            throw wrap(e, SqlException.Stage.PLANNER);
        }

        PhysicalPlanNode physicalPlan;
        try {
            logInfo(context, SqlException.Stage.OPTIMIZER, "input logical=" + logicalPlan.prettyPrint(""));
            physicalPlan = optimizer.optimize(logicalPlan);
            logInfo(context, SqlException.Stage.OPTIMIZER, "output plan=" + physicalPlan.prettyPrint(""));
        } catch (Exception e) {
            throw wrap(e, SqlException.Stage.OPTIMIZER);
        }

        List<Object> results;
        try {
            ExecutionStats.reset();
            logInfo(context, SqlException.Stage.EXECUTOR, "input plan=" + physicalPlan.prettyPrint(""));
            Executor executor = executorFactory.createExecutor(physicalPlan);
            results = executionEngine.execute(executor);
            logInfo(context, SqlException.Stage.EXECUTOR,
                    "output rows=" + (results == null ? 0 : results.size()) +
                            " seqScanRows=" + ExecutionStats.getSeqScanRows() +
                            " indexScanRows=" + ExecutionStats.getIndexScanRows() +
                            " indexScanTids=" + ExecutionStats.getIndexScanTids());
        } catch (Exception e) {
            throw wrap(e, SqlException.Stage.EXECUTOR);
        }

        boolean isSelect = ast instanceof SelectStmt;
        if (!isSelect) {
            operationManager.flushAll();
        }

        List<String> outputColumns = logicalPlan.getOutputColumns();
        return new Result(isSelect, results, outputColumns, logicalPlan, physicalPlan);
    }

    public record Result(boolean isSelect,
                         List<Object> rows,
                         List<String> outputColumns,
                         LogicalPlanNode logicalPlan,
                         PhysicalPlanNode physicalPlan) {
    }

    private SqlException wrap(Exception exception, SqlException.Stage stage) {
        if (exception instanceof SqlException sql) {
            return sql;
        }
        String message = exception.getMessage();
        if (message == null || message.isBlank()) {
            message = exception.getClass().getSimpleName();
        }
        return new SqlException(stage, message, exception);
    }

    private void logInfo(RequestContext context, SqlException.Stage stage, String message) {
        String prefix = logPrefix(context, stage);
        System.out.println(prefix + " " + message);
    }

    private String logPrefix(RequestContext context, SqlException.Stage stage) {
        String session = context == null ? "session=unknown" : "session=" + context.getSessionId();
        String connection = context == null ? "connection=unknown" : "connection=" + context.getConnectionId();
        return "[" + session + " " + connection + " stage=" + stage + "]";
    }
}
