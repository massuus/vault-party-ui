package dev.massuus.vaultpartyui.client.ui.component;

import static java.util.Objects.requireNonNull;

import com.mojang.blaze3d.vertex.PoseStack;
import iskallia.vault.client.gui.framework.element.NineSliceTextInputElement;
import iskallia.vault.client.gui.framework.render.spi.IElementRenderer;
import iskallia.vault.client.gui.style.GuiStyleColours;
import iskallia.vault.client.gui.style.InsetInk;
import net.minecraft.client.Minecraft;

public class InsetTextInput extends NineSliceTextInputElement<InsetTextInput> {
    public InsetTextInput(int x, int y, int width, int height) {
        super(NativeUi.bounds(x, y, width, height), InsetInk.current().inset(), Minecraft.getInstance().font);
    }
    @Override protected void renderCursor(IElementRenderer renderer, PoseStack pose, int textX, int textY) {
        int cursorX = textX + font.width(requireNonNull(text.substring(0, cursorPos)));
        renderer.renderColoredQuad(pose, textColor | 0xFF000000, cursorX, textY + font.lineHeight - 1, 0,
                font.width("_"), 1);
    }
    @Override protected void renderTextContent(IElementRenderer renderer, PoseStack pose) {
        boolean placeholder = showPlaceholder;
        if (isFocused()) showPlaceholder = false;
        try { super.renderTextContent(renderer, pose); }
        finally { showPlaceholder = placeholder; }
    }
    @Override public void render(IElementRenderer renderer, PoseStack pose, int mouseX, int mouseY, float delta) {
        textColor = InsetInk.current().header();
        disabledTextColor = InsetInk.current().name();
        GuiStyleColours.drawWithOwnColours(() -> super.render(renderer, pose, mouseX, mouseY, delta));
    }
}
