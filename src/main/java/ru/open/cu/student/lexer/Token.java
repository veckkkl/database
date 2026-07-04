package ru.open.cu.student.lexer;

import java.util.Objects;

public class Token {

    public enum Type {

        SELECT, FROM, WHERE, CREATE, TABLE, INDEX, USING, UPDATE, INSERT, INTO, VALUES, DELETE, SET, AND, OR, NOT, AS, JOIN, ON,

        STAR, COMMA, SEMICOLON, DOT, LPAREN, RPAREN,

        EQ, NEQ, LT, GT, LE, GE,

        IDENT, NUMBER, STRING,

        EOF
    }

    private final Type type;
    private final String value;

    public Token(Type type, String value) {
        this.type = type;
        this.value = value;
    }

    public Token(Type type) {
        this(type, null);
    }

    public Type getType() {
        return type;
    }

    public String getValue() {
        return value;
    }

    @Override
    public String toString() {
        if (value != null) {
            return type + "(" + value + ")";
        } else {
            return type.toString();
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;

        Token token = (Token) o;
        return type == token.type && Objects.equals(value, token.value);
    }

    @Override
    public int hashCode() {
        return Objects.hash(type, value);
    }
}
