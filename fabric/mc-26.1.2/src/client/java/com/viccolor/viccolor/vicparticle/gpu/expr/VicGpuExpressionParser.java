// SPDX-License-Identifier: LicenseRef-VicColor-GPL-3.0-only-Minecraft
// GPL-3.0-only with the additional permission in docs/licensing/Minecraft-linking-exception.txt
package com.viccolor.viccolor.vicparticle.gpu.expr;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 将 exp4j 安全子集解析为 AST 并生成 GLSL 表达式。
 * 支持：数字、变量、+ - * / ^、括号、sin/cos/tan/abs/sqrt/min/max/exp/log/floor/ceil/pow。
 */
public final class VicGpuExpressionParser {

    private static final Set<String> FUNCTIONS =
            Set.of(
                    "sin",
                    "cos",
                    "tan",
                    "abs",
                    "sqrt",
                    "min",
                    "max",
                    "exp",
                    "log",
                    "floor",
                    "ceil",
                    "pow");

    private static final int MAX_DEPTH = 32;

    private VicGpuExpressionParser() {}

    public static VicGpuExprCompileResult compile(String raw) {
        if (raw == null) {
            return VicGpuExprCompileResult.fail("null expression");
        }
        String s = raw.trim();
        if (s.isEmpty() || "-".equals(s) || "_".equals(s)) {
            return VicGpuExprCompileResult.fail("default channel");
        }
        try {
            List<Token> tokens = tokenize(s);
            if (tokens.isEmpty()) {
                return VicGpuExprCompileResult.fail("empty expression");
            }
            Parser parser = new Parser(tokens);
            Node root = parser.parseExpression();
            if (parser.hasRemaining()) {
                return VicGpuExprCompileResult.fail("unexpected token: " + parser.peek());
            }
            String glsl = new GlslEmitter().emit(root);
            return VicGpuExprCompileResult.ok(glsl);
        } catch (ParseException ex) {
            return VicGpuExprCompileResult.fail(ex.getMessage());
        } catch (Exception ex) {
            return VicGpuExprCompileResult.fail(ex.getClass().getSimpleName() + ": " + ex.getMessage());
        }
    }

    private static List<Token> tokenize(String s) {
        List<Token> tokens = new ArrayList<>();
        int i = 0;
        while (i < s.length()) {
            char c = s.charAt(i);
            if (Character.isWhitespace(c)) {
                i++;
                continue;
            }
            if (Character.isDigit(c) || c == '.') {
                int start = i;
                i++;
                while (i < s.length()) {
                    char d = s.charAt(i);
                    if (Character.isDigit(d) || d == '.') {
                        i++;
                    } else {
                        break;
                    }
                }
                tokens.add(new Token(TokenType.NUMBER, s.substring(start, i)));
                continue;
            }
            if (Character.isLetter(c) || c == '_') {
                int start = i;
                i++;
                while (i < s.length()) {
                    char d = s.charAt(i);
                    if (Character.isLetterOrDigit(d) || d == '_') {
                        i++;
                    } else {
                        break;
                    }
                }
                tokens.add(new Token(TokenType.IDENT, s.substring(start, i)));
                continue;
            }
            switch (c) {
                case '+' -> tokens.add(new Token(TokenType.PLUS, "+"));
                case '-' -> tokens.add(new Token(TokenType.MINUS, "-"));
                case '*' -> tokens.add(new Token(TokenType.MUL, "*"));
                case '/' -> tokens.add(new Token(TokenType.DIV, "/"));
                case '^' -> tokens.add(new Token(TokenType.POW, "^"));
                case '(' -> tokens.add(new Token(TokenType.LPAREN, "("));
                case ')' -> tokens.add(new Token(TokenType.RPAREN, ")"));
                case ',' -> tokens.add(new Token(TokenType.COMMA, ","));
                default -> throw new ParseException("illegal character: " + c);
            }
            i++;
        }
        return tokens;
    }

    private enum TokenType {
        NUMBER,
        IDENT,
        PLUS,
        MINUS,
        MUL,
        DIV,
        POW,
        LPAREN,
        RPAREN,
        COMMA
    }

    private record Token(TokenType type, String text) {}

