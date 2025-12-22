package ru.open.cu.student.planner;


import ru.open.cu.student.ast.QueryTree;
import ru.open.cu.student.catalog.manager.CatalogManager;
import ru.open.cu.student.catalog.model.ColumnDefinition;
import ru.open.cu.student.catalog.model.TableDefinition;
import ru.open.cu.student.ast.Expr;
import ru.open.cu.student.ast.TargetEntry;
import ru.open.cu.student.planner.node.CreateTableNode;
import ru.open.cu.student.planner.node.InsertNode;
import ru.open.cu.student.planner.node.LogicalPlanNode;

import java.util.ArrayList;
import java.util.List;


/**
 * Планировщик, преобразующий QueryTree в LogicalPlanNode.
 */
public class PlannerImpl implements Planner {

    private final CatalogManager catalogManager;

    public PlannerImpl(CatalogManager catalogManager) {
        this.catalogManager = catalogManager;
    }

    @Override
    public LogicalPlanNode plan(QueryTree queryTree) {
        if (queryTree == null) throw new IllegalArgumentException("QueryTree is null");

        return switch (queryTree.commandType) {
            case CREATE -> planCreate(queryTree);
            case INSERT -> planInsert(queryTree);
            case SELECT -> planSelect(queryTree);
        };
    }

    // ---------- CREATE ----------
    private LogicalPlanNode planCreate(QueryTree q) {
        String tableName = extractTableName(q);

        List<ColumnDefinition> columns = new ArrayList<>();
        int position = 0;
        for (TargetEntry te : q.targetList) {
            columns.add(new ColumnDefinition(0, te.alias, position++));
        }

        TableDefinition tableDef = new TableDefinition(0, tableName, "USER", tableName, 0);
        tableDef.setColumns(columns);

        return new CreateTableNode(tableDef);
    }

    // ---------- INSERT ----------
    private LogicalPlanNode planInsert(QueryTree q) {
        String tableName = extractTableName(q);
        TableDefinition tableDef = catalogManager.getTable(tableName);

        List<Expr> values = q.targetList.stream()
                .map(te -> te.expr)
                .toList();

        return new InsertNode(tableDef, values);
    }

    // ---------- SELECT ----------
    private LogicalPlanNode planSelect(QueryTree q) {
        if (q.rangeTable == null || q.rangeTable.isEmpty()) throw new IllegalArgumentException("No FROM table");
        String tableName = q.rangeTable.get(0).tableName;
        if (tableName == null) throw new IllegalArgumentException("Null table in FROM");
        TableDefinition table = catalogManager.getTable(tableName);
        LogicalPlanNode scan = new ru.open.cu.student.planner.node.ScanNode(table);
        scan.setOutputColumns(table.getColumns().stream().map(col -> col.getName()).toList());
        LogicalPlanNode plan = scan;
        if (q.whereClause != null) {
            plan = new ru.open.cu.student.planner.node.FilterNode(plan, q.whereClause);
            plan.setOutputColumns(scan.getOutputColumns());
        }
        plan = new ru.open.cu.student.planner.node.ProjectNode(plan, q.targetList);
        plan.setOutputColumns(q.targetList.stream().map(te -> te.alias != null ? te.alias : te.expr.toString()).toList());
        return plan;
    }


    private String extractTableName(QueryTree q) {
        if (q.rangeTable != null && !q.rangeTable.isEmpty() && q.rangeTable.get(0).tableName != null) {
            return q.rangeTable.get(0).tableName;
        }
        throw new IllegalArgumentException("Cannot determine table name");
    }
}