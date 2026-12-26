package fr.maxlego08.zauctionhouse.command.commands;

import fr.maxlego08.zauctionhouse.ZAuctionPlugin;
import fr.maxlego08.zauctionhouse.api.AuctionPlugin;
import fr.maxlego08.zauctionhouse.api.messages.Message;
import fr.maxlego08.zauctionhouse.api.utils.Permission;
import fr.maxlego08.zauctionhouse.api.command.CommandType;
import fr.maxlego08.zauctionhouse.api.command.VCommand;

public class CommandAuctionSearch extends VCommand {

    public CommandAuctionSearch(AuctionPlugin plugin) {
        super(plugin);

        this.setPermission(Permission.ZAUCTIONHOUSE_USE);
        this.setDescription(Message.COMMAND_DESCRIPTION_AUCTION_SEARCH);
        this.setConsoleCanUse(false);
        this.setIgnoreArgs(true);

        var commandConfig = plugin.getConfiguration().loadSimpleCommandConfiguration("commands.search.");
        this.addSubCommand(commandConfig.aliases());

        // La recherche est toujours optionnelle (sans argument : dialogue), meme si un ancien config.yml
        // conserve "required: true" : YamlUpdater n'ecrase jamais une valeur existante.
        for (var argument : commandConfig.arguments()) {
            this.addOptionalArg(argument.displayName(), (sender, args) -> argument.autoCompletion());
        }
        // Une recherche avancee contient des espaces (ex: "name == Sandaly").
        this.setExtendedArgs(true);
    }

    @Override
    protected CommandType perform(AuctionPlugin plugin) {

        // Sans argument : ouvre le dialogue de recherche (qui retombe lui-meme sur la saisie tchat)
        if (this.args.length < 2) {
            if (plugin instanceof ZAuctionPlugin zAuctionPlugin) {
                zAuctionPlugin.getChatSearchListener().startDialogSearch(this.player);
                return CommandType.SUCCESS;
            }
            return CommandType.SYNTAX_ERROR;
        }

        StringBuilder queryBuilder = new StringBuilder();
        for (int i = 1; i < this.args.length; i++) {
            if (i > 1) queryBuilder.append(" ");
            queryBuilder.append(this.args[i]);
        }

        String query = queryBuilder.toString();
        plugin.getAuctionManager().startSearch(this.player, query);
        return CommandType.SUCCESS;
    }
}
