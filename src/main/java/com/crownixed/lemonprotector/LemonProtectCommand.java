package com.crownixed.lemonprotector;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class LemonProtectCommand implements CommandExecutor, TabCompleter {

    private final LemonProtector plugin;

    public LemonProtectCommand(LemonProtector plugin) {
        this.plugin = plugin;
    }

    private boolean canUse(CommandSender sender) {
        if (!(sender instanceof Player player)) return true;
        return plugin.isAllowedOp(player.getName()) || player.isOp();
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!canUse(sender)) {
            if (sender instanceof Player p) {
                plugin.punishUnauthorizedOp(p.getName(), p);
            }
            return true;
        }

        String prefix = plugin.getConfig().getString("messages.prefix", "&6&lLEMONPROTECTOR &8» &r");

        if (args.length == 0) {
            sender.sendMessage(SmallCaps.format(prefix + "&e/lemonprotect <reload|unban> [player]"));
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "reload" -> {
                plugin.reloadConfig();
                plugin.reloadBanListFile();
                plugin.disableConflictingPluginsIfConfigured();
                plugin.auditAllOnlineAndOperatorPlayers();
                plugin.enforceProtectedPlayersShield();
                sender.sendMessage(SmallCaps.format(prefix + plugin.getConfig().getString(
                        "messages.reloaded", "&aCONFIG RELOADED SUCCESSFULLY.")));
            }
            case "unban" -> {
                if (args.length < 2) {
                    sender.sendMessage(SmallCaps.format(prefix + "&cUSAGE: /lemonprotect unban <name>"));
                    return true;
                }
                String target = args[1];
                plugin.pardonProtectedPlayer(target, null);
                sender.sendMessage(SmallCaps.format(prefix + "&aPARDONED &e" + target + "&a."));
            }
            default -> sender.sendMessage(SmallCaps.format(prefix + "&cUNKNOWN SUBCOMMAND."));
        }
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            return Arrays.asList("reload", "unban");
        }
        return Collections.emptyList();
    }
}
