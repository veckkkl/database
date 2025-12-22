package ru.open.cu.student.catalog.manager;

import ru.open.cu.student.catalog.model.TableDefinition;
import ru.open.cu.student.catalog.model.ColumnDefinition;
import ru.open.cu.student.catalog.model.TypeDefinition;
import ru.open.cu.student.memory.buffer.BufferPoolManager;
import ru.open.cu.student.memory.model.BufferSlot;

import java.util.*;

public class PagedCatalogManager implements CatalogManager {

    private final BufferPoolManager bufferPool;
    private final Map<Integer, TableDefinition> tables = new HashMap<>();
    private final Map<Integer, List<ColumnDefinition>> columns = new HashMap<>();
    private final Map<Integer, TypeDefinition> types = new HashMap<>();

    private final String TABLE_FILE = "table_definitions.dat";
    private final String COLUMN_FILE = "column_definitions.dat";
    private final String TYPE_FILE = "types_definitions.dat";

    private int nextOid = 1;

    public PagedCatalogManager(BufferPoolManager bufferPool) {
        this.bufferPool = bufferPool;
        loadCatalog();
    }

    @Override
    public TableDefinition createTable(String name, List<ColumnDefinition> cols) {
        int oid = nextOid++;
        TableDefinition table = new TableDefinition(oid, name, "TABLE", oid + ".dat", 0);
        tables.put(oid, table);
        columns.put(oid, cols);

        writeObject(TABLE_FILE, table.toBytes());
        for (ColumnDefinition col : cols) {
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

        int maxOid = tables.keySet().stream().mapToInt(i -> i).max().orElse(0);
        nextOid = Math.max(nextOid, maxOid + 1);
    }

    private int basePageIdFor(String file) {
        return switch (file) {
            case TABLE_FILE -> 0;           // страницы каталога таблиц
            case COLUMN_FILE -> 100000;     // страницы каталога колонок
            case TYPE_FILE -> 200000;       // страницы каталога типов
            default -> 300000;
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
