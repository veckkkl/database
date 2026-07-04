package ru.open.cu.student.catalog.manager;

import ru.open.cu.student.catalog.model.TableDefinition;
import ru.open.cu.student.catalog.model.ColumnDefinition;
import ru.open.cu.student.catalog.model.IndexDefinition;
import ru.open.cu.student.catalog.model.TypeDefinition;
import ru.open.cu.student.index.IndexType;
import ru.open.cu.student.memory.buffer.BufferPoolManager;
import ru.open.cu.student.memory.model.BufferSlot;

import java.util.*;

public class PagedCatalogManager implements CatalogManager {

    private final BufferPoolManager bufferPool;
    private final Map<Integer, TableDefinition> tables = new HashMap<>();
    private final Map<Integer, List<ColumnDefinition>> columns = new HashMap<>();
    private final Map<Integer, TypeDefinition> types = new HashMap<>();
    private final Map<String, IndexDefinition> indexesByName = new HashMap<>();
    private final Map<String, List<IndexDefinition>> indexesByTable = new HashMap<>();

    private final String TABLE_FILE = "table_definitions.dat";
    private final String COLUMN_FILE = "column_definitions.dat";
    private final String TYPE_FILE = "types_definitions.dat";
    private final String INDEX_FILE = "index_definitions.dat";

    private int nextOid = 1;
    private int nextIndexOid = 1;

    public PagedCatalogManager(BufferPoolManager bufferPool) {
        this.bufferPool = bufferPool;
        loadCatalog();
        seedTypesIfEmpty();
    }

    @Override
    public TableDefinition createTable(String name, List<ColumnDefinition> cols) {
        int oid = nextOid++;
        TableDefinition table = new TableDefinition(oid, name, "TABLE", name + ".tbl", 0);
        tables.put(oid, table);
        List<ColumnDefinition> fixedCols = new ArrayList<>();
        int colOid = 1;
        for (ColumnDefinition col : cols) {
            fixedCols.add(new ColumnDefinition(colOid++, oid, col.getTypeOid(), col.getName(), col.getPosition()));
        }
        columns.put(oid, fixedCols);

        writeObject(TABLE_FILE, table.toBytes());
        for (ColumnDefinition col : fixedCols) {
            writeObject(COLUMN_FILE, col.toBytes());
        }

        return table;
    }

    @Override
    public TableDefinition getTable(String tableName) {
        return tables.values().stream()
                .filter(t -> t.getName().equals(tableName))
                .findFirst()
                .orElse(null);
    }

    @Override
    public ColumnDefinition getColumn(TableDefinition table, String columnName) {
        return columns.getOrDefault(table.getOid(), List.of()).stream()
                .filter(c -> c.getName().equals(columnName))
                .findFirst()
                .orElse(null);
    }

    @Override
    public List<ColumnDefinition> getColumns(TableDefinition table) {
        if (table == null) {
            return List.of();
        }
        List<ColumnDefinition> cols = new ArrayList<>(getColumnsForTable(table.getOid()));
        cols.sort(Comparator.comparingInt(ColumnDefinition::getPosition));
        return cols;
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
        TableDefinition table = getTable(tableName);
        if (table == null) {
            throw new IllegalArgumentException("Table not found: " + tableName);
        }
        if (getColumn(table, columnName) == null) {
            throw new IllegalArgumentException("Column not found: " + columnName);
        }
        int oid = nextIndexOid++;
        IndexDefinition index = new IndexDefinition(
                oid,
                indexName,
                tableName,
                columnName,
                indexType,
                fileNode
        );
        indexesByName.put(indexName, index);
        indexesByTable.computeIfAbsent(tableName, k -> new ArrayList<>()).add(index);
        writeObject(INDEX_FILE, index.toBytes());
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
        for (TypeDefinition type : types.values()) {
            if (typeName.equalsIgnoreCase(type.getName())) {
                return type;
            }
        }
        return null;
    }

    public List<ColumnDefinition> getColumnsForTable(int tableOid) {
        return columns.getOrDefault(tableOid, List.of());
    }

    public void updateTable(TableDefinition updated) {
        tables.put(updated.getOid(), updated);
        rewriteAll(TABLE_FILE, tables.values().stream().map(TableDefinition::toBytes).toList());
    }

