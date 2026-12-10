package dev.massuus.vaultpartyui.client.players;

import java.util.UUID;
import dev.massuus.vaultpartyui.client.PartyUiClient;

public final class FavoritePlayers {
    private FavoritePlayers() { }
    public static boolean isFavorite(UUID id) { return id != null && PartyUiClient.storage().data().favorites().contains(id); }
    public static void toggleFavorite(UUID id) { setFavorite(id, !isFavorite(id)); }
    public static void setFavorite(UUID id, boolean favorite) { PartyUiClient.storage().setFavorite(id, favorite); }
}
