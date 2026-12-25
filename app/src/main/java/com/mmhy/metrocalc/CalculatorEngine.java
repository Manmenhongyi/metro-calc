package com.mmhy.metrocalc;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Pure-Java calculation engine for the Metro calculator.
 *
 * Holds a continuous expression buffer and evaluates it with standard
 * operator precedence on every keystroke to produce a live (dimmed) preview.
 * Pressing "=" commits the result (flashed in) and appends an entry to history.
 * Negative numbers are entered by placing the minus sign before the digits.
 * No Android dependencies so it can be unit tested on the JVM.
 */
public class CalculatorEngine {

    public enum AngleMode { DEG, RAD, GRAD }

    static final String OP_ADD = "+";
    static final String OP_SUB = "\u2212";
    static final String OP_MUL = "\u00D7";
    static final String OP_DIV = "\u00F7";
    static final String OP_POW = "^";
    static final String CONST_PI = "\u03C0";
    static final String CONST_E = "e";

    private static final int MAX_DIGITS = 14;
    private static final double PI = Math.PI;

    private String expression = "";
    private String preview = "0";
    private String confirmedResult = "0";
    private String expressionLabel = "";
    private double resultValue = 0;
    private boolean confirmed = false;
    private boolean error = false;
    private final List<String> history = new ArrayList<>();
    private AngleMode angleMode = AngleMode.DEG;

    /** Notified whenever entries are added, so the host can persist them. */
    public interface OnHistoryChangedListener {
        void onHistoryChanged(String newEntry);
    }

    private OnHistoryChangedListener historyListener;

    public void setOnHistoryChangedListener(OnHistoryChangedListener listener) {
        historyListener = listener;
    }

    private void notifyHistoryChanged(String newEntry) {
        if (historyListener != null) {
            historyListener.onHistoryChanged(newEntry);
        }
    }

    /** Snapshot of all engine state so rotation can preserve an in-progress calculation. */
    public static class State implements Serializable {
        String expression;
        String preview;
        String confirmedResult;
        String expressionLabel;
        double resultValue;
        boolean confirmed;
        boolean error;
        ArrayList<String> history;
        AngleMode angleMode;
    }

    public State getState() {
        State s = new State();
        s.expression = expression;
        s.preview = preview;
        s.confirmedResult = confirmedResult;
        s.expressionLabel = expressionLabel;
        s.resultValue = resultValue;
        s.confirmed = confirmed;
        s.error = error;
        s.history = new ArrayList<>(history);
        s.angleMode = angleMode;
        return s;
    }

    public void setState(State s) {
        if (s == null) {
            return;
        }
        expression = s.expression == null ? "" : s.expression;
        preview = s.preview == null ? "0" : s.preview;
        confirmedResult = s.confirmedResult == null ? "0" : s.confirmedResult;
        expressionLabel = s.expressionLabel == null ? "" : s.expressionLabel;
        resultValue = s.resultValue;
        confirmed = s.confirmed;
        error = s.error;
        history.clear();
        if (s.history != null) {
            history.addAll(s.history);
        }
        angleMode = s.angleMode == null ? AngleMode.DEG : s.angleMode;
    }

    // ---- Input ----------------------------------------------------------

    public void inputDigit(String digit) {
        if (error) {
            clear();
        }
        if (confirmed) {
            expression = "";
            confirmed = false;
            expressionLabel = "";
        }
        String last = lastChar(expression);
        if (OP_SUB.equals(last) && isUnaryMinusAtEnd(expression)) {
            // negative sign followed by first digit
            expression = expression + digit;
        } else if (CONST_PI.equals(last) || CONST_E.equals(last)) {
            expression = expression + OP_MUL + digit;
        } else if (last == null || isBinaryOperator(last)) {
            expression = expression + digit;
        } else {
            String currentNumber = trailingNumber(expression);
            if (currentNumber.replace(".", "").length() >= MAX_DIGITS) {
                return;
            }
            if ("0".equals(currentNumber) || (OP_SUB + "0").equals(currentNumber)) {
                expression = expression.substring(0, expression.length() - 1) + digit;
            } else {
                expression = expression + digit;
            }
        }
        recomputePreview();
    }

