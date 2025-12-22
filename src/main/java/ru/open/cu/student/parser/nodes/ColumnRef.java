package ru.open.cu.student.parser.nodes;

public class ColumnRef extends Expr {
    private final String catalogOrTable; // qualifier: может быть null
    private final String columnName;

    public ColumnRef(String catalogOrTable, String columnName) {
        this.catalogOrTable = catalogOrTable;
        this.columnName = columnName;
    }

    public ColumnRef(String columnName) {
        this(null, columnName);
    }

    public String getCatalogOrTable() {
        return catalogOrTable;
    }

    public String getColumnName() {
        return columnName;
    }

    @Override
    public String toString() {
        if (catalogOrTable != null) {
            return "ColumnRef(" + catalogOrTable + "." + columnName + ")";
        } else {
            return "ColumnRef(" + columnName + ")";
        }
    }
}

