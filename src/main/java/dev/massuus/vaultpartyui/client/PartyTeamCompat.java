package dev.massuus.vaultpartyui.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Optional client team data, without linking newer Vault classes on older packs. */
public final class PartyTeamCompat {
    private static final Class<?> DATA = findData();
    private static final Team EMPTY = new Team("", List.of(), Set.of());

    private PartyTeamCompat() {
    }

    private static Class<?> findData() {
        try {
            return Class.forName("iskallia.vault.client.data.ClientTeamData");
        } catch (ClassNotFoundException absent) {
            return null;
        }
    }

    public static Team currentTeam() {
        if (DATA == null) return EMPTY;
        try {
            List<Member> members = new ArrayList<>();
            for (Object member : (List<?>) DATA.getMethod("getMembers").invoke(null)) {
                Class<?> type = member.getClass();
                members.add(new Member((UUID) type.getMethod("playerId").invoke(member),
                        (String) type.getMethod("name").invoke(member)));
            }
            Set<String> sharing = ((Set<?>) DATA.getMethod("getSharing").invoke(null)).stream()
                    .map(value -> ((Enum<?>) value).name()).collect(Collectors.toSet());
            return new Team((String) DATA.getMethod("getTeamName").invoke(null), List.copyOf(members), Set.copyOf(sharing));
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Cannot read Vault Hunters team data", exception);
        }
    }

    public static int maxTeamSize() {
        if (DATA == null) return 0;
        try {
            return (Integer) DATA.getMethod("getMaxTeamSize").invoke(null);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Cannot read Vault Hunters team size", exception);
        }
    }

    public static boolean canInvite() {
        Team team = currentTeam();
        int limit = maxTeamSize();
        return !team.members().isEmpty() && (limit <= 0 || team.members().size() < limit);
    }

    public static boolean canCreateOrInvite() {
        return DATA != null && (currentTeam().members().isEmpty() || canInvite());
    }

    public record Member(UUID id, String name) {
    }

    public record Team(String name, List<Member> members, Set<String> sharing) {
        public boolean contains(UUID playerId) {
            return members.stream().anyMatch(member -> member.id().equals(playerId));
        }

        public boolean hasPairIn(List<UUID> partyMembers) {
            return partyMembers != null && members.stream().filter(member -> partyMembers.contains(member.id())).limit(2).count() == 2;
        }
    }
}