    public void inputDecimal() {
        if (error) {
            clear();
        }
        if (confirmed) {
            expression = "";
            confirmed = false;
            expressionLabel = "";
        }
        String last = lastChar(expression);
        if (CONST_PI.equals(last) || CONST_E.equals(last)) {
            expression = expression + OP_MUL + "0.";
        } else if (last == null || isBinaryOperator(last) || OP_SUB.equals(last)) {
            expression = expression + "0.";
        } else if (!trailingNumber(expression).contains(".")) {
            expression = expression + ".";
        }
        recomputePreview();
    }

    /** Enters a mathematical constant (蟺 or e) as an exact symbolic operand. */
    public void inputConstant(String constant) {
        if (error) {
            clear();
        }
        if (confirmed) {
            expression = "";
            confirmed = false;
            expressionLabel = "";
        }
        String last = lastChar(expression);
        if (last != null && (isBinaryOperator(last) || ".".equals(last))) {
            expression = expression + constant;
        } else if (last == null) {
            expression = constant;
        } else {
            // Implicit multiplication after a digit or another constant.
            expression = expression + OP_MUL + constant;
        }
        recomputePreview();
    }

    public void setOperator(String operator) {
        if (error) {
            clear();
        }
        if (confirmed) {
            expression = plainNumber(resultValue);
            confirmed = false;
            expressionLabel = "";
        }
        if (expression.isEmpty()) {
            // A leading minus begins a negative number; other operators need a left operand.
            if (OP_SUB.equals(operator)) {
                expression = OP_SUB;
                recomputePreview();
            }
            return;
        }
        String last = lastChar(expression);
        if (isBinaryOperator(last)) {
            if (OP_SUB.equals(operator)) {
                // A minus right after an operator begins a negative operand.
                expression = expression + OP_SUB;
            } else if (OP_SUB.equals(last) && isUnaryMinusAtEnd(expression)) {
                // Replace a pending binary operator while keeping the negative sign.
                String before = expression.substring(0, expression.length() - 1);
                expression = before + operator + OP_SUB;
            } else {
                expression = expression.substring(0, expression.length() - 1) + operator;
            }
        } else {
            expression = expression + operator;
        }
        recomputePreview();
    }

    public void backspace() {
        if (error) {
            clear();
            return;
        }
        if (confirmed) {
            expression = "";
            confirmed = false;
            expressionLabel = "";
            preview = "0";
            return;
        }
        if (expression.length() > 0) {
            expression = expression.substring(0, expression.length() - 1);
        }
        recomputePreview();
    }

    public void clear() {
        expression = "";
        preview = "0";
        confirmedResult = "0";
        expressionLabel = "";
        confirmed = false;
        error = false;
    }

    public void equals() {
        if (error) {
            return;
        }
        // Repeated "=" on an already confirmed result is a no-op: nothing new
        // was entered, so keep the result instead of re-parsing a formatted string.
        if (confirmed) {
            return;
        }
        String evaluable = stripTrailingOperators(expression);
        if (evaluable.isEmpty()) {
            return;
        }
        try {
            double value = evaluate(evaluable);
            String text = format(value);
            String entry = pretty(evaluable) + " = " + text;
            history.add(entry);
            notifyHistoryChanged(entry);
            resultValue = value;
            confirmedResult = text;
            preview = text;
            // The result row already shows the confirmed value; repeating it in
            // the expression row is redundant, so keep only the formula there.
            expressionLabel = pretty(evaluable);
            // Keep a plain, parsable number in the expression buffer; never
            // store display text (which can contain "脳" and superscript digits).
            expression = plainNumber(value);
            confirmed = true;
            error = false;
        } catch (ArithmeticException e) {
            resultValue = 0;
            error = true;
            confirmed = true;
            confirmedResult = "Error";
            preview = "Error";
            expressionLabel = "Error";
            expression = "";
        }
    }

