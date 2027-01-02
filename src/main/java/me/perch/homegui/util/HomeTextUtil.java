package me.perch.homegui.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;

import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

public final class HomeTextUtil {

    public static final String PREFIX = "&#48ab76Homes &8| &f";
    private static final int CHEST_TITLE_PIXEL_WIDTH = 170;
    private static final Pattern HEX_AMP = Pattern.compile("&#([0-9a-fA-F]{6})");
    private static final Pattern LEGACY_CODE = Pattern.compile("(?i)[&§][0-9a-fk-or]");
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.builder()
            .character('&')
            .hexColors()
            .build();

    private HomeTextUtil() {}

    public static Component color(String raw) {
        if (raw == null || raw.isEmpty()) return Component.empty();
        return LEGACY.deserialize(raw.replace('§', '&'));
    }

    public static Component itemText(String raw) {
        return color(raw).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    public static Component centerGuiTitle(String raw) {
        if (raw == null || raw.isEmpty()) return Component.empty();
        String trimmed = raw.trim();
        int px = estimatePixelWidth(trimmed);
        int spaces = Math.max(0, (CHEST_TITLE_PIXEL_WIDTH - px) / 8);
        return color(" ".repeat(spaces) + trimmed);
    }

    public static int estimatePixelWidth(String raw) {
        if (raw == null || raw.isEmpty()) return 0;
        String cleaned = HEX_AMP.matcher(raw).replaceAll("");
        cleaned = LEGACY_CODE.matcher(cleaned).replaceAll("");
        String plain = PlainTextComponentSerializer.plainText().serialize(color(cleaned));
        int w = 0;
        for (int i = 0; i < plain.length(); i++) {
            char c = plain.charAt(i);
            w += switch (c) {
                case 'i', '!', '.', ',', ':', ';', '|' -> 2;
                case '\'', 'l', '`' -> 3;
                case 'I', 't', ' ', '[', ']', '•' -> 4;
                case '"', '*', '(', ')', '{', '}', '<', '>', 'f', 'k' -> 5;
                default -> 6;
            };
        }
        return w;
    }

    public static String normalizeWorldName(String raw) {
        if (raw == null || raw.isBlank()) return "";
        String resolved = raw.trim();
        try {
            UUID uid = UUID.fromString(resolved);
            World w = Bukkit.getWorld(uid);
            if (w != null) resolved = w.getName();
        } catch (IllegalArgumentException ignored) {
            World w = Bukkit.getWorld(resolved);
            if (w != null) resolved = w.getName();
        }
        String lower = resolved.toLowerCase(Locale.ROOT);
        int colon = lower.indexOf(':');
        if (colon >= 0 && colon + 1 < lower.length()) {
            lower = lower.substring(colon + 1);
        }
        return lower;
    }

    public static String friendlyWorld(String raw) {
        if (raw == null || raw.isBlank()) return "Unknown";
        String lower = normalizeWorldName(raw);
        return switch (lower) {
            case "nest", "world", "overworld" -> "Overworld";
            case "nest_nether", "world_nether", "the_nether", "nether" -> "Nether";
            case "nest_the_end", "world_the_end", "the_end", "end" -> "The End";
            case "resource", "resource_world", "resource_overworld", "resourceoverworld" -> "Resource Overworld";
            case "resource_nether", "resourcenether" -> "Resource Nether";
            case "resource_the_end", "resource_end", "resourceend" -> "Resource End";
            default -> capitalizeWords(lower.replace('_', ' '));
        };
    }

    public static String friendlyMaterial(Material mat) {
        if (mat == null) return "Unknown";
        return capitalizeWords(mat.name().replace('_', ' '));
    }

    public static String safeCap(String s) {
        if (s == null || s.isEmpty()) return "";
        return (s.length() == 1) ? s.toUpperCase(Locale.ROOT) : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static String capitalizeWords(String input) {
        String[] parts = input.trim().split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p.isEmpty()) continue;
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1).toLowerCase(Locale.ROOT));
        }
        return sb.toString();
    }
}