    private void writeObject(String file, byte[] data) {
        int pageId = basePageIdFor(file);
        while (true) {
            var slot = bufferPool.getPage(pageId);
            var page = slot.getPage();
            try {
                page.write(data);
                bufferPool.updatePage(pageId, page);
                bufferPool.flushPage(pageId);
                return;
            } catch (IllegalArgumentException notEnough) {
                pageId++;
            }
        }
    }

    private void rewriteAll(String file, List<byte[]> objects) {
        int base = basePageIdFor(file);

        int lastUsed = base - 1;
        while (true) {
            var slot = bufferPool.getPage(lastUsed + 1);
            if (slot.getPage().size() == 0) break;
            lastUsed++;
        }

        int pageId = base;
        var current = new ru.open.cu.student.memory.page.HeapPage(pageId);
        for (byte[] obj : objects) {
            try {
                current.write(obj);
            } catch (IllegalArgumentException ex) {
                bufferPool.updatePage(pageId, current);
                bufferPool.flushPage(pageId);
                pageId++;
                current = new ru.open.cu.student.memory.page.HeapPage(pageId);
                current.write(obj);
            }
        }
        bufferPool.updatePage(pageId, current);
        bufferPool.flushPage(pageId);

        for (int pid = pageId + 1; pid <= lastUsed; pid++) {
            bufferPool.updatePage(pid, new ru.open.cu.student.memory.page.HeapPage(pid));
            bufferPool.flushPage(pid);
        }
    }

    private void loadCatalog() {
        readObjects(TABLE_FILE, bytes -> {
            TableDefinition td = TableDefinition.fromBytes(bytes);
            tables.put(td.getOid(), td);
        });

        readObjects(COLUMN_FILE, bytes -> {
            ColumnDefinition cd = ColumnDefinition.fromBytes(bytes);
            columns.computeIfAbsent(cd.getTableOid(), k -> new ArrayList<>()).add(cd);
        });

        readObjects(TYPE_FILE, bytes -> {
            TypeDefinition type = TypeDefinition.fromBytes(bytes);
            types.put(type.getOid(), type);
        });

        readObjects(INDEX_FILE, bytes -> {
            IndexDefinition index = IndexDefinition.fromBytes(bytes);
            indexesByName.put(index.getIndexName(), index);
            indexesByTable.computeIfAbsent(index.getTableName(), k -> new ArrayList<>()).add(index);
        });

        int maxOid = tables.keySet().stream().mapToInt(i -> i).max().orElse(0);
        nextOid = Math.max(nextOid, maxOid + 1);

        int maxIndexOid = indexesByName.values().stream().mapToInt(IndexDefinition::getOid).max().orElse(0);
        nextIndexOid = Math.max(nextIndexOid, maxIndexOid + 1);
    }

    private void seedTypesIfEmpty() {
        if (!types.isEmpty()) {
            return;
        }
        TypeDefinition int64 = new TypeDefinition(1, "INT64");
        TypeDefinition varchar = new TypeDefinition(2, "VARCHAR");
        types.put(int64.getOid(), int64);
        types.put(varchar.getOid(), varchar);
        writeObject(TYPE_FILE, int64.toBytes());
        writeObject(TYPE_FILE, varchar.toBytes());
    }

    private int basePageIdFor(String file) {
        return switch (file) {
            case TABLE_FILE -> 0;           // страницы каталога таблиц
            case COLUMN_FILE -> 100000;     // страницы каталога колонок
            case TYPE_FILE -> 200000;       // страницы каталога типов
            case INDEX_FILE -> 300000;      // страницы каталога индексов
            default -> 400000;
        };
    }

    private void readObjects(String file, java.util.function.Consumer<byte[]> consumer) {
        int pageId = basePageIdFor(file);
        while (true) {
            BufferSlot slot = bufferPool.getPage(pageId);
            var page = slot.getPage();
            int count = page.size();
            if (count == 0) break;
            for (int i = 0; i < count; i++) {
                byte[] raw = page.read(i);
                consumer.accept(raw);
            }
            pageId++;
        }
    }
}
