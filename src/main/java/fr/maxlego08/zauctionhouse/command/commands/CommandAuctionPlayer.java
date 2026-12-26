package fr.maxlego08.zauctionhouse.command.commands;

import fr.maxlego08.zauctionhouse.api.AuctionPlugin;
import fr.maxlego08.zauctionhouse.api.command.CommandType;
import fr.maxlego08.zauctionhouse.api.command.VCommand;
import fr.maxlego08.zauctionhouse.api.configuration.commands.SimpleArgumentConfiguration;
import fr.maxlego08.zauctionhouse.api.item.Item;
import fr.maxlego08.zauctionhouse.api.item.ItemStatus;
import fr.maxlego08.zauctionhouse.api.item.StorageType;
import fr.maxlego08.zauctionhouse.api.messages.Message;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.TreeSet;
import java.util.stream.Stream;

/**
 * {@code /ah player <player> [page]} : ouvre l'hotel des ventes avec uniquement les annonces d'un vendeur.
 */
public class CommandAuctionPlayer extends VCommand {

    public static final String PATH = "commands.player.";

    private static final String SELLERS = "%sellers%";
    private static final String ONLINE_PLAYERS = "%online-players%";
    /**
     * La completion est demandee a chaque frappe : la liste des vendeurs est gardee un court instant
     * pour ne pas parcourir toutes les annonces a chaque caractere.
     */
    private static final long SELLERS_CACHE_MS = 2000L;

    private List<String> sellers = List.of();
    private long sellersExpireAt = 0L;

    public CommandAuctionPlayer(AuctionPlugin plugin) {
        super(plugin);

        var config = plugin.getConfig();
        var permission = config.getString(PATH + "permission", "zauctionhouse.use");
        if (!permission.isBlank()) this.setPermission(permission);

        this.setDescription(Message.COMMAND_DESCRIPTION_AUCTION_PLAYER);
        this.setConsoleCanUse(false);

        var commandConfig = plugin.getConfiguration().loadSimpleCommandConfiguration(PATH);
        this.addSubCommand(commandConfig.aliases().stream().map(alias -> alias.toLowerCase(Locale.ROOT)).toList());

        // L'ordre est fixe (joueur puis page) et le joueur toujours obligatoire, quelle que soit la configuration
        var playerArgument = findArgument(commandConfig.arguments(), "player");
        if (playerArgument == null) {
            this.addRequireArg("player", (sender, args) -> complete(sender, List.of(SELLERS)));
        } else {
            this.addRequireArg(playerArgument.displayName(), (sender, args) -> complete(sender, playerArgument.autoCompletion()));
        }

        // Retirer l'argument "page" de la configuration le desactive
        var pageArgument = findArgument(commandConfig.arguments(), "page");
        if (pageArgument != null) {
            this.addOptionalArg(pageArgument.displayName(), (sender, args) -> pageArgument.autoCompletion());
        }
    }

    /**
     * La commande n'est enregistree que si elle est activee et possede au moins un alias.
     */
    public static boolean isEnabled(AuctionPlugin plugin) {
        var config = plugin.getConfig();
        return config.getBoolean(PATH + "enable", true) && !config.getStringList(PATH + "aliases").isEmpty();
    }

    @Override
    protected CommandType perform(AuctionPlugin plugin) {

        String target = argAsString(0);
        if (target == null || target.isBlank()) return CommandType.SYNTAX_ERROR;

        int page = Math.max(1, argAsInteger(1, 1));

        // Nom exact du vendeur (casse d'origine), trouve meme s'il est hors ligne
        String sellerName = plugin.getAuctionManager().getItems(StorageType.LISTED, CommandAuctionPlayer::isVisible).stream()
                .map(Item::getSellerName)
                .filter(target::equalsIgnoreCase)
                .findFirst().orElse(null);

        // Lu a chaque execution : ces options suivent /ah admin reload
        var config = plugin.getConfig();
        if (sellerName == null && !config.getBoolean(PATH + "open-when-empty", false)) {
            message(plugin, this.player, Message.PLAYER_LISTINGS_EMPTY, "%player%", target);
            return CommandType.SUCCESS;
        }

        String displayName = sellerName == null ? target : sellerName;
        message(plugin, this.player, Message.PLAYER_LISTINGS_OPEN, "%player%", displayName);
        plugin.getAuctionManager().openSellerListings(this.player, displayName, page, config.getBoolean(PATH + "reset-category", true));
        return CommandType.SUCCESS;
    }

    private static SimpleArgumentConfiguration findArgument(List<SimpleArgumentConfiguration> arguments, String name) {
        return arguments.stream().filter(argument -> name.equalsIgnoreCase(argument.name())).findFirst().orElse(null);
    }

    /**
     * Meme filtre que la liste principale : une annonce reservee ou expiree n'y apparait pas.
     */
    private static boolean isVisible(Item item) {
        return item.getStatus() == ItemStatus.AVAILABLE && !item.isExpired();
    }

    private List<String> complete(CommandSender sender, List<String> values) {
        return values.stream().flatMap(value -> switch (value) {
            case SELLERS -> getSellers().stream();
            // Ne pas reveler les joueurs en vanish
            case ONLINE_PLAYERS -> Bukkit.getOnlinePlayers().stream()
                    .filter(target -> !(sender instanceof Player viewer) || viewer.canSee(target))
                    .map(Player::getName);
            default -> Stream.of(value);
        }).distinct().toList();
    }

    private synchronized List<String> getSellers() {
        long now = System.currentTimeMillis();
        if (now >= this.sellersExpireAt) {
            var names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
            this.plugin.getAuctionManager().getItems(StorageType.LISTED, CommandAuctionPlayer::isVisible).stream()
                    .map(Item::getSellerName).filter(Objects::nonNull).forEach(names::add);
            this.sellers = List.copyOf(names);
            this.sellersExpireAt = now + SELLERS_CACHE_MS;
        }
        return this.sellers;
    }
}
