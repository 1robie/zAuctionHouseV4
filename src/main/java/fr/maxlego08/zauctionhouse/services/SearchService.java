package fr.maxlego08.zauctionhouse.services;

import fr.maxlego08.zauctionhouse.api.AuctionPlugin;
import fr.maxlego08.zauctionhouse.api.category.Category;
import fr.maxlego08.zauctionhouse.api.filter.SearchField;
import fr.maxlego08.zauctionhouse.api.filter.SearchFilterType;
import fr.maxlego08.zauctionhouse.api.filter.SearchQuery;
import fr.maxlego08.zauctionhouse.api.filter.SearchTextMatcher;
import fr.maxlego08.zauctionhouse.api.filter.SearchTextNormalizer;
import fr.maxlego08.zauctionhouse.api.item.Item;
import fr.maxlego08.zauctionhouse.api.item.SortItem;
import fr.maxlego08.zauctionhouse.api.item.StorageType;
import fr.maxlego08.zauctionhouse.api.item.items.AuctionItem;
import fr.maxlego08.zauctionhouse.api.utils.IntArrayList;
import fr.maxlego08.zauctionhouse.api.utils.IntList;
import fr.maxlego08.zauctionhouse.utils.cache.SortedItemsCache;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;

public class SearchService {

    private final AuctionPlugin plugin;

    public SearchService(AuctionPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Searches through sorted items and returns IDs matching the query.
     *
     * @param sortedItemsCache the sorted items cache
     * @param query            the raw query string
     * @param sort             the current sort order
     * @param category         the current category filter (can be null)
     * @return list of matching item IDs in sorted order
     */
    public IntList search(SortedItemsCache sortedItemsCache, String query, SortItem sort, Category category) {

        SearchQuery parsedQuery = SearchQuery.parse(query, this.plugin.getConfiguration().getSearchFilter());
        if (parsedQuery.value().isEmpty()) {
            return sortedItemsCache.getSortedIds(category, sort);
        }

        IntList allIds = sortedItemsCache.getSortedIds(category, sort);
        IntList results = new IntArrayList();

        // Acces O(1) direct dans le conteneur LISTED. L'ancien code copiait TOUT le store
        // (getItems alloue une ArrayList complete) puis reconstruisait une HashMap de n
        // entrees, a chaque frappe de recherche et pour chaque joueur (C-055).
        var manager = this.plugin.getAuctionManager();
        // Normalisation (NFKC + petites capitales + minuscules) pour que "sandaly" trouve "Sᴀɴᴅᴀʟʏ"
        String normalizedValue = SearchTextNormalizer.normalize(parsedQuery.value());

        for (int id : allIds) {
            Item item = manager.getItem(StorageType.LISTED, id);
            if (item == null) continue;

            if (parsedQuery.isDefault()) {
                if (matchDefault(item, normalizedValue)) {
                    results.add(id);
                }
            } else {
                if (matchWithFilter(item, parsedQuery.field(), parsedQuery.type(), parsedQuery.value())) {
                    results.add(id);
                }
            }
        }

        return results;
    }

    /**
     * Default match: normalized substring on material name, display name, lore, and normalized equality on seller name.
     */
    private boolean matchDefault(Item item, String normalizedQuery) {
        // Material name
        if (containsNormalized(item.getTranslationKey(), normalizedQuery)) {
            return true;
        }

        // Check material type name
        if (item instanceof AuctionItem auctionItem) {
            ItemStack itemStack = auctionItem.getItemStack();
            if (itemStack != null && containsNormalized(itemStack.getType().name(), normalizedQuery)) {
                return true;
            }
        }

        // Display name
        if (containsNormalized(getDisplayName(item), normalizedQuery)) {
            return true;
        }

        // Lore
        List<String> lore = getLore(item);
        if (lore != null) {
            for (String line : lore) {
                if (containsNormalized(line, normalizedQuery)) {
                    return true;
                }
            }
        }

        // Seller name (exact, normalized)
        return item.getSellerName() != null && SearchTextNormalizer.normalize(item.getSellerName()).equals(normalizedQuery);
    }

    private boolean containsNormalized(String value, String normalizedQuery) {
        return value != null && SearchTextNormalizer.normalize(value).contains(normalizedQuery);
    }

    /**
     * Targeted match with a specific field and filter type.
     */
    private boolean matchWithFilter(Item item, SearchField field, SearchFilterType type, String value) {
        if (field == SearchField.ALL) {
            return matchAllFields(item, type, value);
        }

        String fieldValue = getFieldValue(item, field);
        if (fieldValue == null) {
            // For the LORE field, check all lines
            if (field == SearchField.LORE) {
                List<String> lore = getLore(item);
                if (lore == null) return false;
                for (String line : lore) {
                    if (matchValue(line, type, value)) return true;
                }
                return false;
            }
            return false;
        }

        return matchValue(fieldValue, type, value);
    }

    /**
     * Match on every field (display name, seller, translation key, material name, each lore line) with the requested type.
     */
    private boolean matchAllFields(Item item, SearchFilterType type, String value) {
        if (matchValue(getDisplayName(item), type, value)) return true;
        if (matchValue(item.getSellerName(), type, value)) return true;
        if (matchValue(item.getTranslationKey(), type, value)) return true;
        if (matchValue(getFieldValue(item, SearchField.MATERIAL), type, value)) return true;

        List<String> lore = getLore(item);
        if (lore != null) {
            for (String line : lore) {
                if (matchValue(line, type, value)) return true;
            }
        }
        return false;
    }

    private boolean matchValue(String fieldValue, SearchFilterType type, String queryValue) {
        return SearchTextMatcher.matches(fieldValue, type, queryValue);
    }

    private String getFieldValue(Item item, SearchField field) {
        return switch (field) {
            case NAME -> getDisplayName(item);
            case MATERIAL -> {
                if (item instanceof AuctionItem auctionItem) {
                    ItemStack itemStack = auctionItem.getItemStack();
                    yield itemStack != null ? itemStack.getType().name() : null;
                }
                yield null;
            }
            case SELLER -> item.getSellerName();
            case LORE -> null; // Handled separately (multi-line)
            case ALL -> null; // Handled separately (matchAllFields)
        };
    }

    private String getDisplayName(Item item) {
        if (item instanceof AuctionItem auctionItem) {
            ItemStack itemStack = auctionItem.getItemStack();
            if (itemStack != null && itemStack.hasItemMeta()) {
                ItemMeta meta = itemStack.getItemMeta();
                var displayName = meta.displayName();
                if (displayName != null) {
                    return PlainTextComponentSerializer.plainText().serialize(displayName);
                }
            }
        }
        return null;
    }

    private List<String> getLore(Item item) {
        if (item instanceof AuctionItem auctionItem) {
            ItemStack itemStack = auctionItem.getItemStack();
            if (itemStack != null && itemStack.hasItemMeta()) {
                ItemMeta meta = itemStack.getItemMeta();
                var lore = meta.lore();
                if (lore != null) {
                    return lore.stream().map(PlainTextComponentSerializer.plainText()::serialize).toList();
                }
            }
        }
        return null;
    }
}
