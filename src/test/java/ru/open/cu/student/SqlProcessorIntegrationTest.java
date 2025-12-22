package ru.open.cu.student;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.open.cu.student.catalog.manager.CatalogManager;
import ru.open.cu.student.catalog.manager.SimpleCatalogManager;
import ru.open.cu.student.catalog.model.ColumnDefinition;
import ru.open.cu.student.catalog.model.TableDefinition;
import ru.open.cu.student.lexer.DefaultLexer;
import ru.open.cu.student.parser.DefaultParser;
import ru.open.cu.student.semantic.DefaultSemanticAnalyzer;
import ru.open.cu.student.semantic.QueryTree;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class SqlProcessorIntegrationTest {

    private SqlProcessor sqlProcessor;
    private CatalogManager catalogManager;

    @BeforeEach
    void setUp() {
        catalogManager = new SimpleCatalogManager();

        // Create a test table with columns
        List<ColumnDefinition> columns = Arrays.asList(
                new ColumnDefinition(1, 1, 1, "id", 0),
                new ColumnDefinition(2, 1, 2, "name", 1),
                new ColumnDefinition(3, 1, 3, "age", 2)
        );

        catalogManager.createTable("users", columns);

        sqlProcessor = new SqlProcessor(
                new DefaultLexer(),
                new DefaultParser(),
                new DefaultSemanticAnalyzer(),
                catalogManager
        );
    }

    @Test
    void testSimpleSelect() {
        String sql = "SELECT name FROM users;";
        QueryTree result = sqlProcessor.process(sql);

        assertNotNull(result);
        assertEquals(1, result.getFromTables().size());
        assertEquals("users", result.getFromTables().get(0).getTableDefinition().getName());
        assertEquals(1, result.getTargets().size());
        assertNull(result.getWhere());
    }

    @Test
    void testSelectWithWhere() {
        String sql = "SELECT name, age FROM users WHERE age > 18;";
        QueryTree result = sqlProcessor.process(sql);

        assertNotNull(result);
        assertEquals(1, result.getFromTables().size());
        assertEquals(2, result.getTargets().size());
        assertNotNull(result.getWhere());
    }

    @Test
    void testSelectWithTableAlias() {
        String sql = "SELECT u.name FROM users u WHERE u.age > 18;";
        QueryTree result = sqlProcessor.process(sql);

        assertNotNull(result);
        assertEquals(1, result.getFromTables().size());
        assertEquals("u", result.getFromTables().get(0).getAlias());
        assertEquals(1, result.getTargets().size());
        assertNotNull(result.getWhere());
    }

    @Test
    void testSelectStar() {
        String sql = "SELECT * FROM users;";
        QueryTree result = sqlProcessor.process(sql);

        assertNotNull(result);
        assertEquals(1, result.getFromTables().size());
        // SELECT * should result in multiple targets (one per column)
        assertTrue(result.getTargets().size() > 0);
    }

    @Test
    void testLexerTokenization() {
        DefaultLexer lexer = new DefaultLexer();
        String sql = "SELECT name, age FROM users WHERE age > 18;";

        var tokens = lexer.tokenize(sql);

        assertNotNull(tokens);
        assertTrue(tokens.size() > 0);

        // Check that we have the expected token types
        assertTrue(tokens.stream().anyMatch(t -> t.getType().name().equals("SELECT")));
        assertTrue(tokens.stream().anyMatch(t -> t.getType().name().equals("FROM")));
        assertTrue(tokens.stream().anyMatch(t -> t.getType().name().equals("WHERE")));
        assertTrue(tokens.stream().anyMatch(t -> t.getType().name().equals("GT")));
        assertTrue(tokens.stream().anyMatch(t -> t.getType().name().equals("SEMICOLON")));
    }

    @Test
    void testParserAST() {
        DefaultLexer lexer = new DefaultLexer();
        DefaultParser parser = new DefaultParser();

        String sql = "SELECT name FROM users WHERE age > 18;";
        var tokens = lexer.tokenize(sql);
        var ast = parser.parse(tokens);

        assertNotNull(ast);
        assertTrue(ast instanceof ru.open.cu.student.parser.nodes.SelectStmt);

        ru.open.cu.student.parser.nodes.SelectStmt selectStmt = (ru.open.cu.student.parser.nodes.SelectStmt) ast;
        assertEquals(1, selectStmt.getTargetList().size());
        assertEquals(1, selectStmt.getFromClause().size());
        assertNotNull(selectStmt.getWhereClause());
    }

    @Test
    void testSemanticAnalysis() {
        DefaultSemanticAnalyzer analyzer = new DefaultSemanticAnalyzer();

        // Create a simple AST
        var columnRef = new ru.open.cu.student.parser.nodes.ColumnRef("name");
        var resTarget = new ru.open.cu.student.parser.nodes.ResTarget(columnRef, null);
        var rangeVar = new ru.open.cu.student.parser.nodes.RangeVar("users", null);
        var whereExpr = new ru.open.cu.student.parser.nodes.AExpr(
                ru.open.cu.student.parser.nodes.AExpr.Op.GT,
                new ru.open.cu.student.parser.nodes.ColumnRef("age"),
                new ru.open.cu.student.parser.nodes.AConst(18L)
        );

        var selectStmt = new ru.open.cu.student.parser.nodes.SelectStmt(
                Arrays.asList(resTarget),
                Arrays.asList(rangeVar),
                whereExpr
        );

        QueryTree result = analyzer.analyze(selectStmt, catalogManager);

        assertNotNull(result);
        assertEquals(1, result.getFromTables().size());
        assertEquals(1, result.getTargets().size());
        assertNotNull(result.getWhere());
    }

    @Test
    void testErrorHandling() {
        // Test with non-existent table
        String sql = "SELECT name FROM non_existent_table;";

        assertThrows(Exception.class, () -> {
            sqlProcessor.process(sql);
        });
    }

    @Test
    void testComplexQuery() {
        String sql = "SELECT u.name, u.age FROM users u WHERE u.age >= 21 AND u.name = 'John';";
        QueryTree result = sqlProcessor.process(sql);

        assertNotNull(result);
        assertEquals(1, result.getFromTables().size());
        assertEquals("u", result.getFromTables().get(0).getAlias());
        assertEquals(2, result.getTargets().size());
        assertNotNull(result.getWhere());
    }
}
