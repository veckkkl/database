package ru.open.cu.student.memory.buffer;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import ru.open.cu.student.memory.manager.PageFileManager;
import ru.open.cu.student.memory.model.BufferSlot;
import ru.open.cu.student.memory.page.Page;
import ru.open.cu.student.memory.page.HeapPage;
import ru.open.cu.student.memory.replacer.Replacer;


public class DefaultBufferPoolManager implements BufferPoolManager {

    private final int poolSize;
    private final PageFileManager pageFileManager;
    private final Replacer replacer;
    private final Path dbFilePath;

    private final Map<Integer, BufferSlot> bufferPool = new HashMap<>();

    public DefaultBufferPoolManager(int poolSize,
                                    PageFileManager pageFileManager,
                                    Replacer replacer,
                                    Path dbFilePath) {
        this.poolSize = poolSize;
        this.pageFileManager = pageFileManager;
        this.replacer = replacer;
        this.dbFilePath = dbFilePath;
    }

    private boolean isPoolFull() {
        return bufferPool.size() >= poolSize;
    }

    @Override
    public synchronized BufferSlot getPage(int pageId) {
        BufferSlot existing = bufferPool.get(pageId);
        if (existing != null) {
            existing.incrementUsage();
            if (!existing.isPinned()) {
                try { replacer.delete(pageId); } catch (Exception ignored) {}
                replacer.push(existing);
            }
            return existing;
        }

        if (isPoolFull()) {
            boolean evicted = evictIfNeeded();
            if (!evicted) {
                return null;
            }
        }

        Page page;
        try {
            page = pageFileManager.read(pageId, dbFilePath);
        } catch (Exception e) {
            page = new HeapPage(pageId);
        }

        BufferSlot slot = new BufferSlot(pageId, page);
        bufferPool.put(pageId, slot);
        if (!slot.isPinned()) {
            replacer.push(slot);
        }
        slot.incrementUsage();
        return slot;
    }

    @Override
    public synchronized void updatePage(int pageId, Page page) {
        BufferSlot slot = bufferPool.get(pageId);
        if (slot == null) {
            slot = getPage(pageId);
            if (slot == null) {
                throw new IllegalStateException("Cannot load page " + pageId + " to update");
            }
        }
        slot.setPage(page);
        slot.setDirty(true);
        slot.incrementUsage();

        if (!slot.isPinned()) {
            try { replacer.delete(pageId); } catch (Exception ignored) {}
            replacer.push(slot);
        }
    }

    @Override
    public synchronized void pinPage(int pageId) {
        BufferSlot slot = bufferPool.get(pageId);
        if (slot == null) {
            slot = getPage(pageId);
            if (slot == null) {
                throw new IllegalStateException("Cannot pin page " + pageId);
            }
        }
        slot.setPinned(true);
        try { replacer.delete(pageId); } catch (Exception ignored) {}
        slot.incrementUsage();
    }

    @Override
    public synchronized void flushPage(int pageId) {
        BufferSlot slot = bufferPool.get(pageId);
        if (slot == null) return;
        if (slot.isDirty()) {
            writePageToDisk(slot);
            slot.setDirty(false);
        }
    }

    @Override
    public synchronized void flushAllPages() {
        for (BufferSlot slot : new ArrayList<>(bufferPool.values())) {
            if (slot.isDirty()) {
                writePageToDisk(slot);
                slot.setDirty(false);
            }
        }
    }

    @Override
    public synchronized List<BufferSlot> getDirtyPages() {
        List<BufferSlot> res = new ArrayList<>();
        for (BufferSlot s : bufferPool.values()) {
            if (s.isDirty()) res.add(s);
        }
        return res;
    }

    private synchronized boolean evictIfNeeded() {
        BufferSlot victim = replacer.pickVictim();
        while (victim != null) {
            if (victim.isPinned()) {
                try { replacer.delete(victim.getPageId()); } catch (Exception ignored) {}
                victim = replacer.pickVictim();
                continue;
            }

            if (victim.isDirty()) {
                writePageToDisk(victim);
                victim.setDirty(false);
            }

            bufferPool.remove(victim.getPageId());
            try { replacer.delete(victim.getPageId()); } catch (Exception ignored) {}

            return true;
        }
        return false;
    }

    private void writePageToDisk(BufferSlot slot) {
        pageFileManager.write(slot.getPage(), dbFilePath);
    }
}
