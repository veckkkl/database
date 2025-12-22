package ru.open.cu.student.semantic;

public class SemanticConst implements SemanticExpr {
    private final Object value; // Long, Double, String

    public SemanticConst(Object value) {
        this.value = value;
    }

    public Object getValue() {
        return value;
    }

    @Override
    public String toString() {
        if (value instanceof String) return "SemanticConst('" + value + "')";
        return "SemanticConst(" + value + ")";
    }
}