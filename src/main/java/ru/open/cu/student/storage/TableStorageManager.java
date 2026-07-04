package ru.open.cu.student.storage;

import ru.open.cu.student.catalog.model.TableDefinition;
import ru.open.cu.student.index.TID;
import ru.open.cu.student.memory.buffer.BufferPoolManager;
import ru.open.cu.student.memory.buffer.DefaultBufferPoolManager;
import ru.open.cu.student.memory.manager.HeapPageFileManager;
import ru.open.cu.student.memory.manager.PageFileManager;
import ru.open.cu.student.memory.replacer.LRUReplacer;
import ru.open.cu.student.memory.replacer.Replacer;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

public class TableStorageManager {
    private final Path dataDir;
    private final int poolSize;
    private final PageFileManager fileManager;
    private final Map<String, BufferPoolManager> pools = new HashMap<>();

    public TableStorageManager(Path dataDir, int poolSize) {
        this.dataDir = dataDir;
        this.poolSize = poolSize;
        this.fileManager = new HeapPageFileManager();
    }

    public synchronized BufferPoolManager getBufferPool(TableDefinition table) {
        String key = table.getName();
        BufferPoolManager pool = pools.get(key);
        if (pool != null) {
            return pool;
        }
        Replacer replacer = new LRUReplacer();
        Path tablePath = dataDir.resolve("tables").resolve(normalizeFileName(table.getFileNode(), table.getName()));
        BufferPoolManager created = new DefaultBufferPoolManager(poolSize, fileManager, replacer, tablePath);
        pools.put(key, created);
        return created;
    }

    public synchronized void flushAll() {
        for (BufferPoolManager pool : pools.values()) {
            pool.flushAllPages();
        }
    }

    public byte[] readTuple(TableDefinition table, TID tid) {
        if (table == null || tid == null) {
            return null;
        }
        if (tid.pageId() < 0 || tid.pageId() >= table.getPagesCount()) {
            return null;
        }
        BufferPoolManager bufferPool = getBufferPool(table);
        var page = bufferPool.getPage(tid.pageId()).getPage();
        int slotId = tid.slotId();
        if (slotId < 0 || slotId >= page.size()) {
            return null;
        }
        return page.read(slotId);
    }

    private String normalizeFileName(String fileNode, String tableName) {
        String base = fileNode == null || fileNode.isBlank() ? tableName + ".tbl" : fileNode;
        if (!base.endsWith(".tbl")) {
            return base + ".tbl";
        }
        return base;
    }
}
