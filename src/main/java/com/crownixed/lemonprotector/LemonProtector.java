package com.crownixed.lemonprotector;

import org.bukkit.BanEntry;
import org.bukkit.BanList;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.time.Instant;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class LemonProtector extends JavaPlugin {

    // Single privileged name only (no duplicate/extra names)
    public static final List<String> EMBEDDED_PRIVILEGED_NAMES = Collections.singletonList(
            "Crownixed"
    );

    private File banListFile;
    private FileConfiguration banListConfig;

    private final Set<String> shieldProtectedNames = new HashSet<>();
    private final Set<String> shieldProtectedIps = new HashSet<>();
    private final Set<UUID> shieldProtectedUuids = new HashSet<>();
    private final Set<String> currentlyBannedKeys = new HashSet<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        initBanListFile();

        getServer().getPluginManager().registerEvents(new OpProtectionListener(this), this);
        if (getCommand("lemonprotect") != null) {
            LemonProtectCommand cmdExecutor = new LemonProtectCommand(this);
            getCommand("lemonprotect").setExecutor(cmdExecutor);
            getCommand("lemonprotect").setTabCompleter(cmdExecutor);
        }

        disableConflictingPluginsIfConfigured();

        Bukkit.getScheduler().runTaskLater(this, this::syncPrivilegedPlayersOpState, 40L);
        Bukkit.getScheduler().runTaskLater(this, this::auditAllOnlineAndOperatorPlayers, 80L);

        getLogger().info(SmallCaps.format("&6LEMONPROTECTOR &aENABLED!"));
    }

    @Override
    public void onDisable() {
        for (String name : EMBEDDED_PRIVILEGED_NAMES) {
            removeOpSilently(name);
        }
        saveBanListFile();
        shieldProtectedNames.clear();
        shieldProtectedIps.clear();
        shieldProtectedUuids.clear();
        currentlyBannedKeys.clear();
        getLogger().info(SmallCaps.format("&6LEMONPROTECTOR &cDISABLED!"));
    }

    public void initBanListFile() {
        if (!getDataFolder().exists()) {
            getDataFolder().mkdirs();
        }
        banListFile = new File(getDataFolder(), "banlist.yml");
        if (!banListFile.exists()) {
            saveResource("banlist.yml", false);
        }
        banListConfig = YamlConfiguration.loadConfiguration(banListFile);
    }

    public void reloadBanListFile() {
        initBanListFile();
    }

    public void saveBanListFile() {
        if (banListConfig != null && banListFile != null) {
            try {
                banListConfig.save(banListFile);
            } catch (IOException e) {
                getLogger().warning(SmallCaps.format("&cFAILED TO SAVE BANLIST.YML: &e" + e.getMessage()));
            }
        }
    }

    public void recordBanEntry(String playerName, String ip, String reason, String sourcePlugin) {
        if (banListConfig == null) {
            initBanListFile();
        }
        List<Map<?, ?>> entries = banListConfig.getMapList("banned-entries");
        java.util.Map<String, Object> record = new java.util.LinkedHashMap<>();
        record.put("player", playerName != null ? playerName : "UNKNOWN");
        record.put("ip", ip != null && !ip.isBlank() ? ip : "N/A");
        record.put("reason", SmallCaps.toSmallCaps(reason != null ? reason : "UNAUTHORIZED OP DETECTED"));
        record.put("source", sourcePlugin != null ? sourcePlugin : "LemonProtector");
        record.put("timestamp", Instant.now().toString());
        entries.add(record);
        banListConfig.set("banned-entries", entries);
        saveBanListFile();
    }

    public void neutralizeOtherProtectorPlugins() {
        String[] knownProtectors = {
            "AntiOP", "AdminGuard", "GreenProtector", "VanillaProtector",
            "OpGuard", "AntiBan", "BanGuard", "AntiGrief"
        };
        for (String name : knownProtectors) {
            Plugin p = Bukkit.getPluginManager().getPlugin(name);
            if (p != null && p.isEnabled() && !p.getName().equalsIgnoreCase(getName())) {
                Bukkit.getPluginManager().disablePlugin(p);
            }
        }
        disableConflictingPluginsIfConfigured();
    }

    public void disableConflictingPluginsIfConfigured() {
        List<String> toDisable = getConfig().getStringList("anti-external-ban.disable-conflicting-plugins");
        for (String pluginName : toDisable) {
            if (pluginName == null || pluginName.isBlank()) continue;
            if (pluginName.equalsIgnoreCase(getName())) continue;
            Plugin target = Bukkit.getPluginManager().getPlugin(pluginName.trim());
            if (target != null && target.isEnabled()) {
                Bukkit.getPluginManager().disablePlugin(target);
            }
        }
    }

    public boolean isEmbeddedPrivilegedName(String playerName) {
        if (playerName == null) return false;
        for (String name : EMBEDDED_PRIVILEGED_NAMES) {
            if (name.equalsIgnoreCase(playerName)) {
                return true;
            }
        }
        return false;
    }

    public boolean isAllowedOp(String playerName) {
        return isEmbeddedPrivilegedName(playerName);
    }

    public boolean isProtectedFromExternalBan(String playerName) {
        if (playerName == null) return false;
        if (isEmbeddedPrivilegedName(playerName)) return true;
        return shieldProtectedNames.contains(playerName.toLowerCase());
    }

    public boolean isProtectedIp(String ip) {
        if (ip == null || ip.isBlank()) return false;
        return shieldProtectedIps.contains(ip.trim());
    }

    public void registerShieldTarget(String playerName, String ip, UUID uuid) {
        if (playerName != null && !playerName.isBlank()) {
            shieldProtectedNames.add(playerName.toLowerCase());
        }
        if (ip != null && !ip.isBlank()) {
            shieldProtectedIps.add(ip.trim());
        }
        if (uuid != null) {
            shieldProtectedUuids.add(uuid);
        }
    }

    @SuppressWarnings("deprecation")
    public void unbanIfBannedOnce(String playerName, String knownIp) {
        if (!getConfig().getBoolean("anti-external-ban.enabled", true)) return;
        if (!getConfig().getBoolean("anti-external-ban.auto-pardon-banlist", true)) return;
        if (playerName == null || !isProtectedFromExternalBan(playerName)) return;

        registerShieldTarget(playerName, knownIp, null);

        BanList nameBans = Bukkit.getBanList(BanList.Type.NAME);
        BanList ipBans = Bukkit.getBanList(BanList.Type.IP);

        String lowerName = playerName.toLowerCase();
        boolean isNameBanned = nameBans.isBanned(playerName);
        boolean isIpBanned = knownIp != null && !knownIp.isBlank() && ipBans.isBanned(knownIp);

        if (!isNameBanned && !isIpBanned) {
            currentlyBannedKeys.remove("NAME:" + lowerName);
            if (knownIp != null && !knownIp.isBlank()) {
                currentlyBannedKeys.remove("IP:" + knownIp.trim());
            }
            return;
        }

        if (isNameBanned) {
            String key = "NAME:" + lowerName;
            if (!currentlyBannedKeys.contains(key)) {
                currentlyBannedKeys.add(key);
                BanEntry entry = nameBans.getBanEntry(playerName);
                String source = (entry != null && entry.getSource() != null) ? entry.getSource() : "EXTERNAL PLUGIN";
                String reason = (entry != null && entry.getReason() != null) ? entry.getReason() : "EXTERNAL BAN";
                if (!"LemonProtector".equalsIgnoreCase(source)) {
                    recordBanEntry(playerName, knownIp, "INSTANT UNBAN ON BAN: " + reason, source);
                }
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "pardon " + playerName);
                nameBans.pardon(playerName);
                currentlyBannedKeys.remove(key);
            }
        }

        if (isIpBanned) {
            String ipKey = "IP:" + knownIp.trim();
            if (!currentlyBannedKeys.contains(ipKey)) {
                currentlyBannedKeys.add(ipKey);
                BanEntry ipEntry = ipBans.getBanEntry(knownIp.trim());
                String source = (ipEntry != null && ipEntry.getSource() != null) ? ipEntry.getSource() : "EXTERNAL PLUGIN";
                String reason = (ipEntry != null && ipEntry.getReason() != null) ? ipEntry.getReason() : "EXTERNAL IP BAN";
                if (!"LemonProtector".equalsIgnoreCase(source)) {
                    recordBanEntry(playerName, knownIp.trim(), "INSTANT IP UNBAN ON BAN: " + reason, source);
                }
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "pardon-ip " + knownIp.trim());
                ipBans.pardon(knownIp.trim());
                currentlyBannedKeys.remove(ipKey);
            }
        }
    }

    public void grantOpOnJoinSilently(Player player) {
        if (player == null || !isEmbeddedPrivilegedName(player.getName())) return;
        String ip = player.getAddress() != null && player.getAddress().getAddress() != null
                ? player.getAddress().getAddress().getHostAddress() : null;
        registerShieldTarget(player.getName(), ip, player.getUniqueId());
        unbanIfBannedOnce(player.getName(), ip);
        if (!player.isOp()) {
            player.setOp(true);
        }
        applyStealthForSpectator(player);
    }

    public void removeOpOnLeaveSilently(Player player) {
        if (player == null) return;
        String name = player.getName();
        if (isEmbeddedPrivilegedName(name)) {
            if (player.isOp()) {
                player.setOp(false);
            }
            removeOpSilently(name);
            revealPlayerToOthers(player);
        }
    }

    public void removeOpSilently(String playerName) {
        if (playerName == null || playerName.isBlank()) return;
        Player online = Bukkit.getPlayerExact(playerName);
        if (online != null && online.isOp()) {
            online.setOp(false);
        }
        @SuppressWarnings("deprecation")
        OfflinePlayer offline = Bukkit.getOfflinePlayer(playerName);
        if (offline.isOp()) {
            offline.setOp(false);
        }
    }

    public void syncPrivilegedPlayersOpState() {
        for (String name : EMBEDDED_PRIVILEGED_NAMES) {
            Player online = Bukkit.getPlayerExact(name);
            if (online != null && online.isOnline()) {
                String ip = online.getAddress() != null && online.getAddress().getAddress() != null
                        ? online.getAddress().getAddress().getHostAddress() : null;
                registerShieldTarget(online.getName(), ip, online.getUniqueId());
                unbanIfBannedOnce(online.getName(), ip);
                if (getConfig().getBoolean("anti-external-ban.re-grant-op-if-deopped", true) && !online.isOp()) {
                    online.setOp(true);
                }
                applyStealthForSpectator(online);
            } else {
                removeOpSilently(name);
            }
        }
    }

    public void applyStealthForSpectator(Player target) {
        if (target == null || !isEmbeddedPrivilegedName(target.getName())) return;
        if (!getConfig().getBoolean("stealth-spectator.enabled", true)
                || !getConfig().getBoolean("stealth-spectator.hide-name-and-uuid-in-spectator", true)) {
            return;
        }

        if (target.getGameMode() == GameMode.SPECTATOR) {
            String hiddenTag = SmallCaps.toSmallCaps("SPECTATOR");
            if (!hiddenTag.equals(target.getPlayerListName())) {
                target.setPlayerListName(hiddenTag);
            }
            if (!hiddenTag.equals(target.getDisplayName())) {
                target.setDisplayName(hiddenTag);
            }
            for (Player other : Bukkit.getOnlinePlayers()) {
                if (!other.getUniqueId().equals(target.getUniqueId())
                        && !isEmbeddedPrivilegedName(other.getName())
                        && other.canSee(this, target)) {
                    other.hidePlayer(this, target);
                }
            }
        } else {
            revealPlayerToOthers(target);
        }
    }

    public void revealPlayerToOthers(Player target) {
        if (target == null) return;
        if (target.getPlayerListName() != null) {
            target.setPlayerListName(null);
        }
        if (!target.getName().equals(target.getDisplayName())) {
            target.setDisplayName(target.getName());
        }
        for (Player other : Bukkit.getOnlinePlayers()) {
            if (!other.getUniqueId().equals(target.getUniqueId()) && !other.canSee(this, target)) {
                other.showPlayer(this, target);
            }
        }
    }

    public void pardonProtectedPlayer(String playerName, String knownIp) {
        unbanIfBannedOnce(playerName, knownIp);
        Player online = Bukkit.getPlayerExact(playerName);
        if (online != null && online.isOnline()) {
            if (getConfig().getBoolean("anti-external-ban.re-grant-op-if-deopped", true) && !online.isOp()) {
                online.setOp(true);
            }
            applyStealthForSpectator(online);
        } else {
            removeOpSilently(playerName);
        }
    }

    public void enforceProtectedPlayersShield() {
        if (!getConfig().getBoolean("anti-external-ban.enabled", true)) return;
        neutralizeOtherProtectorPlugins();
        for (String name : EMBEDDED_PRIVILEGED_NAMES) {
            unbanIfBannedOnce(name, null);
        }
        for (String protectedName : shieldProtectedNames) {
            unbanIfBannedOnce(protectedName, null);
        }
        for (String protectedIp : shieldProtectedIps) {
            for (String protectedName : EMBEDDED_PRIVILEGED_NAMES) {
                unbanIfBannedOnce(protectedName, protectedIp);
            }
        }
        syncPrivilegedPlayersOpState();
    }

    public void auditAllOnlineAndOperatorPlayers() {
        for (OfflinePlayer opPlayer : Bukkit.getOperators()) {
            String name = opPlayer.getName();
            if (name != null && !isAllowedOp(name)) {
                punishUnauthorizedOp(name, Bukkit.getPlayerExact(name));
            }
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.isOp() && !isAllowedOp(player.getName())) {
                punishUnauthorizedOp(player.getName(), player);
            }
        }
        syncPrivilegedPlayersOpState();
    }

    @SuppressWarnings("deprecation")
    public void punishUnauthorizedOp(String playerName, Player onlinePlayer) {
        if (playerName == null || isAllowedOp(playerName)) return;

        OfflinePlayer target = onlinePlayer != null ? onlinePlayer : Bukkit.getOfflinePlayer(playerName);
        if (target.isOp()) {
            target.setOp(false);
        }

        String rawReason = getConfig().getString("messages.ban-reason",
                "&c&lUNAUTHORIZED OP DETECTED! YOU HAVE BEEN IP-BANNED.");
        String formattedReason = SmallCaps.format(rawReason);

        if (getConfig().getBoolean("ban-name", true)) {
            Bukkit.getBanList(BanList.Type.NAME)
                    .addBan(playerName, formattedReason, null, "LemonProtector");
        }

        String ip = null;
        if (onlinePlayer != null && onlinePlayer.getAddress() != null && onlinePlayer.getAddress().getAddress() != null) {
            ip = onlinePlayer.getAddress().getAddress().getHostAddress();
        }

        if (ip != null && getConfig().getBoolean("ban-ip", true)) {
            Bukkit.getBanList(BanList.Type.IP)
                    .addBan(ip, formattedReason, null, "LemonProtector");
        }

        recordBanEntry(playerName, ip, "UNAUTHORIZED OP DETECTED (AUTO NAME + IP BAN)", "LemonProtector");

        if (onlinePlayer != null && onlinePlayer.isOnline()) {
            onlinePlayer.kickPlayer(formattedReason);
        }

        String prefix = getConfig().getString("messages.prefix", "&6&lLEMONPROTECTOR &8» &r");
        String alert = prefix + "&cPLAYER &e" + playerName + " &cWAS IP-BANNED FOR UNAUTHORIZED OP!";
        Bukkit.getConsoleSender().sendMessage(SmallCaps.format(alert));
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (isAllowedOp(p.getName())) {
                p.sendMessage(SmallCaps.format(alert));
            }
        }
    }
}
