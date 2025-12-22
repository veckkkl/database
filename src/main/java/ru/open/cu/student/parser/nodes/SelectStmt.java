package ru.open.cu.student.parser.nodes;

import java.util.List;

public class SelectStmt extends AstNode {
    private final List<ResTarget> targetList;
    private final List<RangeVar> fromClause;
    private final Expr whereClause;

    public SelectStmt(List<ResTarget> targetList, List<RangeVar> fromClause, Expr whereClause) {
        this.targetList = targetList;
        this.fromClause = fromClause;
        this.whereClause = whereClause;
    }

    public List<ResTarget> getTargetList() {
        return targetList;
    }

    public List<RangeVar> getFromClause() {
        return fromClause;
    }

    public Expr getWhereClause() {
        return whereClause;
    }

    @Override
    public String toString() {
        return "SelectStmt{\n" +
                "  targetList=" + targetList + ",\n" +
                "  fromClause=" + fromClause + ",\n" +
                "  whereClause=" + whereClause + "\n" +
                '}';
    }
}
