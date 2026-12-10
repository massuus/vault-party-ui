package dev.massuus.vaultpartyui.client.party.model;

import java.util.Locale;

public enum AutoAcceptMode {
    OFF, FAVORITES_ONLY, ALL;
    public AutoAcceptMode next() { return values()[(ordinal() + 1) % values().length]; }

    public static AutoAcceptMode fromSerialized(String value) {
        if (value == null) return OFF;
        if (value.equalsIgnoreCase("true")) return ALL;
        try { return valueOf(value.trim().toUpperCase(Locale.ROOT)); }
        catch (IllegalArgumentException ignored) { return OFF; }
    }
}
