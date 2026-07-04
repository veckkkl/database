package ru.open.cu.student.semantic;

import ru.open.cu.student.catalog.manager.CatalogManager;
import ru.open.cu.student.catalog.model.ColumnDefinition;
import ru.open.cu.student.catalog.model.TableDefinition;
import ru.open.cu.student.index.IndexType;
import ru.open.cu.student.parser.nodes.*;

import java.util.ArrayList;
import java.util.List;

public class DefaultSemanticAnalyzer implements SemanticAnalyzer {

    @Override
    public QueryTree analyze(AstNode ast, CatalogManager catalog) {
        if (ast instanceof SelectStmt selectStmt) {
            List<QueryTree.QueryTable> fromTables = analyzeFromClause(selectStmt.getFromClause(), catalog);
            List<QueryTree.QueryTarget> targets = analyzeTargetList(selectStmt.getTargetList(), fromTables, catalog);

            SemanticExpr where = null;
            if (selectStmt.getWhereClause() != null) {
                where = analyzeExpression(selectStmt.getWhereClause(), fromTables, catalog);
            }

            return new QueryTree(fromTables, targets, where);
        }
        if (ast instanceof CreateTableStmt createStmt) {
            return analyzeCreate(createStmt, catalog);
        }
        if (ast instanceof CreateIndexStmt createIndexStmt) {
            return analyzeCreateIndex(createIndexStmt, catalog);
        }
        if (ast instanceof InsertStmt insertStmt) {
            return analyzeInsert(insertStmt, catalog);
        }
        throw new SemanticException("Поддерживаются только операторы SELECT, CREATE, CREATE INDEX, INSERT.");
    }

    private QueryTree analyzeCreate(CreateTableStmt stmt, CatalogManager catalog) {
        String tableName = stmt.getTableName();
        boolean exists = catalog.listTables().stream()
                .anyMatch(t -> t.getName().equalsIgnoreCase(tableName));
        if (exists) {
            throw new SemanticException("Table '" + tableName + "' already exists");
        }
        if (stmt.getColumns() == null || stmt.getColumns().isEmpty()) {
            throw new SemanticException("CREATE TABLE requires at least one column");
        }

        List<QueryTree.CreateColumn> createColumns = new ArrayList<>();
        for (ColumnDef columnDef : stmt.getColumns()) {
            String colName = columnDef.getName();
            String normalizedType = normalizeTypeName(columnDef.getTypeName());
            if (catalog.getTypeByName(normalizedType) == null) {
                throw new SemanticException("Unknown type '" + columnDef.getTypeName() + "' for column '" + colName + "'");
            }
            boolean duplicate = createColumns.stream()
                    .anyMatch(c -> c.getName().equalsIgnoreCase(colName));
            if (duplicate) {
                throw new SemanticException("Duplicate column '" + colName + "' in CREATE TABLE");
            }
            createColumns.add(new QueryTree.CreateColumn(colName, normalizedType));
        }

        return QueryTree.forCreate(tableName, createColumns);
    }

    private QueryTree analyzeInsert(InsertStmt stmt, CatalogManager catalog) {
        TableDefinition table = resolveTable(stmt.getTableName(), catalog);
        List<ColumnDefinition> tableColumns = resolveTableColumns(table, catalog);

        List<String> insertColumns = stmt.getColumns();
        List<Expr> values = stmt.getValues();
        if (values == null || values.isEmpty()) {
            throw new SemanticException("INSERT requires values");
        }

        List<ColumnDefinition> orderedColumns = new ArrayList<>(tableColumns);
        List<SemanticExpr> orderedValues = new ArrayList<>();

        if (insertColumns == null || insertColumns.isEmpty()) {
            if (values.size() != tableColumns.size()) {
                throw new SemanticException("INSERT values count does not match table columns");
            }
            for (int i = 0; i < tableColumns.size(); i++) {
                orderedValues.add(analyzeInsertValue(values.get(i), tableColumns.get(i)));
            }
        } else {
            if (insertColumns.size() != values.size()) {
                throw new SemanticException("INSERT columns count does not match values count");
            }
            if (insertColumns.size() != tableColumns.size()) {
                throw new SemanticException("INSERT must specify all columns for now");
            }

            java.util.Map<String, Expr> valueByColumn = new java.util.HashMap<>();
            for (int i = 0; i < insertColumns.size(); i++) {
                String colName = insertColumns.get(i);
                if (valueByColumn.containsKey(colName.toLowerCase())) {
                    throw new SemanticException("Duplicate column '" + colName + "' in INSERT");
                }
                valueByColumn.put(colName.toLowerCase(), values.get(i));
            }

            for (ColumnDefinition column : tableColumns) {
                Expr valueExpr = valueByColumn.get(column.getName().toLowerCase());
                if (valueExpr == null) {
                    throw new SemanticException("Missing value for column '" + column.getName() + "'");
                }
                orderedValues.add(analyzeInsertValue(valueExpr, column));
            }
        }

        return QueryTree.forInsert(table.getName(), orderedColumns, orderedValues);
    }

