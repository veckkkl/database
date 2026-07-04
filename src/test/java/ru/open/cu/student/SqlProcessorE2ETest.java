package ru.open.cu.student;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.open.cu.student.execution.ExecutionStats;
import ru.open.cu.student.server.SqlPipelineRunner;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class SqlProcessorE2ETest {

    @Test
    void indexSelectionAndRestartPersistence(@TempDir Path tempDir) {
        Path dataDir = tempDir.resolve("data");
        SqlProcessor processor = new SqlProcessor(dataDir);

        processor.process("CREATE TABLE users (id INT, name TEXT);");
        processor.process("INSERT INTO users (id, name) VALUES (1, 'Ann');");
        processor.process("INSERT INTO users (id, name) VALUES (2, 'Bob');");

        SqlPipelineRunner.Result beforeIndex = processor.process(
                "SELECT * FROM users WHERE id = 2;");
        assertEquals(1, beforeIndex.rows().size());
        assertEquals(List.of(2L, "Bob"), beforeIndex.rows().get(0));
        assertTrue(ExecutionStats.getSeqScanRows() > 0);
        assertEquals(0, ExecutionStats.getIndexScanRows());

        processor.process("CREATE INDEX idx_users_id ON users USING HASH (id);");

        SqlPipelineRunner.Result afterIndex = processor.process(
                "SELECT * FROM users WHERE id = 2;");
        assertEquals(1, afterIndex.rows().size());
        assertEquals(List.of(2L, "Bob"), afterIndex.rows().get(0));
        assertEquals(0, ExecutionStats.getSeqScanRows());
        assertTrue(ExecutionStats.getIndexScanRows() > 0);

        SqlProcessor restarted = new SqlProcessor(dataDir);
        SqlPipelineRunner.Result afterRestart = restarted.process(
                "SELECT * FROM users WHERE id = 2;");
        assertEquals(1, afterRestart.rows().size());
        assertEquals(List.of(2L, "Bob"), afterRestart.rows().get(0));
        assertEquals(0, ExecutionStats.getSeqScanRows());
        assertTrue(ExecutionStats.getIndexScanRows() > 0);
    }
}
