package ru.open.cu.student.parser.nodes;

public class AConst extends Expr {
    private final Object value; // String или Number

    public AConst(Object value) {
        this.value = value;
    }

    public Object getValue() {
        return value;
    }

    @Override
    public String toString() {
        if (value instanceof String) {
            return "AConst('" + value + "')";
        } else {
            return "AConst(" + value + ")";
        }
    }
}
