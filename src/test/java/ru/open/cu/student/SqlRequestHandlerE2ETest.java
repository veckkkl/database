package ru.open.cu.student;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.open.cu.student.execution.ExecutionStats;
import ru.open.cu.student.net.ProtocolConstants;
import ru.open.cu.student.net.Request;
import ru.open.cu.student.net.Response;
import ru.open.cu.student.server.RequestContext;
import ru.open.cu.student.server.SqlRequestHandler;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class SqlRequestHandlerE2ETest {

    @Test
    void createInsertSelectRoundTrip(@TempDir Path tempDir) {
        SqlRequestHandler handler = new SqlRequestHandler(tempDir.resolve("data"));
        RequestContext context = new RequestContext(1L, "test");

        Response create = handler.handle(new Request(ProtocolConstants.REQUEST_TYPE_SQL,
                "CREATE TABLE users (id INT, name TEXT);"), context);
        assertEquals(ProtocolConstants.STATUS_OK, create.getStatus());

        Response insert = handler.handle(new Request(ProtocolConstants.REQUEST_TYPE_SQL,
                "INSERT INTO users (id, name) VALUES (1, 'Ann');"), context);
        assertEquals(ProtocolConstants.STATUS_OK, insert.getStatus());

        Response select = handler.handle(new Request(ProtocolConstants.REQUEST_TYPE_SQL,
                "SELECT * FROM users;"), context);
        assertEquals(ProtocolConstants.STATUS_OK, select.getStatus());
        assertEquals(ProtocolConstants.RESPONSE_TYPE_RESULTSET, select.getType());
        assertEquals("[[1,\"Ann\"]]", select.getPayload());
    }

    @Test
    void errorPayloadIncludesStage(@TempDir Path tempDir) {
        SqlRequestHandler handler = new SqlRequestHandler(tempDir.resolve("data"));
        RequestContext context = new RequestContext(2L, "test");

        Response response = handler.handle(new Request(ProtocolConstants.REQUEST_TYPE_SQL,
                "SELECT * FROM missing_table;"), context);

        assertEquals(ProtocolConstants.STATUS_ERROR, response.getStatus());
        assertTrue(response.getPayload().contains("\"stage\":\"SEMANTIC\""));
    }

    @Test
    void indexScanCountersAreUsed(@TempDir Path tempDir) {
        SqlRequestHandler handler = new SqlRequestHandler(tempDir.resolve("data"));
        RequestContext context = new RequestContext(3L, "test");

        handler.handle(new Request(ProtocolConstants.REQUEST_TYPE_SQL,
                "CREATE TABLE users (id INT, name TEXT);"), context);
        handler.handle(new Request(ProtocolConstants.REQUEST_TYPE_SQL,
                "INSERT INTO users (id, name) VALUES (1, 'Ann');"), context);
        handler.handle(new Request(ProtocolConstants.REQUEST_TYPE_SQL,
                "CREATE INDEX idx_users_id ON users USING HASH (id);"), context);

        handler.handle(new Request(ProtocolConstants.REQUEST_TYPE_SQL,
                "SELECT * FROM users WHERE id = 1;"), context);

        assertEquals(0, ExecutionStats.getSeqScanRows());
        assertEquals(1, ExecutionStats.getIndexScanRows());
    }
}
