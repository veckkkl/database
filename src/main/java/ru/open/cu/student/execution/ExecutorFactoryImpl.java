package ru.open.cu.student.execution;

import ru.open.cu.student.catalog.manager.CatalogManager;
import ru.open.cu.student.catalog.model.TableDefinition;
import ru.open.cu.student.catalog.operation.OperationManager;
import ru.open.cu.student.execution.executors.BTreeIndexScanExecutor;
import ru.open.cu.student.execution.executors.CreateTableExecutor;
import ru.open.cu.student.execution.executors.Executor;
import ru.open.cu.student.execution.executors.HashIndexScanExecutor;
import ru.open.cu.student.execution.executors.InsertExecutor;
import ru.open.cu.student.index.IndexType;
import ru.open.cu.student.index.btree.BPlusTreeIndex;
import ru.open.cu.student.index.hash.HashIndex;
import ru.open.cu.student.optimizer.node.PhysicalCreateNode;
import ru.open.cu.student.optimizer.node.PhysicalIndexScanNode;
import ru.open.cu.student.optimizer.node.PhysicalInsertNode;
import ru.open.cu.student.optimizer.node.PhysicalPlanNode;

public class ExecutorFactoryImpl implements ExecutorFactory {
    private final CatalogManager catalogManager;
    private final OperationManager operationManager;

    public ExecutorFactoryImpl(CatalogManager catalogManager, OperationManager operationManager) {
        this.catalogManager = catalogManager;
        this.operationManager = operationManager;
    }

    @Override
    public Executor createExecutor(PhysicalPlanNode plan) {
        if (plan instanceof PhysicalCreateNode create) {
            return new CreateTableExecutor(catalogManager, create.getTableDefinition());
        } else if (plan instanceof PhysicalInsertNode insert) {
            return new InsertExecutor(
                    operationManager,
                    insert.getTableDefinition(),
                    insert.getValues()
            );
        } else if (plan instanceof ru.open.cu.student.optimizer.node.PhysicalProjectNode project) {
            Executor child = createExecutor(project.getChild());
            return new ru.open.cu.student.execution.executors.ProjectExecutor(child, project.getTargets());
        } else if (plan instanceof ru.open.cu.student.optimizer.node.PhysicalFilterNode filter) {
            Executor child = createExecutor(filter.getChild());
            return new ru.open.cu.student.execution.executors.FilterExecutor(child, filter.getPredicate());
        } else if (plan instanceof ru.open.cu.student.optimizer.node.PhysicalSeqScanNode scan) {
            return new ru.open.cu.student.execution.executors.SeqScanExecutor(scan.getTable(), java.util.List.of());
        } else if (plan instanceof PhysicalIndexScanNode indexNode) {
            // сам узел содержит ссылку на индекс, таблицу и буфер строк
            TableDefinition table = indexNode.getTable();
            java.util.List<java.util.List<Object>> buffer = indexNode.getBuffer();

            if (indexNode.getIndexType() == IndexType.HASH && indexNode.hasHashIndex()) {
                HashIndex index = indexNode.getHashIndex();
                Comparable<?> searchKey = indexNode.getValue();
                return new HashIndexScanExecutor(index, searchKey, table, buffer);
            } else if (indexNode.getIndexType() == IndexType.BTREE && indexNode.hasBTreeIndex()) {
                BPlusTreeIndex index = indexNode.getBTreeIndex();
                if (indexNode.hasRange()) {
                    return new BTreeIndexScanExecutor(
                            index,
                            indexNode.getRangeFrom(),
                            indexNode.getRangeTo(),
                            table,
                            buffer
                    );
                } else {
                    return new BTreeIndexScanExecutor(
                            index,
                            indexNode.getValue(),
                            table,
                            buffer
                    );
                }
            }
        }
        throw new UnsupportedOperationException(
                "Неподдерживаемый узел физ плана: " + plan.getClass().getSimpleName()
        );
    }
}