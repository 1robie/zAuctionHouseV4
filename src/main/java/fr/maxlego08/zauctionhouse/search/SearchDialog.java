package fr.maxlego08.zauctionhouse.search;

import fr.maxlego08.zauctionhouse.ZAuctionPlugin;
import fr.maxlego08.zauctionhouse.api.cache.PlayerCacheKey;
import fr.maxlego08.zauctionhouse.api.configuration.records.SearchFilterConfiguration;
import fr.maxlego08.zauctionhouse.api.filter.SearchField;
import fr.maxlego08.zauctionhouse.api.filter.SearchFilterType;
import fr.maxlego08.zauctionhouse.api.filter.SearchQuery;
import fr.maxlego08.zauctionhouse.api.filter.SearchQueryFormatter;
import fr.maxlego08.menu.api.DialogManager;
import fr.maxlego08.menu.api.MenuPlugin;
import fr.maxlego08.menu.api.button.dialogs.InputButton;
import fr.maxlego08.menu.api.context.DialogRenderContext;
import fr.maxlego08.menu.api.inventory.dialog.DialogInventory;
import fr.maxlego08.menu.api.inventory.dialog.MultiActionDialogInventory;
import fr.maxlego08.menu.api.utils.PaperMetaUpdater;
import fr.maxlego08.menu.api.utils.record.dialogs.ActionButtonRecord;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.input.SingleOptionDialogInput;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class SearchDialog {

    private static final String INPUT_KEY = "query";
    private static final String FIELD_KEY = "field";
    private static final String MODE_KEY = "mode";
    static final String MODE_CONTAINS = "contains";
    static final String MODE_EXACT = "exact";
    private static final int MAX_QUERY_LENGTH = 256;
    private final ZAuctionPlugin plugin;
    private final DialogManager dialogManager;
    private MultiActionDialogInventory inventory;
    private final Map<UUID, UUID> sessions = new ConcurrentHashMap<>();

    public SearchDialog(ZAuctionPlugin plugin) {
        this.plugin = plugin;
        this.dialogManager = plugin.getServer().getServicesManager().load(DialogManager.class);
        reload();
    }

    public void reload() {
        this.sessions.clear();
        this.inventory = null;
        if (this.dialogManager == null) return;

        File file = new File(this.plugin.getDataFolder(), "dialogs/search.yml");
        try {
            // Ajoute les cles manquantes (libelles champ/mode) aux fichiers deja installes.
            this.plugin.saveFile("dialogs/search.yml", true);
            YamlConfiguration configuration = new YamlConfiguration();
            configuration.load(file);
            if (prepareConfiguration(configuration)) configuration.save(file);
            this.dialogManager.deleteDialog(this.plugin);
            this.inventory = (MultiActionDialogInventory) this.dialogManager.loadInventory(this.plugin, file);
            MiniMessage miniMessage = MiniMessage.miniMessage();
            Component inputLabel = miniMessage.deserialize(configuration.getString("query-label", "Search query"));
            Component fieldLabel = miniMessage.deserialize(configuration.getString("field-label", "Field"));
            Component modeLabel = miniMessage.deserialize(configuration.getString("mode-label", "Match"));
            Map<String, Component> fieldLabels = new LinkedHashMap<>();
            for (SearchField field : SearchField.values()) {
                fieldLabels.put(field.getKey(), miniMessage.deserialize(configuration.getString("fields." + field.getKey(), SearchQueryFormatter.defaultFieldLabel(field))));
            }
            Map<String, Component> modeLabels = new LinkedHashMap<>();
            modeLabels.put(MODE_CONTAINS, miniMessage.deserialize(configuration.getString("modes." + MODE_CONTAINS, "Contains")));
            modeLabels.put(MODE_EXACT, miniMessage.deserialize(configuration.getString("modes." + MODE_EXACT, "Exact")));

            this.inventory.setInputButtons(List.of(new InputButton() {
                @Override
                public DialogInput build(DialogRenderContext<DialogInput, DialogInventory, PaperMetaUpdater, MenuPlugin> context) {
                    String initial = initialState(context.getPlayer()).value();
                    if (initial.length() > MAX_QUERY_LENGTH) initial = initial.substring(0, MAX_QUERY_LENGTH);
                    return DialogInput.text(INPUT_KEY, inputLabel).initial(initial).maxLength(MAX_QUERY_LENGTH).build();
                }
            }, new InputButton() {
                @Override
                public DialogInput build(DialogRenderContext<DialogInput, DialogInventory, PaperMetaUpdater, MenuPlugin> context) {
                    String selected = initialState(context.getPlayer()).fieldKey();
                    return DialogInput.singleOption(FIELD_KEY, fieldLabel, options(fieldLabels, selected)).build();
                }
            }, new InputButton() {
                @Override
                public DialogInput build(DialogRenderContext<DialogInput, DialogInventory, PaperMetaUpdater, MenuPlugin> context) {
                    String selected = initialState(context.getPlayer()).modeKey();
                    return DialogInput.singleOption(MODE_KEY, modeLabel, options(modeLabels, selected)).build();
                }
            }));
            this.inventory.getActionButtons().clear();
            this.inventory.setNumberOfColumns(3);
            this.inventory.addActionButton(button(configuration.getString("search-label", "<aqua>Search"), "search"));
            this.inventory.addActionButton(button(configuration.getString("clear-label", "<yellow>Clear"), "clear"));
            this.inventory.addActionButton(button(configuration.getString("cancel-label", "<red>Cancel"), "cancel"));
        } catch (Exception exception) {
            this.inventory = null;
            this.plugin.getLogger().log(java.util.logging.Level.WARNING, "Unable to load the search dialog; using chat input", exception);
        }
    }

    static boolean prepareConfiguration(YamlConfiguration configuration) {
        boolean changed = false;
        var actions = configuration.getConfigurationSection("multi-actions");
        if (actions == null || actions.getKeys(false).isEmpty()) {
            // Older search templates omitted the action section required by zMenu's loader.
            configuration.set("multi-actions.search.label", configuration.getString("search-label", "<aqua>Search"));
            configuration.set("multi-actions.clear.label", configuration.getString("clear-label", "<yellow>Clear"));
            configuration.set("multi-actions.cancel.label", configuration.getString("cancel-label", "<red>Cancel"));
            changed = true;
        }
        if (!configuration.contains("after-action") && configuration.contains("after_action")) {
            configuration.set("after-action", configuration.getString("after_action"));
            changed = true;
        }
        if (!configuration.contains("number-of-columns") && configuration.contains("columns")) {
            configuration.set("number-of-columns", configuration.getInt("columns"));
            changed = true;
        }
        return changed;
    }

    private static List<SingleOptionDialogInput.OptionEntry> options(Map<String, Component> labels, String selected) {
        List<SingleOptionDialogInput.OptionEntry> entries = new ArrayList<>(labels.size());
        labels.forEach((id, label) -> entries.add(SingleOptionDialogInput.OptionEntry.create(id, label, id.equals(selected))));
        return entries;
    }

    /**
     * Etat initial du dialogue, deduit de la recherche actuelle du joueur.
     */
    private InitialState initialState(Player player) {
        String query = this.plugin.getAuctionManager().getCache(player).get(PlayerCacheKey.SEARCH_QUERY, "");
        return initialState(query, this.plugin.getConfiguration().getSearchFilter());
    }

    static InitialState initialState(String query, SearchFilterConfiguration searchFilter) {
        SearchQuery parsed = SearchQuery.parse(query, searchFilter);
        SearchField field = parsed.field() == null ? SearchField.ALL : parsed.field();
        String mode = parsed.type() == SearchFilterType.EQUALS || parsed.type() == SearchFilterType.EQUALS_IGNORE_CASE ? MODE_EXACT : MODE_CONTAINS;
        return new InitialState(parsed.value() == null ? "" : parsed.value(), field.getKey(), mode);
    }

    /**
     * Construit la requete brute envoyee a la recherche a partir des trois champs du dialogue.
     * Une requete deja avancee (ex : "seller = Notch") est conservee telle quelle.
     */
    static String buildQuery(String text, String fieldId, String modeId, SearchFilterConfiguration searchFilter) {
        String value = text == null ? "" : text.trim();
        if (value.isEmpty()) return "";
        if (SearchQuery.parse(value, searchFilter).field() != null) return value;

        SearchField field = SearchField.fromKey(fieldId);
        if (field == null) field = SearchField.ALL;
        SearchFilterType type = MODE_EXACT.equalsIgnoreCase(modeId) ? SearchFilterType.EQUALS_IGNORE_CASE : SearchFilterType.CONTAINS_IGNORE_CASE;
        return field.getKey() + " " + searchFilter.getOperator(type) + " " + value;
    }

    record InitialState(String value, String fieldKey, String modeKey) {
    }

    public boolean open(Player player) {
        if (this.inventory == null || !this.plugin.isEnabled() || !player.isOnline() || this.plugin.isShuttingDown()) return false;
        this.sessions.put(player.getUniqueId(), UUID.randomUUID());
        player.closeInventory();
        this.dialogManager.openDialog(player, this.inventory);
        return true;
    }

    private ActionButtonRecord button(String label, String operation) {
        return new ActionButtonRecord(label, "", 150, (inputs, player, menuPlugin, engine, button, placeholders) -> {
            UUID session = this.sessions.get(player.getUniqueId());
            return DialogAction.customClick((response, audience) -> {
                if (!(audience instanceof Player respondingPlayer)
                        || !respondingPlayer.getUniqueId().equals(player.getUniqueId())
                        || session == null || !this.plugin.isEnabled() || this.plugin.isShuttingDown()) return;

                String value = response.getText(INPUT_KEY);
                if (value != null && value.length() > MAX_QUERY_LENGTH) return;
                String fieldId = response.getText(FIELD_KEY);
                String modeId = response.getText(MODE_KEY);
                this.plugin.getScheduler().runAtEntity(player, task -> {
                    if (!this.plugin.isEnabled() || !player.isOnline() || this.plugin.isShuttingDown()
                            || !this.sessions.remove(player.getUniqueId(), session)) return;
                    switch (operation) {
                        case "search" -> this.plugin.getAuctionManager().startSearch(player, buildQuery(value, fieldId, modeId, this.plugin.getConfiguration().getSearchFilter()));
                        case "clear" -> {
                            this.plugin.getAuctionManager().clearSearch(player);
                            this.plugin.getAuctionManager().openMainAuction(player);
                        }
                        default -> this.plugin.getAuctionManager().openMainAuction(player);
                    }
                });
            }, ClickCallback.Options.builder().uses(1).lifetime(Duration.ofMinutes(5)).build());
        });
    }

    public void cancel(Player player) {
        this.sessions.remove(player.getUniqueId());
    }

    public void clear() {
        this.sessions.clear();
        if (this.dialogManager != null) this.dialogManager.deleteDialog(this.plugin);
    }

}
