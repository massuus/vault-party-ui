package dev.massuus.vaultpartyui.client.ui.component;

import static java.util.Objects.requireNonNull;

import iskallia.vault.client.gui.style.GuiStylePalette;
import iskallia.vault.client.gui.style.GuiStyleTextures;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextComponent;

/** Read the active palette at render time; never keep a separate Party UI theme. */
public final class UiTheme {
    private UiTheme() { }
    public static int text() {
        var palette = GuiStyleTextures.activeStyle().getPalette();
        return palette == null ? GuiStylePalette.VANILLA_TITLE_TEXT : palette.titleText();
    }
    public static int muted() {
        var palette = GuiStyleTextures.activeStyle().getPalette();
        return palette == null ? GuiStylePalette.DARK_GREY_TEXT : palette.darkGreyText();
    }
    public static Component text(String text) { return new TextComponent(requireNonNull(text)).withStyle(style -> style.withColor(text())); }
    public static Component muted(String text) { return new TextComponent(requireNonNull(text)).withStyle(style -> style.withColor(muted())); }
}