    public void percent() {
        if (error) {
            return;
        }
        if (confirmed) {
            expression = plainNumber(resultValue);
            confirmed = false;
        }
        String number = trailingNumber(expression);
        if (number.isEmpty()) {
            return;
        }
        try {
            double value = Double.parseDouble(number) / 100.0;
            expression = expression.substring(0, expression.length() - number.length()) + plainNumber(value);
            recomputePreview();
        } catch (NumberFormatException ignored) {
        }
    }

    public void toggleSign() {
        if (error) {
            return;
        }
        // Kept for programmatic use; no +/- button in the UI.
        if (confirmed) {
            expression = plainNumber(resultValue);
            confirmed = false;
        }
        String number = trailingNumber(expression);
        if (number.isEmpty()) {
            return;
        }
        int start = expression.length() - number.length();
        if (number.startsWith(OP_SUB)) {
            expression = expression.substring(0, start) + number.substring(1);
        } else {
            expression = expression.substring(0, start) + OP_SUB + number;
        }
        recomputePreview();
    }

    // ---- Angle mode -----------------------------------------------------

    public void setAngleMode(AngleMode mode) {
        angleMode = mode;
    }

    public AngleMode getAngleMode() {
        return angleMode;
    }

    // ---- Scientific functions -------------------------------------------

    private static final int TRIG_SIN = 0;
    private static final int TRIG_COS = 1;
    private static final int TRIG_TAN = 2;

    // Exact sin(n * PI/12) for n = 0..23, expressed via sqrt constants so that
    // sin(PI), cos(PI), tan(PI), sin(PI/2), cos(PI/2), etc. are exact 0 / +/-1.
    private static final double[] SIN_15 = buildSin15Table();

    private static double[] buildSin15Table() {
        double s2 = Math.sqrt(2.0);
        double s3 = Math.sqrt(3.0);
        double s6 = Math.sqrt(6.0);
        double q15 = (s6 - s2) / 4.0;
        double q75 = (s6 + s2) / 4.0;
        return new double[]{
                0, q15, 0.5, s2 / 2, s3 / 2, q75, 1, q75,
                s3 / 2, s2 / 2, 0.5, q15, 0, -q15, -0.5, -s2 / 2,
                -s3 / 2, -q75, -1, -q75, -s3 / 2, -s2 / 2, -0.5, -q15
        };
    }

    public void sin() {
        if (!exactTrig("SIN", TRIG_SIN)) {
            applyUnary("SIN", x -> Math.sin(toRadians(x)));
        }
    }

    public void cos() {
        if (!exactTrig("COS", TRIG_COS)) {
            applyUnary("COS", x -> Math.cos(toRadians(x)));
        }
    }

    public void tan() {
        if (!exactTrig("TAN", TRIG_TAN)) {
            applyUnary("TAN", x -> Math.tan(toRadians(x)));
        }
    }

    public void ln() {
        if (error) {
            return;
        }
        String evaluable = stripTrailingOperators(expression);
        if (CONST_E.equals(evaluable)) {
            commitUnary("LN(E)", 1.0);
            return;
        }
        applyUnary("LN", x -> x > 0 ? Math.log(x) : Double.NaN);
    }

    /**
     * In RAD mode, evaluates the argument as an exact rational multiple of 蟺.
     * When it is a multiple of 蟺/12, returns an exact special-angle value with
     * no floating-point drift (e.g. sin(蟺)=0, cos(蟺)=-1, tan(蟺)=0).
     */
    private boolean exactTrig(String label, int kind) {
        if (error || angleMode != AngleMode.RAD) {
            return false;
        }
        String evaluable = stripTrailingOperators(expression);
        PiRat value = parsePiRat(evaluable);
        if (value == null || !value.a.isZero() || value.b.isZero()) {
            return false;
        }
        Frac turns = value.b.mod(Frac.TWO); // k in [0, 2), value = k * 蟺
        Frac twelfths = turns.mul(Frac.of(12));
        if (!twelfths.d.equals(java.math.BigInteger.ONE)) {
            return false;
        }
        int n = twelfths.n.intValue();
        if (n < 0 || n >= 24) {
            return false;
        }
        double s = SIN_15[n];
        double c = SIN_15[(n + 6) % 24];
        if (kind == TRIG_SIN) {
            commitUnary(label + "(" + pretty(evaluable) + ")", s);
        } else if (kind == TRIG_COS) {
            commitUnary(label + "(" + pretty(evaluable) + ")", c);
        } else {
            if (Math.abs(c) == 0) {
                commitUnaryError(label);
            } else {
                commitUnary(label + "(" + pretty(evaluable) + ")", s / c);
            }
        }
        return true;
    }

