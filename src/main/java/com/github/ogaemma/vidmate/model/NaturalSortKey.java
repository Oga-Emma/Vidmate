package com.github.ogaemma.vidmate.model;

/**
 * Turns a name into a key whose plain text order is the order people expect: ignoring case, and with
 * "Episode 2" before "Episode 10". Making the key once per file keeps sorting long lists fast.
 */
final class NaturalSortKey {

    private NaturalSortKey() {
    }

    /**
     * Folds the case and writes each number as a zero, its number of digits (as one character) and its digits
     * without leading zeros. So numbers still sort among other characters as digits do, but a number with
     * more digits comes after one with fewer.
     */
    static String of(String name) {
        var key = new StringBuilder(name.length() + 8);
        int i = 0;
        while (i < name.length()) {
            if (!isDigit(name.charAt(i))) {
                key.append(foldCase(name.charAt(i++)));
                continue;
            }
            int end = i;
            while (end < name.length() && isDigit(name.charAt(end))) end++;
            while (i < end && name.charAt(i) == '0') i++;
            key.append('0').append((char) (end - i)).append(name, i, end);
            i = end;
        }
        return key.toString();
    }

    private static boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }

    /** The same folding as String.CASE_INSENSITIVE_ORDER. */
    private static char foldCase(char c) {
        return Character.toLowerCase(Character.toUpperCase(c));
    }
}
