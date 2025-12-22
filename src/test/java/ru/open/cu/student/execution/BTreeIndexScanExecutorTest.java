package ru.open.cu.student.execution;

import org.junit.jupiter.api.Test;
import ru.open.cu.student.catalog.model.TableDefinition;
import ru.open.cu.student.execution.executors.BTreeIndexScanExecutor;
import ru.open.cu.student.execution.executors.Executor;
import ru.open.cu.student.index.TID;
import ru.open.cu.student.index.btree.BPlusTreeIndex;
import ru.open.cu.student.index.btree.BPlusTreeIndexImpl;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class BTreeIndexScanExecutorTest {

    @Test
    void equalityScanReturnsSingleRow() {
        BPlusTreeIndex index = new BPlusTreeIndexImpl("idx_test_btree", "id", 4);
        TableDefinition table = new TableDefinition(1, "orders", "table", "file_orders", 0);
        List<List<Object>> buffer = List.of(
                List.of(10, "row10"),
                List.of(20, "row20")
        );

        index.insert(10, new TID(0, 0));
        index.insert(20, new TID(0, 1));

        Executor exec = new BTreeIndexScanExecutor(index, 20, table, buffer);
        exec.open();
        Object r1 = exec.next();
        Object r2 = exec.next();

        assertEquals(buffer.get(1), r1);
        assertNull(r2);
        exec.close();
    }

    @Test
    void rangeScanReturnsRowsInOrder() {
        BPlusTreeIndex index = new BPlusTreeIndexImpl("idx_test_btree", "id", 4);
        TableDefinition table = new TableDefinition(1, "orders", "table", "file_orders", 0);
        List<List<Object>> buffer = List.of(
                List.of(5, "row5"),
                List.of(10, "row10"),
                List.of(20, "row20")
        );

        index.insert(5, new TID(0, 0));
        index.insert(10, new TID(0, 1));
        index.insert(20, new TID(0, 2));

        Executor exec = new BTreeIndexScanExecutor(index, 5, 15, table, buffer);
        exec.open();

        Object r1 = exec.next();
        Object r2 = exec.next();
        Object r3 = exec.next();

        assertEquals(buffer.get(0), r1);
        assertEquals(buffer.get(1), r2);
        assertNull(r3);

        exec.close();
    }
}


