package ru.open.cu.student.parser;

import ru.open.cu.student.lexer.Token;
import ru.open.cu.student.parser.nodes.*;

import java.util.ArrayList;
import java.util.List;

public class DefaultParser implements Parser {

    private final List<Token> tokens;
    private int pos;

    public DefaultParser() {
        this.tokens = null;
    }

    public DefaultParser(List<Token> tokens) {
        this.tokens = tokens;
        this.pos = 0;
    }

    @Override
    public AstNode parse(List<Token> tokens) {
        // создаём новый парсер-экземпляр для данной последовательности
        DefaultParser p = new DefaultParser(tokens);
        return p.parseTop();
    }

    private AstNode parseTop() {
        if (match(Token.Type.SELECT)) {
            return parseSelect();
        }
        if (match(Token.Type.CREATE)) {
            return parseCreate();
        }
        if (match(Token.Type.INSERT)) {
            return parseInsert();
        }
        throw error("Unsupported statement (current token: " + peek() + ")");
    }

    private SelectStmt parseSelect() {
        // уже съели SELECT в match
        // но our match consumed SELECT? match(...) checks current token and advances; in parseTop we did match(Token.Type.SELECT)
        // However above parseTop used match(Token.Type.SELECT) only to check; to be safe, ensure current token is SELECT and advance if not already.
        // Simpler: ensure current pos-1 is SELECT if we matched earlier; but to avoid confusion, re-check and consume if present.
        if (previousIsNot(Token.Type.SELECT)) {
            consume(Token.Type.SELECT);
        }

        List<ResTarget> targets = parseTargetList();
        consume(Token.Type.FROM, "Expected FROM after select list");
        List<RangeVar> from = parseFromList();

        Expr where = null;
        if (accept(Token.Type.WHERE)) {
            where = parseExpression();
        }

        // optional semicolon
        accept(Token.Type.SEMICOLON);
        // optional EOF
        if (peek().getType() != Token.Type.EOF) {
            // allow trailing semicolon already checked; if more tokens - error
            // But tolerantly ignore trailing EOF representation
        }

        return new SelectStmt(targets, from, where);
    }

    private AstNode parseCreate() {
        if (previousIsNot(Token.Type.CREATE)) {
            consume(Token.Type.CREATE);
        }
        if (accept(Token.Type.TABLE)) {
            return parseCreateTable();
        }
        if (accept(Token.Type.INDEX)) {
            return parseCreateIndex();
        }
        throw error("Expected TABLE or INDEX after CREATE");
    }

    private CreateTableStmt parseCreateTable() {
        Token tableToken = consume(Token.Type.IDENT, "Expected table name after CREATE TABLE");
        consume(Token.Type.LPAREN, "Expected '(' after table name");

        List<ColumnDef> columns = new ArrayList<>();
        do {
            Token colName = consume(Token.Type.IDENT, "Expected column name");
            String typeName = parseTypeName();
            columns.add(new ColumnDef(colName.getValue(), typeName));
        } while (accept(Token.Type.COMMA));

        consume(Token.Type.RPAREN, "Expected ')'");
        accept(Token.Type.SEMICOLON);
        return new CreateTableStmt(tableToken.getValue(), columns);
    }

    private CreateIndexStmt parseCreateIndex() {
        Token indexName = consume(Token.Type.IDENT, "Expected index name after CREATE INDEX");
        consume(Token.Type.ON, "Expected ON after index name");
        Token tableName = consume(Token.Type.IDENT, "Expected table name after ON");
        String indexType = null;
        if (accept(Token.Type.USING)) {
            Token type = consume(Token.Type.IDENT, "Expected index type after USING");
            indexType = type.getValue();
        }
        consume(Token.Type.LPAREN, "Expected '(' before index column");
        Token columnName = consume(Token.Type.IDENT, "Expected column name for index");
        consume(Token.Type.RPAREN, "Expected ')'");
        accept(Token.Type.SEMICOLON);
        return new CreateIndexStmt(
                indexName.getValue(),
                tableName.getValue(),
                columnName.getValue(),
                indexType
        );
    }

