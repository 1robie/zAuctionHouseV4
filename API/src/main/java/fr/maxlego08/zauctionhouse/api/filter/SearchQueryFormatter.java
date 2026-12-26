package fr.maxlego08.zauctionhouse.api.filter;

import fr.maxlego08.zauctionhouse.api.configuration.records.SearchFilterConfiguration;

import java.util.function.Function;

/**
 * Formats a raw search query into a human-readable string, for example
 * {@code "name == Sandaly"} becomes {@code "Name exact: Sandaly"}.
 */
public final class SearchQueryFormatter {

    /**
     * Default display pattern used by {@link #format(String, SearchFilterConfiguration)}.
     */
    public static final String DEFAULT_PATTERN = "%field% %mode%: %value%";

    /**
     * Value returned by {@link #format(String, SearchFilterConfiguration)} when no search is active.
     */
    public static final String DEFAULT_NONE = "None";

    private SearchQueryFormatter() {
    }

    /**
     * Formats a raw query using the English default labels.
     *
     * @param raw    the raw query string
     * @param config the search filter configuration containing operator mappings
     * @return the formatted query, or {@code "None"} if the query has no value
     */
    public static String format(String raw, SearchFilterConfiguration config) {
        String formatted = format(raw, config, DEFAULT_PATTERN, SearchQueryFormatter::defaultFieldLabel, SearchQueryFormatter::defaultModeLabel);
        return formatted == null ? DEFAULT_NONE : formatted;
    }

    /**
     * Formats a raw query with custom labels.
     * <p>
     * A query without field is displayed as {@link SearchField#ALL}, and a query without
     * filter type as {@link SearchFilterType#CONTAINS_IGNORE_CASE}.
     *
     * @param raw        the raw query string
     * @param config     the search filter configuration containing operator mappings
     * @param pattern    the display pattern, supporting {@code %field%}, {@code %mode%} and {@code %value%}
     * @param fieldLabel provides the label of a search field
     * @param modeLabel  provides the label of a filter type
     * @return the formatted query, or null if the query has no value (the caller then displays its own none value)
     */
    public static String format(String raw, SearchFilterConfiguration config, String pattern,
                                Function<SearchField, String> fieldLabel, Function<SearchFilterType, String> modeLabel) {
        SearchQuery query = SearchQuery.parse(raw, config);
        String value = query.value() == null ? "" : query.value().trim();
        if (value.isEmpty()) return null;

        SearchField field = query.field() == null ? SearchField.ALL : query.field();
        SearchFilterType type = query.type() == null ? SearchFilterType.CONTAINS_IGNORE_CASE : query.type();

        return pattern.replace("%field%", String.valueOf(fieldLabel.apply(field)))
                .replace("%mode%", String.valueOf(modeLabel.apply(type)))
                .replace("%value%", value);
    }

    /**
     * Returns the default English label of a search field.
     *
     * @param field the search field
     * @return the label, for example {@code "Everything"} or {@code "Name"}
     */
    public static String defaultFieldLabel(SearchField field) {
        if (field == SearchField.ALL) return "Everything";
        String key = field.getKey();
        return Character.toUpperCase(key.charAt(0)) + key.substring(1);
    }

    /**
     * Returns the default English label of a filter type.
     *
     * @param type the filter type
     * @return {@code "exact"} for equality types, {@code "contains"} otherwise
     */
    public static String defaultModeLabel(SearchFilterType type) {
        return switch (type) {
            case EQUALS, EQUALS_IGNORE_CASE -> "exact";
            case CONTAINS, CONTAINS_IGNORE_CASE -> "contains";
        };
    }
}