    private QueryTree analyzeCreateIndex(CreateIndexStmt stmt, CatalogManager catalog) {
        String indexName = stmt.getIndexName();
        String tableName = stmt.getTableName();
        String columnName = stmt.getColumnName();
        String typeName = stmt.getIndexType();

        TableDefinition table = resolveTable(tableName, catalog);
        ColumnDefinition column = catalog.getColumn(table, columnName);
        if (column == null) {
            throw new SemanticException("Column '" + columnName + "' does not exist in table '" + tableName + "'");
        }
        if (catalog.getIndex(indexName) != null) {
            throw new SemanticException("Index '" + indexName + "' already exists");
        }

        IndexType indexType = normalizeIndexType(typeName);
        return QueryTree.forCreateIndex(indexName, tableName, columnName, indexType);
    }

    private List<QueryTree.QueryTable> analyzeFromClause(List<RangeVar> fromClause, CatalogManager catalog) {
        List<QueryTree.QueryTable> tables = new ArrayList<>();

        for (RangeVar rangeVar : fromClause) {
            String tableName = rangeVar.getRelname();
            TableDefinition tableDef = catalog.getTable(tableName);

            if (tableDef == null) {
                throw new SemanticException("Таблица '" + tableName + "' не существует");
            }
            tables.add(new QueryTree.QueryTable(tableDef, rangeVar.getAlias()));
        }
        return tables;
    }

    private List<QueryTree.QueryTarget> analyzeTargetList(List<ResTarget> targetList,
                                                          List<QueryTree.QueryTable> fromTables,
                                                          CatalogManager catalog) {
        List<QueryTree.QueryTarget> targets = new ArrayList<>();

        for (ResTarget resTarget : targetList) {
            Expr expr = resTarget.getVal();

            if (expr instanceof ColumnRef) {
                ColumnRef columnRef = (ColumnRef) expr;

                if ("*".equals(columnRef.getColumnName())) {
                    for (QueryTree.QueryTable table : fromTables) {
                        List<ru.open.cu.student.catalog.model.ColumnDefinition> cols =
                                catalog.getColumns(table.getTableDefinition());
                        if (cols == null) {
                            throw new SemanticException("SELECT * expansion requires a catalog that can list columns");
                        }
                        String tableAlias = table.getAlias() != null ? table.getAlias() : table.getTableDefinition().getName();
                        for (ru.open.cu.student.catalog.model.ColumnDefinition col : cols) {
                            targets.add(new QueryTree.QueryTarget(col, tableAlias, null));
                        }
                    }
                } else {
                    ColumnDefinition columnDef = resolveColumn(columnRef, fromTables, catalog);
                    String tableAlias = findTableAliasForColumn(columnRef, fromTables);

                    targets.add(new QueryTree.QueryTarget(columnDef, tableAlias, resTarget.getAlias()));
                }
            } else {
                throw new SemanticException("Expressions in SELECT list are not yet supported");
            }
        }

        return targets;
    }

