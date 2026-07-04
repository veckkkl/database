package ru.open.cu.student.execution;

import ru.open.cu.student.catalog.manager.CatalogManager;
import ru.open.cu.student.catalog.model.TableDefinition;
import ru.open.cu.student.catalog.model.ColumnDefinition;
import ru.open.cu.student.catalog.operation.OperationManager;
import ru.open.cu.student.execution.executors.BTreeIndexScanExecutor;
import ru.open.cu.student.execution.executors.CreateTableExecutor;
import ru.open.cu.student.execution.executors.Executor;
import ru.open.cu.student.execution.executors.HashIndexScanExecutor;
import ru.open.cu.student.execution.executors.InsertExecutor;
import ru.open.cu.student.index.Index;
import ru.open.cu.student.index.IndexManager;
import ru.open.cu.student.index.IndexType;
import ru.open.cu.student.index.btree.BPlusTreeIndex;
import ru.open.cu.student.index.hash.HashIndex;
import ru.open.cu.student.optimizer.node.PhysicalCreateIndexNode;
import ru.open.cu.student.optimizer.node.PhysicalCreateNode;
import ru.open.cu.student.optimizer.node.PhysicalIndexScanNode;
import ru.open.cu.student.optimizer.node.PhysicalInsertNode;
import ru.open.cu.student.optimizer.node.PhysicalPlanNode;

import java.util.List;

public class ExecutorFactoryImpl implements ExecutorFactory {
    private final CatalogManager catalogManager;
    private final OperationManager operationManager;
    private final IndexManager indexManager;

    public ExecutorFactoryImpl(CatalogManager catalogManager,
                               OperationManager operationManager,
                               IndexManager indexManager) {
        this.catalogManager = catalogManager;
        this.operationManager = operationManager;
        this.indexManager = indexManager;
    }

    @Override
    public Executor createExecutor(PhysicalPlanNode plan) {
        if (plan instanceof PhysicalCreateNode create) {
            return new CreateTableExecutor(catalogManager, create.getTableDefinition());
        } else if (plan instanceof PhysicalCreateIndexNode createIndex) {
            if (indexManager == null) {
                throw new IllegalStateException("IndexManager is required for CREATE INDEX");
            }
            return new ru.open.cu.student.execution.executors.CreateIndexExecutor(indexManager, createIndex);
        } else if (plan instanceof PhysicalInsertNode insert) {
            return new InsertExecutor(
                    operationManager,
                    insert.getTableDefinition(),
                    insert.getValues()
            );
        } else if (plan instanceof ru.open.cu.student.optimizer.node.PhysicalProjectNode project) {
            Executor child = createExecutor(project.getChild());
            List<ColumnDefinition> schema = resolveSchema(project);
            return new ru.open.cu.student.execution.executors.ProjectExecutor(child, project.getTargets(), schema);
        } else if (plan instanceof ru.open.cu.student.optimizer.node.PhysicalFilterNode filter) {
            Executor child = createExecutor(filter.getChild());
            List<ColumnDefinition> schema = resolveSchema(filter);
            return new ru.open.cu.student.execution.executors.FilterExecutor(child, filter.getPredicate(), schema);
        } else if (plan instanceof ru.open.cu.student.optimizer.node.PhysicalSeqScanNode scan) {
            return new ru.open.cu.student.execution.executors.SeqScanExecutor(operationManager, scan.getTable());
        } else if (plan instanceof PhysicalIndexScanNode indexNode) {
            // сам узел содержит ссылку на индекс, таблицу и буфер строк
            TableDefinition table = indexNode.getTable();
            if (table == null && indexNode.getTableName() != null) {
                table = catalogManager.getTable(indexNode.getTableName());
            }
            Index index = resolveIndex(indexNode);
            if (index == null) {
                throw new IllegalStateException("Index not found for scan: " + indexNode.getIndexName());
            }
            if (table == null) {
                throw new IllegalStateException("Table not found for index scan: " + indexNode.getTableName());
            }
            if (operationManager == null) {
                throw new IllegalStateException("OperationManager is required for index scan execution");
            }
            final TableDefinition tableFinal = table;

            if (indexNode.getIndexType() == IndexType.HASH && indexNode.hasHashIndex()) {
                Comparable<?> searchKey = indexNode.getValue();
                return new HashIndexScanExecutor((HashIndex) index, searchKey,
                        tid -> operationManager.fetchByTid(tableFinal, tid));
            } else if (indexNode.getIndexType() == IndexType.BTREE && indexNode.hasBTreeIndex()) {
                if (indexNode.hasRange()) {
                    return new BTreeIndexScanExecutor(
                            (BPlusTreeIndex) index,
                            indexNode.getRangeFrom(),
                            indexNode.getRangeTo(),
                            indexNode.isRangeInclusive(),
                            tid -> operationManager.fetchByTid(tableFinal, tid)
                    );
                } else {
                    return new BTreeIndexScanExecutor(
                            (BPlusTreeIndex) index,
                            indexNode.getValue(),
                            tid -> operationManager.fetchByTid(tableFinal, tid)
                    );
                }
            } else if (indexNode.getIndexType() == IndexType.HASH) {
                Comparable<?> searchKey = indexNode.getValue();
                return new HashIndexScanExecutor((HashIndex) index, searchKey,
                        tid -> operationManager.fetchByTid(tableFinal, tid));
            } else if (indexNode.getIndexType() == IndexType.BTREE) {
                if (indexNode.hasRange()) {
                    return new BTreeIndexScanExecutor(
                            (BPlusTreeIndex) index,
                            indexNode.getRangeFrom(),
                            indexNode.getRangeTo(),
                            indexNode.isRangeInclusive(),
                            tid -> operationManager.fetchByTid(tableFinal, tid)
                    );
                }
                return new BTreeIndexScanExecutor(
                        (BPlusTreeIndex) index,
                        indexNode.getValue(),
                        tid -> operationManager.fetchByTid(tableFinal, tid)
                );
            }
        }
        throw new UnsupportedOperationException(
                "Неподдерживаемый узел физ плана: " + plan.getClass().getSimpleName()
        );
    }

