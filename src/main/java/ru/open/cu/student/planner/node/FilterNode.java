package ru.open.cu.student.planner.node;

import ru.open.cu.student.ast.Expr;

public class FilterNode extends LogicalPlanNode {
    private final LogicalPlanNode child;
    private final Expr predicate;
    public FilterNode(LogicalPlanNode child, Expr predicate) {
        super("Filter");
        this.child = child;
        this.predicate = predicate;
    }
    public LogicalPlanNode getChild() {
        return child;
    }
    public Expr getPredicate() {
        return predicate;
    }
    @Override
    public String prettyPrint(String indent) {
        return indent + "Filter(" + predicate + ")\n" + child.prettyPrint(indent + "  ");
    }
}