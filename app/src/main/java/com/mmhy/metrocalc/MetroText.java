package com.mmhy.metrocalc;

import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.RelativeSizeSpan;
import android.text.style.SuperscriptSpan;

/**
 * Renders scientific-notation exponents using real SuperscriptSpan + RelativeSizeSpan
 * over normal digits instead of Unicode superscript glyphs. Unicode superscripts come
 * from mixed font blocks (e.g. U+00B9 vs U+2076) whose metrics differ in condensed
 * typefaces, which caused the exponent digits to misalign for certain values.
 */
final class MetroText {

    private static final char[] SUPERSCRIPT_DIGITS = {
            '\u2070', '\u00B9', '\u00B2', '\u00B3', '\u2074',
            '\u2075', '\u2076', '\u2077', '\u2078', '\u2079'
    };
    private static final char SUPERSCRIPT_MINUS = '\u207B';
    private static final float EXPONENT_SCALE = 0.62f;

    private MetroText() {
    }

    static CharSequence style(CharSequence source) {
        String s = source == null ? "" : source.toString();
        boolean found = false;
        for (int i = 0; i < s.length(); i++) {
            if (normalOf(s.charAt(i)) != 0) {
                found = true;
                break;
            }
        }
        if (!found) {
            return s;
        }

        SpannableStringBuilder sb = new SpannableStringBuilder();
        int i = 0;
        while (i < s.length()) {
            char normal = normalOf(s.charAt(i));
            if (normal != 0) {
                int start = sb.length();
                while (i < s.length()) {
                    char n = normalOf(s.charAt(i));
                    if (n == 0) {
                        break;
                    }
                    sb.append(n);
                    i++;
                }
                sb.setSpan(new SuperscriptSpan(), start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                sb.setSpan(new RelativeSizeSpan(EXPONENT_SCALE), start, sb.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else {
                sb.append(s.charAt(i));
                i++;
            }
        }
        return sb;
    }

    /** Returns the ASCII digit (or '-') for a superscript char, else 0. */
    private static char normalOf(char c) {
        if (c == SUPERSCRIPT_MINUS) {
            return '-';
        }
        for (int d = 0; d < SUPERSCRIPT_DIGITS.length; d++) {
            if (SUPERSCRIPT_DIGITS[d] == c) {
                return (char) ('0' + d);
            }
        }
        return 0;
    }
}