    private SemanticExpr analyzeExpression(Expr expr, List<QueryTree.QueryTable> fromTables, CatalogManager catalog) {
        if (expr instanceof AExpr) {
            AExpr aExpr = (AExpr) expr;
            SemanticExpr left = analyzeExpression(aExpr.getLeft(), fromTables, catalog);
            SemanticExpr right = analyzeExpression(aExpr.getRight(), fromTables, catalog);

            if (aExpr.getOp() == AExpr.Op.AND || aExpr.getOp() == AExpr.Op.OR) {
            } else {
                checkTypeCompatibility(left, right, aExpr.getOp());
            }

            return new SemanticAExpr(convertOp(aExpr.getOp()), left, right);
        } else if (expr instanceof ColumnRef) {
            ColumnRef columnRef = (ColumnRef) expr;
            ColumnDefinition columnDef = resolveColumn(columnRef, fromTables, catalog);
            TableDefinition tableDef = findTableForColumn(columnRef, fromTables);

            return new SemanticColumnRef(tableDef, columnDef);
        } else if (expr instanceof AConst) {
            AConst aConst = (AConst) expr;
            return new SemanticConst(aConst.getValue());
        } else {
            throw new SemanticException("Unsupported expression type: " + expr.getClass().getSimpleName());
        }
    }

    private ColumnDefinition resolveColumn(ColumnRef columnRef, List<QueryTree.QueryTable> fromTables, CatalogManager catalog) {
        String tableName = columnRef.getCatalogOrTable();
        String columnName = columnRef.getColumnName();

        if (tableName != null) {
            // Qualified column reference: qualifier could be table name or alias
            TableDefinition tableDef = findTableByNameOrAlias(tableName, fromTables);
            if (tableDef == null) {
                throw new SemanticException("Table '" + tableName + "' does not exist");
            }
            ColumnDefinition columnDef = catalog.getColumn(tableDef, columnName);
            if (columnDef == null) {
                throw new SemanticException("Column '" + columnName + "' does not exist in table '" + tableName + "'");
            }
            return columnDef;
        } else {
            if (fromTables.size() == 1) {
                TableDefinition tableDef = fromTables.get(0).getTableDefinition();
                ColumnDefinition columnDef = catalog.getColumn(tableDef, columnName);
                if (columnDef == null) {
                    throw new SemanticException("Column '" + columnName + "' does not exist in table '" + tableDef.getName() + "'");
                }
                return columnDef;
            } else {
                throw new SemanticException("Column '" + columnName + "' is ambiguous (multiple tables in FROM clause)");
            }
        }
    }

    private TableDefinition resolveTable(String tableName, CatalogManager catalog) {
        try {
            TableDefinition table = catalog.getTable(tableName);
            if (table == null) {
                throw new SemanticException("Table '" + tableName + "' does not exist");
            }
            return table;
        } catch (RuntimeException e) {
            throw new SemanticException("Table '" + tableName + "' does not exist");
        }
    }

    private List<ColumnDefinition> resolveTableColumns(TableDefinition table, CatalogManager catalog) {
        List<ColumnDefinition> columns = catalog.getColumns(table);
        if (columns == null) {
            throw new SemanticException("Catalog does not support column listing");
        }
        return columns;
    }

    private SemanticExpr analyzeInsertValue(Expr expr, ColumnDefinition column) {
        if (!(expr instanceof AConst)) {
            throw new SemanticException("INSERT supports only literal values");
        }
        AConst constant = (AConst) expr;
        Object value = constant.getValue();

        if (column.getTypeOid() == 1) {
            if (!(value instanceof Long)) {
                throw new SemanticException("Column '" + column.getName() + "' expects INT64");
            }
        } else if (column.getTypeOid() == 2) {
            if (!(value instanceof String)) {
                throw new SemanticException("Column '" + column.getName() + "' expects VARCHAR");
            }
        }
        return new SemanticConst(value);
    }

    private String normalizeTypeName(String rawType) {
        if (rawType == null) {
            return null;
        }
        String upper = rawType.toUpperCase(java.util.Locale.ROOT);
        return switch (upper) {
            case "INT", "INTEGER", "INT64", "BIGINT" -> "INT64";
            case "TEXT", "VARCHAR", "STRING" -> "VARCHAR";
            default -> upper;
        };
    }

