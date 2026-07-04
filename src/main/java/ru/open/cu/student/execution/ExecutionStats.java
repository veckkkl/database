package ru.open.cu.student.execution;

import java.util.concurrent.atomic.LongAdder;

public final class ExecutionStats {
    private static final LongAdder SEQ_SCAN_ROWS = new LongAdder();
    private static final LongAdder INDEX_SCAN_ROWS = new LongAdder();
    private static final LongAdder INDEX_SCAN_TIDS = new LongAdder();

    private ExecutionStats() {
    }

    public static void reset() {
        SEQ_SCAN_ROWS.reset();
        INDEX_SCAN_ROWS.reset();
        INDEX_SCAN_TIDS.reset();
    }

    public static void addSeqScanRows(long count) {
        if (count > 0) {
            SEQ_SCAN_ROWS.add(count);
        }
    }

    public static void addIndexScanRows(long count) {
        if (count > 0) {
            INDEX_SCAN_ROWS.add(count);
        }
    }

    public static void addIndexScanTids(long count) {
        if (count > 0) {
            INDEX_SCAN_TIDS.add(count);
        }
    }

    public static long getSeqScanRows() {
        return SEQ_SCAN_ROWS.sum();
    }

    public static long getIndexScanRows() {
        return INDEX_SCAN_ROWS.sum();
    }

    public static long getIndexScanTids() {
        return INDEX_SCAN_TIDS.sum();
    }
}
