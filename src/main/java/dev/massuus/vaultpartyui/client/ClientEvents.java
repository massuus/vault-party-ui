package dev.massuus.vaultpartyui.client;

import dev.massuus.vaultpartyui.VaultPartyUiMod;
import dev.massuus.vaultpartyui.client.ui.screen.PartyScreen;
import dev.massuus.vaultpartyui.client.integration.vault.VaultPartyClient;
import dev.massuus.vaultpartyui.client.difficulty.DifficultyService;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ClientChatEvent;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Forwards input and lifecycle events; feature logic belongs to services. */
@Mod.EventBusSubscriber(modid = VaultPartyUiMod.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ClientEvents {
    private ClientEvents() { }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft client = Minecraft.getInstance();
        while (KeyBindings.OPEN_PARTY_UI.consumeClick()) {
            if (client.player != null) client.setScreen(new PartyScreen(client.screen));
        }
        while (KeyBindings.CREATE_AND_INVITE_ALL.consumeClick()) PartyUiClient.invites().inviteAll();
        while (KeyBindings.CREATE_AND_INVITE_FAVORITES.consumeClick()) PartyUiClient.invites().inviteFavorites();
        while (KeyBindings.INVITE_NEARBY.consumeClick()) PartyUiClient.invites().inviteNearby();
        PartyUiClient.tick(client);
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggedOutEvent event) {
        PartyUiClient.resetSession();
    }

    @SubscribeEvent
    public static void onChat(ClientChatReceivedEvent event) {
        if (PartyUiClient.switches().onChat(event.getMessage())) event.setCanceled(true);
        else PartyUiClient.invites().onChat(event.getMessage(), event.getType());
    }

    @SubscribeEvent
    public static void onCommand(ClientChatEvent event) {
        DifficultyService.onCommand(event.getMessage());
        if (PartyUiClient.switches().onCommand(event.getMessage())) event.setCanceled(true);
        else if (!VaultPartyClient.isDispatching()
                && event.getMessage().toLowerCase(java.util.Locale.ROOT).startsWith("/party ")) {
            PartyUiClient.invites().onManualPartyCommand();
        }
    }
}
