package ru.open.cu.student.semantic;

import ru.open.cu.student.catalog.model.ColumnDefinition;
import ru.open.cu.student.catalog.model.TableDefinition;

public class SemanticColumnRef implements SemanticExpr {
    private final TableDefinition table;
    private final ColumnDefinition column;

    public SemanticColumnRef(TableDefinition table, ColumnDefinition column) {
        this.table = table;
        this.column = column;
    }

    public TableDefinition getTable() {
        return table;
    }

    public ColumnDefinition getColumn() {
        return column;
    }

    @Override
    public String toString() {
        return "SemanticColumnRef(" + table.getName() + "." + column.getName() + " : typeOid=" + column.getTypeOid() + ")";
    }
}