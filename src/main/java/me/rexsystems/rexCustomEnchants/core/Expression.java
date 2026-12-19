package me.rexsystems.rexCustomEnchants.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.ToDoubleFunction;

/**
 * A small math expression, parsed once and evaluated many times.
 * Supports numbers, variables, + - * / % ^, parentheses, unary minus,
 * comparisons that give 1 or 0, and the functions min, max, floor, ceil,
 * round, abs, sqrt, clamp.
 * <p>
 * Variables are looked up by name, for example {@code level} or {@code damage}.
 * Braces around the whole expression are allowed, so {@code {level*5}} and
 * {@code level*5} mean the same.
 */
public final class Expression {

    private final String source;
    private final Node root;

    private Expression(String source, Node root) {
        this.source = source;
        this.root = root;
    }

    public static Expression constant(double value) {
        return new Expression(String.valueOf(value), new Num(value));
    }

    public static Expression parse(String input) {
        if (input == null) {
            throw new ExpressionException("Empty expression");
        }
        String text = input.trim();
        if (text.startsWith("{") && text.endsWith("}")) {
            text = text.substring(1, text.length() - 1).trim();
        }
        text = text.replace("{", "").replace("}", "");
        if (text.isEmpty()) {
            throw new ExpressionException("Empty expression");
        }
        Parser parser = new Parser(text);
        Node node = parser.parseComparison();
        parser.skipSpaces();
        if (!parser.atEnd()) {
            throw new ExpressionException("Unexpected '" + parser.peek() + "' in '" + input + "'");
        }
        return new Expression(input.trim(), node);
    }

    public double evaluate(Map<String, Double> variables) {
        return root.eval(name -> {
            Double value = variables == null ? null : variables.get(name);
            if (value == null) {
                throw new ExpressionException("Unknown variable '" + name + "' in '" + source + "'");
            }
            return value;
        });
    }

    public double evaluate(int level) {
        return evaluate(Map.of("level", (double) level));
    }

    public boolean isConstant() {
        return root instanceof Num;
    }

    /** Names of every variable this expression reads. */
    public List<String> variables() {
        List<String> out = new ArrayList<>();
        root.collect(out);
        return out;
    }

    public String source() {
        return source;
    }

    @Override
    public String toString() {
        return source;
    }

    private interface Node {
        double eval(ToDoubleFunction<String> vars);

        default void collect(List<String> out) {
        }
    }

    private record Num(double value) implements Node {
        public double eval(ToDoubleFunction<String> vars) {
            return value;
        }
    }

    private record Var(String name) implements Node {
        public double eval(ToDoubleFunction<String> vars) {
            return vars.applyAsDouble(name);
        }

        public void collect(List<String> out) {
            if (!out.contains(name)) {
                out.add(name);
            }
        }
    }

    private record Neg(Node inner) implements Node {
        public double eval(ToDoubleFunction<String> vars) {
            return -inner.eval(vars);
        }

        public void collect(List<String> out) {
            inner.collect(out);
        }
    }

    private record Bin(char op, Node left, Node right) implements Node {
        public double eval(ToDoubleFunction<String> vars) {
            double a = left.eval(vars);
            double b = right.eval(vars);
            return switch (op) {
                case '+' -> a + b;
                case '-' -> a - b;
                case '*' -> a * b;
                case '/' -> b == 0 ? 0 : a / b;
                case '%' -> b == 0 ? 0 : a % b;
                case '^' -> Math.pow(a, b);
                case '<' -> a < b ? 1 : 0;
                case '>' -> a > b ? 1 : 0;
                case 'l' -> a <= b ? 1 : 0;
                case 'g' -> a >= b ? 1 : 0;
                case '=' -> Math.abs(a - b) < 1e-9 ? 1 : 0;
                case '!' -> Math.abs(a - b) >= 1e-9 ? 1 : 0;
                default -> throw new ExpressionException("Bad operator " + op);
            };
        }

        public void collect(List<String> out) {
            left.collect(out);
            right.collect(out);
        }
    }

    private record Call(String name, List<Node> args) implements Node {
        public double eval(ToDoubleFunction<String> vars) {
            double[] v = new double[args.size()];
            for (int i = 0; i < v.length; i++) {
                v[i] = args.get(i).eval(vars);
            }
            return switch (name) {
                case "min" -> Math.min(v[0], v[1]);
                case "max" -> Math.max(v[0], v[1]);
                case "floor" -> Math.floor(v[0]);
                case "ceil" -> Math.ceil(v[0]);
                case "round" -> Math.round(v[0]);
                case "abs" -> Math.abs(v[0]);
                case "sqrt" -> Math.sqrt(Math.max(0, v[0]));
                case "clamp" -> Math.max(v[1], Math.min(v[2], v[0]));
                default -> throw new ExpressionException("Unknown function " + name);
            };
        }

