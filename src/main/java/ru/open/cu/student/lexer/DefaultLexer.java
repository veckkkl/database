package ru.open.cu.student.lexer;

import java.util.*;

public class DefaultLexer implements Lexer {

    private static final Map<String, Token.Type> KEYWORDS = new HashMap<>();

    static {
        KEYWORDS.put("SELECT", Token.Type.SELECT);
        KEYWORDS.put("FROM", Token.Type.FROM);
        KEYWORDS.put("WHERE", Token.Type.WHERE);
        KEYWORDS.put("CREATE", Token.Type.CREATE);
        KEYWORDS.put("TABLE", Token.Type.TABLE);
        KEYWORDS.put("INDEX", Token.Type.INDEX);
        KEYWORDS.put("USING", Token.Type.USING);
        KEYWORDS.put("UPDATE", Token.Type.UPDATE);
        KEYWORDS.put("INSERT", Token.Type.INSERT);
        KEYWORDS.put("INTO", Token.Type.INTO);
        KEYWORDS.put("VALUES", Token.Type.VALUES);
        KEYWORDS.put("DELETE", Token.Type.DELETE);
        KEYWORDS.put("SET", Token.Type.SET);
        KEYWORDS.put("AND", Token.Type.AND);
        KEYWORDS.put("OR", Token.Type.OR);
        KEYWORDS.put("NOT", Token.Type.NOT);
        KEYWORDS.put("AS", Token.Type.AS);
        KEYWORDS.put("JOIN", Token.Type.JOIN);
        KEYWORDS.put("ON", Token.Type.ON);
    }

    @Override
    public List<Token> tokenize(String sql) {
        List<Token> tokens = new ArrayList<>();
        if (sql == null) {
            tokens.add(new Token(Token.Type.EOF, null));
            return tokens;
        }
        int pos = 0;
        int len = sql.length();

        while (pos < len) {
            char c = sql.charAt(pos);

            if (Character.isWhitespace(c)) {
                pos++;
                continue;
            }

            if (c == '-' && pos + 1 < len && sql.charAt(pos + 1) == '-') {
                pos += 2;
                while (pos < len && sql.charAt(pos) != '\n') pos++;
                continue;
            }

            if (c == '/' && pos + 1 < len && sql.charAt(pos + 1) == '*') {
                pos += 2;
                while (pos + 1 < len && !(sql.charAt(pos) == '*' && sql.charAt(pos + 1) == '/')) pos++;
                pos += 2;
                continue;
            }

            if (c == '\'') {
                pos++;
                int start = pos;
                while (pos < len && sql.charAt(pos) != '\'') {
                    pos++;
                }
                String content = sql.substring(start, Math.min(pos, len));
                if (pos < len && sql.charAt(pos) == '\'') pos++;
                tokens.add(new Token(Token.Type.STRING, content));
                continue;
            }

            if (Character.isDigit(c)) {
                int start = pos;
                boolean dotSeen = false;
                while (pos < len && (Character.isDigit(sql.charAt(pos)) || (!dotSeen && sql.charAt(pos) == '.'))) {
                    if (sql.charAt(pos) == '.') dotSeen = true;
                    pos++;
                }
                String num = sql.substring(start, pos);
                tokens.add(new Token(Token.Type.NUMBER, num));
                continue;
            }

            if (Character.isLetter(c) || c == '_') {
                int start = pos;
                pos++;
                while (pos < len && (Character.isLetterOrDigit(sql.charAt(pos)) || sql.charAt(pos) == '_')) pos++;
                String word = sql.substring(start, pos);
                String up = word.toUpperCase(Locale.ROOT);
                Token.Type t = KEYWORDS.get(up);
                if (t != null) {
                    tokens.add(new Token(t, up));
                } else {
                    tokens.add(new Token(Token.Type.IDENT, word));
                }
                continue;
            }

            if (c == '<') {
                if (pos + 1 < len && sql.charAt(pos + 1) == '=') {
                    tokens.add(new Token(Token.Type.LE, "<="));
                    pos += 2;
                    continue;
                } else if (pos + 1 < len && sql.charAt(pos + 1) == '>') {
                    tokens.add(new Token(Token.Type.NEQ, "<>"));
                    pos += 2;
                    continue;
                } else {
                    tokens.add(new Token(Token.Type.LT, "<"));
                    pos++;
                    continue;
                }
            }
            if (c == '>') {
                if (pos + 1 < len && sql.charAt(pos + 1) == '=') {
                    tokens.add(new Token(Token.Type.GE, ">="));
                    pos += 2;
                    continue;
                } else {
                    tokens.add(new Token(Token.Type.GT, ">"));
                    pos++;
                    continue;
                }
            }
            if (c == '!') {
                if (pos + 1 < len && sql.charAt(pos + 1) == '=') {
                    tokens.add(new Token(Token.Type.NEQ, "!="));
                    pos += 2;
                    continue;
                } else {
                    throw new RuntimeException("Unexpected token ! at position " + pos);
                }
            }
            switch (c) {
                case '=':
                    tokens.add(new Token(Token.Type.EQ, "="));
                    pos++;
                    break;
                case '*':
                    tokens.add(new Token(Token.Type.STAR, "*"));
                    pos++;
                    break;
                case ',':
                    tokens.add(new Token(Token.Type.COMMA, ","));
                    pos++;
                    break;
                case ';':
                    tokens.add(new Token(Token.Type.SEMICOLON, ";"));
                    pos++;
                    break;
                case '.':
                    tokens.add(new Token(Token.Type.DOT, "."));
                    pos++;
                    break;
                case '(':
                    tokens.add(new Token(Token.Type.LPAREN, "("));
                    pos++;
                    break;
                case ')':
                    tokens.add(new Token(Token.Type.RPAREN, ")"));
                    pos++;
                    break;
                default:
                    throw new RuntimeException("Unexpected character in SQL input: '" + c + "' at pos " + pos);
            }
        }

        tokens.add(new Token(Token.Type.EOF, null));
        return tokens;
    }
}
