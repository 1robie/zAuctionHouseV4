package fr.maxlego08.zauctionhouse.api.filter;

import java.text.Normalizer;

/**
 * Normalizes text before a case-insensitive search comparison.
 * <p>
 * The input is first normalized with {@link Normalizer.Form#NFKC} (which folds compatibility
 * characters such as full-width letters), then every Unicode "small caps" letter commonly used in
 * item names (for example {@code "sᴀɴᴅᴀʟʏ"}) is mapped to its ASCII equivalent, and finally each
 * code point is lower-cased. This lets {@code "sandaly"} match {@code "Sᴀɴᴅᴀʟʏ"}.
 */
public final class SearchTextNormalizer {

    private SearchTextNormalizer() {
    }

    /**
     * Normalizes the given text for search comparison.
     *
     * @param text the text to normalize, may be null
     * @return the normalized text, or an empty string if the input is null or empty
     */
    public static String normalize(String text) {
        if (text == null || text.isEmpty()) return "";

        String normalized = Normalizer.normalize(text, Normalizer.Form.NFKC);
        StringBuilder builder = new StringBuilder(normalized.length());
        normalized.codePoints().forEach(codePoint -> builder.appendCodePoint(Character.toLowerCase(mapSmallCaps(codePoint))));
        return builder.toString();
    }

    /**
     * Maps a small caps code point to its ASCII letter, or returns it unchanged.
     *
     * @param codePoint the code point to map
     * @return the ASCII letter, or the original code point
     */
    private static int mapSmallCaps(int codePoint) {
        return switch (codePoint) {
            case 0x1D00 -> 'a';
            case 0x0299 -> 'b';
            case 0x1D04 -> 'c';
            case 0x1D05 -> 'd';
            case 0x1D07 -> 'e';
            case 0xA730 -> 'f';
            case 0x0262 -> 'g';
            case 0x029C -> 'h';
            case 0x026A -> 'i';
            case 0x1D0A -> 'j';
            case 0x1D0B -> 'k';
            case 0x029F -> 'l';
            case 0x1D0D -> 'm';
            case 0x0274 -> 'n';
            case 0x1D0F -> 'o';
            case 0x1D18 -> 'p';
            case 0xA7AF -> 'q';
            case 0x0280 -> 'r';
            case 0xA731 -> 's';
            case 0x1D1B -> 't';
            case 0x1D1C -> 'u';
            case 0x1D20 -> 'v';
            case 0x1D21 -> 'w';
            case 0x028F -> 'y';
            case 0x1D22 -> 'z';
            default -> codePoint;
        };
    }
}