    public void log() {
        applyUnary("LOG", x -> x > 0 ? Math.log10(x) : Double.NaN);
    }

    public void tenToX() {
        applyUnary("10^X", x -> Math.pow(10, x));
    }

    public void sqrt() {
        applyUnary("\u221A", x -> x >= 0 ? Math.sqrt(x) : Double.NaN);
    }

    public void square() {
        applyUnary("X\u00B2", x -> x * x);
    }

    public void factorial() {
        if (error) {
            return;
        }
        double arg = currentNumericValue();
        if (arg < 0 || arg > 170 || Math.abs(arg - Math.rint(arg)) > 1e-9) {
            commitUnaryError("N!");
            return;
        }
        double result = 1;
        for (int i = 2; i <= (int) Math.rint(arg); i++) {
            result *= i;
        }
        commitUnary("(" + format(arg) + ") N!", result);
    }

    private interface UnaryFunction {
        double apply(double x);
    }

    private void applyUnary(String label, UnaryFunction function) {
        if (error) {
            return;
        }
        double arg = currentNumericValue();
        double result = function.apply(arg);
        if (Double.isNaN(result) || Double.isInfinite(result) || Math.abs(result) > 1e100) {
            commitUnaryError(label);
            return;
        }
        commitUnary(label + "(" + format(arg) + ")", result);
    }

    private void commitUnary(String label, double result) {
        String value = format(result);
        String entry = label + " = " + value;
        history.add(entry);
        notifyHistoryChanged(entry);
        resultValue = result;
        confirmedResult = value;
        preview = value;
        // Keep only the formula in the expression row; the result row already
        // shows the confirmed value.
        expressionLabel = label;
        expression = plainNumber(result);
        confirmed = true;
        error = false;
    }

    private void commitUnaryError(String label) {
        resultValue = 0;
        error = true;
        confirmed = true;
        confirmedResult = "Error";
        preview = "Error";
        expressionLabel = label + " ERROR";
        expression = "";
    }

    private double currentNumericValue() {
        if (confirmed) {
            return resultValue;
        }
        String evaluable = stripTrailingOperators(expression);
        if (evaluable.isEmpty()) {
            return 0;
        }
        try {
            return evaluate(evaluable);
        } catch (ArithmeticException e) {
            return 0;
        }
    }

    private double toRadians(double value) {
        switch (angleMode) {
            case RAD:
                return value;
            case GRAD:
                return value * PI / 200.0;
            case DEG:
            default:
                return value * PI / 180.0;
        }
    }

    // ---- Preview / display ----------------------------------------------

    private void recomputePreview() {
        String evaluable = stripTrailingOperators(expression);
        if (evaluable.isEmpty()) {
            preview = "0";
            expressionLabel = pretty(expression);
            return;
        }
        try {
            preview = format(evaluate(evaluable));
            expressionLabel = pretty(expression);
        } catch (ArithmeticException ignored) {
            // Keep the last valid preview while the user is mid-expression.
            expressionLabel = pretty(expression);
        }
    }

    /** Value shown in the result area: live preview while typing, committed result after "=". */
    public String getDisplay() {
        return error ? "Error" : (confirmed ? confirmedResult : preview);
    }

    /** Formula shown above the result. */
    public String getExpression() {
        return expressionLabel.isEmpty() ? "0" : expressionLabel;
    }

    public boolean isConfirmed() {
        return confirmed;
    }

    public boolean isError() {
        return error;
    }

    public List<String> getHistory() {
        return Collections.unmodifiableList(history);
    }

