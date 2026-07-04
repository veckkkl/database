package ru.open.cu.student.catalog.manager;

import ru.open.cu.student.catalog.model.TableDefinition;
import ru.open.cu.student.catalog.model.ColumnDefinition;
import ru.open.cu.student.catalog.model.IndexDefinition;
import ru.open.cu.student.catalog.model.TypeDefinition;
import ru.open.cu.student.index.IndexType;

import java.util.List;

public interface CatalogManager {

    TableDefinition createTable(String name, List<ColumnDefinition> columns);

    TableDefinition getTable(String tableName);

    ColumnDefinition getColumn(TableDefinition table, String columnName);

    List<ColumnDefinition> getColumns(TableDefinition table);

    IndexDefinition createIndex(String indexName,
                                String tableName,
                                String columnName,
                                IndexType indexType,
                                String fileNode);

    IndexDefinition getIndex(String indexName);

    List<IndexDefinition> listIndexes();

    List<IndexDefinition> listIndexes(TableDefinition table);

    List<TableDefinition> listTables();

    TypeDefinition getTypeByName(String typeName);

}
