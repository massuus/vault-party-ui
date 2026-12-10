package dev.massuus.vaultpartyui.client.players;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import dev.massuus.vaultpartyui.client.PartyUiClient;
import net.minecraft.client.Minecraft;

/** Session names for offline members; heads are rendered by VH's PlayerFaceElement. */
public final class PlayerDirectory {
    private static final Map<UUID, String> names = new HashMap<>();
    private PlayerDirectory() { }
    public static void update(Minecraft client) {
        var connection = client.getConnection();
        if (connection != null) connection.getOnlinePlayers().forEach(info ->
                names.put(info.getProfile().getId(), info.getProfile().getName()));
    }
    public static String name(UUID id) {
        if (names.containsKey(id)) return names.get(id);
        return PartyUiClient.storage().data().previousParty().stream().filter(member -> member.id().equals(id))
                .map(member -> member.name()).findFirst().orElse(null);
    }
    public static boolean online(UUID id) {
        var connection = Minecraft.getInstance().getConnection();
        return connection != null && id != null && connection.getPlayerInfo(id) != null;
    }
    public static void resetSession() { names.clear(); }
}