    private static final class ParseException extends RuntimeException {
        ParseException(String message) {
            super(message);
        }
    }

    private interface Node {}

    private static final class NumberNode implements Node {
        final double value;

        NumberNode(double value) {
            this.value = value;
        }
    }

    private static final class VariableNode implements Node {
        final String name;

        VariableNode(String name) {
            this.name = name;
        }
    }

    private static final class UnaryNode implements Node {
        final String op;
        final Node child;

        UnaryNode(String op, Node child) {
            this.op = op;
            this.child = child;
        }
    }

    private static final class BinaryNode implements Node {
        final String op;
        final Node left;
        final Node right;

        BinaryNode(String op, Node left, Node right) {
            this.op = op;
            this.left = left;
            this.right = right;
        }
    }

    private static final class FunctionNode implements Node {
        final String name;
        final List<Node> args;

        FunctionNode(String name, List<Node> args) {
            this.name = name;
            this.args = args;
        }
    }

    private static final class Parser {
        private final List<Token> tokens;
        private int pos;

        Parser(List<Token> tokens) {
            this.tokens = tokens;
        }

        boolean hasRemaining() {
            return pos < tokens.size();
        }

        Token peek() {
            return pos < tokens.size() ? tokens.get(pos) : null;
        }

        Node parseExpression() {
            return parseAddSub();
        }

        private Node parseAddSub() {
            Node left = parseMulDiv();
            while (true) {
                Token t = peek();
                if (t == null || (!t.type.equals(TokenType.PLUS) && !t.type.equals(TokenType.MINUS))) {
                    break;
                }
                pos++;
                Node right = parseMulDiv();
                left = new BinaryNode(t.text, left, right);
            }
            return left;
        }

        private Node parseMulDiv() {
            Node left = parsePow();
            while (true) {
                Token t = peek();
                if (t == null || (!t.type.equals(TokenType.MUL) && !t.type.equals(TokenType.DIV))) {
                    break;
                }
                pos++;
                Node right = parsePow();
                left = new BinaryNode(t.text, left, right);
            }
            return left;
        }

        private Node parsePow() {
            Node left = parseUnary();
            Token t = peek();
            if (t != null && t.type.equals(TokenType.POW)) {
                pos++;
                Node right = parsePow();
                left = new BinaryNode("^", left, right);
            }
            return left;
        }

        private Node parseUnary() {
            Token t = peek();
            if (t != null && t.type.equals(TokenType.MINUS)) {
                pos++;
                return new UnaryNode("-", parseUnary());
            }
            if (t != null && t.type.equals(TokenType.PLUS)) {
                pos++;
                return parseUnary();
            }
            return parsePrimary();
        }

        private Node parsePrimary() {
            Token t = peek();
            if (t == null) {
                throw new ParseException("unexpected end");
            }
            if (t.type.equals(TokenType.NUMBER)) {
                pos++;
                return new NumberNode(Double.parseDouble(t.text));
            }
            if (t.type.equals(TokenType.IDENT)) {
                pos++;
                String name = t.text;
                if (peek() != null && peek().type.equals(TokenType.LPAREN)) {
                    if (!FUNCTIONS.contains(name)) {
                        throw new ParseException("unsupported function: " + name);
                    }
                    pos++;
                    List<Node> args = new ArrayList<>();
                    if (peek() != null && !peek().type.equals(TokenType.RPAREN)) {
                        args.add(parseExpression());
                        while (peek() != null && peek().type.equals(TokenType.COMMA)) {
                            pos++;
                            args.add(parseExpression());
                        }
                    }
                    expect(TokenType.RPAREN);
                    if ("pow".equals(name) && args.size() != 2) {
                        throw new ParseException("pow requires 2 arguments");
                    }
                    if (!"pow".equals(name) && !"min".equals(name) && !"max".equals(name) && args.size() != 1) {
                        throw new ParseException(name + " requires 1 argument");
                    }
                    if (("min".equals(name) || "max".equals(name)) && args.size() != 2) {
                        throw new ParseException(name + " requires 2 arguments");
                    }
                    return new FunctionNode(name, args);
                }
                if (!VicGpuSingleParticleVariables.isAllowed(name)) {
                    throw new ParseException("variable not allowed on GPU single path: " + name);
                }
                return new VariableNode(name);
            }
            if (t.type.equals(TokenType.LPAREN)) {
                pos++;
                Node inner = parseExpression();
                expect(TokenType.RPAREN);
                return inner;
            }
            throw new ParseException("unexpected token: " + t.text);
        }

