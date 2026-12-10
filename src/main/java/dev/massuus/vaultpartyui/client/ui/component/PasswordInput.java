package dev.massuus.vaultpartyui.client.ui.component;

import com.mojang.blaze3d.vertex.PoseStack;
import iskallia.vault.client.gui.framework.render.spi.IElementRenderer;

/** Mask the native input without replacing its selection, clipboard, or editing behavior. */
public final class PasswordInput extends InsetTextInput {
    public PasswordInput(int x, int y, int width, int height) { super(x, y, width, height); }
    @Override public void render(IElementRenderer renderer, PoseStack pose, int mouseX, int mouseY, float delta) {
        String actual = text;
        text = "*".repeat(actual.length());
        try { super.render(renderer, pose, mouseX, mouseY, delta); }
        finally { text = actual; }
    }
    @Override protected int getCharIndexAtPosition(int x) {
        String actual = text;
        text = "*".repeat(actual.length());
        try { return super.getCharIndexAtPosition(x); }
        finally { text = actual; }
    }
    @Override protected void updateDisplayPos() {
        String actual = text;
        text = "*".repeat(actual.length());
        try { super.updateDisplayPos(); }
        finally { text = actual; }
    }
}
