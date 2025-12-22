package ru.open.cu.student.optimizer.node;

import ru.open.cu.student.ast.Expr;

public class PhysicalFilterNode extends PhysicalPlanNode {
    private final PhysicalPlanNode child;
    private final Expr predicate;
    public PhysicalFilterNode(PhysicalPlanNode child, Expr predicate) {
        super("PhysicalFilter");
        this.child = child;
        this.predicate = predicate;
    }
    public PhysicalPlanNode getChild() {
        return child;
    }
    public Expr getPredicate() {
        return predicate;
    }
    @Override
    public String prettyPrint(String indent) {
        return indent + "PhysicalFilter(" + predicate + ")\n" + child.prettyPrint(indent + "  ");
    }
}