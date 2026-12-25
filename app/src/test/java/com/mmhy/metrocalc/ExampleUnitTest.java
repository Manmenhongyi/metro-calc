package com.mmhy.metrocalc;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ExampleUnitTest {

    private static CalculatorEngine type(String sequence) {
        CalculatorEngine engine = new CalculatorEngine();
        for (char c : sequence.toCharArray()) {
            String key = String.valueOf(c);
            if (Character.isDigit(c)) {
                engine.inputDigit(key);
            } else if (c == '.') {
                engine.inputDecimal();
            } else if (c == '+') {
                engine.setOperator(CalculatorEngine.OP_ADD);
            } else if (c == '-') {
                engine.setOperator(CalculatorEngine.OP_SUB);
            } else if (c == '*') {
                engine.setOperator(CalculatorEngine.OP_MUL);
            } else if (c == '/') {
                engine.setOperator(CalculatorEngine.OP_DIV);
            } else if (c == '^') {
                engine.setOperator(CalculatorEngine.OP_POW);
            }
        }
        return engine;
    }

    @Test
    public void livePreviewRespectsPrecedence() {
        CalculatorEngine engine = type("2+3*4");
        assertEquals("14", engine.getDisplay());
        assertFalse(engine.isConfirmed());
        engine.equals();
        assertEquals("14", engine.getDisplay());
        assertTrue(engine.isConfirmed());
    }

    @Test
    public void subtractionAndDivisionPrecedence() {
        assertEquals("4", type("10-2*3").getDisplay());
        assertEquals("2", type("8/2/2").getDisplay());
        assertEquals("11", type("2*3+5").getDisplay());
    }

    @Test
    public void negativeNumbersUseLeadingMinus() {
        assertEquals("-3", type("-5+2").getDisplay());
        assertEquals("-6", type("-2*3").getDisplay());
        assertEquals("-2", type("-5--3").getDisplay());
    }

    @Test
    public void divisionAndDecimal() {
        assertEquals("0.75", type("1.5/2").getDisplay());
    }

    @Test
    public void divisionByZeroShowsErrorOnEquals() {
        CalculatorEngine engine = type("8/0");
        engine.equals();
        assertTrue(engine.isError());
        assertEquals("Error", engine.getDisplay());
    }

    @Test
    public void percentAndBackspace() {
        CalculatorEngine engine = new CalculatorEngine();
        engine.inputDigit("5");
        engine.inputDigit("0");
        engine.percent();
        assertEquals("0.5", engine.getDisplay());
        engine.backspace();
        assertEquals("0", engine.getDisplay());
        engine.backspace();
        assertEquals("0", engine.getDisplay());
    }

    @Test
    public void historyRecordsEquations() {
        CalculatorEngine engine = type("2+3");
        engine.equals();
        assertEquals(1, engine.getHistory().size());
        assertTrue(engine.getHistory().get(0).contains("="));
    }

    @Test
    public void continueFromConfirmedResult() {
        CalculatorEngine engine = type("3+5");
        engine.equals();
        assertEquals("8", engine.getDisplay());
        engine.setOperator(CalculatorEngine.OP_MUL);
        engine.inputDigit("2");
        assertEquals("16", engine.getDisplay());
        assertFalse(engine.isConfirmed());
    }

    @Test
    public void trigonometricFunctionsAndAngleModes() {
        CalculatorEngine engine = new CalculatorEngine();
        engine.inputDigit("3");
        engine.inputDigit("0");
        engine.sin();
        assertEquals("0.5", engine.getDisplay());

        engine.setAngleMode(CalculatorEngine.AngleMode.RAD);
        engine.inputDigit("0");
        engine.cos();
        assertEquals("1", engine.getDisplay());

        engine.setAngleMode(CalculatorEngine.AngleMode.GRAD);
        engine.inputDigit("1");
        engine.inputDigit("0");
        engine.inputDigit("0");
        engine.sin();
        assertEquals("1", engine.getDisplay());
    }

    @Test
    public void scientificUnaryFunctions() {
        CalculatorEngine engine = new CalculatorEngine();
        engine.inputDigit("9");
        engine.sqrt();
        assertEquals("3", engine.getDisplay());

        engine.inputDigit("4");
        engine.square();
        assertEquals("16", engine.getDisplay());

        engine.inputDigit("5");
        engine.factorial();
        assertEquals("120", engine.getDisplay());

        engine.inputDigit("1");
        engine.inputDigit("0");
        engine.inputDigit("0");
        engine.log();
        assertEquals("2", engine.getDisplay());
    }

    @Test
    public void powerAndErrorGuards() {
        assertEquals("8", type("2^3").getDisplay());
        CalculatorEngine engine = new CalculatorEngine();
        engine.inputDigit("9");
        engine.toggleSign();
        engine.sqrt();
        assertTrue(engine.isError());
    }

    @Test
    public void shortDecimalsAvoidOverflow() {
        CalculatorEngine engine = type("1/3");
        assertEquals("0.333333", engine.getDisplay());
        assertTrue(engine.getDisplay().length() <= 11);

        CalculatorEngine repeating = type("2/3");
        assertEquals("0.666667", repeating.getDisplay());
    }

    @Test
    public void hugeNumbersUseSuperscriptScientificNotation() {
        CalculatorEngine engine = type("1200000*10000000");
        assertEquals("1.2\u00D710\u00B9\u00B3", engine.getDisplay());

        CalculatorEngine bigger = type("9999999999*100000");
        assertTrue(bigger.getDisplay().contains("\u00D710"));
        assertTrue(bigger.getDisplay().length() <= 12);

        CalculatorEngine tiny = type("1/10000000");
        assertEquals("1\u00D710\u207B\u2077", tiny.getDisplay());
    }

    @Test
    public void repeatedEqualsOnLargeResultIsIdempotent() {
        CalculatorEngine engine = type("11111111111111");
        engine.equals();
        String first = engine.getDisplay();
        assertEquals("1.1111\u00D710\u00B9\u00B3", first);
        int historySize = engine.getHistory().size();

        engine.equals();
        assertEquals(first, engine.getDisplay());
        assertFalse(engine.isError());
        assertEquals(historySize, engine.getHistory().size());

        engine.equals();
        assertEquals(first, engine.getDisplay());
        assertFalse(engine.isError());
    }

    @Test
    public void continueAfterLargeResultKeepsParsableValue() {
        CalculatorEngine engine = type("11111111111111");
        engine.equals();
        engine.setOperator(CalculatorEngine.OP_ADD);
        engine.inputDigit("1");
        assertFalse(engine.isError());
        engine.equals();
        assertFalse(engine.isError());
        assertEquals("1.1111\u00D710\u00B9\u00B3", engine.getDisplay());

        // Unary function after a large confirmed result must not error.
        engine.sqrt();
        assertFalse(engine.isError());
    }

    @Test
    public void lnOfEIsExactlyOne() {
        CalculatorEngine engine = new CalculatorEngine();
        engine.inputConstant(CalculatorEngine.CONST_E);
        engine.ln();
        assertEquals("1", engine.getDisplay());
        assertFalse(engine.isError());
    }

    @Test
    public void trigOfPiInRadiansIsExact() {
        CalculatorEngine engine = new CalculatorEngine();
        engine.setAngleMode(CalculatorEngine.AngleMode.RAD);

        engine.inputConstant(CalculatorEngine.CONST_PI);
        engine.sin();
        assertEquals("0", engine.getDisplay());

        engine.inputConstant(CalculatorEngine.CONST_PI);
        engine.cos();
        assertEquals("-1", engine.getDisplay());

        engine.inputConstant(CalculatorEngine.CONST_PI);
        engine.tan();
        assertEquals("0", engine.getDisplay());

        engine.inputConstant(CalculatorEngine.CONST_PI);
        engine.setOperator(CalculatorEngine.OP_DIV);
        engine.inputDigit("2");
        engine.sin();
        assertEquals("1", engine.getDisplay());

        engine.inputConstant(CalculatorEngine.CONST_PI);
        engine.setOperator(CalculatorEngine.OP_DIV);
        engine.inputDigit("2");
        engine.cos();
        assertEquals("0", engine.getDisplay());

        engine.inputDigit("2");
        engine.setOperator(CalculatorEngine.OP_MUL);
        engine.inputConstant(CalculatorEngine.CONST_PI);
        engine.sin();
        assertEquals("0", engine.getDisplay());

        engine.inputConstant(CalculatorEngine.CONST_PI);
        engine.setOperator(CalculatorEngine.OP_DIV);
        engine.inputDigit("6");
        engine.sin();
        assertEquals("0.5", engine.getDisplay());
    }

    @Test
    public void constantsInExpressions() {
        CalculatorEngine engine = new CalculatorEngine();
        engine.setAngleMode(CalculatorEngine.AngleMode.RAD);
        engine.inputConstant(CalculatorEngine.CONST_PI);
        engine.setOperator(CalculatorEngine.OP_MUL);
        engine.inputDigit("2");
        engine.equals();
        assertEquals("6.283185", engine.getDisplay());

        engine.inputConstant(CalculatorEngine.CONST_E);
        engine.setOperator(CalculatorEngine.OP_ADD);
        engine.inputDigit("1");
        assertFalse(engine.isError());
    }

    @Test
    public void stateSnapshotPreservesCalculation() {
        CalculatorEngine engine = type("12+3*4");
        CalculatorEngine.State state = engine.getState();
        CalculatorEngine restored = new CalculatorEngine();
        restored.setState(state);
        assertEquals(engine.getDisplay(), restored.getDisplay());
        assertEquals(engine.getExpression(), restored.getExpression());
        restored.equals();
        assertEquals("24", restored.getDisplay());
    }

    @Test
    public void expressionRowShowsFormulaOnlyAfterEquals() {
        CalculatorEngine engine = type("555+666");
        engine.equals();
        assertEquals("1221", engine.getDisplay());
        // The result row already shows the value; the expression row must
        // not repeat it after the equals sign.
        assertEquals("555 + 666", engine.getExpression());
        assertFalse(engine.getExpression().contains("="));
    }

    @Test
    public void historyEntryRestoresCalculation() {
        CalculatorEngine engine = type("555+666");
        engine.equals();
        String entry = engine.getHistory().get(engine.getHistory().size() - 1);
        assertEquals("555 + 666 = 1221", entry);

        CalculatorEngine restored = new CalculatorEngine();
        assertTrue(restored.restoreFromHistory(entry));
        assertEquals("1221", restored.getDisplay());
        assertEquals("555 + 666", restored.getExpression());
        assertTrue(restored.isConfirmed());
        // The restored state keeps the result as a parsable operand.
        restored.setOperator(CalculatorEngine.OP_ADD);
        restored.inputDigit("1");
        restored.equals();
        assertEquals("1222", restored.getDisplay());
    }

    @Test
    public void restoreFromHistoryRejectsMalformedEntries() {
        CalculatorEngine restored = new CalculatorEngine();
        assertFalse(restored.restoreFromHistory(null));
        assertFalse(restored.restoreFromHistory("no result here"));
        assertFalse(restored.restoreFromHistory("broken = abc"));
    }

    @Test
    public void restoreFromHistoryHandlesScientificNotation() {
        // Large results are stored with "×10" and superscript exponent digits.
        CalculatorEngine engine = new CalculatorEngine();
        for (char c : "57504249".toCharArray()) {
            engine.inputDigit(String.valueOf(c));
        }
        engine.setOperator(CalculatorEngine.OP_MUL);
        for (char c : "99999".toCharArray()) {
            engine.inputDigit(String.valueOf(c));
        }
        engine.equals();
        String entry = engine.getHistory().get(engine.getHistory().size() - 1);
        // Sanity: the stored entry really uses the ×10 superscript form.
        assertTrue(entry, entry.contains("\u00D710"));

        CalculatorEngine restored = new CalculatorEngine();
        assertTrue(restored.restoreFromHistory(entry));
        assertTrue(restored.isConfirmed());
        // The restored value must round-trip to the same display text.
        assertEquals(engine.getDisplay(), restored.getDisplay());
        // The restored result stays a parsable operand: multiplying by 1 and
        // confirming reproduces the same scientific-notation display value.
        restored.setOperator(CalculatorEngine.OP_MUL);
        restored.inputDigit("1");
        restored.equals();
        assertEquals(engine.getDisplay(), restored.getDisplay());
    }

    @Test
    public void restoreFromHistoryHandlesPlainDigitExponent() {
        // MetroText.style() renders exponents as plain digits with spans, so
        // the adapter's display text is "5.7504×1012" (no superscripts). The
        // decoder must accept that form too.
        CalculatorEngine restored = new CalculatorEngine();
        assertTrue(restored.restoreFromHistory("57504249 \u00D7 99999 = 5.7504\u00D71012"));
        assertTrue(restored.isConfirmed());
        // Reformatting the restored value yields the canonical scientific form.
        assertEquals("5.7504\u00D710\u00B9\u00B2", restored.getDisplay());
    }

    @Test
    public void restoreFromHistoryHandlesNegativeExponent() {
        // Very small results also use scientific notation (negative exponent).
        CalculatorEngine engine = new CalculatorEngine();
        engine.inputDigit("1");
        engine.setOperator(CalculatorEngine.OP_DIV);
        for (char c : "10000000".toCharArray()) {
            engine.inputDigit(String.valueOf(c));
        }
        engine.equals();
        String entry = engine.getHistory().get(engine.getHistory().size() - 1);
        assertTrue(entry, entry.contains("\u00D710"));

        CalculatorEngine restored = new CalculatorEngine();
        assertTrue(restored.restoreFromHistory(entry));
        assertTrue(restored.isConfirmed());
        assertEquals(engine.getDisplay(), restored.getDisplay());
    }
}
