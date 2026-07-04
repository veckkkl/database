package ru.open.cu.student.ast;

public class AExpr extends Expr {
    public enum Op {
        EQ, NEQ, LT, GT, LE, GE, AND, OR
    }

    public final Op op;
    public final Expr left;
    public final Expr right;

    public AExpr(Op op, Expr left, Expr right) {
        this.op = op;
        this.left = left;
        this.right = right;
    }

    @Override
    public String toString() {
        return "AExpr(" + op + ", " + left + ", " + right + ")";
    }
}
