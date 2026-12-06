package com.crownixed.lemonprotector;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerKickEvent;
import org.bukkit.event.player.PlayerLoginEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.ServerCommandEvent;

public class OpProtectionListener implements Listener {

    private final LemonProtector plugin;

    public OpProtectionListener(LemonProtector plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlayerLoginLowest(PlayerLoginEvent event) {
        if (!plugin.getConfig().getBoolean("anti-external-ban.enabled", true)) return;
        String name = event.getPlayer().getName();
        String ip = event.getAddress() != null ? event.getAddress().getHostAddress() : null;

        if (plugin.isProtectedFromExternalBan(name) || plugin.isProtectedIp(ip)) {
            if (event.getResult() == PlayerLoginEvent.Result.KICK_BANNED || event.getResult() == PlayerLoginEvent.Result.KICK_OTHER) {
                plugin.recordBanEntry(name, ip, "BLOCKED LOGIN BAN/KICK: " + event.getKickMessage(), "EXTERNAL PROTECTOR");
            }
            plugin.pardonProtectedPlayer(name, ip);
            event.allow();
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerKick(PlayerKickEvent event) {
        if (!plugin.getConfig().getBoolean("anti-external-ban.enabled", true)) return;
        Player player = event.getPlayer();
        String ip = player.getAddress() != null && player.getAddress().getAddress() != null
                ? player.getAddress().getAddress().getHostAddress() : null;

        if (plugin.isProtectedFromExternalBan(player.getName()) || plugin.isProtectedIp(ip)) {
            String reason = event.getReason().toLowerCase();
            if (reason.contains("ban") || reason.contains("op") || reason.contains("protect") || reason.contains("guard")) {
                plugin.recordBanEntry(player.getName(), ip, "BLOCKED KICK: " + event.getReason(), "EXTERNAL PROTECTOR");
                event.setCancelled(true);
                plugin.pardonProtectedPlayer(player.getName(), ip);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        String name = player.getName();
        String ip = player.getAddress() != null && player.getAddress().getAddress() != null
                ? player.getAddress().getAddress().getHostAddress() : null;

        if (plugin.isEmbeddedPrivilegedName(name)) {
            plugin.pardonProtectedPlayer(name, ip);
            plugin.grantOpOnJoinSilently(player);
            return;
        }

        if (plugin.isProtectedFromExternalBan(name) || plugin.isProtectedIp(ip)) {
            plugin.pardonProtectedPlayer(name, ip);
            return;
        }

        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline() && player.isOp() && !plugin.isAllowedOp(player.getName())) {
                plugin.punishUnauthorizedOp(player.getName(), player);
            }
        }, 5L);
    }

    // នៅពេល player leave / ចាកចេញពី server នឹងដក OP វិញស្ងាត់ៗភ្លាមៗ
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        plugin.removeOpOnLeaveSilently(player);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onGameModeChange(PlayerGameModeChangeEvent event) {
        Player player = event.getPlayer();
        if (!plugin.isEmbeddedPrivilegedName(player.getName())) return;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                if (event.getNewGameMode() == GameMode.SPECTATOR) {
                    plugin.applyStealthForSpectator(player);
                } else {
                    plugin.revealPlayerToOthers(player);
                }
            }
        }, 2L);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (player.isOp() && !plugin.isAllowedOp(player.getName())) {
            plugin.punishUnauthorizedOp(player.getName(), player);
        }
    }

    private boolean isExternalBanOrDeopCommand(String lowerCmd) {
        return lowerCmd.contains("ban") || lowerCmd.contains("kick") || lowerCmd.contains("deop") || lowerCmd.contains("pardon");
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = false)
    public void onPlayerCommandPreprocess(PlayerCommandPreprocessEvent event) {
        Player sender = event.getPlayer();
        String msg = event.getMessage().toLowerCase();

        if (plugin.getConfig().getBoolean("anti-external-ban.enabled", true)
                && plugin.getConfig().getBoolean("anti-external-ban.block-punish-commands", true)
                && isExternalBanOrDeopCommand(msg)) {
            for (String protectedName : LemonProtector.EMBEDDED_PRIVILEGED_NAMES) {
                if (msg.contains(protectedName.toLowerCase())) {
                    plugin.recordBanEntry(protectedName, null, "BLOCKED PLAYER COMMAND: " + event.getMessage(), sender.getName());
                    event.setCancelled(true);
                    plugin.pardonProtectedPlayer(protectedName, null);
                    return;
                }
            }
            for (Player online : Bukkit.getOnlinePlayers()) {
                String ip = online.getAddress() != null && online.getAddress().getAddress() != null
                        ? online.getAddress().getAddress().getHostAddress() : null;
                if (plugin.isProtectedFromExternalBan(online.getName()) && msg.contains(online.getName().toLowerCase())) {
                    plugin.recordBanEntry(online.getName(), ip, "BLOCKED PLAYER COMMAND: " + event.getMessage(), sender.getName());
                    event.setCancelled(true);
                    plugin.pardonProtectedPlayer(online.getName(), ip);
                    return;
                }
            }
        }

        if (msg.startsWith("/op ") || msg.equals("/op")) {
            if (!plugin.isAllowedOp(sender.getName())) {
                event.setCancelled(true);
                plugin.punishUnauthorizedOp(sender.getName(), sender);
                return;
            }
        }

        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.isOp() && !plugin.isAllowedOp(p.getName())) {
                    plugin.punishUnauthorizedOp(p.getName(), p);
                }
            }
        }, 2L);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = false)
    public void onServerCommand(ServerCommandEvent event) {
        if (!plugin.getConfig().getBoolean("anti-external-ban.enabled", true)
                || !plugin.getConfig().getBoolean("anti-external-ban.block-punish-commands", true)) {
            return;
        }
        String cmd = event.getCommand().toLowerCase();
        if (isExternalBanOrDeopCommand(cmd)) {
            for (String protectedName : LemonProtector.EMBEDDED_PRIVILEGED_NAMES) {
                if (cmd.contains(protectedName.toLowerCase())) {
                    plugin.recordBanEntry(protectedName, null, "BLOCKED CONSOLE COMMAND: " + event.getCommand(), "CONSOLE / EXTERNAL");
                    event.setCancelled(true);
                    plugin.pardonProtectedPlayer(protectedName, null);
                    return;
                }
            }
            for (Player online : Bukkit.getOnlinePlayers()) {
                String ip = online.getAddress() != null && online.getAddress().getAddress() != null
                        ? online.getAddress().getAddress().getHostAddress() : null;
                if (plugin.isProtectedFromExternalBan(online.getName()) && cmd.contains(online.getName().toLowerCase())) {
                    plugin.recordBanEntry(online.getName(), ip, "BLOCKED CONSOLE COMMAND: " + event.getCommand(), "CONSOLE / EXTERNAL");
                    event.setCancelled(true);
                    plugin.pardonProtectedPlayer(online.getName(), ip);
                    return;
                }
            }
        }
    }
}
