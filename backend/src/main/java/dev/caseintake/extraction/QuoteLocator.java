package dev.caseintake.extraction;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds a quote in a document and returns its position. The language model supplies only the quote text;
 * positions are always computed here, because models count characters badly.
 * <p>
 * Matching ignores case, runs of whitespace, the dash variants and the curly apostrophe, the same
 * normalisation the checker applies. Offsets are Unicode code points, as the schema requires.
 */
public final class QuoteLocator {

    private static final Pattern PAGE_MARKER = Pattern.compile("Page\\s+(\\d+)\\s+of\\s+\\d+", Pattern.CASE_INSENSITIVE);
    /** The checker rejects quotes shorter than this. */
    public static final int MIN_QUOTE_LENGTH = 3;

    private final String text;
    private final int[] codePoints;
    /** Normalised text, one char per kept code point. */
    private final String normalised;
    /** For each UTF-16 char of {@link #normalised}, the code point index it came from in the original text. */
    private final int[] origin;
    private final List<int[]> pageMarkers;

    public QuoteLocator(String text) {
        this.text = text;
        this.codePoints = text.codePoints().toArray();
        StringBuilder sb = new StringBuilder(codePoints.length);
        // One entry per UTF-16 char of the normalised text (a supplementary code point takes two).
        int[] map = new int[codePoints.length * 2];
        int n = 0;
        boolean lastWasSpace = true;
        for (int i = 0; i < codePoints.length; i++) {
            int cp = fold(codePoints[i]);
            if (Character.isWhitespace(cp)) {
                if (lastWasSpace) {
                    continue;
                }
                cp = ' ';
                lastWasSpace = true;
            } else {
                lastWasSpace = false;
            }
            sb.appendCodePoint(cp);
            for (int k = 0; k < Character.charCount(cp); k++) {
                map[n++] = i;
            }
        }
        this.normalised = sb.toString();
        this.origin = Arrays.copyOf(map, n);
        this.pageMarkers = findPageMarkers(text);
    }

    public record Span(String quote, int start, int end, Integer page) {
    }

    /** The first place the quote occurs, or empty when it does not occur or is too short to be evidence. */
    public Optional<Span> locate(String quote) {
        if (quote == null) {
            return Optional.empty();
        }
        String needle = normalise(quote);
        if (needle.length() < MIN_QUOTE_LENGTH) {
            return Optional.empty();
        }
        int at = normalised.indexOf(needle);
        if (at < 0) {
            return Optional.empty();
        }
        int start = origin[at];
        int end = origin[at + needle.length() - 1] + 1;
        String exact = new String(codePoints, start, end - start);
        return Optional.of(new Span(exact, start, end, pageAt(start)));
    }

    public String text() {
        return text;
    }

    public int length() {
        return codePoints.length;
    }

    public static String normalise(String s) {
        StringBuilder sb = new StringBuilder();
        boolean lastWasSpace = true;
        for (int cp : s.codePoints().toArray()) {
            int c = fold(cp);
            if (Character.isWhitespace(c)) {
                if (!lastWasSpace) {
                    sb.append(' ');
                }
                lastWasSpace = true;
            } else {
                sb.appendCodePoint(c);
                lastWasSpace = false;
            }
        }
        String out = sb.toString().strip();
        while (out.endsWith(".")) {
            out = out.substring(0, out.length() - 1).strip();
        }
        return out;
    }

    /** Case folding plus the character equivalences the checker uses. Always one code point in, one out. */
    private static int fold(int cp) {
        return switch (cp) {
            case '–', '—' -> '-';
            case '’' -> '\'';
            default -> Character.toLowerCase(cp);
        };
    }

    private Integer pageAt(int codePointOffset) {
        if (pageMarkers.isEmpty()) {
            return null;
        }
        int page = pageMarkers.get(0)[1];
        for (int[] marker : pageMarkers) {
            if (marker[0] <= codePointOffset) {
                page = marker[1];
            }
        }
        return page;
    }

    private static List<int[]> findPageMarkers(String text) {
        List<int[]> markers = new ArrayList<>();
        Matcher m = PAGE_MARKER.matcher(text);
        while (m.find()) {
            int cpOffset = text.codePointCount(0, m.start());
            markers.add(new int[]{cpOffset, Integer.parseInt(m.group(1))});
        }
        return markers;
    }
}
