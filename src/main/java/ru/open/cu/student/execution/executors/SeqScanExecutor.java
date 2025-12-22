package ru.open.cu.student.execution.executors;

import ru.open.cu.student.catalog.model.TableDefinition;
import java.util.Iterator;
import java.util.List;

public class SeqScanExecutor implements Executor {
    private final TableDefinition table;
    private Iterator<List<Object>> iterator;
    private List<List<Object>> buffer;
    private int pos;
    public SeqScanExecutor(TableDefinition table, List<List<Object>> buffer) {
        this.table = table;
        this.buffer = buffer;
        this.pos = 0;
    }
    @Override
    public void open() {
        iterator = buffer.iterator();
        pos = 0;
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