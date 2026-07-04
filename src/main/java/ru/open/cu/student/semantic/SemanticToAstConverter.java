package ru.open.cu.student.semantic;

import ru.open.cu.student.ast.AConst;
import ru.open.cu.student.ast.AExpr;
import ru.open.cu.student.ast.ColumnRef;
import ru.open.cu.student.ast.QueryTree;
import ru.open.cu.student.ast.QueryType;
import ru.open.cu.student.ast.RangeTblEntry;
import ru.open.cu.student.ast.TargetEntry;
import ru.open.cu.student.catalog.model.ColumnDefinition;
import ru.open.cu.student.catalog.model.TableDefinition;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class SemanticToAstConverter {
    private SemanticToAstConverter() {
    }

    public static QueryTree toAstQueryTree(ru.open.cu.student.semantic.QueryTree semanticTree) {
        if (semanticTree == null) {
            throw new IllegalArgumentException("semanticTree is null");
        }

        QueryTree tree = new QueryTree();
        switch (semanticTree.getCommandType()) {
            case SELECT -> {
                tree.commandType = QueryType.SELECT;

                Map<Integer, TableDefinition> tableByOid = new HashMap<>();
                int index = 0;
                for (ru.open.cu.student.semantic.QueryTree.QueryTable qt : semanticTree.getFromTables()) {
                    TableDefinition table = qt.getTableDefinition();
                    tableByOid.put(table.getOid(), table);
                    RangeTblEntry rte = new RangeTblEntry(table.getName());
                    rte.alias = qt.getAlias();
                    rte.index = index++;
                    tree.rangeTable.add(rte);
                }

                for (ru.open.cu.student.semantic.QueryTree.QueryTarget target : semanticTree.getTargets()) {
                    ColumnDefinition column = target.getColumnDefinition();
                    String tableAlias = target.getTableAlias();
                    String tableName = resolveTableName(tableByOid, column, tableAlias);
                    ColumnRef ref = new ColumnRef(tableName, column.getName());
                    TargetEntry entry = new TargetEntry(ref, target.getOutputAlias());
                    tree.targetList.add(entry);
                }

                if (semanticTree.getWhere() != null) {
                    tree.whereClause = convertExpr(semanticTree.getWhere());
                }
            }
            case CREATE -> {
                tree.commandType = QueryType.CREATE;
                String tableName = semanticTree.getTableName();
                RangeTblEntry rte = new RangeTblEntry(tableName);
                tree.rangeTable.add(rte);

                for (ru.open.cu.student.semantic.QueryTree.CreateColumn col : semanticTree.getCreateColumns()) {
                    ColumnRef ref = new ColumnRef(col.getName());
                    TargetEntry entry = new TargetEntry(ref, col.getName());
                    entry.resultType = col.getTypeName();
                    tree.targetList.add(entry);
                }
            }
            case INSERT -> {
                tree.commandType = QueryType.INSERT;
                String tableName = semanticTree.getTableName();
                RangeTblEntry rte = new RangeTblEntry(tableName);
                tree.rangeTable.add(rte);

                for (SemanticExpr expr : semanticTree.getInsertValues()) {
                    TargetEntry entry = new TargetEntry(convertExpr(expr), null);
                    tree.targetList.add(entry);
                }
            }
            case CREATE_INDEX -> {
                tree.commandType = QueryType.CREATE_INDEX;
                String tableName = semanticTree.getTableName();
                RangeTblEntry rte = new RangeTblEntry(tableName);
                tree.rangeTable.add(rte);
                tree.indexName = semanticTree.getIndexName();
                tree.indexColumn = semanticTree.getIndexColumn();
                tree.indexType = semanticTree.getIndexType();
            }
            default -> throw new IllegalArgumentException("Unsupported semantic command: " + semanticTree.getCommandType());
        }
        return tree;
    }

    private static String resolveTableName(Map<Integer, TableDefinition> tableByOid,
                                           ColumnDefinition column,
                                           String tableAlias) {
        TableDefinition table = tableByOid.get(column.getTableOid());
        if (table != null) {
            return table.getName();
        }
        return tableAlias;
    }

    private static ru.open.cu.student.ast.Expr convertExpr(SemanticExpr expr) {
        if (expr instanceof SemanticAExpr aExpr) {
            AExpr.Op op = convertOp(aExpr.getOp());
            return new AExpr(op, convertExpr(aExpr.getLeft()), convertExpr(aExpr.getRight()));
        }
        if (expr instanceof SemanticColumnRef columnRef) {
            return new ColumnRef(columnRef.getTable().getName(), columnRef.getColumn().getName());
        }
        if (expr instanceof SemanticConst constant) {
            return new AConst(constant.getValue());
        }
        throw new IllegalArgumentException("Unsupported semantic expr: " + expr);
    }

    private static AExpr.Op convertOp(SemanticAExpr.Op op) {
        return switch (op) {
            case EQ -> AExpr.Op.EQ;
            case NEQ -> AExpr.Op.NEQ;
            case LT -> AExpr.Op.LT;
            case GT -> AExpr.Op.GT;
            case LE -> AExpr.Op.LE;
            case GE -> AExpr.Op.GE;
            case AND -> AExpr.Op.AND;
            case OR -> AExpr.Op.OR;
        };
    }
}
