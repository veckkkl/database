package ru.open.cu.student.parser;

import org.junit.jupiter.api.Test;
import ru.open.cu.student.lexer.DefaultLexer;
import ru.open.cu.student.lexer.Token;
import ru.open.cu.student.parser.nodes.*;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class DefaultParserTest {

    private final DefaultLexer lexer = new DefaultLexer();
    private final DefaultParser parser = new DefaultParser();

    @Test
    void testSimpleSelect() {
        String sql = "SELECT name FROM users;";
        List<Token> tokens = lexer.tokenize(sql);
        AstNode ast = parser.parse(tokens);

        assertNotNull(ast);
        assertTrue(ast instanceof SelectStmt);

        SelectStmt selectStmt = (SelectStmt) ast;
        assertEquals(1, selectStmt.getTargetList().size());
        assertEquals(1, selectStmt.getFromClause().size());
        assertNull(selectStmt.getWhereClause());

        // Check target list
        ResTarget target = selectStmt.getTargetList().get(0);
        assertTrue(target.getVal() instanceof ColumnRef);
        ColumnRef columnRef = (ColumnRef) target.getVal();
        assertEquals("name", columnRef.getColumnName());
        assertNull(columnRef.getCatalogOrTable());

        // Check from clause
        RangeVar rangeVar = selectStmt.getFromClause().get(0);
        assertEquals("users", rangeVar.getRelname());
        assertNull(rangeVar.getAlias());
    }

    @Test
    void testSelectWithWhere() {
        String sql = "SELECT name FROM users WHERE age > 18;";
        List<Token> tokens = lexer.tokenize(sql);
        AstNode ast = parser.parse(tokens);

        assertNotNull(ast);
        assertTrue(ast instanceof SelectStmt);

        SelectStmt selectStmt = (SelectStmt) ast;
        assertNotNull(selectStmt.getWhereClause());
        assertTrue(selectStmt.getWhereClause() instanceof AExpr);

        AExpr whereExpr = (AExpr) selectStmt.getWhereClause();
        assertEquals(AExpr.Op.GT, whereExpr.getOp());
        assertTrue(whereExpr.getLeft() instanceof ColumnRef);
        assertTrue(whereExpr.getRight() instanceof AConst);

        ColumnRef leftCol = (ColumnRef) whereExpr.getLeft();
        assertEquals("age", leftCol.getColumnName());

        AConst rightConst = (AConst) whereExpr.getRight();
        assertEquals(18L, rightConst.getValue());
    }

    @Test
    void testSelectWithAlias() {
        String sql = "SELECT name AS user_name FROM users u;";
        List<Token> tokens = lexer.tokenize(sql);
        AstNode ast = parser.parse(tokens);

        assertNotNull(ast);
        assertTrue(ast instanceof SelectStmt);

        SelectStmt selectStmt = (SelectStmt) ast;
        ResTarget target = selectStmt.getTargetList().get(0);
        assertEquals("user_name", target.getAlias());

        RangeVar rangeVar = selectStmt.getFromClause().get(0);
        assertEquals("users", rangeVar.getRelname());
        assertEquals("u", rangeVar.getAlias());
    }

    @Test
    void testSelectStar() {
        String sql = "SELECT * FROM users;";
        List<Token> tokens = lexer.tokenize(sql);
        AstNode ast = parser.parse(tokens);

        assertNotNull(ast);
        assertTrue(ast instanceof SelectStmt);

        SelectStmt selectStmt = (SelectStmt) ast;
        ResTarget target = selectStmt.getTargetList().get(0);
        assertTrue(target.getVal() instanceof ColumnRef);

        ColumnRef columnRef = (ColumnRef) target.getVal();
        assertEquals("*", columnRef.getColumnName());
    }

    @Test
    void testSelectMultipleColumns() {
        String sql = "SELECT name, age, id FROM users;";
        List<Token> tokens = lexer.tokenize(sql);
        AstNode ast = parser.parse(tokens);

        assertNotNull(ast);
        assertTrue(ast instanceof SelectStmt);

        SelectStmt selectStmt = (SelectStmt) ast;
        assertEquals(3, selectStmt.getTargetList().size());

        // Check each column
        ResTarget target1 = selectStmt.getTargetList().get(0);
        assertTrue(target1.getVal() instanceof ColumnRef);
        assertEquals("name", ((ColumnRef) target1.getVal()).getColumnName());

        ResTarget target2 = selectStmt.getTargetList().get(1);
        assertTrue(target2.getVal() instanceof ColumnRef);
        assertEquals("age", ((ColumnRef) target2.getVal()).getColumnName());

        ResTarget target3 = selectStmt.getTargetList().get(2);
        assertTrue(target3.getVal() instanceof ColumnRef);
        assertEquals("id", ((ColumnRef) target3.getVal()).getColumnName());
    }

    @Test
    void testComplexWhereClause() {
        String sql = "SELECT name FROM users WHERE age > 18 AND name = 'John';";
        List<Token> tokens = lexer.tokenize(sql);
        AstNode ast = parser.parse(tokens);

        assertNotNull(ast);
        assertTrue(ast instanceof SelectStmt);

        SelectStmt selectStmt = (SelectStmt) ast;
        assertNotNull(selectStmt.getWhereClause());
        assertTrue(selectStmt.getWhereClause() instanceof AExpr);

        AExpr whereExpr = (AExpr) selectStmt.getWhereClause();
        assertEquals(AExpr.Op.AND, whereExpr.getOp());

        // Left side: age > 18
        assertTrue(whereExpr.getLeft() instanceof AExpr);
        AExpr leftExpr = (AExpr) whereExpr.getLeft();
        assertEquals(AExpr.Op.GT, leftExpr.getOp());

        // Right side: name = 'John'
        assertTrue(whereExpr.getRight() instanceof AExpr);
        AExpr rightExpr = (AExpr) whereExpr.getRight();
        assertEquals(AExpr.Op.EQ, rightExpr.getOp());
    }

    @Test
    void testQualifiedColumnNames() {
        String sql = "SELECT users.name FROM users;";
        List<Token> tokens = lexer.tokenize(sql);
        AstNode ast = parser.parse(tokens);

        assertNotNull(ast);
        assertTrue(ast instanceof SelectStmt);

        SelectStmt selectStmt = (SelectStmt) ast;
        ResTarget target = selectStmt.getTargetList().get(0);
        assertTrue(target.getVal() instanceof ColumnRef);

        ColumnRef columnRef = (ColumnRef) target.getVal();
        assertEquals("users", columnRef.getCatalogOrTable());
        assertEquals("name", columnRef.getColumnName());
    }

    @Test
    void testStringLiterals() {
        String sql = "SELECT name FROM users WHERE name = 'John';";
        List<Token> tokens = lexer.tokenize(sql);
        AstNode ast = parser.parse(tokens);

        assertNotNull(ast);
        assertTrue(ast instanceof SelectStmt);

        SelectStmt selectStmt = (SelectStmt) ast;
        AExpr whereExpr = (AExpr) selectStmt.getWhereClause();
        assertTrue(whereExpr.getRight() instanceof AConst);

        AConst constExpr = (AConst) whereExpr.getRight();
        assertEquals("John", constExpr.getValue());
    }

    @Test
    void testNumericLiterals() {
        String sql = "SELECT age FROM users WHERE age > 18.5;";
        List<Token> tokens = lexer.tokenize(sql);
        AstNode ast = parser.parse(tokens);

        assertNotNull(ast);
        assertTrue(ast instanceof SelectStmt);

        SelectStmt selectStmt = (SelectStmt) ast;
        AExpr whereExpr = (AExpr) selectStmt.getWhereClause();
        assertTrue(whereExpr.getRight() instanceof AConst);

        AConst constExpr = (AConst) whereExpr.getRight();
        assertEquals(18.5, constExpr.getValue());
    }

    @Test
    void testParseError() {
        String sql = "SELECT FROM users;"; // Missing column list
        List<Token> tokens = lexer.tokenize(sql);

        assertThrows(RuntimeException.class, () -> {
            parser.parse(tokens);
        });
    }
}