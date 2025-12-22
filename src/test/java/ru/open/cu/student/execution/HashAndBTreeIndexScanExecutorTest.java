package ru.open.cu.student.execution;

import org.junit.jupiter.api.Test;
import ru.open.cu.student.execution.executors.BTreeIndexScanExecutor;
import ru.open.cu.student.execution.executors.Executor;
import ru.open.cu.student.execution.executors.HashIndexScanExecutor;
import ru.open.cu.student.index.TID;
import ru.open.cu.student.index.btree.BPlusTreeIndex;
import ru.open.cu.student.index.btree.BPlusTreeIndexImpl;
import ru.open.cu.student.index.hash.HashIndex;
import ru.open.cu.student.index.hash.HashIndexImpl;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class HashAndBTreeIndexScanExecutorTest {

    @Test
    void hashIndexScanExecutorReturnsRowsForKey() {
        HashIndex index = new HashIndexImpl("idx_test", "id");
        Map<TID, List<Object>> table = new HashMap<>();

        TID tid1 = new TID(0, 1);
        TID tid2 = new TID(0, 2);
        table.put(tid1, List.of("row1"));
        table.put(tid2, List.of("row2"));

        index.insert(42, tid1);
        index.insert(42, tid2);

        Executor exec = new HashIndexScanExecutor(index, 42, table::get);
        exec.open();

        Object r1 = exec.next();
        Object r2 = exec.next();
        Object r3 = exec.next();

        assertEquals(List.of("row1"), r1);
        assertEquals(List.of("row2"), r2);
        assertNull(r3);

        exec.close();
    }

    @Test
    void bTreeIndexScanExecutorRangeReturnsRowsInOrder() {
        BPlusTreeIndex index = new BPlusTreeIndexImpl("idx_test_btree", "id", 4);
        Map<TID, List<Object>> table = new HashMap<>();

        TID t1 = new TID(0, 1);
        TID t2 = new TID(0, 2);
        TID t3 = new TID(0, 3);
        table.put(t1, List.of("row5"));
        table.put(t2, List.of("row10"));
        table.put(t3, List.of("row20"));

        index.insert(5, t1);
        index.insert(10, t2);
        index.insert(20, t3);

        Executor exec = new BTreeIndexScanExecutor(index, 5, 15, table::get);
        exec.open();

        Object r1 = exec.next();
        Object r2 = exec.next();
        Object r3 = exec.next();

        // В диапазон [5,15] попадают первые две строки
        assertEquals(List.of("row5"), r1);
        assertEquals(List.of("row10"), r2);
        assertNull(r3);

        exec.close();
    }
}


