package ru.open.cu.student.optimizer.node;

import ru.open.cu.student.catalog.model.ColumnDefinition;
import ru.open.cu.student.catalog.model.TableDefinition;
import ru.open.cu.student.index.IndexType;

public class PhysicalCreateIndexNode extends PhysicalPlanNode {
    private final TableDefinition table;
    private final ColumnDefinition column;
    private final String indexName;
    private final IndexType indexType;

    public PhysicalCreateIndexNode(TableDefinition table,
                                   ColumnDefinition column,
                                   String indexName,
                                   IndexType indexType) {
        super("PhysicalCreateIndex");
        this.table = table;
        this.column = column;
        this.indexName = indexName;
        this.indexType = indexType;
    }

    public TableDefinition getTable() {
        return table;
    }

    public ColumnDefinition getColumn() {
        return column;
    }

    public String getIndexName() {
        return indexName;
    }

    public IndexType getIndexType() {
        return indexType;
    }

    @Override
    public String prettyPrint(String indent) {
        return indent + "PhysicalCreateIndex(" + indexName + " on " + table.getName() + "." +
                column.getName() + " type=" + indexType + ")\n";
    }
}