    private InsertStmt parseInsert() {
        if (previousIsNot(Token.Type.INSERT)) {
            consume(Token.Type.INSERT);
        }
        consume(Token.Type.INTO, "Expected INTO after INSERT");
        Token tableToken = consume(Token.Type.IDENT, "Expected table name after INSERT INTO");

        List<String> columns = null;
        if (accept(Token.Type.LPAREN)) {
            columns = new ArrayList<>();
            do {
                Token col = consume(Token.Type.IDENT, "Expected column name");
                columns.add(col.getValue());
            } while (accept(Token.Type.COMMA));
            consume(Token.Type.RPAREN, "Expected ')'");
        }

        consume(Token.Type.VALUES, "Expected VALUES");
        consume(Token.Type.LPAREN, "Expected '(' after VALUES");
        List<Expr> values = parseInsertValues();
        consume(Token.Type.RPAREN, "Expected ')'");
        accept(Token.Type.SEMICOLON);

        return new InsertStmt(tableToken.getValue(), columns, values);
    }

    private boolean previousIsNot(Token.Type t) {
        if (pos - 1 >= 0 && pos - 1 < tokens.size()) {
            return tokens.get(pos - 1).getType() != t;
        }
        return true;
    }

    private List<ResTarget> parseTargetList() {
        List<ResTarget> targets = new ArrayList<>();
        if (accept(Token.Type.STAR)) {
            targets.add(new ResTarget(new ColumnRef("*"), null));
            return targets;
        }

        do {
            Expr expr = parseSimpleValueOrColumn();
            String alias = null;
            if (accept(Token.Type.AS)) {
                Token ident = consume(Token.Type.IDENT, "Expected identifier after AS");
                alias = ident.getValue();
            } else if (peek().getType() == Token.Type.IDENT) {
                Token ident = consume(Token.Type.IDENT, null);
                alias = ident.getValue();
            }
            targets.add(new ResTarget(expr, alias));
        } while (accept(Token.Type.COMMA));
        return targets;
    }

    private List<RangeVar> parseFromList() {
        List<RangeVar> list = new ArrayList<>();
        do {
            Token t = consume(Token.Type.IDENT, "Expected table name in FROM clause");
            String tableName = t.getValue();
            String alias = null;
            if (accept(Token.Type.AS)) {
                Token a = consume(Token.Type.IDENT, "Expected alias after AS");
                alias = a.getValue();
            } else if (peek().getType() == Token.Type.IDENT) {
                // permissive alias without AS
                Token a = consume(Token.Type.IDENT, null);
                alias = a.getValue();
            }
            list.add(new RangeVar(tableName, alias));
        } while (accept(Token.Type.COMMA));
        return list;
    }

    private String parseTypeName() {
        Token cur = peek();
        if (cur.getType() == Token.Type.IDENT) {
            return consume(Token.Type.IDENT, null).getValue();
        }
        throw error("Expected type name, got " + cur);
    }

    private List<Expr> parseInsertValues() {
        List<Expr> values = new ArrayList<>();
        do {
            values.add(parseInsertValue());
        } while (accept(Token.Type.COMMA));
        return values;
    }

    private Expr parseInsertValue() {
        Token cur = peek();
        switch (cur.getType()) {
            case NUMBER:
                Token num = consume(Token.Type.NUMBER, null);
                String s = num.getValue();
                if (s.contains(".")) {
                    try {
                        Double d = Double.parseDouble(s);
                        return new AConst(d);
                    } catch (NumberFormatException e) {
                        throw error("Invalid number literal: " + s);
                    }
                }
                try {
                    Long l = Long.parseLong(s);
                    return new AConst(l);
                } catch (NumberFormatException e) {
                    throw error("Invalid integer literal: " + s);
                }
            case STRING:
                Token st = consume(Token.Type.STRING, null);
                return new AConst(st.getValue());
            default:
                throw error("Expected literal value in INSERT, got " + cur);
        }
    }

    // выражение: OR-level
    private Expr parseExpression() {
        return parseOr();
    }

    private Expr parseOr() {
        Expr left = parseAnd();
        while (accept(Token.Type.OR)) {
            Expr right = parseAnd();
            left = new AExpr(AExpr.Op.OR, left, right);
        }
        return left;
    }

    private Expr parseAnd() {
        Expr left = parseNot();
        while (accept(Token.Type.AND)) {
            Expr right = parseNot();
            left = new AExpr(AExpr.Op.AND, left, right);
        }
        return left;
    }

