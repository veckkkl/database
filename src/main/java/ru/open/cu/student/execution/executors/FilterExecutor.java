package ru.open.cu.student.execution.executors;

import ru.open.cu.student.ast.Expr;

public class FilterExecutor implements Executor {
    private final Executor child;
    private final Expr predicate;
    public FilterExecutor(Executor child, Expr predicate) {
        this.child = child;
        this.predicate = predicate;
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
        return true;
    }
}