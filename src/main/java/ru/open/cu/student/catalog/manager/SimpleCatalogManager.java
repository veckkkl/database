package ru.open.cu.student.catalog.manager;

import ru.open.cu.student.catalog.model.ColumnDefinition;
import ru.open.cu.student.catalog.model.TableDefinition;
import ru.open.cu.student.catalog.model.TypeDefinition;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class SimpleCatalogManager implements CatalogManager {
    private final Map<String, TableDefinition> tables = new HashMap<>();
    private final Map<String, List<ColumnDefinition>> tableColumns = new HashMap<>();
    private final Map<String, TypeDefinition> types = new HashMap<>();
    private int nextOid = 1;

    public SimpleCatalogManager() {
        types.put("INT64", new TypeDefinition(1, "INT64"));
        types.put("VARCHAR", new TypeDefinition(2, "VARCHAR"));
    }

    @Override
    public TableDefinition createTable(String name, List<ColumnDefinition> columns) {
        if (tables.containsKey(name)) {
            return null;
        }
        TableDefinition table = new TableDefinition(nextOid++, name, "table", "file_" + name, 0);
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
