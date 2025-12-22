package ru.open.cu.student.planner.node;

import ru.open.cu.student.catalog.model.TableDefinition;

public class ScanNode extends LogicalPlanNode {
    private final TableDefinition table;
    public ScanNode(TableDefinition table) {
        super("Scan");
        this.table = table;
    }
    public TableDefinition getTable() {
        return table;
    }
    @Override
    public String prettyPrint(String indent) {
        return indent + "Scan(" + table.getName() + ")\n";
    }
}