package ru.open.cu.student.execution.executors;

import ru.open.cu.student.ast.TargetEntry;
import ru.open.cu.student.catalog.model.ColumnDefinition;

import java.util.ArrayList;
import java.util.List;

public class ProjectExecutor implements Executor {
    private final Executor child;
    private final List<TargetEntry> targets;
    private final RowExpressionEvaluator evaluator;

    public ProjectExecutor(Executor child, List<TargetEntry> targets, List<ColumnDefinition> schema) {
        this.child = child;
        this.targets = targets;
        this.evaluator = new RowExpressionEvaluator(schema);
    }
    @Override
    public void open() {
        child.open();
    }
    @Override
    public Object next() {
        Object row = child.next();
        if (row == null) return null;
        return project(row);
    }
    @Override
    public void close() {
        child.close();
    }
    private Object project(Object row) {
        if (!(row instanceof List<?> list)) {
            throw new IllegalArgumentException("ProjectExecutor expects row as List<Object>");
        }
        if (targets == null || targets.isEmpty()) {
            return row;
        }
        if (targets.size() == 1 && targets.get(0).expr instanceof ru.open.cu.student.ast.ColumnRef ref
                && "*".equals(ref.column)) {
            return row;
        }
        List<Object> projected = new ArrayList<>(targets.size());
        for (TargetEntry target : targets) {
            Object value = evaluator.eval(target.expr, (List<Object>) list);
            projected.add(value);
        }
        return projected;
    }
}
