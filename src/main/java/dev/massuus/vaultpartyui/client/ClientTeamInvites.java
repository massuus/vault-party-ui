package dev.massuus.vaultpartyui.client;

import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.TranslatableComponent;

/** Waits for the server's team sync before inviting, even after the UI closes. */
public final class ClientTeamInvites {
    private static Pending pending;

    private ClientTeamInvites() {
    }

    public static boolean isCreatingTeam() {
        return pending != null;
    }

    public static boolean invite(UUID targetId, String targetName) {
        Minecraft client = Minecraft.getInstance();
        ClientPacketListener connection = client.getConnection();
        if (pending != null || client.player == null || connection == null || targetId == null
                || targetId.equals(client.player.getUUID()) || targetName == null
                || !targetName.matches("[A-Za-z0-9_]{1,16}") || connection.getPlayerInfo(targetId) == null
                || PartyTeamCompat.currentTeam().contains(targetId) || !PartyTeamCompat.canCreateOrInvite()) return false;
        if (PartyTeamCompat.currentTeam().members().isEmpty()) {
            pending = new Pending(targetId, targetName, connection);
            client.player.chat("/the_vault team create");
            client.player.displayClientMessage(new TranslatableComponent("screen.vaultpartyui.team_creating", targetName), false);
        } else {
            client.player.chat("/the_vault team invite " + targetName);
        }
        return true;
    }

    public static void tick(Minecraft client) {
        Pending request = pending;
        if (request == null) return;
        if (client.player == null || client.getConnection() != request.connection) {
            pending = null;
            return;
        }
        if (request.connection.getPlayerInfo(request.targetId) == null) {
            finish(client, "screen.vaultpartyui.team_target_offline");
        } else if (!PartyTeamCompat.currentTeam().members().isEmpty()) {
            pending = null;
            if (PartyTeamCompat.currentTeam().contains(request.targetId)) return;
            if (PartyTeamCompat.canInvite()) {
                client.player.chat("/the_vault team invite " + request.targetName);
                client.player.displayClientMessage(new TranslatableComponent("screen.vaultpartyui.team_invite_requested", request.targetName), false);
            } else {
                client.player.displayClientMessage(new TranslatableComponent("screen.vaultpartyui.team_invite_unavailable"), false);
            }
        } else if (--request.ticksRemaining <= 0) {
            finish(client, "screen.vaultpartyui.team_create_timeout");
        }
    }

    private static void finish(Minecraft client, String messageKey) {
        pending = null;
        client.player.displayClientMessage(new TranslatableComponent(messageKey), false);
    }

    private static final class Pending {
        private final UUID targetId;
        private final String targetName;
        private final ClientPacketListener connection;
        private int ticksRemaining = 200;

        private Pending(UUID targetId, String targetName, ClientPacketListener connection) {
            this.targetId = targetId;
            this.targetName = targetName;
            this.connection = connection;
        }
    }
}
