package dev.massuus.vaultpartyui.client.ui.component;

import static java.util.Objects.requireNonNull;

import com.mojang.blaze3d.vertex.PoseStack;
import iskallia.vault.client.gui.framework.element.ClickableLabelElement;
import iskallia.vault.client.gui.framework.render.spi.IElementRenderer;
import iskallia.vault.client.gui.framework.spatial.Spatials;
import iskallia.vault.client.gui.framework.text.LabelTextStyle;
import iskallia.vault.client.gui.style.GuiStyleColours;
import iskallia.vault.client.gui.style.InsetInk;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.network.chat.TextColor;

public final class InsetAction extends ClickableLabelElement {
    public InsetAction(int x, int y, String text, Runnable action) {
        this(x, y, text, action, true);
    }
    public InsetAction(int x, int y, String text, Runnable action, boolean underlined) {
        super(Spatials.positionXY(x, y), new TextComponent(requireNonNull(text)), TextColor.fromRgb(InsetInk.current().header()),
                TextColor.fromRgb(InsetInk.current().headerHover()), TextColor.fromRgb(InsetInk.current().quiet()),
                LabelTextStyle.defaultStyle(), action, !underlined);
    }
    @Override public void render(IElementRenderer renderer, PoseStack pose, int mouseX, int mouseY, float delta) {
        GuiStyleColours.drawWithOwnColours(() -> super.render(renderer, pose, mouseX, mouseY, delta));
    }
}
