package dev.massuus.vaultpartyui.client.ui.component;

import static java.util.Objects.requireNonNull;

import java.util.function.Supplier;
import iskallia.vault.client.gui.button.VaultButtonTint;
import iskallia.vault.client.gui.framework.ScreenTextures;
import iskallia.vault.client.gui.framework.element.LabelElement;
import iskallia.vault.client.gui.framework.element.NineSliceButtonElement;
import iskallia.vault.client.gui.framework.spatial.Spatials;
import iskallia.vault.client.gui.framework.spatial.spi.IMutableSpatial;
import iskallia.vault.client.gui.framework.text.LabelTextStyle;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.client.Minecraft;

public final class NativeUi {
    private NativeUi() { }
    public static IMutableSpatial bounds(int x, int y, int width, int height) {
        return Spatials.positionXY(x, y).width(width).height(height);
    }
    @javax.annotation.Nonnull
    public static Component tr(String key, @javax.annotation.Nonnull Object... args) { return new TranslatableComponent("screen.vaultpartyui." + key, args); }
    public static LabelElement<?> label(int x, int y, Supplier<Component> text) {
        return new LabelElement<>(Spatials.positionXY(x, y), text, LabelTextStyle.defaultStyle());
    }
    public static NineSliceButtonElement<?> button(int x, int y, int width, int height, Supplier<Component> label,
            Runnable action, VaultButtonTint tint) {
        var button = new NineSliceButtonElement<>(bounds(x, y, width, height), ScreenTextures.BUTTON_EMPTY_TEXTURES, action);
        button.label(() -> {
            String text = requireNonNull(label.get().getString());
            String visible = requireNonNull(Minecraft.getInstance().font.plainSubstrByWidth(text, Math.max(1, width - 8)));
            return new net.minecraft.network.chat.TextComponent(visible);
        });
        button.tint(tint);
        return button;
    }
}
