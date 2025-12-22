package ru.open.cu.student.optimizer.node;

import ru.open.cu.student.catalog.model.TableDefinition;

public class PhysicalSeqScanNode extends PhysicalPlanNode {
    private final TableDefinition table;
    public PhysicalSeqScanNode(TableDefinition table) {
        super("PhysicalSeqScan");
        this.table = table;
    }
    public TableDefinition getTable() {
        return table;
    }
    @Override
    public String prettyPrint(String indent) {
        return indent + "PhysicalSeqScan(" + table.getName() + ")\n";
    }
}