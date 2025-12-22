package ru.open.cu.student.catalog.operation;

import ru.open.cu.student.catalog.manager.CatalogManager;
import ru.open.cu.student.catalog.manager.PagedCatalogManager;
import ru.open.cu.student.catalog.model.ColumnDefinition;
import ru.open.cu.student.catalog.model.TableDefinition;
import ru.open.cu.student.memory.buffer.BufferPoolManager;
import ru.open.cu.student.memory.page.Page;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class DefaultOperationManager implements OperationManager {

    private final CatalogManager catalog;
    private final BufferPoolManager bufferPool;
    private final int PAGE_SIZE = 4096;

    public DefaultOperationManager(CatalogManager catalog, BufferPoolManager bufferPool) {
        this.catalog = catalog;
        this.bufferPool = bufferPool;
    }

    @Override
    public void insert(String tableName, List<Object> values) {
        TableDefinition table = catalog.getTable(tableName);
        if (table == null) {
            throw new IllegalArgumentException("Table not found: " + tableName);
        }

        List<ColumnDefinition> cols = ((PagedCatalogManager) catalog).getColumnsForTable(table.getOid());
        if (cols.size() != values.size()) {
            throw new IllegalArgumentException("Values count does not match table columns");
        }

        byte[] tupleBytes = serializeTuple(cols, values);
        int base = baseDataPageId(table);
        for (int i = 0; i < table.getPagesCount(); i++) {
            int pageId = base + i;
            Page page = bufferPool.getPage(pageId).getPage();
            try {
                page.write(tupleBytes);
                bufferPool.updatePage(pageId, page);
                return;
            } catch (IllegalArgumentException notEnough) {
            }
        }

        int newPageId = base + table.getPagesCount();
        Page page = bufferPool.getPage(newPageId).getPage();
        page.write(tupleBytes);
        bufferPool.updatePage(newPageId, page);
        TableDefinition updated = new TableDefinition(
                table.getOid(),
                table.getName(),
                table.getType(),
                table.getFileNode(),
                table.getPagesCount() + 1
        );
        ((PagedCatalogManager) catalog).updateTable(updated);
    }

    @Override
    public List<Object> select(String tableName, List<String> columnNames) {
        TableDefinition table = catalog.getTable(tableName);
        if (table == null) {
            throw new IllegalArgumentException("Table not found: " + tableName);
        }

        List<ColumnDefinition> cols = ((PagedCatalogManager) catalog).getColumnsForTable(table.getOid());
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
                                () -> { throw new IllegalArgumentException("Column not found: " + colName); });
            }
        }

        List<Object> rows = new ArrayList<>();
        int base = baseDataPageId(table);
        for (int i = 0; i < table.getPagesCount(); i++) {
            int pageId = base + i;
            Page page = bufferPool.getPage(pageId).getPage();
            int count = page.size();
            for (int r = 0; r < count; r++) {
                byte[] tuple = page.read(r);
                rows.add(deserializeTuple(tuple, cols, selectedCols));
            }
        }

        return rows;
    }

    private byte[] serializeTuple(List<ColumnDefinition> cols, List<Object> values) {
        ByteBuffer buffer = ByteBuffer.allocate(PAGE_SIZE);
        for (int i = 0; i < cols.size(); i++) {
            Object val = values.get(i);
            int typeOid = cols.get(i).getTypeOid();

            if (typeOid == 1 && val instanceof Long) { // INT64
                buffer.putLong((Long) val);
            } else if (typeOid == 2 && val instanceof String) { // VARCHAR
                byte[] strBytes = ((String) val).getBytes(StandardCharsets.UTF_8);
                buffer.putInt(strBytes.length);
                buffer.put(strBytes);
            } else {
                throw new IllegalArgumentException("Неподдерживаемый тип или значение для столбца " + cols.get(i).getName());
            }
        }
        buffer.flip();
        byte[] result = new byte[buffer.limit()];
        buffer.get(result);
        return result;
    }

    private List<Object> deserializeTuple(byte[] data, List<ColumnDefinition> allCols, List<ColumnDefinition> selectedCols) {
        List<Object> fullRow = new ArrayList<>();
        ByteBuffer buf = ByteBuffer.wrap(data);
        for (ColumnDefinition col : allCols) {
            if (col.getTypeOid() == 1) {
                fullRow.add(buf.getLong());
            } else if (col.getTypeOid() == 2) {
                int len = buf.getInt();
                byte[] strBytes = new byte[len];
                buf.get(strBytes);
                fullRow.add(new String(strBytes, StandardCharsets.UTF_8));
            }
        }
        List<Object> row = new ArrayList<>();
        for (ColumnDefinition selCol : selectedCols) {
            int idx = allCols.indexOf(selCol);
            row.add(fullRow.get(idx));
        }
        return row;
    }

    private int baseDataPageId(TableDefinition table) {
        return 1_000_000 + table.getOid() * 1000;
    }
}
