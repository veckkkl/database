package ru.open.cu.student.lexer;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class DefaultLexerTest {

    private final DefaultLexer lexer = new DefaultLexer();

    @Test
    void testSimpleSelect() {
        String sql = "SELECT name FROM users;";
        List<Token> tokens = lexer.tokenize(sql);

        assertNotNull(tokens);
        assertEquals(6, tokens.size()); // SELECT, IDENT(name), FROM, IDENT(users), SEMICOLON, EOF

        assertEquals(Token.Type.SELECT, tokens.get(0).getType());
        assertEquals(Token.Type.IDENT, tokens.get(1).getType());
        assertEquals("name", tokens.get(1).getValue());
        assertEquals(Token.Type.FROM, tokens.get(2).getType());
        assertEquals(Token.Type.IDENT, tokens.get(3).getType());
        assertEquals("users", tokens.get(3).getValue());
        assertEquals(Token.Type.SEMICOLON, tokens.get(4).getType());
        assertEquals(Token.Type.EOF, tokens.get(5).getType());
    }

    @Test
    void testSelectWithWhere() {
        String sql = "SELECT name, age FROM users WHERE age > 18;";
        List<Token> tokens = lexer.tokenize(sql);

        assertNotNull(tokens);
        assertTrue(tokens.size() > 6);

        // Check for specific tokens
        assertTrue(tokens.stream().anyMatch(t -> t.getType() == Token.Type.SELECT));
        assertTrue(tokens.stream().anyMatch(t -> t.getType() == Token.Type.COMMA));
        assertTrue(tokens.stream().anyMatch(t -> t.getType() == Token.Type.WHERE));
        assertTrue(tokens.stream().anyMatch(t -> t.getType() == Token.Type.GT));
        assertTrue(tokens.stream().anyMatch(t -> t.getType() == Token.Type.NUMBER && "18".equals(t.getValue())));
    }

    @Test
    void testStringLiteral() {
        String sql = "SELECT 'hello world' FROM users;";
        List<Token> tokens = lexer.tokenize(sql);

        assertNotNull(tokens);
        assertTrue(tokens.stream().anyMatch(t -> t.getType() == Token.Type.STRING && "hello world".equals(t.getValue())));
    }

    @Test
    void testNumericLiterals() {
        String sql = "SELECT 42, 3.14 FROM users;";
        List<Token> tokens = lexer.tokenize(sql);

        assertNotNull(tokens);
        assertTrue(tokens.stream().anyMatch(t -> t.getType() == Token.Type.NUMBER && "42".equals(t.getValue())));
        assertTrue(tokens.stream().anyMatch(t -> t.getType() == Token.Type.NUMBER && "3.14".equals(t.getValue())));
    }

    @Test
    void testOperators() {
        String sql = "SELECT * FROM users WHERE age = 18 AND score > 90;";
        List<Token> tokens = lexer.tokenize(sql);

        assertNotNull(tokens);
        assertTrue(tokens.stream().anyMatch(t -> t.getType() == Token.Type.STAR));
        assertTrue(tokens.stream().anyMatch(t -> t.getType() == Token.Type.EQ));
        assertTrue(tokens.stream().anyMatch(t -> t.getType() == Token.Type.AND));
        assertTrue(tokens.stream().anyMatch(t -> t.getType() == Token.Type.GT));
    }

    @Test
    void testComments() {
        String sql = "SELECT name FROM users; -- This is a comment";
        List<Token> tokens = lexer.tokenize(sql);

        assertNotNull(tokens);
        // Comments should be ignored, so we should only get the main tokens
        assertTrue(tokens.stream().anyMatch(t -> t.getType() == Token.Type.SELECT));
        assertTrue(tokens.stream().anyMatch(t -> t.getType() == Token.Type.SEMICOLON));
    }

    @Test
    void testWhitespace() {
        String sql = "  SELECT   name   FROM   users  ;  ";
        List<Token> tokens = lexer.tokenize(sql);

        assertNotNull(tokens);
        // Whitespace should be ignored
        assertTrue(tokens.stream().anyMatch(t -> t.getType() == Token.Type.SELECT));
        assertTrue(tokens.stream().anyMatch(t -> t.getType() == Token.Type.IDENT && "name".equals(t.getValue())));
    }

    @Test
    void testNullInput() {
        List<Token> tokens = lexer.tokenize(null);

        assertNotNull(tokens);
        assertEquals(1, tokens.size());
        assertEquals(Token.Type.EOF, tokens.get(0).getType());
    }

    @Test
    void testEmptyInput() {
        List<Token> tokens = lexer.tokenize("");

        assertNotNull(tokens);
        assertEquals(1, tokens.size());
        assertEquals(Token.Type.EOF, tokens.get(0).getType());
    }
}