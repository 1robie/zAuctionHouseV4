package fr.maxlego08.zauctionhouse.command.commands;

import fr.maxlego08.zauctionhouse.api.AuctionManager;
import fr.maxlego08.zauctionhouse.api.AuctionPlugin;
import fr.maxlego08.zauctionhouse.api.command.CommandType;
import fr.maxlego08.zauctionhouse.api.configuration.Configuration;
import fr.maxlego08.zauctionhouse.api.configuration.commands.SimpleArgumentConfiguration;
import fr.maxlego08.zauctionhouse.api.configuration.commands.SimpleCommandConfiguration;
import fr.maxlego08.zauctionhouse.api.item.Item;
import fr.maxlego08.zauctionhouse.api.item.ItemStatus;
import fr.maxlego08.zauctionhouse.api.item.StorageType;
import fr.maxlego08.zauctionhouse.api.messages.Message;
import fr.maxlego08.zauctionhouse.testutil.MockPlugins;
import fr.maxlego08.zauctionhouse.utils.yaml.YamlUpdater;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Predicate;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("/ah player <player> [page]")
class CommandAuctionPlayerTest {

    @TempDir
    File dataFolder;

    private final YamlConfiguration config = new YamlConfiguration();
    private AuctionPlugin plugin;
    private AuctionManager manager;
    private Player viewer;

    @BeforeEach
    void setUp() {
        plugin = mock(AuctionPlugin.class);
        manager = mock(AuctionManager.class);
        Configuration configuration = mock(Configuration.class);
        viewer = MockPlugins.player("Viewer");
        when(plugin.getConfig()).thenReturn(config);
        when(plugin.getAuctionManager()).thenReturn(manager);
        when(plugin.getConfiguration()).thenReturn(configuration);
        when(configuration.loadSimpleCommandConfiguration("commands.player.")).thenReturn(new SimpleCommandConfiguration(List.of("player", "Seller"), List.of(
                new SimpleArgumentConfiguration("player", "player", true, List.of("%sellers%", "Extra")),
                new SimpleArgumentConfiguration("page", "page", false, List.of("1")))));
        config.set("commands.player.aliases", List.of("player"));

        List<Item> items = List.of(item("Notch", ItemStatus.AVAILABLE), item("Notch", ItemStatus.AVAILABLE),
                item("Alice", ItemStatus.AVAILABLE), item("Hidden", ItemStatus.IS_PURCHASE_CONFIRM));
        when(manager.getItems(eq(StorageType.LISTED), any())).thenAnswer(invocation -> {
            Predicate<Item> predicate = invocation.getArgument(1);
            return items.stream().filter(predicate).toList();
        });
    }

    private Item item(String seller, ItemStatus status) {
        Item item = mock(Item.class);
        when(item.getSellerName()).thenReturn(seller);
        when(item.getStatus()).thenReturn(status);
        return item;
    }

    private CommandAuctionPlayer command() {
        CommandAuctionPlayer command = new CommandAuctionPlayer(plugin);
        // Rattache la commande a un parent, comme /ah
        when(plugin.getCommandManager()).thenReturn(mock(fr.maxlego08.zauctionhouse.api.command.CommandManager.class));
        new fr.maxlego08.zauctionhouse.api.command.RecordingCommand(plugin, "ah").addSubCommand(command);
        return command;
    }

    private CommandType run(String... args) {
        return command().prePerform(plugin, viewer, args);
    }

    @Test
    @DisplayName("ouvre les annonces du vendeur avec la casse d'origine, la page et le reset de categorie")
    void opensListings() {
        assertEquals(CommandType.SUCCESS, run("player", "nOTCH", "2"));
        verify(manager).openSellerListings(viewer, "Notch", 2, true);
        verify(plugin).sendMessage(viewer, Message.PLAYER_LISTINGS_OPEN, "%player%", "Notch");
    }

    @Test
    @DisplayName("reset-category: false est transmis et une page invalide devient 1")
    void keepsCategory() {
        config.set("commands.player.reset-category", false);
        run("player", "Alice", "-4");
        verify(manager).openSellerListings(viewer, "Alice", 1, false);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Nobody", "Hidden"})
    @DisplayName("sans annonce visible : message, pas d'ouverture")
    void emptySeller(String name) {
        run("player", name);
        verify(plugin).sendMessage(viewer, Message.PLAYER_LISTINGS_EMPTY, "%player%", name);
        verify(manager, never()).openSellerListings(any(), any(), anyInt(), anyBoolean());
    }

    @Test
    @DisplayName("open-when-empty: true ouvre quand meme")
    void openWhenEmpty() {
        config.set("commands.player.open-when-empty", true);
        run("player", "Nobody");
        verify(manager).openSellerListings(viewer, "Nobody", 1, true);
    }

    @Test
    @DisplayName("le joueur est obligatoire")
    void playerRequired() {
        assertEquals(CommandType.SYNTAX_ERROR, run("player"));
    }

    @Test
    @DisplayName("permission, alias et activation viennent de la configuration")
    void configurable() {
        assertEquals("zauctionhouse.use", command().getPermission());
        assertEquals(List.of("player", "seller"), command().getSubCommands());
        config.set("commands.player.permission", "");
        assertNull(command().getPermission());
        config.set("commands.player.permission", "custom.permission");
        assertEquals("custom.permission", command().getPermission());

        assertTrue(CommandAuctionPlayer.isEnabled(plugin));
        config.set("commands.player.enable", false);
        assertFalse(CommandAuctionPlayer.isEnabled(plugin));
        config.set("commands.player.enable", true);
        config.set("commands.player.aliases", List.of());
        assertFalse(CommandAuctionPlayer.isEnabled(plugin));
    }

    @Test
    @DisplayName("completion : vendeurs visibles sans doublon, puis valeurs fixes")
    void completion() {
        assertEquals(List.of("Alice", "Notch", "Extra"), command().toTab(plugin, viewer, new String[]{"player", ""}));
        assertEquals(List.of("Notch"), command().toTab(plugin, viewer, new String[]{"player", "not"}));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "fr/", "es/", "it/", "th/", "id/"})
    @DisplayName("un ancien config.yml recoit la section commands.player complete")
    void existingConfigIsUpdated(String language) throws Exception {
        Path resource = Path.of("src/main/resources/" + language + "config.yml");
        String defaults = Files.readString(resource).replace("\r\n", "\n");
        String old = defaults.replaceFirst("(?m)^  player:\\n(?:    .*\\n)+", "");
        assertFalse(old.contains("%sellers%"));
        Path target = dataFolder.toPath().resolve("config.yml");
        Files.writeString(target, old);

        when(plugin.getDataFolder()).thenReturn(dataFolder);
        when(plugin.getLogger()).thenReturn(Logger.getLogger("test"));
        when(plugin.getResource("config.yml")).thenAnswer(i -> Files.newInputStream(resource));
        assertTrue(new YamlUpdater(plugin).update("config.yml", "config.yml"));

        YamlConfiguration expected = new YamlConfiguration();
        expected.loadFromString(defaults);
        YamlConfiguration updated = new YamlConfiguration();
        updated.loadFromString(Files.readString(target));
        assertEquals(expected.getConfigurationSection("commands").getValues(true).keySet(),
                updated.getConfigurationSection("commands").getValues(true).keySet());
        assertEquals(expected.getMapList("commands.player.arguments"), updated.getMapList("commands.player.arguments"));
        assertEquals(expected.getStringList("commands.player.aliases"), updated.getStringList("commands.player.aliases"));
    }
}