    private Expr parseNot() {
        if (accept(Token.Type.NOT)) {
            throw error("Unary NOT is not supported in this simplified parser");
        }
        return parseComparison();
    }

    private Expr parseComparison() {
        Expr left = parsePrimary();

        Token.Type t = peek().getType();
        AExpr.Op op = null;
        boolean isComparison = false;

        switch (t) {
            case EQ: op = AExpr.Op.EQ; isComparison = true; break;
            case NEQ: op = AExpr.Op.NEQ; isComparison = true; break;
            case LT: op = AExpr.Op.LT; isComparison = true; break;
            case GT: op = AExpr.Op.GT; isComparison = true; break;
            case LE: op = AExpr.Op.LE; isComparison = true; break;
            case GE: op = AExpr.Op.GE; isComparison = true; break;
            default: isComparison = false;
        }

        if (isComparison) {
            consume(t); // consume operator
            Expr right = parsePrimary();
            return new AExpr(op, left, right);
        }
        return left;
    }

    private Expr parsePrimary() {
        Token cur = peek();
        switch (cur.getType()) {
            case IDENT:
                // parse possible qualified name: table.column
                Token id = consume(Token.Type.IDENT, null);
                if (accept(Token.Type.DOT)) {
                    Token col = consume(Token.Type.IDENT, "Expected column name after '.'");
                    return new ColumnRef(id.getValue(), col.getValue());
                } else {
                    return new ColumnRef(id.getValue());
                }
            case NUMBER:
                Token num = consume(Token.Type.NUMBER, null);
                String s = num.getValue();
                // try integer or double
                if (s.contains(".")) {
                    try {
                        Double d = Double.parseDouble(s);
                        return new AConst(d);
                    } catch (NumberFormatException e) {
                        throw error("Invalid number literal: " + s);
                    }
                } else {
                    try {
                        Long l = Long.parseLong(s);
                        return new AConst(l);
                    } catch (NumberFormatException e) {
                        throw error("Invalid integer literal: " + s);
                    }
                }
            case STRING:
                Token st = consume(Token.Type.STRING, null);
                return new AConst(st.getValue());
            case LPAREN:
                consume(Token.Type.LPAREN, null);
                Expr inside = parseExpression();
                consume(Token.Type.RPAREN, "Expected ')'");
                return inside;
            default:
                throw error("Unexpected token in expression: " + cur);
        }
    }

    // parse simple value or column used in select list (no function calls)
    private Expr parseSimpleValueOrColumn() {
        Token cur = peek();
        switch (cur.getType()) {
            case IDENT:
                Token id = consume(Token.Type.IDENT, null);
                if (accept(Token.Type.DOT)) {
                    Token col = consume(Token.Type.IDENT, "Expected column name after '.'");
                    return new ColumnRef(id.getValue(), col.getValue());
                } else {
                    return new ColumnRef(id.getValue());
                }
            case STAR:
                consume(Token.Type.STAR, null);
                return new ColumnRef("*");
            case STRING:
                Token st = consume(Token.Type.STRING, null);
                return new AConst(st.getValue());
            case NUMBER:
                Token num = consume(Token.Type.NUMBER, null);
                String s = num.getValue();
                if (s.contains(".")) {
                    return new AConst(Double.parseDouble(s));
                } else {
                    return new AConst(Long.parseLong(s));
                }
            default:
                throw error("Unexpected token in select list: " + cur);
        }
    }

    /* ---------- token helpers ---------- */

    private Token peek() {
        if (pos >= tokens.size()) {
            return new Token(Token.Type.EOF, null);
        }
        return tokens.get(pos);
    }

    private Token consume(Token.Type expected, String message) {
        Token cur = peek();
        if (cur.getType() != expected) {
            if (message == null) message = "Expected token " + expected + " but found " + cur;
            throw error(message);
        }
        pos++;
        return cur;
    }

    private Token consume(Token.Type expected) {
        return consume(expected, null);
    }


    private boolean accept(Token.Type t) {
        if (peek().getType() == t) {
            pos++;
            return true;
        }
        return false;
    }

    private boolean match(Token.Type t) {
        if (peek().getType() == t) {
            pos++;
            return true;
        }
        return false;
    }

    private RuntimeException error(String message) {
        Token cur = peek();
        return new RuntimeException("Parse error at token " + cur + " (pos=" + pos + "): " + message);
    }
}
