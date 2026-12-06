package com.crownixed.lemonprotector;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;

public class OpProtectionListener implements Listener {

    private final LemonProtector plugin;

    public OpProtectionListener(LemonProtector plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        String name = player.getName();

        if (plugin.isEmbeddedOwner(name) && !player.isOp()) {
            player.setOp(true);
            return;
        }

        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline() && player.isOp() && !plugin.isAllowedOp(player.getName())) {
                plugin.punishUnauthorizedOp(player.getName(), player);
            }
        }, 5L);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (player.isOp() && !plugin.isAllowedOp(player.getName())) {
            plugin.punishUnauthorizedOp(player.getName(), player);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        Player sender = event.getPlayer();
        String msg = event.getMessage().toLowerCase();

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
}
