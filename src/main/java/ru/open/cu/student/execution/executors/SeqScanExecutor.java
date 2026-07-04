package ru.open.cu.student.execution.executors;

import ru.open.cu.student.catalog.model.TableDefinition;
import ru.open.cu.student.catalog.operation.OperationManager;

import java.util.Iterator;
import java.util.List;

public class SeqScanExecutor implements Executor {
    private final TableDefinition table;
    private final OperationManager operationManager;
    private Iterator<List<Object>> iterator;
    private List<List<Object>> buffer;

    public SeqScanExecutor(TableDefinition table, List<List<Object>> buffer) {
        this.table = table;
        this.buffer = buffer;
        this.operationManager = null;
    }

    public SeqScanExecutor(OperationManager operationManager, TableDefinition table) {
        this.table = table;
        this.operationManager = operationManager;
        this.buffer = List.of();
    }
    @Override
    public void open() {
        if (operationManager != null) {
            buffer = operationManager.select(table.getName(), List.of());
        }
        ru.open.cu.student.execution.ExecutionStats.addSeqScanRows(buffer.size());
        iterator = buffer.iterator();
    }
    @Override
    public Object next() {
        if (iterator.hasNext()) {
            return iterator.next();
        }
        return null;
    }
    @Override
    public void close() {}
}
