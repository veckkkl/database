package ru.open.cu.student;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.open.cu.student.error.SqlException;
import ru.open.cu.student.server.SqlPipelineRunner;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class SqlProcessorIntegrationTest {

    @Test
    void createInsertSelectRoundTrip(@TempDir Path tempDir) {
        SqlProcessor processor = new SqlProcessor(tempDir.resolve("data"));

        processor.process("CREATE TABLE users (id INT, name TEXT);");
        processor.process("INSERT INTO users (id, name) VALUES (1, 'Ann');");

        SqlPipelineRunner.Result result = processor.process("SELECT id, name FROM users;");

        assertTrue(result.isSelect());
        assertEquals(List.of("id", "name"), result.outputColumns());
        assertEquals(1, result.rows().size());
        assertEquals(List.of(1L, "Ann"), result.rows().get(0));
    }

    @Test
    void missingTableReportsSemanticStage(@TempDir Path tempDir) {
        SqlProcessor processor = new SqlProcessor(tempDir.resolve("data"));

        SqlException exception = assertThrows(SqlException.class,
                () -> processor.process("SELECT * FROM missing_table;"));

        assertEquals(SqlException.Stage.SEMANTIC, exception.getStage());
    }
}
