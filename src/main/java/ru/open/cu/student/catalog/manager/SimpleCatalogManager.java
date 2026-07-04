package ru.open.cu.student.catalog.manager;

import ru.open.cu.student.catalog.model.ColumnDefinition;
import ru.open.cu.student.catalog.model.IndexDefinition;
import ru.open.cu.student.catalog.model.TableDefinition;
import ru.open.cu.student.catalog.model.TypeDefinition;
import ru.open.cu.student.index.IndexType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class SimpleCatalogManager implements CatalogManager {
    private final Map<String, TableDefinition> tables = new HashMap<>();
    private final Map<String, List<ColumnDefinition>> tableColumns = new HashMap<>();
    private final Map<String, IndexDefinition> indexesByName = new HashMap<>();
    private final Map<String, List<IndexDefinition>> indexesByTable = new HashMap<>();
    private final Map<String, TypeDefinition> types = new HashMap<>();
    private int nextOid = 1;
    private int nextIndexOid = 1;

    public SimpleCatalogManager() {
        types.put("INT64", new TypeDefinition(1, "INT64"));
        types.put("VARCHAR", new TypeDefinition(2, "VARCHAR"));
    }

    @Override
    public TableDefinition createTable(String name, List<ColumnDefinition> columns) {
        if (tables.containsKey(name)) {
            return null;
        }
        TableDefinition table = new TableDefinition(nextOid++, name, "table", name + ".tbl", 0);
        tables.put(name, table);
        tableColumns.put(name, new ArrayList<>(columns));
        return table;
    }

    @Override
    public TableDefinition getTable(String tableName) {
        TableDefinition table = tables.get(tableName);
        if (table == null) throw new IllegalArgumentException("Table not found: " + tableName);
        return table;
    }

    @Override
    public ColumnDefinition getColumn(TableDefinition table, String columnName) {
        List<ColumnDefinition> columns = tableColumns.get(table.getName());
        if (columns == null) {
            return null;
        }

        for (ColumnDefinition column : columns) {
            if (column.getName().equals(columnName)) {
                return column;
            }
        }
        return null;
    }

    @Override
    public List<ColumnDefinition> getColumns(TableDefinition table) {
        if (table == null) {
            return List.of();
        }
        List<ColumnDefinition> columns = new ArrayList<>(getColumnsForTable(table.getName()));
        columns.sort(Comparator.comparingInt(ColumnDefinition::getPosition));
        return columns;
    }

    @Override
    public IndexDefinition createIndex(String indexName,
                                       String tableName,
                                       String columnName,
                                       IndexType indexType,
                                       String fileNode) {
        if (indexesByName.containsKey(indexName)) {
            throw new IllegalArgumentException("Index already exists: " + indexName);
        }
        if (!tables.containsKey(tableName)) {
            throw new IllegalArgumentException("Table not found: " + tableName);
        }
        if (getColumn(tables.get(tableName), columnName) == null) {
            throw new IllegalArgumentException("Column not found: " + columnName);
        }
        IndexDefinition index = new IndexDefinition(
                nextIndexOid++,
                indexName,
                tableName,
                columnName,
                indexType,
                fileNode
        );
        indexesByName.put(indexName, index);
        indexesByTable.computeIfAbsent(tableName, k -> new ArrayList<>()).add(index);
        return index;
    }

    @Override
    public IndexDefinition getIndex(String indexName) {
        return indexesByName.get(indexName);
    }

    @Override
    public List<IndexDefinition> listIndexes() {
        return new ArrayList<>(indexesByName.values());
    }

    @Override
    public List<IndexDefinition> listIndexes(TableDefinition table) {
        if (table == null) {
            return List.of();
        }
        return new ArrayList<>(indexesByTable.getOrDefault(table.getName(), List.of()));
    }

    @Override
    public List<TableDefinition> listTables() {
        return new ArrayList<>(tables.values());
    }

    @Override
    public TypeDefinition getTypeByName(String typeName) {
        if (typeName == null) {
            return null;
        }
        return types.get(typeName.toUpperCase());
    }

    public List<ColumnDefinition> getColumnsForTable(String tableName) {
        return tableColumns.getOrDefault(tableName, List.of());
    }
}
