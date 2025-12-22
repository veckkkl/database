package ru.open.cu.student.execution.executors;

import ru.open.cu.student.ast.TargetEntry;
import java.util.List;

public class ProjectExecutor implements Executor {
    private final Executor child;
    private final List<TargetEntry> targets;
    public ProjectExecutor(Executor child, List<TargetEntry> targets) {
        this.child = child;
        this.targets = targets;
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
        return row;
    }
}