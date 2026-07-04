package ru.open.cu.student;

import org.junit.jupiter.api.Test;
import ru.open.cu.student.execution.ExecutionStats;
import ru.open.cu.student.execution.executors.Executor;
import ru.open.cu.student.execution.executors.HashIndexScanExecutor;
import ru.open.cu.student.execution.executors.SeqScanExecutor;
import ru.open.cu.student.index.TID;
import ru.open.cu.student.index.hash.HashIndex;
import ru.open.cu.student.index.hash.HashIndexImpl;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class ExecutionStatsTest {

    @Test
    void countersReflectSeqScanAndIndexScan() {
        ExecutionStats.reset();

        SeqScanExecutor seq = new SeqScanExecutor(null, List.of(
                List.of(1L, "Ann"),
                List.of(2L, "Bob"),
                List.of(3L, "Cara")
        ));
        seq.open();
        while (seq.next() != null) {
            // drain
        }
        seq.close();

        assertEquals(3, ExecutionStats.getSeqScanRows());
        assertEquals(0, ExecutionStats.getIndexScanRows());

        HashIndex index = new HashIndexImpl("idx_users_id", "id");
        index.insert(2L, new TID(0, 0));
        index.insert(2L, new TID(0, 1));

        List<List<Object>> rows = List.of(
                List.of(2L, "Bob"),
                List.of(2L, "Bobby")
        );
        Executor idx = new HashIndexScanExecutor(index, 2L, tid -> rows.get(tid.slotId()));
        idx.open();
        while (idx.next() != null) {
            // drain
        }
        idx.close();

        assertEquals(2, ExecutionStats.getIndexScanRows());
        assertEquals(2, ExecutionStats.getIndexScanTids());
    }
}
