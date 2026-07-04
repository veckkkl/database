package ru.open.cu.student.semantic;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.open.cu.student.catalog.manager.CatalogManager;
import ru.open.cu.student.catalog.manager.SimpleCatalogManager;
import ru.open.cu.student.catalog.model.ColumnDefinition;
import ru.open.cu.student.parser.nodes.AConst;
import ru.open.cu.student.parser.nodes.ColumnDef;
import ru.open.cu.student.parser.nodes.CreateTableStmt;
import ru.open.cu.student.parser.nodes.InsertStmt;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class DefaultSemanticAnalyzerTest {
    private DefaultSemanticAnalyzer analyzer;
    private CatalogManager catalog;

    @BeforeEach
    void setUp() {
        analyzer = new DefaultSemanticAnalyzer();
        catalog = new SimpleCatalogManager();
    }

    @Test
    void createTableUnknownTypeFails() {
        CreateTableStmt stmt = new CreateTableStmt(
                "users",
                List.of(new ColumnDef("id", "UUID"))
        );

        assertThrows(SemanticException.class, () -> analyzer.analyze(stmt, catalog));
    }

    @Test
    void createTableDuplicateColumnFails() {
        CreateTableStmt stmt = new CreateTableStmt(
                "users",
                List.of(new ColumnDef("id", "INT"), new ColumnDef("id", "INT"))
        );

        assertThrows(SemanticException.class, () -> analyzer.analyze(stmt, catalog));
    }

    @Test
    void createTableDuplicateNameFails() {
        catalog.createTable("users", List.of(new ColumnDefinition(1, "id", 0)));

        CreateTableStmt stmt = new CreateTableStmt(
                "users",
                List.of(new ColumnDef("id", "INT"))
        );

        assertThrows(SemanticException.class, () -> analyzer.analyze(stmt, catalog));
    }

    @Test
    void insertReordersColumnsToTableOrder() {
        catalog.createTable("users", List.of(
                new ColumnDefinition(1, "id", 0),
                new ColumnDefinition(2, "name", 1)
        ));

        InsertStmt stmt = new InsertStmt(
                "users",
                List.of("name", "id"),
                List.of(new AConst("Ann"), new AConst(1L))
        );

        QueryTree tree = analyzer.analyze(stmt, catalog);

        assertEquals(QueryTree.CommandType.INSERT, tree.getCommandType());
        assertEquals(2, tree.getInsertColumns().size());
        assertEquals("id", tree.getInsertColumns().get(0).getName());
        assertEquals("name", tree.getInsertColumns().get(1).getName());

        assertEquals(2, tree.getInsertValues().size());
        assertTrue(tree.getInsertValues().get(0) instanceof SemanticConst);
        assertTrue(tree.getInsertValues().get(1) instanceof SemanticConst);
        assertEquals(1L, ((SemanticConst) tree.getInsertValues().get(0)).getValue());
        assertEquals("Ann", ((SemanticConst) tree.getInsertValues().get(1)).getValue());
    }

    @Test
    void insertTypeMismatchFails() {
        catalog.createTable("users", List.of(
                new ColumnDefinition(1, "id", 0),
                new ColumnDefinition(2, "name", 1)
        ));

        InsertStmt stmt = new InsertStmt(
                "users",
                List.of("id", "name"),
                List.of(new AConst("not-a-number"), new AConst("Ann"))
        );

        assertThrows(SemanticException.class, () -> analyzer.analyze(stmt, catalog));
    }

    @Test
    void insertRequiresAllColumnsForNow() {
        catalog.createTable("users", List.of(
                new ColumnDefinition(1, "id", 0),
                new ColumnDefinition(2, "name", 1)
        ));

        InsertStmt stmt = new InsertStmt(
                "users",
                List.of("id"),
                List.of(new AConst(1L))
        );

        assertThrows(SemanticException.class, () -> analyzer.analyze(stmt, catalog));
    }
}
