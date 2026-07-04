package ru.open.cu.student.execution.executors;

import ru.open.cu.student.index.IndexManager;
import ru.open.cu.student.optimizer.node.PhysicalCreateIndexNode;

public class CreateIndexExecutor implements Executor {
    private final IndexManager indexManager;
    private final PhysicalCreateIndexNode node;

    public CreateIndexExecutor(IndexManager indexManager, PhysicalCreateIndexNode node) {
        this.indexManager = indexManager;
        this.node = node;
    }

    @Override
    public void open() { }

    @Override
    public Object next() {
        indexManager.createIndex(
                node.getIndexName(),
                node.getTable().getName(),
                node.getColumn().getName(),
                node.getIndexType()
        );
        return null;
    }

    @Override
    public void close() { }
}
