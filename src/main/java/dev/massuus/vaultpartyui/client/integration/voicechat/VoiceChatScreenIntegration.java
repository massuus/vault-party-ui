package dev.massuus.vaultpartyui.client.integration.voicechat;

import dev.massuus.vaultpartyui.client.PartyUiClient;


import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Objects;

import dev.massuus.vaultpartyui.VaultPartyUiMod;
import net.minecraft.client.gui.components.Button;
import iskallia.vault.client.gui.button.VaultButtonWidget;
import iskallia.vault.client.gui.button.VaultButtonTint;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = VaultPartyUiMod.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class VoiceChatScreenIntegration {
    private static final int GROUP_HALF_WIDTH = 118;
    private static final int BUTTON_OFFSET_X = 74;
    private static final int DEFAULT_TOP = 32;
    private static final int BOTTOM_INSET = 27;
    private static final int FALLBACK_BOTTOM_INSET = 52;
    private static final int BUTTON_WIDTH = 88;
    private static final int BUTTON_HEIGHT = 20;
    private static final String VOICECHAT_GROUP_SCREEN = "de.maxhenkel.voicechat.gui.group.GroupScreen";

    private VoiceChatScreenIntegration() {
    }

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.InitScreenEvent.Post event) {
        Screen screen = event.getScreen();
        if (screen == null || !VOICECHAT_GROUP_SCREEN.equals(screen.getClass().getName())) {
            return;
        }

        int x = readInt(screen, "guiLeft", screen.width / 2 - GROUP_HALF_WIDTH) + BUTTON_OFFSET_X;
        int y = readInt(screen, "guiTop", DEFAULT_TOP) + readInt(screen, "ySize", 0) - BOTTOM_INSET;
        if (y <= 0) {
            y = screen.height - FALLBACK_BOTTOM_INSET;
        }

        Button button = new VaultButtonWidget(
                x,
                y,
                BUTTON_WIDTH,
                BUTTON_HEIGHT,
                new TranslatableComponent("screen.vaultpartyui.voicechat_party_button"),
                ignored -> PartyUiClient.invites().inviteVoiceGroup(),
                (pressed, poseStack, mouseX, mouseY) -> screen.renderTooltip(
                        poseStack,
                        new TranslatableComponent("screen.vaultpartyui.voicechat_party_tooltip"),
                        mouseX,
                        mouseY
                ),
                VaultButtonTint.NEUTRAL
        );
        button.active = VoiceChatIntegration.hasLocalVoiceGroup();
        event.addListener(button);
    }

    private static int readInt(Screen screen, String fieldName, int fallback) {
        Objects.requireNonNull(screen, "screen");
        Class<?> type = screen.getClass();
        while (type != null) {
            try {
                Field field = type.getDeclaredField(fieldName);
                field.setAccessible(true);
                return field.getInt(screen);
            } catch (NoSuchFieldException ignored) {
                type = type.getSuperclass();
            } catch (IllegalAccessException ignored) {
                break;
            }
        }

        String getterName = "get" + Character.toUpperCase(fieldName.charAt(0)) + fieldName.substring(1);
        try {
            Method method = screen.getClass().getMethod(getterName);
            Object value = method.invoke(screen);
            if (value instanceof Integer integer) {
                return integer;
            }
        } catch (ReflectiveOperationException ignored) {
        }
        return fallback;
    }
}
