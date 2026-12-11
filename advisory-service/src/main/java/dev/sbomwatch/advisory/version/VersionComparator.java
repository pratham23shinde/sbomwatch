package dev.sbomwatch.advisory.version;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Orders versions across ecosystems with one rule set: a version is split into numeric and
 * qualifier parts, numbers compare by value, and a pre-release qualifier sorts before the
 * release. It is the Maven ordering, which is close enough to semver and PEP 440 for matching
 * advisory ranges. Build metadata after '+' is ignored.
 */
public final class VersionComparator {

    private static final int RELEASE_RANK = 6;
    private static final Map<String, Integer> QUALIFIER_RANK = Map.ofEntries(
            Map.entry("dev", 0),
            Map.entry("alpha", 1), Map.entry("a", 1),
            Map.entry("beta", 2), Map.entry("b", 2),
            Map.entry("milestone", 3), Map.entry("m", 3),
            Map.entry("rc", 4), Map.entry("cr", 4),
            Map.entry("snapshot", 5),
            Map.entry("", RELEASE_RANK), Map.entry("ga", RELEASE_RANK),
            Map.entry("final", RELEASE_RANK), Map.entry("release", RELEASE_RANK),
            Map.entry("sp", 7));

    private VersionComparator() {
    }

    public static int compare(String left, String right) {
        List<Token> a = tokenize(left);
        List<Token> b = tokenize(right);
        int size = Math.max(a.size(), b.size());
        for (int i = 0; i < size; i++) {
            Token x = i < a.size() ? a.get(i) : padFor(b.get(i));
            Token y = i < b.size() ? b.get(i) : padFor(a.get(i));
            int c = x.compareTo(y);
            if (c != 0) {
                return c;
            }
        }
        return 0;
    }

    /** A missing number counts as 0 and a missing qualifier as the release. */
    private static Token padFor(Token other) {
        return other.numeric() ? new Token(true, "0") : new Token(false, "");
    }

    static List<Token> tokenize(String version) {
        String v = version.trim();
        if (v.startsWith("v") || v.startsWith("V")) {
            v = v.substring(1);
        }
        int plus = v.indexOf('+');
        if (plus >= 0) {
            v = v.substring(0, plus);
        }
        List<Token> tokens = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        Boolean currentIsDigit = null;
        for (int i = 0; i <= v.length(); i++) {
            char ch = i < v.length() ? v.charAt(i) : '.';
            if (ch == '.' || ch == '-' || ch == '_' || ch == '~') {
                flush(tokens, current, currentIsDigit);
                current.setLength(0);
                currentIsDigit = null;
                continue;
            }
            boolean digit = Character.isDigit(ch);
            if (currentIsDigit != null && currentIsDigit != digit) {
                flush(tokens, current, currentIsDigit);
                current.setLength(0);
            }
            current.append(Character.toLowerCase(ch));
            currentIsDigit = digit;
        }
        return tokens;
    }

    private static void flush(List<Token> tokens, StringBuilder current, Boolean digit) {
        if (current.isEmpty() && digit == null) {
            return;
        }
        if (Boolean.TRUE.equals(digit)) {
            tokens.add(new Token(true, current.toString()));
        } else {
            tokens.add(new Token(false, current.toString()));
        }
    }

    record Token(boolean numeric, String text) implements Comparable<Token> {

        private static final int RELEASE_RANK = 6;

        @Override
        public int compareTo(Token other) {
            if (numeric && other.numeric) {
                return compareNumbers(text, other.text);
            }
            if (numeric) {
                return 1;
            }
            if (other.numeric) {
                return -1;
            }
            int rank = rank(text);
            int otherRank = rank(other.text);
            if (rank == RELEASE_RANK && otherRank == RELEASE_RANK) {
                return 0; // "final", "ga" and "release" all mean the release itself
            }
            if (rank != otherRank) {
                return Integer.compare(rank, otherRank);
            }
            return text.compareTo(other.text);
        }

        private static int rank(String qualifier) {
            return QUALIFIER_RANK.getOrDefault(qualifier.toLowerCase(Locale.ROOT), 5);
        }

        private static int compareNumbers(String a, String b) {
            String x = stripZeros(a);
            String y = stripZeros(b);
            if (x.length() != y.length()) {
                return Integer.compare(x.length(), y.length());
            }
            return x.compareTo(y);
        }

        private static String stripZeros(String digits) {
            int i = 0;
            while (i < digits.length() - 1 && digits.charAt(i) == '0') {
                i++;
            }
            return digits.substring(i);
        }
    }
}
