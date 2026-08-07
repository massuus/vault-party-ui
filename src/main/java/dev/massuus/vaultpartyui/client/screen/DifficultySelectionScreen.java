package dev.massuus.vaultpartyui.client.screen;

import java.util.Objects;

import javax.annotation.Nonnull;

import com.mojang.blaze3d.vertex.PoseStack;

import iskallia.vault.world.VaultDifficulty;
import iskallia.vault.world.data.ServerVaults;
import iskallia.vault.world.data.WorldSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.TranslatableComponent;

final class DifficultySelectionScreen extends Screen {
    private static final int PANEL_WIDTH = 230;
    private static final int BUTTON_WIDTH = 190;
    private static final int BUTTON_HEIGHT = 20;
    private static final int BUTTON_GAP = 4;
    private final Screen parent;
    private boolean inVault;

    DifficultySelectionScreen(Screen parent) {
        super(new TranslatableComponent("screen.vaultpartyui.difficulty_title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        this.inVault = client.level != null && ServerVaults.isInVault(client.level);
        VaultDifficulty current = client.level == null || player == null
                ? null : WorldSettings.get(client.level).getPlayerDifficulty(player.getUUID());
        VaultDifficulty[] difficulties = VaultDifficulty.getOrderedDifficulties();
        int panelHeight = 54 + difficulties.length * (BUTTON_HEIGHT + BUTTON_GAP);
        int x = this.width / 2 - BUTTON_WIDTH / 2;
        int y = this.height / 2 - panelHeight / 2 + 38;

        for (VaultDifficulty difficulty : difficulties) {
            Button button = addRenderableWidget(new Button(x, y, BUTTON_WIDTH, BUTTON_HEIGHT,
                    Objects.requireNonNull(difficulty.getDisplayName()), ignored -> select(difficulty)));
            button.active = !this.inVault && difficulty != current;
            y += BUTTON_HEIGHT + BUTTON_GAP;
        }
    }

    private void select(VaultDifficulty difficulty) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && !this.inVault) {
            player.chat("/the_vault local_difficulty " + player.getGameProfile().getName() + " " + difficulty.getKey());
            Minecraft.getInstance().setScreen(this.parent);
        }
    }

    @Override
    public void render(@Nonnull PoseStack poseStack, int mouseX, int mouseY, float partialTick) {
        renderBackground(poseStack);
        VaultDifficulty[] difficulties = VaultDifficulty.getOrderedDifficulties();
        int panelHeight = 54 + difficulties.length * (BUTTON_HEIGHT + BUTTON_GAP);
        int panelX = this.width / 2 - PANEL_WIDTH / 2;
        int panelY = this.height / 2 - panelHeight / 2;
        GuiComponent.fill(poseStack, panelX, panelY, panelX + PANEL_WIDTH, panelY + panelHeight, 0xEE111111);
        GuiComponent.fill(poseStack, panelX, panelY, panelX + PANEL_WIDTH, panelY + 1, 0xFFE3C38C);
        GuiComponent.drawCenteredString(poseStack, Objects.requireNonNull(this.font), Objects.requireNonNull(this.title), this.width / 2, panelY + 12, 0xFFFFFF);
        if (this.inVault) {
            GuiComponent.drawCenteredString(poseStack, Objects.requireNonNull(this.font),
                    Objects.requireNonNull(new TranslatableComponent("screen.vaultpartyui.difficulty_in_vault")), this.width / 2, panelY + 26, 0xFF7777);
        }
        super.render(poseStack, mouseX, mouseY, partialTick);
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(this.parent);
    }
}