    private IndexType normalizeIndexType(String rawType) {
        if (rawType == null || rawType.isBlank()) {
            return IndexType.BTREE;
        }
        String upper = rawType.toUpperCase(java.util.Locale.ROOT);
        if ("HASH".equals(upper)) {
            return IndexType.HASH;
        }
        if ("BTREE".equals(upper) || "BPTREE".equals(upper) || "BPLUS".equals(upper)) {
            return IndexType.BTREE;
        }
        throw new SemanticException("Unknown index type: " + rawType);
    }

    private String findTableAliasForColumn(ColumnRef columnRef, List<QueryTree.QueryTable> fromTables) {
        String tableName = columnRef.getCatalogOrTable();

        if (tableName != null) {
            for (QueryTree.QueryTable table : fromTables) {
                if (tableName.equals(table.getTableDefinition().getName()) ||
                        tableName.equals(table.getAlias())) {
                    return table.getAlias() != null ? table.getAlias() : table.getTableDefinition().getName();
                }
            }
        } else {
            if (fromTables.size() == 1) {
                QueryTree.QueryTable table = fromTables.get(0);
                return table.getAlias() != null ? table.getAlias() : table.getTableDefinition().getName();
            }
        }
        return null;
    }

    private TableDefinition findTableForColumn(ColumnRef columnRef, List<QueryTree.QueryTable> fromTables) {
        String tableName = columnRef.getCatalogOrTable();

        if (tableName != null) {
            TableDefinition table = findTableByNameOrAlias(tableName, fromTables);
            if (table != null) return table;
        } else {
            if (fromTables.size() == 1) {
                return fromTables.get(0).getTableDefinition();
            }
        }

        return null;
    }

    private TableDefinition findTableByNameOrAlias(String qualifier, List<QueryTree.QueryTable> fromTables) {
        for (QueryTree.QueryTable t : fromTables) {
            if (qualifier.equals(t.getTableDefinition().getName())) return t.getTableDefinition();
            if (t.getAlias() != null && qualifier.equals(t.getAlias())) return t.getTableDefinition();
        }
        return null;
    }

    /**
     * Упрощённая модель типов для семантической проверки.
     */
    private enum InferredType {
        NUMBER,
        STRING,
        BOOLEAN,
        UNKNOWN
    }

    /**
     * Попытаться вывести тип выражения на основе его семантического представления.
     */
    private InferredType inferType(SemanticExpr expr) {
        if (expr instanceof SemanticConst sc) {
            Object v = sc.getValue();
            if (v == null) {
                return InferredType.UNKNOWN;
            }
            if (v instanceof Boolean) {
                return InferredType.BOOLEAN;
            }
            if (v instanceof Number) {
                return InferredType.NUMBER;
            }
            if (v instanceof String) {
                return InferredType.STRING;
            }
            return InferredType.UNKNOWN;
        }
        if (expr instanceof SemanticAExpr) {
            // Логическое или сравнительное выражение — всегда boolean
            return InferredType.BOOLEAN;
        }
        if (expr instanceof SemanticColumnRef) {
            // Для колонок у нас есть только typeOid; без полного описания типов
            // считаем их совместимыми только между собой (по typeOid) и с константой,
            // если тип константы известен.
            return InferredType.UNKNOWN;
        }
        return InferredType.UNKNOWN;
    }

