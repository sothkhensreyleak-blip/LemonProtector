package com.crownixed.lemonprotector;

import org.bukkit.ChatColor;

public class SmallCaps {

    public static String toSmallCaps(String input) {
        if (input == null) return "";
        return input;
    }

    public static String format(String raw) {
        if (raw == null) return "";
        return ChatColor.translateAlternateColorCodes('&', raw);
    }
}
