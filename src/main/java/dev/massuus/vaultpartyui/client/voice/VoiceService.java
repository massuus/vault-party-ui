package dev.massuus.vaultpartyui.client.voice;

import java.util.UUID;
import java.time.Duration;
import dev.massuus.vaultpartyui.client.integration.voicechat.VoiceChatIntegration;
import iskallia.vault.client.data.ClientPartyData;
import net.minecraft.client.Minecraft;

public final class VoiceService {
    private static final int GAME_TICKS_PER_SECOND = 20;
    private static final int GROUP_TIMEOUT_TICKS = (int)Duration.ofSeconds(5).getSeconds() * GAME_TICKS_PER_SECOND;
    private int waitingTicks;
    private String pendingPlayer;
    private boolean inviteAfterCreation;

    public boolean invitePlayer(String name) { return VoiceChatIntegration.hasLocalVoiceGroup() && VoiceChatIntegration.invitePlayer(name); }
    public void leaveGroup() { VoiceChatIntegration.leaveGroup(); }
    public void resetSession() { cancelPendingGroup(); }
    public boolean isWaitingForGroup() { return waitingTicks > 0; }
    public void cancelPendingGroup() { waitingTicks = 0; pendingPlayer = null; inviteAfterCreation = false; }

    public boolean createGroup(VoiceGroupSettings settings, String target) {
        if (!VoiceChatIntegration.isConnected() || isWaitingForGroup() || VoiceChatIntegration.hasLocalVoiceGroup()) return false;
        if (!VoiceChatIntegration.createVoiceGroup(settings.name(), settings.password(), settings.type())) return false;
        pendingPlayer = target;
        inviteAfterCreation = true;
        waitingTicks = GROUP_TIMEOUT_TICKS;
        return true;
    }

    public boolean joinGroup(UUID id, String password) {
        if (!VoiceChatIntegration.isConnected() || isWaitingForGroup() || VoiceChatIntegration.hasLocalVoiceGroup() || !VoiceChatIntegration.joinVoiceGroup(id, password)) return false;
        pendingPlayer = null;
        inviteAfterCreation = false;
        waitingTicks = GROUP_TIMEOUT_TICKS;
        return true;
    }

    public void tick() {
        if (!isWaitingForGroup()) return;
        if (!VoiceChatIntegration.isConnected()) { cancelPendingGroup(); return; }
        if (VoiceChatIntegration.hasLocalVoiceGroup()) {
            String target = pendingPlayer;
            boolean invite = inviteAfterCreation;
            cancelPendingGroup();
            if (invite) { if (target == null) inviteParty(); else invitePlayer(target); }
        } else if (--waitingTicks <= 0) cancelPendingGroup();
    }

    public void inviteParty() {
        var client = Minecraft.getInstance();
        var player = client.player;
        var connection = client.getConnection();
        if (player == null || connection == null || !VoiceChatIntegration.hasLocalVoiceGroup()) return;
        var party = ClientPartyData.getParty(player.getUUID());
        if (party == null) return;
        var voice = VoiceChatIntegration.getLocalVoiceGroupMemberIds();
        for (UUID id : party.getMembers()) {
            if (id == null) continue;
            var info = connection.getPlayerInfo(id);
            if (!id.equals(player.getUUID()) && !voice.contains(id) && info != null) invitePlayer(info.getProfile().getName());
        }
    }
}
