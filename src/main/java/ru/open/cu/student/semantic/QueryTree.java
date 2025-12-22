package ru.open.cu.student.semantic;

import ru.open.cu.student.catalog.model.ColumnDefinition;
import ru.open.cu.student.catalog.model.TableDefinition;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class QueryTree {

    private final List<QueryTable> fromTables;
    private final List<QueryTarget> targets;
    private final SemanticExpr where; // может быть null

    public QueryTree(List<QueryTable> fromTables, List<QueryTarget> targets, SemanticExpr where) {
        this.fromTables = fromTables;
        this.targets = targets;
        this.where = where;
    }

    public List<QueryTable> getFromTables() {
        return fromTables;
    }

    public List<QueryTarget> getTargets() {
        return targets;
    }

    public SemanticExpr getWhere() {
        return where;
    }

    @Override
    public String toString() {
        return "QueryTree{\n" +
                "  fromTables=" + fromTables + ",\n" +
                "  targets=" + targets + ",\n" +
                "  where=" + where + "\n" +
                '}';
    }

    // ---- helper classes ----

    public static class QueryTable {
        private final TableDefinition tableDefinition;
        private final String alias; // может быть null

        public QueryTable(TableDefinition tableDefinition, String alias) {
            this.tableDefinition = tableDefinition;
            this.alias = alias;
        }

        public TableDefinition getTableDefinition() {
            return tableDefinition;
        }

        public String getAlias() {
            return alias;
        }

        @Override
        public String toString() {
            return "QueryTable(" + tableDefinition.getName() + (alias != null ? " AS " + alias : "") + ")";
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof QueryTable)) return false;
            QueryTable that = (QueryTable) o;
            return Objects.equals(tableDefinition.getOid(), that.tableDefinition.getOid()) &&
                    Objects.equals(alias, that.alias);
        }

        @Override
        public int hashCode() {
            return Objects.hash(tableDefinition.getOid(), alias);
        }
    }

    public static class QueryTarget {
        private final ColumnDefinition columnDefinition;
        private final String tableAlias; // alias or table name used in query to identify source (for clarity)
        private final String outputAlias; // alias in SELECT ... AS alias (может быть null)

        public QueryTarget(ColumnDefinition columnDefinition, String tableAlias, String outputAlias) {
            this.columnDefinition = columnDefinition;
            this.tableAlias = tableAlias;
            this.outputAlias = outputAlias;
        }

        public ColumnDefinition getColumnDefinition() {
            return columnDefinition;
        }

        public String getTableAlias() {
            return tableAlias;
        }

        public String getOutputAlias() {
            return outputAlias;
        }

        @Override
        public String toString() {
            return "QueryTarget(" + (tableAlias != null ? tableAlias + "." : "") + columnDefinition.getName()
                    + (outputAlias != null ? " AS " + outputAlias : "") + " : typeOid=" + columnDefinition.getTypeOid() + ")";
        }
    }
}