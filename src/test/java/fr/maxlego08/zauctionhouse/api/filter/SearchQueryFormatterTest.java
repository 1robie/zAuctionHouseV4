package fr.maxlego08.zauctionhouse.api.filter;

import fr.maxlego08.zauctionhouse.api.configuration.records.SearchFilterConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Tests de {@link SearchQueryFormatter} : libelles anglais par defaut et libelles personnalises.
 */
class SearchQueryFormatterTest {

    private static SearchFilterConfiguration defaults() {
        Map<SearchFilterType, String> operators = new EnumMap<>(SearchFilterType.class);
        for (SearchFilterType type : SearchFilterType.values()) operators.put(type, type.getDefaultOperator());
        return new SearchFilterConfiguration(operators);
    }

    @Test
    @DisplayName("une recherche simple s'affiche comme 'Everything contains'")
    void format_plainQuery() {
        assertEquals("Everything contains: diamond", SearchQueryFormatter.format("diamond", defaults()));
    }

    @Test
    @DisplayName("chaque champ et chaque mode ont leur libelle par defaut")
    void format_filteredQueries() {
        assertEquals("Name exact: Sandaly", SearchQueryFormatter.format("name == Sandaly", defaults()));
        assertEquals("Name exact: Sandaly", SearchQueryFormatter.format("name = Sandaly", defaults()));
        assertEquals("Lore contains: Sharpness", SearchQueryFormatter.format("lore ~ Sharpness", defaults()));
        assertEquals("Material contains: sword", SearchQueryFormatter.format("material ~= sword", defaults()));
        assertEquals("Seller exact: Notch", SearchQueryFormatter.format("seller == Notch", defaults()));
        assertEquals("Everything contains: sandaly", SearchQueryFormatter.format("all ~= sandaly", defaults()));
    }

    @Test
    @DisplayName("une requete vide ou sans valeur donne 'None' avec la surcharge par defaut")
    void format_blank_isNone() {
        assertEquals("None", SearchQueryFormatter.format(null, defaults()));
        assertEquals("None", SearchQueryFormatter.format("", defaults()));
        assertEquals("None", SearchQueryFormatter.format("   ", defaults()));
        assertEquals("None", SearchQueryFormatter.format("name ~", defaults()));
    }

    @Test
    @DisplayName("libelles personnalises : le motif et les fonctions sont utilises, null si vide")
    void format_customLabels() {
        String formatted = SearchQueryFormatter.format("seller = Notch", defaults(), "[%mode%] %field% -> %value%",
                field -> field == SearchField.SELLER ? "Vendeur" : "?", type -> type == SearchFilterType.EQUALS ? "exact" : "?");
        assertEquals("[exact] Vendeur -> Notch", formatted);

        assertNull(SearchQueryFormatter.format("", defaults(), "%value%", field -> "", type -> ""));
    }
}
