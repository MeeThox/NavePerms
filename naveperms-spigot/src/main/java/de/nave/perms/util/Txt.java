package de.nave.perms.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

/**
 * Zentrale Text-Formatierung mit &-Farbcodes.
 *
 * Unterstützte Codes:
 *   &0-&9, &a-&f  → Farben (0=black, 1=dark_blue, 2=dark_green, 3=dark_aqua,
 *                           4=dark_red, 5=dark_purple, 6=gold, 7=gray,
 *                           8=dark_gray, 9=blue, a=green, b=aqua,
 *                           c=red, d=light_purple, e=yellow, f=white)
 *   &k  → magic/obfuscated
 *   &l  → bold
 *   &m  → strikethrough
 *   &n  → underline
 *   &o  → italic
 *   &r  → reset
 *   &#RRGGBB  → Hex-Farbe (z.B. &#ff6600)
 *
 * Beispiele:
 *   "&6[Owner] "         → Goldener Prefix
 *   "&c&l[Admin] "       → Fettes Rot
 *   "&#ff6600Nice"       → Orange Hex-Farbe
 */
public final class Txt {

    private static final LegacyComponentSerializer SERIALIZER = LegacyComponentSerializer.builder()
        .character('&')
        .hexColors()
        .useUnusualXRepeatedCharacterHexFormat()
        .build();

    private Txt() {}

    /**
     * Wandelt einen String mit &-Codes in eine Adventure Component um.
     * Deaktiviert automatisch Italic (sonst sehen GUI-Items kursiv aus).
     */
    public static Component parse(String text) {
        if (text == null || text.isEmpty()) return Component.empty();
        return SERIALIZER.deserialize(text).decoration(TextDecoration.ITALIC, false);
    }

    /**
     * Wandelt einen String mit &-Codes in eine Component um, ohne Italic-Reset.
     * Für Chat-Nachrichten o.ä.
     */
    public static Component parseKeepItalic(String text) {
        if (text == null || text.isEmpty()) return Component.empty();
        return SERIALIZER.deserialize(text);
    }

    /**
     * Konvertiert &-Codes direkt in §-Codes (Legacy-Format).
     * Wird für setFormat() und ältere APIs genutzt.
     */
    public static String toLegacy(String text) {
        if (text == null) return "";
        return SERIALIZER.serialize(SERIALIZER.deserialize(text));
    }

    /**
     * Entfernt alle &-Farbcodes aus einem String.
     */
    public static String strip(String text) {
        if (text == null) return "";
        return text.replaceAll("(?i)&[0-9a-fklmnor]", "")
                   .replaceAll("(?i)&#[0-9a-f]{6}", "");
    }

    /**
     * Simple Fallback-Farbe falls null übergeben wird.
     */
    public static NamedTextColor defaultColor() { return NamedTextColor.GRAY; }
}
