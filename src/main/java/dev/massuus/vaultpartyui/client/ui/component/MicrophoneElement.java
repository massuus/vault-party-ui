package dev.massuus.vaultpartyui.client.ui.component;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import iskallia.vault.client.gui.framework.element.spi.AbstractSpatialElement;
import iskallia.vault.client.gui.framework.element.spi.IRenderedElement;
import iskallia.vault.client.gui.framework.render.spi.IElementRenderer;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;

/** Uses the installed voice mod's microphone art, tinted for the active VH palette. */
public final class MicrophoneElement extends AbstractSpatialElement<MicrophoneElement> implements IRenderedElement {
    @javax.annotation.Nonnull private static final ResourceLocation TEXTURE = new ResourceLocation("voicechat", "textures/icons/microphone.png");
    private static final int TEXTURE_SIZE = 16;
    private boolean visible = true;
    @Override public boolean isVisible() { return visible; }
    @Override public void setVisible(boolean visible) { this.visible = visible; }
    public MicrophoneElement(int x, int y, int size) { super(NativeUi.bounds(x, y, size, size)); tooltip(() -> NativeUi.tr("tip_voice_group_member")); }
    @Override public void render(IElementRenderer renderer, PoseStack pose, int mouseX, int mouseY, float delta) {
        renderer.end();
        int color = iskallia.vault.client.gui.style.InsetInk.current().header();
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, TEXTURE);
        RenderSystem.setShaderColor(((color >> 16) & 255) / 255f, ((color >> 8) & 255) / 255f, (color & 255) / 255f, 1);
        pose.pushPose();
        pose.translate(x(), y(), z());
        pose.scale(width() / (float)TEXTURE_SIZE, height() / (float)TEXTURE_SIZE, 1);
        GuiComponent.blit(pose, 0, 0, 0f, 0f, TEXTURE_SIZE, TEXTURE_SIZE, TEXTURE_SIZE, TEXTURE_SIZE);
        pose.popPose();
        RenderSystem.setShaderColor(1, 1, 1, 1);
        renderer.begin();
    }
}
