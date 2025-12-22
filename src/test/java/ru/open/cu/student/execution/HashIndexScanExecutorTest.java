package ru.open.cu.student.execution;

import org.junit.jupiter.api.Test;
import ru.open.cu.student.catalog.model.TableDefinition;
import ru.open.cu.student.execution.executors.Executor;
import ru.open.cu.student.execution.executors.HashIndexScanExecutor;
import ru.open.cu.student.index.TID;
import ru.open.cu.student.index.hash.HashIndex;
import ru.open.cu.student.index.hash.HashIndexImpl;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HashIndexScanExecutorTest {

    @Test
    void returnsRowsForExistingKey() {
        HashIndex index = new HashIndexImpl("idx_test", "id");
        TableDefinition table = new TableDefinition(1, "users", "table", "file_users", 0);
        List<List<Object>> buffer = List.of(
                List.of(1, "Alice"),
                List.of(2, "Bob")
        );

        index.insert(1, new TID(0, 0));
        index.insert(1, new TID(0, 1));

        Executor exec = new HashIndexScanExecutor(index, 1, table, buffer);
        exec.open();

        Object r1 = exec.next();
        Object r2 = exec.next();
        Object r3 = exec.next();

        assertEquals(buffer.get(0), r1);
        assertEquals(buffer.get(1), r2);
        assertNull(r3);

        exec.close();
    }

    @Test
    void nextReturnsNullWhenNoResults() {
        HashIndex index = new HashIndexImpl("idx_test", "id");
        TableDefinition table = new TableDefinition(1, "users", "table", "file_users", 0);
        List<List<Object>> buffer = List.of();

        Executor exec = new HashIndexScanExecutor(index, 42, table, buffer);
        exec.open();
        assertNull(exec.next());
        exec.close();
    }
}


