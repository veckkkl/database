package ru.open.cu.student.semantic;

import ru.open.cu.student.catalog.model.ColumnDefinition;
import ru.open.cu.student.catalog.model.TableDefinition;

import java.util.List;
import java.util.Objects;

public class QueryTree {

    public enum CommandType {
        SELECT,
        CREATE,
        INSERT,
        CREATE_INDEX
    }

    private final CommandType commandType;
    private final List<QueryTable> fromTables;
    private final List<QueryTarget> targets;
    private final SemanticExpr where; // может быть null
    private final String tableName; // for CREATE/INSERT
    private final List<CreateColumn> createColumns;
    private final List<SemanticExpr> insertValues;
    private final List<ColumnDefinition> insertColumns;
    private final String indexName;
    private final String indexColumn;
    private final ru.open.cu.student.index.IndexType indexType;

    public QueryTree(List<QueryTable> fromTables, List<QueryTarget> targets, SemanticExpr where) {
        this(CommandType.SELECT, fromTables, targets, where, null, List.of(), List.of(), List.of(),
                null, null, null);
    }

    private QueryTree(CommandType commandType,
                      List<QueryTable> fromTables,
                      List<QueryTarget> targets,
                      SemanticExpr where,
                      String tableName,
                      List<CreateColumn> createColumns,
                      List<SemanticExpr> insertValues,
                      List<ColumnDefinition> insertColumns,
                      String indexName,
                      String indexColumn,
                      ru.open.cu.student.index.IndexType indexType) {
        this.commandType = commandType;
        this.fromTables = fromTables;
        this.targets = targets;
        this.where = where;
        this.tableName = tableName;
        this.createColumns = createColumns;
        this.insertValues = insertValues;
        this.insertColumns = insertColumns;
        this.indexName = indexName;
        this.indexColumn = indexColumn;
        this.indexType = indexType;
    }

    public static QueryTree forCreate(String tableName, List<CreateColumn> columns) {
        return new QueryTree(CommandType.CREATE, List.of(), List.of(), null, tableName, columns, List.of(), List.of(),
                null, null, null);
    }

    public static QueryTree forInsert(String tableName,
                                      List<ColumnDefinition> insertColumns,
                                      List<SemanticExpr> insertValues) {
        return new QueryTree(CommandType.INSERT, List.of(), List.of(), null, tableName, List.of(), insertValues, insertColumns,
                null, null, null);
    }

    public static QueryTree forCreateIndex(String indexName,
                                           String tableName,
                                           String columnName,
                                           ru.open.cu.student.index.IndexType indexType) {
        return new QueryTree(CommandType.CREATE_INDEX, List.of(), List.of(), null, tableName, List.of(), List.of(), List.of(),
                indexName, columnName, indexType);
    }

    public CommandType getCommandType() {
        return commandType;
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

    public String getTableName() {
        return tableName;
    }

    public List<CreateColumn> getCreateColumns() {
        return createColumns;
    }

    public List<SemanticExpr> getInsertValues() {
        return insertValues;
    }

    public List<ColumnDefinition> getInsertColumns() {
        return insertColumns;
    }

    public String getIndexName() {
        return indexName;
    }

    public String getIndexColumn() {
        return indexColumn;
    }

    public ru.open.cu.student.index.IndexType getIndexType() {
        return indexType;
    }

    @Override
    public String toString() {
        return "QueryTree{\n" +
                "  commandType=" + commandType + ",\n" +
                "  fromTables=" + fromTables + ",\n" +
                "  targets=" + targets + ",\n" +
                "  where=" + where + ",\n" +
                "  tableName=" + tableName + ",\n" +
                "  createColumns=" + createColumns + ",\n" +
                "  insertValues=" + insertValues + "\n" +
                "  indexName=" + indexName + "\n" +
                "  indexColumn=" + indexColumn + "\n" +
                "  indexType=" + indexType + "\n" +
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

    public static class CreateColumn {
        private final String name;
        private final String typeName;

        public CreateColumn(String name, String typeName) {
            this.name = name;
            this.typeName = typeName;
        }

        public String getName() {
            return name;
        }

        public String getTypeName() {
            return typeName;
        }

        @Override
        public String toString() {
            return "CreateColumn(" + name + " " + typeName + ")";
        }
    }
}