        private void expect(TokenType type) {
            Token t = peek();
            if (t == null || !t.type.equals(type)) {
                throw new ParseException("expected " + type + " got " + t);
            }
            pos++;
        }
    }

    private static final class GlslEmitter {
        private int depth;

        String emit(Node node) {
            depth = 0;
            return emitNode(node);
        }

        private String emitNode(Node node) {
            if (++depth > MAX_DEPTH) {
                throw new ParseException("expression too deep");
            }
            try {
                if (node instanceof NumberNode n) {
                    double v = n.value;
                    if (Double.isNaN(v) || Double.isInfinite(v)) {
                        throw new ParseException("non-finite number");
                    }
                    return trimFloat(v);
                }
                if (node instanceof VariableNode v) {
                    return VicGpuSingleParticleVariables.glslAccessor(v.name);
                }
                if (node instanceof UnaryNode u) {
                    if (!"-".equals(u.op)) {
                        throw new ParseException("unsupported unary: " + u.op);
                    }
                    return "(-(" + emitNode(u.child) + "))";
                }
                if (node instanceof BinaryNode b) {
                    String op = b.op;
                    if ("^".equals(op)) {
                        return "pow((" + emitNode(b.left) + "),(" + emitNode(b.right) + "))";
                    }
                    if (!"+".equals(op) && !"-".equals(op) && !"*".equals(op) && !"/".equals(op)) {
                        throw new ParseException("unsupported op: " + op);
                    }
                    return "((" + emitNode(b.left) + ")" + op + "(" + emitNode(b.right) + "))";
                }
                if (node instanceof FunctionNode f) {
                    return emitFunction(f);
                }
                throw new ParseException("unknown node");
            } finally {
                depth--;
            }
        }

        private String emitFunction(FunctionNode f) {
            String name = f.name.toLowerCase(Locale.ROOT);
            GlslEmitter sub = new GlslEmitter();
            if ("sin".equals(name)) {
                return "sin(" + sub.emitNode(f.args.get(0)) + ")";
            }
            if ("cos".equals(name)) {
                return "cos(" + sub.emitNode(f.args.get(0)) + ")";
            }
            if ("tan".equals(name)) {
                return "tan(" + sub.emitNode(f.args.get(0)) + ")";
            }
            if ("abs".equals(name)) {
                return "abs(" + sub.emitNode(f.args.get(0)) + ")";
            }
            if ("sqrt".equals(name)) {
                return "sqrt(max(" + sub.emitNode(f.args.get(0)) + ", 0.0))";
            }
            if ("exp".equals(name)) {
                return "exp(" + sub.emitNode(f.args.get(0)) + ")";
            }
            if ("log".equals(name)) {
                return "log(max(" + sub.emitNode(f.args.get(0)) + ", 1e-6))";
            }
            if ("floor".equals(name)) {
                return "floor(" + sub.emitNode(f.args.get(0)) + ")";
            }
            if ("ceil".equals(name)) {
                return "ceil(" + sub.emitNode(f.args.get(0)) + ")";
            }
            if ("min".equals(name)) {
                return "min(" + sub.emitNode(f.args.get(0)) + "," + sub.emitNode(f.args.get(1)) + ")";
            }
            if ("max".equals(name)) {
                return "max(" + sub.emitNode(f.args.get(0)) + "," + sub.emitNode(f.args.get(1)) + ")";
            }
            if ("pow".equals(name)) {
                return "pow((" + sub.emitNode(f.args.get(0)) + "),(" + sub.emitNode(f.args.get(1)) + "))";
            }
            throw new ParseException("unsupported function: " + name);
        }

        private static String trimFloat(double v) {
            if (v == (long) v) {
                return Long.toString((long) v) + ".0";
            }
            return Double.toString(v);
        }
    }
}
