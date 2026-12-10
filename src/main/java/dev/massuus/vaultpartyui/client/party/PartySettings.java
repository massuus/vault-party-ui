package dev.massuus.vaultpartyui.client.party;

import dev.massuus.vaultpartyui.client.PartyUiClient;
import dev.massuus.vaultpartyui.client.party.model.AutoAcceptMode;
import dev.massuus.vaultpartyui.client.players.FavoritePlayers;
import net.minecraft.client.Minecraft;

public final class PartySettings {
    private PartySettings() { }
    public static AutoAcceptMode getAutoAcceptMode() { return PartyUiClient.storage().data().autoAcceptMode(); }
    public static void setAutoAcceptMode(AutoAcceptMode mode) { PartyUiClient.storage().setAutoAcceptMode(mode); }
    public static void cycleAutoAcceptMode() { setAutoAcceptMode(getAutoAcceptMode().next()); }

    public static boolean shouldAutoAcceptInvite(Minecraft client, String inviterName) {
        var connection = client == null ? null : client.getConnection();
        return switch (getAutoAcceptMode()) {
            case OFF -> false;
            case ALL -> true;
            case FAVORITES_ONLY -> connection != null && inviterName != null
                    && connection.getOnlinePlayers().stream()
                    .anyMatch(info -> info.getProfile().getName().equalsIgnoreCase(inviterName)
                            && FavoritePlayers.isFavorite(info.getProfile().getId()));
        };
    }
}
