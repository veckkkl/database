package ru.open.cu.student.semantic;

public class SemanticAExpr implements SemanticExpr {

    public enum Op {
        EQ, NEQ, LT, GT, LE, GE, AND, OR
    }

    private final Op op;
    private final SemanticExpr left;
    private final SemanticExpr right;

    public SemanticAExpr(Op op, SemanticExpr left, SemanticExpr right) {
        this.op = op;
        this.left = left;
        this.right = right;
    }

    public Op getOp() {
        return op;
    }

    public SemanticExpr getLeft() {
        return left;
    }

    public SemanticExpr getRight() {
        return right;
    }

    @Override
    public String toString() {
        return "SemanticAExpr(" + op + ", " + left + ", " + right + ")";
    }
}

