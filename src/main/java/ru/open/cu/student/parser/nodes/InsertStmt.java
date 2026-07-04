package ru.open.cu.student.parser.nodes;

import java.util.List;

public class InsertStmt extends AstNode {
    private final String tableName;
    private final List<String> columns;
    private final List<Expr> values;

    public InsertStmt(String tableName, List<String> columns, List<Expr> values) {
        this.tableName = tableName;
        this.columns = columns;
        this.values = values;
    }

    public String getTableName() {
        return tableName;
    }

    public List<String> getColumns() {
        return columns;
    }

    public List<Expr> getValues() {
        return values;
    }

    @Override
    public String toString() {
        return "InsertStmt{\n" +
                "  tableName='" + tableName + "',\n" +
                "  columns=" + columns + ",\n" +
                "  values=" + values + "\n" +
                '}';
    }
}
