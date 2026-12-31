package com.lac.chatbot.service;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic arithmetic & percentage calculation helper for mathematics queries.
 * Provides exact verified numerical answers to pair with step-by-step AI explanations
 * or offline local responses without external code execution.
 */
@Service
public class MathEvaluationService {

    public record MathResult(String expression, String formattedResult) {}

    private static final Pattern PERCENT_OF = Pattern.compile(
            "(?i)(?:what\\s+is\\s+|calculate\\s+|find\\s+)?(-?\\d+(?:\\.\\d+)?)\\s*%\\s+of\\s+(-?\\d+(?:\\.\\d+)?)");

    private static final Pattern ARITHMETIC_QUERY = Pattern.compile(
            "(?i)^(?:calculate|solve|compute|evaluate|what\\s+is|find)?\\s*((?:[0-9()+\\-*/^%.\\s]|sqrt\\s*\\([^)]+\\))+)[?=\\s]*$");

    private static final Pattern HAS_OPERATOR = Pattern.compile(".*(\\d\\s*[+\\-*/^%]\\s*[\\d(]|sqrt\\s*\\().*", Pattern.CASE_INSENSITIVE);

    public Optional<MathResult> tryEvaluate(String query) {
        if (query == null || query.isBlank()) {
            return Optional.empty();
        }
        String trimmed = query.trim();

        Matcher pct = PERCENT_OF.matcher(trimmed);
        if (pct.find()) {
            try {
                double rate = Double.parseDouble(pct.group(1));
                double base = Double.parseDouble(pct.group(2));
                double value = (rate / 100.0) * base;
                return Optional.of(new MathResult(pct.group(1) + "% of " + pct.group(2), formatNumber(value)));
            } catch (NumberFormatException ignored) {
                return Optional.empty();
            }
        }

        Matcher arith = ARITHMETIC_QUERY.matcher(trimmed);
        if (arith.matches()) {
            String expr = arith.group(1).trim();
            if (!HAS_OPERATOR.matcher(expr).matches()) {
                return Optional.empty();
            }
            try {
                double value = new ExpressionParser(expr).parse();
                if (Double.isNaN(value) || Double.isInfinite(value)) {
                    return Optional.empty();
                }
                return Optional.of(new MathResult(expr, formatNumber(value)));
            } catch (RuntimeException ignored) {
                return Optional.empty();
            }
        }
        return Optional.empty();
    }

    private String formatNumber(double value) {
        BigDecimal bd = BigDecimal.valueOf(value).setScale(6, RoundingMode.HALF_UP).stripTrailingZeros();
        return bd.scale() <= 0 ? bd.toPlainString() : bd.toPlainString();
    }

    private static final class ExpressionParser {
        private final String input;
        private int pos = -1;
        private int ch;

        ExpressionParser(String input) {
            this.input = input.toLowerCase(Locale.ROOT);
            nextChar();
        }

        private void nextChar() {
            ch = (++pos < input.length()) ? input.charAt(pos) : -1;
        }

        private boolean eat(int charToEat) {
            while (ch == ' ') nextChar();
            if (ch == charToEat) {
                nextChar();
                return true;
            }
            return false;
        }

        double parse() {
            double x = parseExpression();
            while (ch == ' ') nextChar();
            if (pos < input.length()) {
                throw new IllegalArgumentException("Unexpected character: " + (char) ch);
            }
            return x;
        }

        private double parseExpression() {
            double x = parseTerm();
            while (true) {
                if (eat('+')) x += parseTerm();
                else if (eat('-')) x -= parseTerm();
                else return x;
            }
        }

        private double parseTerm() {
            double x = parseFactor();
            while (true) {
                if (eat('*')) x *= parseFactor();
                else if (eat('/')) {
                    double divisor = parseFactor();
                    if (divisor == 0.0) throw new ArithmeticException("Division by zero");
                    x /= divisor;
                } else if (eat('%')) {
                    double mod = parseFactor();
                    if (mod == 0.0) throw new ArithmeticException("Modulo by zero");
                    x %= mod;
                } else return x;
            }
        }

        private double parseFactor() {
            if (eat('+')) return parseFactor();
            if (eat('-')) return -parseFactor();

            double x;
            int startPos = pos;
            while (ch == ' ') {
                nextChar();
                startPos = pos;
            }
            if (eat('(')) {
                x = parseExpression();
                if (!eat(')')) throw new IllegalArgumentException("Missing closing parenthesis");
            } else if ((ch >= '0' && ch <= '9') || ch == '.') {
                while ((ch >= '0' && ch <= '9') || ch == '.') nextChar();
                x = Double.parseDouble(input.substring(startPos, pos));
            } else if (ch >= 'a' && ch <= 'z') {
                while (ch >= 'a' && ch <= 'z') nextChar();
                String func = input.substring(startPos, pos);
                if (!"sqrt".equals(func) || !eat('(')) {
                    throw new IllegalArgumentException("Unsupported function: " + func);
                }
                double arg = parseExpression();
                if (!eat(')') || arg < 0) throw new IllegalArgumentException("Invalid sqrt argument");
                x = Math.sqrt(arg);
            } else {
                throw new IllegalArgumentException("Unexpected token");
            }

            if (eat('^')) {
                x = Math.pow(x, parseFactor());
            }
            return x;
        }
    }
}
