package ru.open.cu.student.memory.replacer;

import java.util.LinkedHashMap;
import java.util.Map;

import ru.open.cu.student.memory.model.BufferSlot;

public class LRUReplacer implements Replacer {

    private final Map<Integer, BufferSlot> cache = new LinkedHashMap<>(16, 0.75f, true);

    @Override
    public synchronized void push(BufferSlot bufferSlot) {
        cache.put(bufferSlot.getPageId(), bufferSlot);
    }

    @Override
    public synchronized void delete(int pageId) {
        cache.remove(pageId);
    }

    @Override
    public synchronized BufferSlot pickVictim() {
        if (cache.isEmpty()) return null;
        Integer oldestKey = cache.keySet().iterator().next();
        BufferSlot victim = cache.remove(oldestKey);
        return victim;
    }
}


