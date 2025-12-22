package ru.open.cu.student.memory.io;

import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import ru.open.cu.student.memory.buffer.BufferPoolManager;
import ru.open.cu.student.memory.model.BufferSlot;

public class DefaultDirtyPageWriter implements DirtyPageWriter {

    private final BufferPoolManager bufferPoolManager;
    private final long flushIntervalMs;
    private final long checkpointIntervalMs;
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(2);

    public DefaultDirtyPageWriter(BufferPoolManager bufferPoolManager,
                                  long flushIntervalMs,
                                  long checkpointIntervalMs) {
        this.bufferPoolManager = bufferPoolManager;
        this.flushIntervalMs = flushIntervalMs;
        this.checkpointIntervalMs = checkpointIntervalMs;
    }

    @Override
    public void startBackgroundWriter() {
        scheduler.scheduleAtFixedRate(() -> {
            try {
                List<BufferSlot> dirtyPages = bufferPoolManager.getDirtyPages();
                for (BufferSlot slot : dirtyPages) {
                    bufferPoolManager.flushPage(slot.getPageId());
                }
            } catch (Exception e) {
                System.err.println("Background writer error: " + e.getMessage());
                e.printStackTrace();
            }
        }, flushIntervalMs, flushIntervalMs, TimeUnit.MILLISECONDS);
    }

    @Override
    public void startCheckPointer() {
        scheduler.scheduleAtFixedRate(() -> {
            try {
                bufferPoolManager.flushAllPages();
            } catch (Exception e) {
                System.err.println("Checkpoint error: " + e.getMessage());
                e.printStackTrace();
            }
        }, checkpointIntervalMs, checkpointIntervalMs, TimeUnit.MILLISECONDS);
    }
}
