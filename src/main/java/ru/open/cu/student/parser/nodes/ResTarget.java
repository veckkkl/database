package ru.open.cu.student.parser.nodes;

public class ResTarget extends AstNode {
    private final Expr val; // например ColumnRef или AExpr
    private final String alias; // может быть null

    public ResTarget(Expr val, String alias) {
        this.val = val;
        this.alias = alias;
    }

    public Expr getVal() {
        return val;
    }

    public String getAlias() {
        return alias;
    }

    @Override
    public String toString() {
        return "ResTarget(" + val + (alias != null ? " AS " + alias : "") + ")";
    }
}