        public void collect(List<String> out) {
            for (Node arg : args) {
                arg.collect(out);
            }
        }
    }

    private static int arity(String name) {
        return switch (name) {
            case "min", "max" -> 2;
            case "floor", "ceil", "round", "abs", "sqrt" -> 1;
            case "clamp" -> 3;
            default -> -1;
        };
    }

    private static final class Parser {
        private final String text;
        private int pos;

        Parser(String text) {
            this.text = text;
        }

        boolean atEnd() {
            return pos >= text.length();
        }

        char peek() {
            return text.charAt(pos);
        }

        void skipSpaces() {
            while (!atEnd() && Character.isWhitespace(peek())) {
                pos++;
            }
        }

        boolean eat(String token) {
            skipSpaces();
            if (text.startsWith(token, pos)) {
                pos += token.length();
                return true;
            }
            return false;
        }

        Node parseComparison() {
            Node left = parseSum();
            while (true) {
                if (eat("<=")) {
                    left = new Bin('l', left, parseSum());
                } else if (eat(">=")) {
                    left = new Bin('g', left, parseSum());
                } else if (eat("==")) {
                    left = new Bin('=', left, parseSum());
                } else if (eat("!=")) {
                    left = new Bin('!', left, parseSum());
                } else if (eat("<")) {
                    left = new Bin('<', left, parseSum());
                } else if (eat(">")) {
                    left = new Bin('>', left, parseSum());
                } else {
                    return left;
                }
            }
        }

        Node parseSum() {
            Node left = parseProduct();
            while (true) {
                if (eat("+")) {
                    left = new Bin('+', left, parseProduct());
                } else if (eat("-")) {
                    left = new Bin('-', left, parseProduct());
                } else {
                    return left;
                }
            }
        }

        Node parseProduct() {
            Node left = parseUnary();
            while (true) {
                if (eat("*")) {
                    left = new Bin('*', left, parseUnary());
                } else if (eat("/")) {
                    left = new Bin('/', left, parseUnary());
                } else if (eat("%")) {
                    left = new Bin('%', left, parseUnary());
                } else {
                    return left;
                }
            }
        }

        Node parseUnary() {
            if (eat("-")) {
                return new Neg(parseUnary());
            }
            if (eat("+")) {
                return parseUnary();
            }
            return parsePower();
        }

        Node parsePower() {
            Node base = parseAtom();
            if (eat("^")) {
                return new Bin('^', base, parseUnary());
            }
            return base;
        }

        Node parseAtom() {
            skipSpaces();
            if (atEnd()) {
                throw new ExpressionException("Unexpected end of '" + text + "'");
            }
            if (eat("(")) {
                Node inner = parseComparison();
                if (!eat(")")) {
                    throw new ExpressionException("Missing ')' in '" + text + "'");
                }
                return inner;
            }
            char c = peek();
            if (Character.isDigit(c) || c == '.') {
                int start = pos;
                while (!atEnd() && (Character.isDigit(peek()) || peek() == '.')) {
                    pos++;
                }
                String number = text.substring(start, pos);
                try {
                    return new Num(Double.parseDouble(number));
                } catch (NumberFormatException e) {
                    throw new ExpressionException("Bad number '" + number + "' in '" + text + "'");
                }
            }
            if (Character.isLetter(c) || c == '_') {
                int start = pos;
                while (!atEnd() && (Character.isLetterOrDigit(peek()) || peek() == '_')) {
                    pos++;
                }
                String name = text.substring(start, pos).toLowerCase(Locale.ROOT);
                if (eat("(")) {
                    List<Node> args = new ArrayList<>();
                    if (!eat(")")) {
                        do {
                            args.add(parseComparison());
                        } while (eat(","));
                        if (!eat(")")) {
                            throw new ExpressionException("Missing ')' after " + name + " in '" + text + "'");
                        }
                    }
                    int want = arity(name);
                    if (want < 0) {
                        throw new ExpressionException("Unknown function '" + name + "' in '" + text + "'");
                    }
                    if (want != args.size()) {
                        throw new ExpressionException(name + " takes " + want + " value(s) in '" + text + "'");
                    }
                    return new Call(name, args);
                }
                return new Var(name);
            }
            throw new ExpressionException("Unexpected '" + c + "' in '" + text + "'");
        }
    }
}