    private Index resolveIndex(PhysicalIndexScanNode indexNode) {
        if (indexNode.getIndexType() == IndexType.HASH && indexNode.hasHashIndex()) {
            return indexNode.getHashIndex();
        }
        if (indexNode.getIndexType() == IndexType.BTREE && indexNode.hasBTreeIndex()) {
            return indexNode.getBTreeIndex();
        }
        if (indexManager == null) {
            return null;
        }
        Index index = indexManager.getIndex(indexNode.getIndexName());
        if (index == null) {
            return null;
        }
        if (indexNode.getIndexType() == IndexType.HASH && !(index instanceof HashIndex)) {
            throw new IllegalStateException("Expected HASH index for " + indexNode.getIndexName());
        }
        if (indexNode.getIndexType() == IndexType.BTREE && !(index instanceof BPlusTreeIndex)) {
            throw new IllegalStateException("Expected BTREE index for " + indexNode.getIndexName());
        }
        return index;
    }

    private List<ColumnDefinition> resolveSchema(PhysicalPlanNode plan) {
        TableDefinition table = resolveTable(plan);
        if (table == null) {
            return List.of();
        }
        return catalogManager.getColumns(table);
    }

    private TableDefinition resolveTable(PhysicalPlanNode plan) {
        if (plan instanceof ru.open.cu.student.optimizer.node.PhysicalSeqScanNode seq) {
            return seq.getTable();
        }
        if (plan instanceof PhysicalIndexScanNode index) {
            TableDefinition table = index.getTable();
            if (table == null && index.getTableName() != null) {
                return catalogManager.getTable(index.getTableName());
            }
            return table;
        }
        if (plan instanceof ru.open.cu.student.optimizer.node.PhysicalFilterNode filter) {
            return resolveTable(filter.getChild());
        }
        if (plan instanceof ru.open.cu.student.optimizer.node.PhysicalProjectNode project) {
            return resolveTable(project.getChild());
        }
        return null;
    }
}
