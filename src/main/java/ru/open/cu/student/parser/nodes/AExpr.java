package ru.open.cu.student.parser.nodes;

public class AExpr extends Expr {
    public enum Op {
        EQ, NEQ, LT, GT, LE, GE, AND, OR
    }

    private final Op op;
    private final Expr left;
    private final Expr right;

    public AExpr(Op op, Expr left, Expr right) {
        this.op = op;
        this.left = left;
        this.right = right;
    }

    public Op getOp() {
        return op;
    }

    public Expr getLeft() {
        return left;
    }

    public Expr getRight() {
        return right;
    }

    @Override
    public String toString() {
        return "AExpr(" + op + ", " + left + ", " + right + ")";
    }
}

