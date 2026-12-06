package com.crownixed.lemonprotector;

import org.bukkit.ChatColor;

public class SmallCaps {

    private static final String NORMAL = "abcdefghijklmnopqrstuvwxyz";
    private static final String SMALL_CAPS = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀꜱᴛᴜᴠᴡxʏᴢ";

    public static String toSmallCaps(String input) {
        if (input == null) return "";
        StringBuilder out = new StringBuilder(input.length());
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (c == '&' && i + 1 < input.length()) {
                out.append(c).append(input.charAt(i + 1));
                i++;
                continue;
            }
            int idx = NORMAL.indexOf(Character.toLowerCase(c));
            if (idx != -1) {
                out.append(SMALL_CAPS.charAt(idx));
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    public static String format(String raw) {
        return ChatColor.translateAlternateColorCodes('&', toSmallCaps(raw));
    }
}
