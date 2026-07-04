package ru.open.cu.student.index;

import ru.open.cu.student.catalog.manager.CatalogManager;
import ru.open.cu.student.catalog.model.ColumnDefinition;
import ru.open.cu.student.catalog.model.IndexDefinition;
import ru.open.cu.student.catalog.model.TableDefinition;
import ru.open.cu.student.index.btree.BPlusTreeIndex;
import ru.open.cu.student.index.btree.BPlusTreeIndexImpl;
import ru.open.cu.student.index.hash.HashIndex;
import ru.open.cu.student.index.hash.HashIndexImpl;
import ru.open.cu.student.memory.buffer.BufferPoolManager;
import ru.open.cu.student.memory.page.Page;
import ru.open.cu.student.memory.serializer.RowSerializer;
import ru.open.cu.student.storage.TableStorageManager;

import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class IndexManager {
    private static final int DEFAULT_BTREE_ORDER = 64;

    private final CatalogManager catalog;
    private final TableStorageManager storageManager;
    private final RowSerializer rowSerializer;
    private final IndexStorage indexStorage;
    private final Map<String, IndexHandle> indexesByName = new HashMap<>();
    private final Map<String, List<IndexHandle>> indexesByTable = new HashMap<>();

    public IndexManager(CatalogManager catalog, TableStorageManager storageManager, Path dataDir) {
        this.catalog = catalog;
        this.storageManager = storageManager;
        this.rowSerializer = new RowSerializer();
        this.indexStorage = new IndexStorage(dataDir.resolve("indexes"));
        loadIndexes();
    }

    public synchronized IndexDefinition createIndex(String indexName,
                                                    String tableName,
                                                    String columnName,
                                                    IndexType indexType) {
        TableDefinition table = catalog.getTable(tableName);
        if (table == null) {
            throw new IllegalArgumentException("Table not found: " + tableName);
        }
        ColumnDefinition column = catalog.getColumn(table, columnName);
        if (column == null) {
            throw new IllegalArgumentException("Column not found: " + columnName);
        }
        String fileNode = indexName + ".idx";
        IndexDefinition definition = catalog.createIndex(indexName, tableName, columnName, indexType, fileNode);

        Index index = buildIndexInstance(definition);
        IndexHandle handle = new IndexHandle(definition, table, column, index);
        rebuildIndex(handle);
        registerIndex(handle);
        return definition;
    }

    public synchronized Index getIndex(String indexName) {
        IndexHandle handle = indexesByName.get(indexName);
        return handle == null ? null : handle.index;
    }

    public synchronized IndexDefinition getIndexDefinition(String indexName) {
        IndexHandle handle = indexesByName.get(indexName);
        return handle == null ? null : handle.definition;
    }

    public synchronized List<IndexDefinition> listIndexes(TableDefinition table) {
        if (table == null) {
            return List.of();
        }
        List<IndexHandle> handles = indexesByTable.getOrDefault(table.getName(), List.of());
        List<IndexDefinition> defs = new ArrayList<>(handles.size());
        for (IndexHandle handle : handles) {
            defs.add(handle.definition);
        }
        return defs;
    }

    public synchronized IndexHandle findIndex(TableDefinition table, String columnName) {
        if (table == null || columnName == null) {
            return null;
        }
        List<IndexHandle> handles = indexesByTable.getOrDefault(table.getName(), List.of());
        for (IndexHandle handle : handles) {
            if (handle.column.getName().equalsIgnoreCase(columnName)) {
                return handle;
            }
        }
        return null;
    }

    public synchronized void onInsert(TableDefinition table,
                                      List<ColumnDefinition> columns,
                                      List<Object> values,
                                      TID tid) {
        if (table == null || values == null || tid == null) {
            return;
        }
        List<IndexHandle> handles = indexesByTable.getOrDefault(table.getName(), List.of());
        if (handles.isEmpty()) {
            return;
        }
        Map<String, Integer> positions = new HashMap<>();
        for (int i = 0; i < columns.size(); i++) {
            positions.put(columns.get(i).getName().toLowerCase(java.util.Locale.ROOT), i);
        }
        for (IndexHandle handle : handles) {
            Integer index = positions.get(handle.column.getName().toLowerCase(java.util.Locale.ROOT));
            if (index == null || index >= values.size()) {
                continue;
            }
            Object key = values.get(index);
            if (!(key instanceof Comparable<?> comparable)) {
                throw new IllegalArgumentException("Index key must be Comparable for column " + handle.column.getName());
            }
            handle.index.insert(comparable, tid);
            indexStorage.append(handle.definition, handle.column, comparable, tid);
        }
    }

    private void loadIndexes() {
        for (IndexDefinition definition : catalog.listIndexes()) {
            TableDefinition table;
            try {
                table = catalog.getTable(definition.getTableName());
            } catch (RuntimeException e) {
                continue;
            }
            if (table == null) {
                continue;
            }
            ColumnDefinition column = catalog.getColumn(table, definition.getColumnName());
            if (column == null) {
                continue;
            }
            Index index = buildIndexInstance(definition);
            IndexHandle handle = new IndexHandle(definition, table, column, index);
            if (indexStorage.exists(definition)) {
                for (IndexStorage.IndexEntry entry : indexStorage.readAll(definition, column)) {
                    handle.index.insert(entry.key(), entry.tid());
                }
            } else {
                rebuildIndex(handle);
            }
            registerIndex(handle);
        }
    }

    private Index buildIndexInstance(IndexDefinition definition) {
        if (definition.getIndexType() == IndexType.HASH) {
            return new HashIndexImpl(definition.getIndexName(), definition.getColumnName());
        }
        return new BPlusTreeIndexImpl(definition.getIndexName(), definition.getColumnName(), DEFAULT_BTREE_ORDER);
    }

    private void registerIndex(IndexHandle handle) {
        indexesByName.put(handle.definition.getIndexName(), handle);
        indexesByTable.computeIfAbsent(handle.table.getName(), k -> new ArrayList<>()).add(handle);
    }

    private void rebuildIndex(IndexHandle handle) {
        BufferPoolManager bufferPool = storageManager.getBufferPool(handle.table);
        List<ColumnDefinition> columns = catalog.getColumns(handle.table);
        int columnPos = findColumnPosition(columns, handle.column.getName());
        if (columnPos < 0) {
            throw new IllegalStateException("Column not found for index: " + handle.column.getName());
        }
        try (DataOutputStream out = indexStorage.openWriter(handle.definition)) {
            for (int pageId = 0; pageId < handle.table.getPagesCount(); pageId++) {
                Page page = bufferPool.getPage(pageId).getPage();
                int count = page.size();
                for (int slotId = 0; slotId < count; slotId++) {
                    byte[] tuple = page.read(slotId);
                    List<Object> row = rowSerializer.deserialize(tuple, columns);
                    Object key = row.get(columnPos);
                    if (!(key instanceof Comparable<?> comparable)) {
                        throw new IllegalArgumentException("Index key must be Comparable for column " + handle.column.getName());
                    }
                    TID tid = new TID(pageId, slotId);
                    handle.index.insert(comparable, tid);
                    out.writeInt(handle.column.getTypeOid());
                    writeKey(out, handle.column.getTypeOid(), comparable);
                    out.writeInt(tid.pageId());
                    out.writeShort(tid.slotId());
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("Failed to rebuild index: " + handle.definition.getIndexName(), e);
        }
    }

    private int findColumnPosition(List<ColumnDefinition> columns, String name) {
        for (int i = 0; i < columns.size(); i++) {
            if (columns.get(i).getName().equalsIgnoreCase(name)) {
                return i;
            }
        }
        return -1;
    }

    private void writeKey(DataOutputStream out, int typeOid, Comparable<?> key) throws IOException {
        if (typeOid == 1) {
            if (!(key instanceof Number)) {
                throw new IllegalArgumentException("Expected numeric key for INT64 index");
            }
            out.writeLong(((Number) key).longValue());
            return;
        }
        if (typeOid == 2) {
            if (!(key instanceof String)) {
                throw new IllegalArgumentException("Expected string key for VARCHAR index");
            }
            byte[] bytes = ((String) key).getBytes(java.nio.charset.StandardCharsets.UTF_8);
            out.writeInt(bytes.length);
            out.write(bytes);
            return;
        }
        throw new IllegalArgumentException("Unsupported type oid for index: " + typeOid);
    }

    public static final class IndexHandle {
        private final IndexDefinition definition;
        private final TableDefinition table;
        private final ColumnDefinition column;
        private final Index index;

        private IndexHandle(IndexDefinition definition,
                            TableDefinition table,
                            ColumnDefinition column,
                            Index index) {
            this.definition = definition;
            this.table = table;
            this.column = column;
            this.index = index;
        }

        public IndexDefinition getDefinition() {
            return definition;
        }

        public TableDefinition getTable() {
            return table;
        }

        public ColumnDefinition getColumn() {
            return column;
        }

        public Index getIndex() {
            return index;
        }
    }
}
