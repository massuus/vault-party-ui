package dev.massuus.vaultpartyui.client.ui.screen;

import dev.massuus.vaultpartyui.client.difficulty.DifficultyService;
import dev.massuus.vaultpartyui.client.ui.component.*;
import iskallia.vault.client.gui.button.VaultButtonTint;
import iskallia.vault.client.gui.framework.ScreenRenderers;
import iskallia.vault.client.gui.framework.ScreenTextures;
import iskallia.vault.client.gui.framework.element.NineSliceElement;
import iskallia.vault.client.gui.framework.screen.AbstractElementScreen;
import iskallia.vault.client.gui.framework.spatial.Spatials;
import iskallia.vault.world.VaultDifficulty;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import static dev.massuus.vaultpartyui.client.ui.component.NativeUi.*;

public final class DifficultyScreen extends AbstractElementScreen {
    private static final int WIDTH = 224;
    private static final int PADDING = 8;
    private static final int ROW = 22;
    private static final int LIST_TOP = 28;
    private static final int WINDOW_CHROME_HEIGHT = 64;
    private static final int LIST_CHROME_HEIGHT = 54;
    private static final int BUTTON_HEIGHT = 18;
    private static final int CLOSE_BOTTOM = 24;
    private final Screen parent;
    public DifficultyScreen(Screen parent) {
        super(tr("difficulty_title"), ScreenRenderers.getBuffered(), dev.massuus.vaultpartyui.client.ui.component.PartyTooltipRenderer::new);
        this.parent = parent;
    }
    @Override protected void init() {
        super.init(); removeAllElements();
        VaultDifficulty[] levels = VaultDifficulty.getOrderedDifficulties();
        int size = Math.min(WIDTH, width - PADDING * 2);
        int tall = Math.min(height - PADDING * 2, WINDOW_CHROME_HEIGHT + levels.length * ROW);
        setGuiSize(Spatials.size(size, tall));
        leftPos = (width - size) / 2;
        topPos = (height - tall) / 2;
        var root = addElement(new UiContainer(Spatials.size(size, tall)));
        root.layout(translateWorldSpatial());
        root.put(new NineSliceElement<>(Spatials.size(size, tall), ScreenTextures.DEFAULT_WINDOW_BACKGROUND));
        root.put(label(PADDING, PADDING, () -> UiTheme.text(tr("difficulty_title").getString())));
        var list = root.put(new ScrollingContent(PADDING, LIST_TOP, size - PADDING * 2, tall - LIST_CHROME_HEIGHT));
        // Difficulty definitions come from VH, not a copied list of modes.
        int y = 0;
        for (var level : levels) {
            var button = list.put(button(0, y, list.contentWidth(), BUTTON_HEIGHT, level::getDisplayName, () -> {
                if (DifficultyService.change(level)) onClose();
            }, VaultButtonTint.NEUTRAL));
            button.setDisabled(() -> DifficultyService.inVault() || level == DifficultyService.current());
            button.tooltip(() -> DifficultyService.inVault() ? tr("difficulty_in_vault") : level.getDisplayName());
            y += ROW;
        }
        root.put(button(PADDING, tall - CLOSE_BOTTOM, size - PADDING * 2, BUTTON_HEIGHT, () -> tr("disband_confirm_no"), this::onClose, VaultButtonTint.NEUTRAL));
        requestLayout();
    }
    @Override public void onClose() { Minecraft.getInstance().setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
}