    /**
     * Restores a previous calculation from a history entry such as
     * "555 + 666 = 1221" or "sqrt(9) = 3": the calculator shows the original
     * formula and the confirmed result, and can continue computing from it.
     * Returns false when the entry does not contain a parsable result.
     */
    public boolean restoreFromHistory(String entry) {
        if (entry == null) {
            return false;
        }
        int eq = entry.lastIndexOf(" = ");
        if (eq <= 0) {
            return false;
        }
        String formula = entry.substring(0, eq);
        String value = entry.substring(eq + 3).trim();
        double result;
        try {
            result = parseDisplayNumber(value);
        } catch (NumberFormatException e) {
            return false;
        }
        if (Double.isNaN(result) || Double.isInfinite(result)) {
            return false;
        }
        error = false;
        confirmed = true;
        resultValue = result;
        confirmedResult = format(result);
        preview = confirmedResult;
        expressionLabel = pretty(formula.replace(" ", ""));
        expression = plainNumber(result);
        return true;
    }

    /**
     * Parses a display-formatted result, including the scientific notation
     * produced by {@link #scientific(double)} such as "5.7504\u00D710\u00B9\u00B2".
     * The exponent digits may be Unicode superscripts (raw history text) or
     * plain ASCII digits (after MetroText.style() rendered them as spans), so
     * both forms are accepted. Falls back to plain parsing otherwise.
     */
    private static double parseDisplayNumber(String value) {
        int mul = value.indexOf(OP_MUL);
        if (mul > 0 && value.startsWith("10", mul + 1)) {
            String mantissa = value.substring(0, mul);
            String exponent = value.substring(mul + 3);
            double base = Double.parseDouble(mantissa);
            StringBuilder exp = new StringBuilder();
            for (int i = 0; i < exponent.length(); i++) {
                char c = exponent.charAt(i);
                if (c == '\u207B' || c == '-') {
                    exp.append('-');
                    continue;
                }
                if (c >= '0' && c <= '9') {
                    // Plain digit (exponent already de-superscripted by the UI).
                    exp.append(c);
                    continue;
                }
                int digit = -1;
                for (int d = 0; d < SUPERSCRIPT.length; d++) {
                    if (SUPERSCRIPT[d] == c) {
                        digit = d;
                        break;
                    }
                }
                if (digit < 0) {
                    throw new NumberFormatException("Bad exponent: " + value);
                }
                exp.append((char) ('0' + digit));
            }
            return base * Math.pow(10, Integer.parseInt(exp.toString()));
        }
        return Double.parseDouble(value);
    }

    // ---- Expression parsing (recursive descent, standard precedence) ----

    private static String stripTrailingOperators(String expr) {
        String s = expr;
        while (!s.isEmpty() && isBinaryOperator(lastChar(s))) {
            s = s.substring(0, s.length() - 1);
        }
        // A dangling unary minus (e.g. "5\u00D7\u2212") has no operand yet.
        if (s.endsWith(OP_SUB)) {
            String without = s.substring(0, s.length() - 1);
            if (without.isEmpty() || isBinaryOperator(lastChar(without))) {
                s = without;
            }
        }
        return s;
    }

    private static double evaluate(String expr) {
        Parser parser = new Parser(expr);
        double value = parser.parseExpression();
        if (parser.hasMore()) {
            throw new ArithmeticException("Unexpected token");
        }
        if (Double.isNaN(value) || Double.isInfinite(value) || Math.abs(value) > 1e100) {
            throw new ArithmeticException("Out of range");
        }
        return value;
    }

    private static class Parser {
        private final String input;
        private int pos = 0;

        Parser(String input) {
            this.input = input;
        }

        boolean hasMore() {
            return pos < input.length();
        }

        double parseExpression() {
            double value = parseTerm();
            while (hasMore()) {
                String c = peek();
                if (OP_ADD.equals(c)) {
                    pos++;
                    value += parseTerm();
                } else if (OP_SUB.equals(c)) {
                    pos++;
                    value -= parseTerm();
                } else {
                    break;
                }
            }
            return value;
        }

        double parseTerm() {
            double value = parsePower();
            while (hasMore()) {
                String c = peek();
                if (OP_MUL.equals(c)) {
                    pos++;
                    value *= parsePower();
                } else if (OP_DIV.equals(c)) {
                    pos++;
                    double rhs = parsePower();
                    if (rhs == 0) {
                        throw new ArithmeticException("Division by zero");
                    }
                    value /= rhs;
                } else {
                    break;
                }
            }
            return value;
        }

