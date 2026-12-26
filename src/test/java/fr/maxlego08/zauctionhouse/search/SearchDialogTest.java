package fr.maxlego08.zauctionhouse.search;

import fr.maxlego08.zauctionhouse.api.configuration.records.SearchFilterConfiguration;
import fr.maxlego08.zauctionhouse.api.filter.SearchFilterType;
import fr.maxlego08.zauctionhouse.testutil.TestResources;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Seules la migration de configuration ({@code prepareConfiguration}), la construction de la requete
 * ({@code buildQuery}) et l'etat initial ({@code initialState}) sont pures : le reste de la classe
 * exige le DialogManager de zMenu et l'API Dialog de Paper, indisponibles sans serveur.
 */
class SearchDialogTest {

    private static SearchFilterConfiguration defaults() {
        Map<SearchFilterType, String> operators = new EnumMap<>(SearchFilterType.class);
        for (SearchFilterType type : SearchFilterType.values()) operators.put(type, type.getDefaultOperator());
        return new SearchFilterConfiguration(operators);
    }

    @Test
    @DisplayName("buildQuery : texte vide ou blanc -> requete vide (efface la recherche)")
    void buildQuery_blank_isEmpty() {
        assertEquals("", SearchDialog.buildQuery(null, "name", "exact", defaults()));
        assertEquals("", SearchDialog.buildQuery("   ", "name", "exact", defaults()));
    }

    @Test
    @DisplayName("buildQuery : champ + mode du dialogue -> operateur insensible a la casse configure")
    void buildQuery_fromSelectors() {
        assertEquals("all ~= sandaly", SearchDialog.buildQuery("  sandaly ", "all", "contains", defaults()));
        assertEquals("name == Epic Sword", SearchDialog.buildQuery("Epic Sword", "name", "exact", defaults()));
        assertEquals("seller == Notch", SearchDialog.buildQuery("Notch", "seller", "exact", defaults()));
        assertEquals("lore ~= sharp", SearchDialog.buildQuery("sharp", "lore", "contains", defaults()));
    }

    @Test
    @DisplayName("buildQuery : champ inconnu ou absent -> all, mode inconnu -> contains")
    void buildQuery_unknownIds_fallBack() {
        assertEquals("all ~= x", SearchDialog.buildQuery("x", "price", "contains", defaults()));
        assertEquals("all ~= x", SearchDialog.buildQuery("x", null, null, defaults()));
    }

    @Test
    @DisplayName("buildQuery : une syntaxe avancee saisie dans le texte est conservee telle quelle")
    void buildQuery_advancedSyntax_kept() {
        assertEquals("seller = Notch", SearchDialog.buildQuery("seller = Notch", "name", "contains", defaults()));
    }

    @Test
    @DisplayName("buildQuery : utilise les operateurs configures")
    void buildQuery_usesConfiguredOperators() {
        Map<SearchFilterType, String> operators = new EnumMap<>(SearchFilterType.class);
        operators.put(SearchFilterType.CONTAINS, "like");
        operators.put(SearchFilterType.EQUALS, "is");
        operators.put(SearchFilterType.CONTAINS_IGNORE_CASE, "ilike");
        operators.put(SearchFilterType.EQUALS_IGNORE_CASE, "iis");
        SearchFilterConfiguration configuration = new SearchFilterConfiguration(operators);

        assertEquals("name iis Sword", SearchDialog.buildQuery("Sword", "name", "exact", configuration));
        assertEquals("material ilike sword", SearchDialog.buildQuery("sword", "material", "contains", configuration));
    }

    @Test
    @DisplayName("initialState : recherche simple -> all / contains, recherche ciblee -> champ et mode deduits")
    void initialState_fromCurrentQuery() {
        SearchDialog.InitialState empty = SearchDialog.initialState("", defaults());
        assertEquals("", empty.value());
        assertEquals("all", empty.fieldKey());
        assertEquals("contains", empty.modeKey());

        SearchDialog.InitialState plain = SearchDialog.initialState("diamond", defaults());
        assertEquals("diamond", plain.value());
        assertEquals("all", plain.fieldKey());
        assertEquals("contains", plain.modeKey());

        SearchDialog.InitialState seller = SearchDialog.initialState("seller = Notch", defaults());
        assertEquals("Notch", seller.value());
        assertEquals("seller", seller.fieldKey());
        assertEquals("exact", seller.modeKey());

        SearchDialog.InitialState name = SearchDialog.initialState("name == sandaly", defaults());
        assertEquals("name", name.fieldKey());
        assertEquals("exact", name.modeKey());

        SearchDialog.InitialState lore = SearchDialog.initialState("lore ~ Sharp", defaults());
        assertEquals("lore", lore.fieldKey());
        assertEquals("contains", lore.modeKey());
    }

