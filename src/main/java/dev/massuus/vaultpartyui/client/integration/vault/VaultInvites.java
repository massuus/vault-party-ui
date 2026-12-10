package dev.massuus.vaultpartyui.client.integration.vault;

import java.util.UUID;
import iskallia.vault.client.data.ClientInviteState;
import iskallia.vault.network.message.ServerboundInviteResponseMessage;
import iskallia.vault.world.data.PlayerInviteTracker.InviteKind;

/** Direct, party-only access to the pinned VH invitation API. */
public final class VaultInvites {
    private VaultInvites() { }

    public static boolean hasPendingInvite() {
        return ClientInviteState.hasPendingInvite() && ClientInviteState.getKind() == InviteKind.PARTY;
    }

    public static UUID getInviteId() { return hasPendingInvite() ? ClientInviteState.getInviteId() : null; }
    public static String getInviterName() { return hasPendingInvite() ? ClientInviteState.getInviterName() : null; }

    public static boolean respond(UUID id, boolean accepted) {
        if (id == null || !id.equals(getInviteId())) return false;
        ServerboundInviteResponseMessage.send(id, accepted);
        ClientInviteState.clearInvite(InviteKind.PARTY);
        return true;
    }
}
