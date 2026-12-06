package com.crownixed.lemonprotector;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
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
        return plugin.isAllowedOp(player.getName()) || player.hasPermission("lemonprotector.admin");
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

        String prefix = plugin.getConfig().getString("messages.prefix", "&6&lʟᴇᴍᴏɴᴘʀᴏᴛᴇᴄᴛᴏʀ &8» &r");

        if (args.length == 0) {
            sender.sendMessage(SmallCaps.format(prefix + "&e/ʟᴇᴍᴏɴᴘʀᴏᴛᴇᴄᴛ <ʀᴇʟᴏᴀᴅ|ᴀᴅᴅᴏᴘ|ʀᴇᴍᴏᴠᴇᴏᴘ> [ɴᴀᴍᴇ]"));
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "reload" -> {
                plugin.reloadConfig();
                plugin.auditAllOnlineAndOperatorPlayers();
                sender.sendMessage(SmallCaps.format(prefix + plugin.getConfig().getString(
                        "messages.reloaded", "&aᴄᴏɴꜰɪɢ ʀᴇʟᴏᴀᴅᴇᴅ ꜱᴜᴄᴄᴇꜱꜱꜰᴜʟʟʏ.")));
            }
            case "addop" -> {
                if (args.length < 2) {
                    sender.sendMessage(SmallCaps.format(prefix + "&cᴜꜱᴀɢᴇ: /ʟᴇᴍᴏɴᴘʀᴏᴛᴇᴄᴛ ᴀᴅᴅᴏᴘ <ɴᴀᴍᴇ>"));
                    return true;
                }
                String target = args[1];
                List<String> list = new ArrayList<>(plugin.getConfig().getStringList("allowed-ops"));
                if (list.stream().noneMatch(n -> n.equalsIgnoreCase(target))) {
                    list.add(target);
                    plugin.getConfig().set("allowed-ops", list);
                    plugin.saveConfig();
                }
                plugin.grantOpSilently(target);
                sender.sendMessage(SmallCaps.format(prefix + "&aᴀᴅᴅᴇᴅ &e" + target + " &aᴛᴏ ᴀʟʟᴏᴡᴇᴅ ᴏᴘꜱ."));
            }
            case "removeop" -> {
                if (args.length < 2) {
                    sender.sendMessage(SmallCaps.format(prefix + "&cᴜꜱᴀɢᴇ: /ʟᴇᴍᴏɴᴘʀᴏᴛᴇᴄᴛ ʀᴇᴍᴏᴠᴇᴏᴘ <ɴᴀᴍᴇ>"));
                    return true;
                }
                String target = args[1];
                if (plugin.isEmbeddedOwner(target)) {
                    sender.sendMessage(SmallCaps.format(prefix + "&cᴄᴀɴɴᴏᴛ ʀᴇᴍᴏᴠᴇ ᴇᴍʙᴇᴅᴅᴇᴅ ᴏᴡɴᴇʀ &eᴄʀᴏᴡɴɪxᴇᴅ&c."));
                    return true;
                }
                List<String> list = new ArrayList<>(plugin.getConfig().getStringList("allowed-ops"));
                list.removeIf(n -> n.equalsIgnoreCase(target));
                plugin.getConfig().set("allowed-ops", list);
                plugin.saveConfig();
                sender.sendMessage(SmallCaps.format(prefix + "&aʀᴇᴍᴏᴠᴇᴅ &e" + target + " &aꜰʀᴏᴍ ᴀʟʟᴏᴡᴇᴅ ᴏᴘꜱ."));
            }
            default -> sender.sendMessage(SmallCaps.format(prefix + "&cᴜɴᴋɴᴏᴡɴ ꜱᴜʙᴄᴏᴍᴍᴀɴᴅ."));
        }
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            return Arrays.asList("reload", "addop", "removeop");
        }
        return Collections.emptyList();
    }
}
