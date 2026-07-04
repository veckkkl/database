package ru.open.cu.student.execution.executors;

import ru.open.cu.student.ast.Expr;
import ru.open.cu.student.catalog.model.ColumnDefinition;

import java.util.List;

public class FilterExecutor implements Executor {
    private final Executor child;
    private final Expr predicate;
    private final RowExpressionEvaluator evaluator;

    public FilterExecutor(Executor child, Expr predicate, List<ColumnDefinition> schema) {
        this.child = child;
        this.predicate = predicate;
        this.evaluator = new RowExpressionEvaluator(schema);
    }
    @Override
    public void open() {
        child.open();
    }
    @Override
    public Object next() {
        while (true) {
            Object row = child.next();
            if (row == null) return null;
            if (evaluate(row)) return row;
        }
    }
    @Override
    public void close() {
        child.close();
    }
    private boolean evaluate(Object row) {
        if (predicate == null) {
            return true;
        }
        if (!(row instanceof List<?> list)) {
            throw new IllegalArgumentException("FilterExecutor expects row as List<Object>");
        }
        Object value = evaluator.eval(predicate, (List<Object>) list);
        if (!(value instanceof Boolean)) {
            throw new IllegalArgumentException("Filter predicate must evaluate to boolean");
        }
        return (Boolean) value;
    }
}
