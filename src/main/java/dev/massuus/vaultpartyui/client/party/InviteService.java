package dev.massuus.vaultpartyui.client.party;

import static java.util.Objects.requireNonNull;

import java.time.Duration;
import java.util.UUID;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import dev.massuus.vaultpartyui.client.players.FavoritePlayers;
import dev.massuus.vaultpartyui.client.integration.vault.VaultInvites;
import dev.massuus.vaultpartyui.client.integration.vault.VaultPartyClient;
import dev.massuus.vaultpartyui.client.integration.voicechat.VoiceChatIntegration;
import iskallia.vault.client.data.ClientPartyData;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.network.chat.ChatType;
import net.minecraft.world.scores.PlayerTeam;

/** Shared invite actions, correlated individual rejection fallback, and confirmed leave/accept. */
public final class InviteService {
    private static final long RECENT_REQUEST_MS = Duration.ofSeconds(8).toMillis();
    private final java.util.Map<String, Long> recentRequests = new java.util.HashMap<>();
    private static final long DEPARTURE_TIMEOUT_MS = Duration.ofSeconds(5).toMillis();
    private final InviteResponseTracker responses = new InviteResponseTracker();
    private final PartySwitchService switches;
    private final LongSupplier clock;
    private Acceptance acceptance;

    public InviteService(PartySwitchService switches) {
        this(switches, System::currentTimeMillis);
    }

    public InviteService(PartySwitchService switches, LongSupplier clock) {
        this.switches = switches;
        this.clock = clock;
    }

    public void inviteAll() {
        responses.clear();
        VaultPartyClient.inviteAll();
    }

    public void inviteNearby() {
        responses.clear();
        VaultPartyClient.inviteNearby();
    }

    public void inviteFavorites() {
        inviteMatching(FavoritePlayers::isFavorite);
    }

    public void inviteVoiceGroup() {
        var members = VoiceChatIntegration.getLocalVoiceGroupMemberIds();
        inviteMatching(members::contains);
    }

    /** Only this individual UI path is eligible for switch-request fallback. */
    public void invitePlayer(String name) {
        Minecraft client = Minecraft.getInstance();
        var player = client.player;
        var connection = client.getConnection();
        if (!VaultPartyClient.validName(name) || player == null || connection == null) {
            return;
        }
        var info = connection.getOnlinePlayers().stream()
                .filter(p -> p.getProfile().getName().equalsIgnoreCase(name)).findFirst().orElse(null);
        if (info == null || info.getProfile().getId().equals(player.getUUID())) {
            return;
        }
        var party = ClientPartyData.getParty(player.getUUID());
        if (party != null && party.hasMember(info.getProfile().getId())) {
            return;
        }

        String actualName = requireNonNull(info.getProfile().getName());
        String display = PlayerTeam.formatNameForTeam(info.getTeam(), new TextComponent(actualName)).getString();
        VaultPartyClient.invite(actualName);
        // ClientChatEvent may invalidate older attempts during command dispatch.
        responses.sent(actualName, display, clock.getAsLong());
        recentRequests.put(actualName.toLowerCase(java.util.Locale.ROOT), clock.getAsLong() + RECENT_REQUEST_MS);
    }

    /** Restore/bulk/protocol actions never trigger automatic switch requests. */
    public void inviteWithoutSwitch(String name) {
        responses.clear();
        VaultPartyClient.invite(name);
    }

    private void inviteMatching(Predicate<UUID> predicate) {
        responses.clear();
        var client = Minecraft.getInstance();
        var player = client.player;
        var connection = client.getConnection();
        if (player == null || connection == null) {
            return;
        }
        var party = ClientPartyData.getParty(player.getUUID());
        for (var info : connection.getOnlinePlayers()) {
            var profile = info.getProfile();
            UUID id = profile.getId();
            if (id.equals(player.getUUID()) || (party != null && party.hasMember(id))) {
                continue;
            }
            if (predicate.test(id)) {
                VaultPartyClient.invite(profile.getName());
            }
        }
    }

    public void onChat(Component message, ChatType type) {
        boolean literal = type == ChatType.SYSTEM && message instanceof TextComponent && message.getSiblings().isEmpty();
        responses.rejected(message.getString(), literal, clock.getAsLong()).ifPresent(switches::sendRequest);
    }
    public void onManualPartyCommand() {
        responses.clear();
    }

    public boolean respond(UUID id, boolean accepted) {
        boolean currentInvite = id != null && id.equals(VaultInvites.getInviteId());
        if (!currentInvite || switches.isSwitching() || acceptance != null) {
            return false;
        }
        var player = Minecraft.getInstance().player;
        if (player == null) {
            return false;
        }
        if (!accepted || ClientPartyData.getParty(player.getUUID()) == null) {
            return VaultInvites.respond(id, accepted);
        }

        acceptance = new Acceptance(id, clock.getAsLong() + DEPARTURE_TIMEOUT_MS);
        VaultPartyClient.leave();
        return true;
    }

    public void tick(Minecraft client) {
        var player = client.player;
        if (player == null || client.getConnection() == null) {
            resetSession();
            return;
        }
        responses.expire(clock.getAsLong());
        recentRequests.values().removeIf(until -> until <= clock.getAsLong());
        if (acceptance != null) {
            updatePendingAcceptance(player.getUUID());
            return;
        }
        autoAcceptIfAllowed(client, player.getUUID());
    }

    private void updatePendingAcceptance(UUID localId) {
        boolean timedOut = clock.getAsLong() >= acceptance.expiresAt();
        if (timedOut || !acceptance.id().equals(VaultInvites.getInviteId())) {
            acceptance = null;
        } else if (ClientPartyData.getParty(localId) == null) {
            VaultInvites.respond(acceptance.id(), true);
            acceptance = null;
        }
    }

    private void autoAcceptIfAllowed(Minecraft client, UUID localId) {
        if (!switches.isSwitching() && ClientPartyData.getParty(localId) == null
                && VaultInvites.hasPendingInvite()
                && PartySettings.shouldAutoAcceptInvite(client, VaultInvites.getInviterName())) {
            VaultInvites.respond(VaultInvites.getInviteId(), true);
        }
    }

    public boolean recentlyRequested(String name) {
        if (name == null) {
            return false;
        }
        long until = recentRequests.getOrDefault(name.toLowerCase(java.util.Locale.ROOT), 0L);
        return until > clock.getAsLong();
    }

    public void resetSession() {
        responses.clear();
        acceptance = null;
        recentRequests.clear();
    }

    public boolean isAccepting() {
        return acceptance != null;
    }

    private record Acceptance(UUID id, long expiresAt) { }
}