        double parsePower() {
            double value = parseUnary();
            if (hasMore() && OP_POW.equals(peek())) {
                pos++;
                value = Math.pow(value, parsePower());
            }
            return value;
        }

        double parseUnary() {
            if (hasMore() && OP_SUB.equals(peek())) {
                pos++;
                return -parseUnary();
            }
            return parsePrimary();
        }

        double parsePrimary() {
            if (!hasMore()) {
                throw new ArithmeticException("Missing operand");
            }
            if (input.startsWith(CONST_PI, pos)) {
                pos += CONST_PI.length();
                return Math.PI;
            }
            if (input.startsWith(CONST_E, pos)) {
                pos += CONST_E.length();
                return Math.E;
            }
            int start = pos;
            while (hasMore()) {
                char ch = input.charAt(pos);
                if (Character.isDigit(ch) || ch == '.') {
                    pos++;
                } else {
                    break;
                }
            }
            if (pos == start) {
                throw new ArithmeticException("Expected number");
            }
            try {
                return Double.parseDouble(input.substring(start, pos));
            } catch (NumberFormatException e) {
                throw new ArithmeticException("Invalid number");
            }
        }

        private String peek() {
            return String.valueOf(input.charAt(pos));
        }
    }

    private static String pretty(String expr) {
        return expr.replace(OP_MUL, " " + OP_MUL + " ")
                .replace(OP_DIV, " " + OP_DIV + " ")
                .replace(OP_ADD, " " + OP_ADD + " ")
                .replace(OP_SUB, " " + OP_SUB + " ")
                .replace(OP_POW, " " + OP_POW + " ")
                .replaceAll("\\s+", " ").trim();
    }

    private static final int MAX_DISPLAY_LENGTH = 11;
    private static final int MAX_DECIMALS = 6;
    private static final char[] SUPERSCRIPT = {
            '\u2070', '\u00B9', '\u00B2', '\u00B3', '\u2074',
            '\u2075', '\u2076', '\u2077', '\u2078', '\u2079'
    };

    /**
     * Short decimals and a character budget keep the result on one line.
     * Very large / small values use "1.2\u00D710\u2076" style scientific notation.
     */
    private static String format(double value) {
        if (Math.abs(value) < 1e-12) {
            value = 0;
        }
        double magnitude = Math.abs(value);
        if (magnitude >= 1e10 || (value != 0 && magnitude < 1e-6)) {
            return scientific(value);
        }
        // Only round small magnitudes: value * 1e12 must stay within long range.
        double rounded = magnitude < 1e6 ? Math.round(value * 1e12) / 1e12 : value;
        for (int decimals = MAX_DECIMALS; decimals >= 0; decimals--) {
            String candidate = String.format(java.util.Locale.US, "%." + decimals + "f", rounded);
            if (candidate.contains(".")) {
                candidate = candidate.replaceAll("0+$", "").replaceAll("\\.$", "");
            }
            if (candidate.length() <= MAX_DISPLAY_LENGTH) {
                return candidate;
            }
        }
        return scientific(rounded);
    }

