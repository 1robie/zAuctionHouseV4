package fr.maxlego08.zauctionhouse.api.filter;

/**
 * Compares a field value against a search value according to a {@link SearchFilterType}.
 * <p>
 * Case-sensitive types ({@link SearchFilterType#CONTAINS} and {@link SearchFilterType#EQUALS}) compare
 * the raw strings. Case-insensitive types compare both sides after {@link SearchTextNormalizer#normalize},
 * so small caps and compatibility characters match their ASCII equivalent.
 */
public final class SearchTextMatcher {

    private SearchTextMatcher() {
    }

    /**
     * Checks whether a field value matches a query value.
     *
     * @param fieldValue the value of the item field, may be null
     * @param type       the filter type to apply
     * @param queryValue the value typed by the player
     * @return true if the field value matches, false otherwise (or if any argument is null)
     */
    public static boolean matches(String fieldValue, SearchFilterType type, String queryValue) {
        if (fieldValue == null || type == null || queryValue == null) return false;

        return switch (type) {
            case CONTAINS -> fieldValue.contains(queryValue);
            case EQUALS -> fieldValue.equals(queryValue);
            case CONTAINS_IGNORE_CASE -> SearchTextNormalizer.normalize(fieldValue).contains(SearchTextNormalizer.normalize(queryValue));
            case EQUALS_IGNORE_CASE -> SearchTextNormalizer.normalize(fieldValue).equals(SearchTextNormalizer.normalize(queryValue));
        };
    }
}
