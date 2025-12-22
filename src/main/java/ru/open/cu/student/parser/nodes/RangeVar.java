package ru.open.cu.student.parser.nodes;

public class RangeVar extends AstNode {
    private final String relname;
    private final String alias; // может быть null

    public RangeVar(String relname, String alias) {
        this.relname = relname;
        this.alias = alias;
    }

    public String getRelname() {
        return relname;
    }

    public String getAlias() {
        return alias;
    }

    @Override
    public String toString() {
        return "RangeVar(" + relname + (alias != null ? " AS " + alias : "") + ")";
    }
}

