package dev.massuus.vaultpartyui.client.ui.model;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import dev.massuus.vaultpartyui.client.difficulty.DifficultyService;
import dev.massuus.vaultpartyui.client.integration.voicechat.VoiceChatIntegration;
import dev.massuus.vaultpartyui.client.players.FavoritePlayers;
import dev.massuus.vaultpartyui.client.players.PlayerDirectory;
import iskallia.vault.client.data.ClientPartyData;
import iskallia.vault.world.data.VaultPartyData.Party;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;

/** Immutable display snapshot; reads game state without sending actions. */
public record PartyScreenState(
        List<PlayerRowState> members,
        List<PlayerRowState> online,
        List<PlayerRowState> voiceGuests,
        boolean inParty,
        boolean leader) {

    public static PartyScreenState capture(String query) {
        var client = Minecraft.getInstance();
        var player = client.player;
        var connection = client.getConnection();
        if (player == null || connection == null) {
            return new PartyScreenState(List.of(), List.of(), List.of(), false, false);
        }

        PlayerDirectory.update(client);
        UUID localId = player.getUUID();
        Party party = ClientPartyData.getParty(localId);
        Set<UUID> voiceMembers = VoiceChatIntegration.getLocalVoiceGroupMemberIds();

        List<PlayerRowState> members = readPartyMembers(party, localId, voiceMembers);
        List<PlayerRowState> allOnline = readOnlinePlayers(connection, party, localId, voiceMembers);
        List<PlayerRowState> matchingPlayers = matchingPlayers(allOnline, query);
        List<PlayerRowState> guests = voiceGuests(allOnline);
        boolean isLeader = party != null && party.isLeader(localId);
        return new PartyScreenState(members, matchingPlayers, guests, party != null, isLeader);
    }

    private static List<PlayerRowState> readPartyMembers(Party party, UUID localId, Set<UUID> voiceMembers) {
        if (party == null) {
            return List.of();
        }

        var members = new ArrayList<PlayerRowState>();
        for (UUID id : party.getMembers()) {
            members.add(playerRow(id, localId, true, party.isLeader(id), voiceMembers.contains(id)));
        }

        // Voice members first, then the leader, then names in alphabetical order.
        members.sort(Comparator.comparing((PlayerRowState row) -> row.voice()).reversed()
                .thenComparing(row -> !row.leader())
                .thenComparing(row -> sortableName(row)));
        return List.copyOf(members);
    }

    private static List<PlayerRowState> readOnlinePlayers(ClientPacketListener connection,
            Party party, UUID localId, Set<UUID> voiceMembers) {
        var players = new ArrayList<PlayerRowState>();
        for (var info : connection.getOnlinePlayers()) {
            UUID id = info.getProfile().getId();
            if (id.equals(localId)) {
                continue;
            }

            boolean member = party != null && party.hasMember(id);
            boolean leader = party != null && party.isLeader(id);
            players.add(playerRow(id, localId, member, leader, voiceMembers.contains(id)));
        }
        return players;
    }

    private static List<PlayerRowState> matchingPlayers(List<PlayerRowState> players, String query) {
        String search = query.toLowerCase(Locale.ROOT);
        var matching = new ArrayList<PlayerRowState>();
        for (PlayerRowState player : players) {
            if (player.name().toLowerCase(Locale.ROOT).contains(search)) {
                matching.add(player);
            }
        }

        matching.sort(Comparator.comparing((PlayerRowState row) -> row.favorite()).reversed()
                .thenComparing(row -> row.name(), String.CASE_INSENSITIVE_ORDER));
        return List.copyOf(matching);
    }

    private static List<PlayerRowState> voiceGuests(List<PlayerRowState> players) {
        var guests = new ArrayList<PlayerRowState>();
        for (PlayerRowState player : players) {
            if (player.voice() && !player.member()) {
                guests.add(player);
            }
        }
        guests.sort(Comparator.comparing(row -> row.name(), String.CASE_INSENSITIVE_ORDER));
        return List.copyOf(guests);
    }

    private static String sortableName(PlayerRowState player) {
        return player.name() == null ? "" : player.name().toLowerCase(Locale.ROOT);
    }

    private static PlayerRowState playerRow(UUID id, UUID localId,
            boolean member, boolean leader, boolean inVoiceGroup) {
        boolean self = id.equals(localId);
        boolean favorite = FavoritePlayers.isFavorite(id);
        boolean joinableVoice = VoiceChatIntegration.getPlayerVoiceGroupId(id) != null;

        return new PlayerRowState(
                id, PlayerDirectory.name(id), PlayerDirectory.online(id),
                member, self, leader, favorite, inVoiceGroup, joinableVoice,
                DifficultyService.displayName(id), memberStatus(id));
    }

    private static String memberStatus(UUID id) {
        var member = ClientPartyData.getCachedMember(id);
        if (member == null || member.status == null) {
            return "NORMAL";
        }
        return member.status.name();
    }
}