    @Test
    @DisplayName("sans section multi-actions : les trois actions sont creees depuis les labels et la config est marquee modifiee")
    void missingMultiActions_createdFromLabels() {
        YamlConfiguration configuration = TestResources.yamlOf("""
                search-label: "<aqua>Chercher"
                clear-label: "<yellow>Effacer"
                cancel-label: "<red>Annuler"
                """);

        boolean changed = SearchDialog.prepareConfiguration(configuration);

        assertTrue(changed);
        assertEquals("<aqua>Chercher", configuration.getString("multi-actions.search.label"));
        assertEquals("<yellow>Effacer", configuration.getString("multi-actions.clear.label"));
        assertEquals("<red>Annuler", configuration.getString("multi-actions.cancel.label"));
    }

    @Test
    @DisplayName("sans labels ni multi-actions : valeurs par defaut Search / Clear / Cancel")
    void missingEverything_defaults() {
        YamlConfiguration configuration = new YamlConfiguration();

        assertTrue(SearchDialog.prepareConfiguration(configuration));
        assertEquals("<aqua>Search", configuration.getString("multi-actions.search.label"));
        assertEquals("<yellow>Clear", configuration.getString("multi-actions.clear.label"));
        assertEquals("<red>Cancel", configuration.getString("multi-actions.cancel.label"));
    }

    @Test
    @DisplayName("section multi-actions vide (sans cle) : traitee comme absente")
    void emptyMultiActions_treatedAsMissing() {
        YamlConfiguration configuration = new YamlConfiguration();
        configuration.createSection("multi-actions");

        assertTrue(SearchDialog.prepareConfiguration(configuration));
        assertEquals("<aqua>Search", configuration.getString("multi-actions.search.label"));
    }

    @Test
    @DisplayName("section multi-actions deja presente : rien n'est touche, pas de modification")
    void existingMultiActions_untouched() {
        YamlConfiguration configuration = TestResources.yamlOf("""
                search-label: "<aqua>Chercher"
                multi-actions:
                  go:
                    label: "Go"
                """);

        assertFalse(SearchDialog.prepareConfiguration(configuration));
        assertEquals("Go", configuration.getString("multi-actions.go.label"));
        assertNull(configuration.getString("multi-actions.search.label"));
    }

    @Test
    @DisplayName("after_action (ancien nom) est copie vers after-action")
    void legacyAfterAction_migrated() {
        YamlConfiguration configuration = TestResources.yamlOf("""
                multi-actions:
                  search:
                    label: "s"
                after_action: CLOSE
                """);

        assertTrue(SearchDialog.prepareConfiguration(configuration));
        assertEquals("CLOSE", configuration.getString("after-action"));
        // l'ancienne cle n'est pas supprimee
        assertEquals("CLOSE", configuration.getString("after_action"));
    }

    @Test
    @DisplayName("after-action deja present : after_action n'ecrase pas la nouvelle cle")
    void afterAction_notOverwritten() {
        YamlConfiguration configuration = TestResources.yamlOf("""
                multi-actions:
                  search:
                    label: "s"
                after-action: NONE
                after_action: CLOSE
                """);

        assertFalse(SearchDialog.prepareConfiguration(configuration));
        assertEquals("NONE", configuration.getString("after-action"));
    }

    @Test
    @DisplayName("columns (ancien nom) est copie vers number-of-columns en entier")
    void legacyColumns_migrated() {
        YamlConfiguration configuration = TestResources.yamlOf("""
                multi-actions:
                  search:
                    label: "s"
                columns: 2
                """);

        assertTrue(SearchDialog.prepareConfiguration(configuration));
        assertEquals(2, configuration.getInt("number-of-columns"));
    }

    @Test
    @DisplayName("number-of-columns deja present : columns ignore")
    void columns_notOverwritten() {
        YamlConfiguration configuration = TestResources.yamlOf("""
                multi-actions:
                  search:
                    label: "s"
                number-of-columns: 3
                columns: 2
                """);

        assertFalse(SearchDialog.prepareConfiguration(configuration));
        assertEquals(3, configuration.getInt("number-of-columns"));
    }

    @Test
    @DisplayName("configuration deja moderne et complete : aucune modification")
    void modernConfiguration_unchanged() {
        YamlConfiguration configuration = TestResources.yamlOf("""
                query-label: "Search query"
                multi-actions:
                  search:
                    label: "<aqua>Search"
                  clear:
                    label: "<yellow>Clear"
                  cancel:
                    label: "<red>Cancel"
                after-action: CLOSE
                number-of-columns: 3
                """);
        String before = configuration.saveToString();

        assertFalse(SearchDialog.prepareConfiguration(configuration));
        assertEquals(before, configuration.saveToString());
    }

    @Test
    @DisplayName("les trois migrations peuvent s'appliquer en une passe")
    void allMigrations_inOnePass() {
        YamlConfiguration configuration = TestResources.yamlOf("""
                after_action: CLOSE
                columns: 1
                """);

        assertTrue(SearchDialog.prepareConfiguration(configuration));
        assertEquals("<aqua>Search", configuration.getString("multi-actions.search.label"));
        assertEquals("CLOSE", configuration.getString("after-action"));
        assertEquals(1, configuration.getInt("number-of-columns"));
    }
}