    private void checkTypeCompatibility(SemanticExpr left, SemanticExpr right, AExpr.Op op) {
        InferredType leftType = inferType(left);
        InferredType rightType = inferType(right);

        // Логические операторы: AND / OR — оба операнда должны быть boolean-подобными
        if (op == AExpr.Op.AND || op == AExpr.Op.OR) {
            if (leftType != InferredType.BOOLEAN || rightType != InferredType.BOOLEAN) {
                throw new SemanticException("Logical operator " + op +
                        " expects boolean operands, got: left=" + leftType + ", right=" + rightType);
            }
            return;
        }

        // Сравнительные операторы ( =, <>, <, >, <=, >= )
        boolean isEquality = (op == AExpr.Op.EQ || op == AExpr.Op.NEQ);
        boolean isOrdering = (op == AExpr.Op.LT || op == AExpr.Op.GT || op == AExpr.Op.LE || op == AExpr.Op.GE);

        if (isEquality || isOrdering) {
            // Константа-Константа: строго проверяем совпадение семейства типов
            if (left instanceof SemanticConst && right instanceof SemanticConst) {
                Object leftVal = ((SemanticConst) left).getValue();
                Object rightVal = ((SemanticConst) right).getValue();

                if (leftVal == null || rightVal == null) {
                    // сравнение с NULL оставляем на уровень выполнения (IS NULL / IS NOT NULL)
                    return;
                }

                if (leftVal instanceof Number && rightVal instanceof Number) {
                    // numeric vs numeric — всегда допустимо
                    return;
                }
                if (leftVal instanceof String && rightVal instanceof String) {
                    // string vs string — допустимо и для = / <>; для <, > — лексикографический порядок
                    return;
                }
                if ((leftVal instanceof Boolean || rightVal instanceof Boolean) && !isEquality) {
                    // boolean можно сравнивать только через = / <>
                    throw new SemanticException("Boolean values can only be compared with '=' or '<>' operators");
                }
                if (leftVal.getClass() != rightVal.getClass()) {
                    throw new SemanticException("Cannot compare " + leftVal.getClass().getSimpleName() +
                            " with " + rightVal.getClass().getSimpleName());
                }
                return;
            }

            // Колонка-константа / константа-колонка: проверяем, что константа имеет известный скалярный тип
            if ((left instanceof SemanticColumnRef && right instanceof SemanticConst)
                    || (left instanceof SemanticConst && right instanceof SemanticColumnRef)) {
                InferredType constType = (left instanceof SemanticConst) ? leftType : rightType;
                if (constType == InferredType.UNKNOWN) {
                    throw new SemanticException("Cannot use constant of unknown type in comparison with column");
                }
                if (constType == InferredType.BOOLEAN && !isEquality) {
                    throw new SemanticException("Boolean constant can only be used with '=' or '<>'");
                }
                // Больше ничего строго проверить не можем без полноценного описания типов столбцов.
                return;
            }

            // Колонка-Колонка: минимальная проверка — одинаковый typeOid
            if (left instanceof SemanticColumnRef && right instanceof SemanticColumnRef) {
                int leftOid = ((SemanticColumnRef) left).getColumn().getTypeOid();
                int rightOid = ((SemanticColumnRef) right).getColumn().getTypeOid();
                if (leftOid != rightOid) {
                    throw new SemanticException("Cannot compare columns of different types (typeOid " +
                            leftOid + " vs " + rightOid + ")");
                }
                return;
            }
        }

        // Если выражения других типов дошли до сюда — ограничимся предупреждением через исключение.
        // Это защищает от ошибок вроде сравнения произвольных выражений без понятного типа.
        if (!(left instanceof SemanticColumnRef || left instanceof SemanticConst || left instanceof SemanticAExpr) ||
                !(right instanceof SemanticColumnRef || right instanceof SemanticConst || right instanceof SemanticAExpr)) {
            throw new SemanticException("Unsupported operand types for operator " + op +
                    " (left=" + left.getClass().getSimpleName() +
                    ", right=" + right.getClass().getSimpleName() + ")");
        }
    }

    private SemanticAExpr.Op convertOp(AExpr.Op op) {
        switch (op) {
            case EQ: return SemanticAExpr.Op.EQ;
            case NEQ: return SemanticAExpr.Op.NEQ;
            case LT: return SemanticAExpr.Op.LT;
            case GT: return SemanticAExpr.Op.GT;
            case LE: return SemanticAExpr.Op.LE;
            case GE: return SemanticAExpr.Op.GE;
            case AND: return SemanticAExpr.Op.AND;
            case OR: return SemanticAExpr.Op.OR;
            default: throw new SemanticException("Unsupported operator: " + op);
        }
    }
}
