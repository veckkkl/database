package ru.open.cu.student.execution.executors;

import ru.open.cu.student.ast.AConst;
import ru.open.cu.student.ast.AExpr;
import ru.open.cu.student.ast.ColumnRef;
import ru.open.cu.student.ast.Expr;
import ru.open.cu.student.catalog.model.ColumnDefinition;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

class RowExpressionEvaluator {
    private final List<ColumnDefinition> schema;
    private final Map<String, Integer> indexByName;

    RowExpressionEvaluator(List<ColumnDefinition> schema) {
        if (schema == null) {
            throw new IllegalArgumentException("Schema is required for expression evaluation");
        }
        List<ColumnDefinition> sorted = new ArrayList<>(schema);
        sorted.sort(Comparator.comparingInt(ColumnDefinition::getPosition));
        this.schema = sorted;
        this.indexByName = new HashMap<>();
        for (int i = 0; i < sorted.size(); i++) {
            String name = sorted.get(i).getName();
            indexByName.put(name.toLowerCase(Locale.ROOT), i);
        }
    }

    Object eval(Expr expr, List<Object> row) {
        if (expr == null) {
            return null;
        }
        if (expr instanceof AConst c) {
            return c.value;
        }
        if (expr instanceof ColumnRef ref) {
            return resolveColumn(ref, row);
        }
        if (expr instanceof AExpr aExpr) {
            return evalAExpr(aExpr, row);
        }
        throw new IllegalArgumentException("Unsupported expression type: " + expr.getClass().getSimpleName());
    }

    private Object resolveColumn(ColumnRef ref, List<Object> row) {
        String column = ref.column;
        if (column == null) {
            throw new IllegalArgumentException("Column reference is missing a column name");
        }
        Integer idx = indexByName.get(column.toLowerCase(Locale.ROOT));
        if (idx == null) {
            throw new IllegalArgumentException("Unknown column in row: " + column);
        }
        if (idx < 0 || idx >= row.size()) {
            throw new IllegalArgumentException("Column index out of bounds for '" + column + "'");
        }
        return row.get(idx);
    }

    private Boolean evalAExpr(AExpr expr, List<Object> row) {
        return switch (expr.op) {
            case AND -> evalBoolean(expr.left, row) && evalBoolean(expr.right, row);
            case OR -> evalBoolean(expr.left, row) || evalBoolean(expr.right, row);
            case EQ, NEQ, LT, GT, LE, GE -> compareValues(expr.op, eval(expr.left, row), eval(expr.right, row));
        };
    }

    private boolean evalBoolean(Expr expr, List<Object> row) {
        Object value = eval(expr, row);
        if (!(value instanceof Boolean)) {
            throw new IllegalArgumentException("Expected boolean expression, got: " +
                    (value == null ? "null" : value.getClass().getSimpleName()));
        }
        return (Boolean) value;
    }

    private boolean compareValues(AExpr.Op op, Object left, Object right) {
        if (left == null || right == null) {
            return false;
        }
        if (left instanceof Number && right instanceof Number) {
            int cmp = Double.compare(((Number) left).doubleValue(), ((Number) right).doubleValue());
            return compareByOp(op, cmp);
        }
        if (left instanceof String && right instanceof String) {
            int cmp = ((String) left).compareTo((String) right);
            return compareByOp(op, cmp);
        }
        if (left instanceof Boolean && right instanceof Boolean) {
            if (op != AExpr.Op.EQ && op != AExpr.Op.NEQ) {
                throw new IllegalArgumentException("Boolean values support only = and != comparisons");
            }
            boolean eq = left.equals(right);
            return op == AExpr.Op.EQ ? eq : !eq;
        }
        if (!left.getClass().equals(right.getClass())) {
            throw new IllegalArgumentException("Cannot compare " + left.getClass().getSimpleName() +
                    " with " + right.getClass().getSimpleName());
        }
        if (left instanceof Comparable<?> comparable) {
            @SuppressWarnings("unchecked")
            Comparable<Object> casted = (Comparable<Object>) comparable;
            int cmp = casted.compareTo(right);
            return compareByOp(op, cmp);
        }
        throw new IllegalArgumentException("Values are not comparable: " + left.getClass().getSimpleName());
    }

    private boolean compareByOp(AExpr.Op op, int cmp) {
        return switch (op) {
            case EQ -> cmp == 0;
            case NEQ -> cmp != 0;
            case LT -> cmp < 0;
            case GT -> cmp > 0;
            case LE -> cmp <= 0;
            case GE -> cmp >= 0;
            default -> throw new IllegalArgumentException("Unsupported comparison operator: " + op);
        };
    }
}