    /** Plain, parsable decimal with no exponent, "脳" or superscript glyphs. */
    private static String plainNumber(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return "0";
        }
        BigDecimal bd = BigDecimal.valueOf(value).stripTrailingZeros();
        if (bd.scale() < 0) {
            bd = bd.setScale(0);
        }
        return bd.toPlainString();
    }

    private static String scientific(double value) {
        String s = String.format(java.util.Locale.US, "%.4E", value);
        int eIndex = s.indexOf('E');
        String mantissa = s.substring(0, eIndex);
        if (mantissa.contains(".")) {
            mantissa = mantissa.replaceAll("0+$", "").replaceAll("\\.$", "");
        }
        int exponent = Integer.parseInt(s.substring(eIndex + 1));
        StringBuilder sb = new StringBuilder();
        sb.append(mantissa).append(OP_MUL).append("10");
        String expText = String.valueOf(exponent);
        for (int i = 0; i < expText.length(); i++) {
            char c = expText.charAt(i);
            sb.append(c == '-' ? '\u207B' : SUPERSCRIPT[c - '0']);
        }
        return sb.toString();
    }

    /** Exact rational number (numerator / denominator) using BigInteger. */
    private static final class Frac {
        static final Frac ZERO = new Frac(java.math.BigInteger.ZERO, java.math.BigInteger.ONE);
        static final Frac ONE = new Frac(java.math.BigInteger.ONE, java.math.BigInteger.ONE);
        static final Frac TWO = new Frac(java.math.BigInteger.valueOf(2), java.math.BigInteger.ONE);

        final java.math.BigInteger n;
        final java.math.BigInteger d;

        Frac(java.math.BigInteger n, java.math.BigInteger d) {
            if (d.signum() == 0) {
                throw new ArithmeticException("Zero denominator");
            }
            if (d.signum() < 0) {
                n = n.negate();
                d = d.negate();
            }
            java.math.BigInteger g = n.gcd(d);
            if (g.signum() != 0) {
                n = n.divide(g);
                d = d.divide(g);
            }
            this.n = n;
            this.d = d;
        }

        static Frac of(long value) {
            return new Frac(java.math.BigInteger.valueOf(value), java.math.BigInteger.ONE);
        }

        boolean isZero() {
            return n.signum() == 0;
        }

        Frac add(Frac o) {
            return new Frac(n.multiply(o.d).add(o.n.multiply(d)), d.multiply(o.d));
        }

        Frac sub(Frac o) {
            return new Frac(n.multiply(o.d).subtract(o.n.multiply(d)), d.multiply(o.d));
        }

        Frac mul(Frac o) {
            return new Frac(n.multiply(o.n), d.multiply(o.d));
        }

        Frac div(Frac o) {
            return new Frac(n.multiply(o.d), d.multiply(o.n));
        }

        /** Positive modulo m, result in [0, m). */
        Frac mod(Frac m) {
            Frac q = this.div(m);
            java.math.BigInteger floor = q.n.divide(q.d);
            if (q.n.signum() < 0 && q.n.mod(q.d).signum() != 0) {
                floor = floor.subtract(java.math.BigInteger.ONE);
            }
            return this.sub(new Frac(floor, java.math.BigInteger.ONE).mul(m));
        }
    }

    /** Exact symbolic value of the form a + b路蟺 with rational a, b. */
    private static final class PiRat {
        final Frac a;
        final Frac b;

        PiRat(Frac a, Frac b) {
            this.a = a;
            this.b = b;
        }
    }

    /** Parses an expression into a + b路蟺; returns null if not exactly representable. */
    private static PiRat parsePiRat(String expr) {
        if (expr == null || expr.isEmpty()) {
            return null;
        }
        try {
            PiRatParser p = new PiRatParser(expr);
            PiRat result = p.parseExpression();
            return p.hasMore() ? null : result;
        } catch (ArithmeticException e) {
            return null;
        }
    }

    private static class PiRatParser {
        private final String input;
        private int pos = 0;

        PiRatParser(String input) {
            this.input = input;
        }

        boolean hasMore() {
            return pos < input.length();
        }

        PiRat parseExpression() {
            PiRat v = parseTerm();
            while (hasMore()) {
                String c = peek();
                if (OP_ADD.equals(c)) {
                    pos++;
                    v = add(v, parseTerm());
                } else if (OP_SUB.equals(c)) {
                    pos++;
                    v = sub(v, parseTerm());
                } else {
                    break;
                }
            }
            return v;
        }

        PiRat parseTerm() {
            PiRat v = parsePower();
            while (hasMore()) {
                String c = peek();
                if (OP_MUL.equals(c)) {
                    pos++;
                    v = mul(v, parsePower());
                } else if (OP_DIV.equals(c)) {
                    pos++;
                    v = div(v, parsePower());
                } else {
                    break;
                }
            }
            return v;
        }

        PiRat parsePower() {
            PiRat v = parseUnary();
            if (hasMore() && OP_POW.equals(peek())) {
                pos++;
                PiRat exponent = parsePower();
                // Only exact for exponent 0 (=> 1) or 1 (=> v) with pure-rational base.
                if (exponent.b.isZero() && exponent.a.n.equals(java.math.BigInteger.ZERO)) {
                    return new PiRat(Frac.ONE, Frac.ZERO);
                }
                if (exponent.b.isZero() && exponent.a.n.equals(java.math.BigInteger.ONE) && v.b.isZero()) {
                    return v;
                }
                throw new ArithmeticException("Non-exact power");
            }
            return v;
        }

        PiRat parseUnary() {
            if (hasMore() && OP_SUB.equals(peek())) {
                pos++;
                PiRat v = parseUnary();
                return new PiRat(new Frac(v.a.n.negate(), v.a.d), new Frac(v.b.n.negate(), v.b.d));
            }
            return parsePrimary();
        }

        PiRat parsePrimary() {
            if (!hasMore()) {
                throw new ArithmeticException("Missing operand");
            }
            if (input.startsWith(CONST_PI, pos)) {
                pos += CONST_PI.length();
                return new PiRat(Frac.ZERO, Frac.ONE);
            }
            if (input.startsWith(CONST_E, pos)) {
                throw new ArithmeticException("e is not a rational multiple of pi");
            }
            int start = pos;
            while (hasMore()) {
                char ch = input.charAt(pos);
                if (Character.isDigit(ch) || ch == '.') {
                    pos++;
                } else {
                    break;
                }
            }
            if (pos == start) {
                throw new ArithmeticException("Expected number");
            }
            java.math.BigDecimal bd = new java.math.BigDecimal(input.substring(start, pos));
            return new PiRat(new Frac(bd.unscaledValue(),
                    java.math.BigInteger.TEN.pow(bd.scale())), Frac.ZERO);
        }

        private PiRat add(PiRat x, PiRat y) {
            return new PiRat(x.a.add(y.a), x.b.add(y.b));
        }

        private PiRat sub(PiRat x, PiRat y) {
            return new PiRat(x.a.sub(y.a), x.b.sub(y.b));
        }

        private PiRat mul(PiRat x, PiRat y) {
            // (a + b蟺)(c + d蟺) = (ac + bd蟺虏) + (ad + bc)蟺; 蟺虏 is not linear.
            if (!x.b.isZero() && !y.b.isZero()) {
                throw new ArithmeticException("蟺虏 term");
            }
            return new PiRat(x.a.mul(y.a), x.a.mul(y.b).add(y.a.mul(x.b)));
        }

        private PiRat div(PiRat x, PiRat y) {
            if (!y.b.isZero()) {
                throw new ArithmeticException("Division by 蟺");
            }
            return new PiRat(x.a.div(y.a), x.b.div(y.a));
        }

        private String peek() {
            return String.valueOf(input.charAt(pos));
        }
    }

    private static String lastChar(String s) {
        return s == null || s.isEmpty() ? null : String.valueOf(s.charAt(s.length() - 1));
    }

    private static boolean isBinaryOperator(String c) {
        return c != null && (OP_ADD.equals(c) || OP_SUB.equals(c) || OP_MUL.equals(c)
                || OP_DIV.equals(c) || OP_POW.equals(c));
    }

    /** True when the final minus sign is a unary sign (start of a negative operand). */
    private static boolean isUnaryMinusAtEnd(String expr) {
        if (expr == null || !expr.endsWith(OP_SUB)) {
            return false;
        }
        String before = expr.substring(0, expr.length() - 1);
        return before.isEmpty() || isBinaryOperator(lastChar(before));
    }

    private static String trailingNumber(String expr) {
        int i = expr.length();
        while (i > 0) {
            char ch = expr.charAt(i - 1);
            if (Character.isDigit(ch) || ch == '.') {
                i--;
            } else {
                break;
            }
        }
        if (i < expr.length() && i > 0 && OP_SUB.equals(String.valueOf(expr.charAt(i - 1)))
                && isUnaryMinusAtEnd(expr.substring(0, i))) {
            i--;
        }
        return expr.substring(i);
    }
}
