package ru.open.cu.student.catalog.operation;

import ru.open.cu.student.catalog.manager.CatalogManager;
import ru.open.cu.student.catalog.manager.PagedCatalogManager;
import ru.open.cu.student.catalog.model.ColumnDefinition;
import ru.open.cu.student.catalog.model.TableDefinition;
import ru.open.cu.student.error.SqlException;
import ru.open.cu.student.index.IndexManager;
import ru.open.cu.student.index.TID;
import ru.open.cu.student.memory.buffer.BufferPoolManager;
import ru.open.cu.student.memory.page.Page;
import ru.open.cu.student.memory.serializer.RowSerializer;
import ru.open.cu.student.storage.TableStorageManager;

import java.util.ArrayList;
import java.util.List;

public class DefaultOperationManager implements OperationManager {

    private final CatalogManager catalog;
    private final TableStorageManager storageManager;
    private final RowSerializer rowSerializer;
    private final IndexManager indexManager;

    public DefaultOperationManager(CatalogManager catalog,
                                   TableStorageManager storageManager,
                                   IndexManager indexManager) {
        this.catalog = catalog;
        this.storageManager = storageManager;
        this.rowSerializer = new RowSerializer();
        this.indexManager = indexManager;
    }

    @Override
    public TID insert(String tableName, List<Object> values) {
        try {
            TableDefinition table = catalog.getTable(tableName);
            if (table == null) {
                throw new IllegalArgumentException("Table not found: " + tableName);
            }

            List<ColumnDefinition> cols = resolveColumns(table);
            if (cols.size() != values.size()) {
                throw new IllegalArgumentException("Values count does not match table columns");
            }

            byte[] tupleBytes = rowSerializer.serialize(cols, values);
            BufferPoolManager bufferPool = storageManager.getBufferPool(table);
            for (int i = 0; i < table.getPagesCount(); i++) {
                int pageId = i;
                Page page = bufferPool.getPage(pageId).getPage();
                int slotId = page.size();
                try {
                    page.write(tupleBytes);
                    bufferPool.updatePage(pageId, page);
                    TID tid = new TID(pageId, slotId);
                    if (indexManager != null) {
                        indexManager.onInsert(table, cols, values, tid);
                    }
                    return tid;
                } catch (IllegalArgumentException notEnough) {
                    // try next page
                }
            }

            int newPageId = table.getPagesCount();
            Page page = bufferPool.getPage(newPageId).getPage();
            int slotId = page.size();
            page.write(tupleBytes);
            bufferPool.updatePage(newPageId, page);
            if (catalog instanceof PagedCatalogManager pagedCatalog) {
                TableDefinition updated = new TableDefinition(
                        table.getOid(),
                        table.getName(),
                        table.getType(),
                        table.getFileNode(),
                        table.getPagesCount() + 1
                );
                pagedCatalog.updateTable(updated);
            } else {
                table.setPagesCount(table.getPagesCount() + 1);
            }
            TID tid = new TID(newPageId, slotId);
            if (indexManager != null) {
                indexManager.onInsert(table, cols, values, tid);
            }
            return tid;
        } catch (RuntimeException e) {
            throw new SqlException(SqlException.Stage.STORAGE, e.getMessage(), e);
        }
    }

    @Override
    public List<List<Object>> select(String tableName, List<String> columnNames) {
        try {
            TableDefinition table = catalog.getTable(tableName);
            if (table == null) {
                throw new IllegalArgumentException("Table not found: " + tableName);
            }

        List<ColumnDefinition> cols = resolveColumns(table);
        List<ColumnDefinition> selectedCols;

        if (columnNames == null || columnNames.isEmpty()) {
            selectedCols = cols;
        } else {
            selectedCols = new ArrayList<>();
            for (String colName : columnNames) {
                cols.stream()
                        .filter(c -> c.getName().equals(colName))
                        .findFirst()
                        .ifPresentOrElse(selectedCols::add,
                                () -> {
                                    throw new IllegalArgumentException("Column not found: " + colName);
                                });
            }
        }

        List<List<Object>> rows = new ArrayList<>();
        BufferPoolManager bufferPool = storageManager.getBufferPool(table);
        for (int i = 0; i < table.getPagesCount(); i++) {
            int pageId = i;
            Page page = bufferPool.getPage(pageId).getPage();
            int count = page.size();
            for (int r = 0; r < count; r++) {
                byte[] tuple = page.read(r);
                List<Object> fullRow = rowSerializer.deserialize(tuple, cols);
                rows.add(projectRow(fullRow, cols, selectedCols));
            }
        }

            return rows;
        } catch (RuntimeException e) {
            throw new SqlException(SqlException.Stage.STORAGE, e.getMessage(), e);
        }
    }

    @Override
    public List<Object> fetchByTid(TableDefinition table, TID tid) {
        try {
            if (table == null || tid == null) {
                return null;
            }
            List<ColumnDefinition> cols = resolveColumns(table);
            byte[] tuple = storageManager.readTuple(table, tid);
            if (tuple == null) {
                return null;
            }
            return rowSerializer.deserialize(tuple, cols);
        } catch (RuntimeException e) {
            throw new SqlException(SqlException.Stage.STORAGE, e.getMessage(), e);
        }
    }

    @Override
    public void flushAll() {
        storageManager.flushAll();
    }

    private List<ColumnDefinition> resolveColumns(TableDefinition table) {
        List<ColumnDefinition> columns = catalog.getColumns(table);
        if (columns == null) {
            throw new IllegalStateException("Catalog does not support column listing");
        }
        return columns;
    }

    private List<Object> projectRow(List<Object> fullRow,
                                    List<ColumnDefinition> allCols,
                                    List<ColumnDefinition> selectedCols) {
        if (selectedCols == allCols) {
            return fullRow;
        }
        List<Object> row = new ArrayList<>();
        for (ColumnDefinition selCol : selectedCols) {
            int idx = allCols.indexOf(selCol);
            row.add(fullRow.get(idx));
        }
        return row;
    }
}
