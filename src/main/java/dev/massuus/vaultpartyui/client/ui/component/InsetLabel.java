package dev.massuus.vaultpartyui.client.ui.component;

import static java.util.Objects.requireNonNull;

import java.util.function.Supplier;
import java.util.function.IntSupplier;
import com.mojang.blaze3d.vertex.PoseStack;
import iskallia.vault.client.gui.framework.element.LabelElement;
import iskallia.vault.client.gui.framework.render.spi.IElementRenderer;
import iskallia.vault.client.gui.framework.spatial.Spatials;
import iskallia.vault.client.gui.framework.text.LabelTextStyle;
import iskallia.vault.client.gui.style.GuiStyleColours;
import iskallia.vault.client.gui.style.InsetInk;
import net.minecraft.network.chat.TextComponent;

/** Inset panels have their own contrast palette, independent of the window palette. */
public final class InsetLabel extends LabelElement<InsetLabel> {
    public InsetLabel(int x, int y, Supplier<String> text, boolean muted) {
        this(x, y, text, () -> muted ? InsetInk.current().name() : InsetInk.current().header());
    }
    public InsetLabel(int x, int y, Supplier<String> text, IntSupplier color) {
        super(Spatials.positionXY(x, y), () -> new TextComponent(requireNonNull(text.get())).withStyle(style ->
                style.withColor(color.getAsInt())), LabelTextStyle.defaultStyle());
    }
    @Override public void render(IElementRenderer renderer, PoseStack pose, int mouseX, int mouseY, float delta) {
        GuiStyleColours.drawWithOwnColours(() -> super.render(renderer, pose, mouseX, mouseY, delta));
    }
}
