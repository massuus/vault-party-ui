package dev.massuus.vaultpartyui.client.ui.component;

import static java.util.Objects.requireNonNull;

import java.util.List;
import com.mojang.blaze3d.vertex.PoseStack;
import iskallia.vault.client.gui.framework.render.ScreenTooltipRenderer;
import iskallia.vault.client.gui.framework.render.TooltipDirection;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Keep VH tooltip rendering, wrapping text to the available GUI space. */
public final class PartyTooltipRenderer extends ScreenTooltipRenderer {
    private static final int MAX_WIDTH = 220;
    private static final int SCREEN_MARGIN = 24;

    public PartyTooltipRenderer(Screen screen) { super(screen); }

    @Override public void renderTooltip(PoseStack pose, Component text, int x, int y, TooltipDirection direction) {
        renderComponentTooltip(pose, List.of(text), x, y, direction);
    }

    @Override public void renderComponentTooltip(PoseStack pose, List<Component> text, int x, int y, TooltipDirection direction) {
        int width = Math.max(1, Math.min(MAX_WIDTH, screen.width - SCREEN_MARGIN));
        var font = Minecraft.getInstance().font;
        List<FormattedCharSequence> lines = text.stream().flatMap(line -> font.split(requireNonNull(line), width).stream()).toList();
        super.renderTooltip(pose, lines, x, y, direction);
    }
}
