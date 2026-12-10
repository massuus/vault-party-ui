package dev.massuus.vaultpartyui.client.screen;

import java.util.List;
import java.util.UUID;
import dev.massuus.vaultpartyui.client.PartyTeamCompat.Team;

/** Restrictions the client can establish from its own synced team. Other teams remain server-validated. */
final class PartyRules {
    private PartyRules() {
    }

    static boolean leaveLocked(boolean modern, UUID localId, List<UUID> members, Team team) {
        return modern && team.contains(localId) && members != null && members.contains(localId) && team.hasPairIn(members);
    }

    static boolean disbandLocked(boolean modern, List<UUID> members, Team team) {
        return modern && team.hasPairIn(members);
    }

    static boolean removeLocked(boolean modern, UUID targetId, List<UUID> members, Team team) {
        return modern && team.contains(targetId) && team.hasPairIn(members);
    }
}
