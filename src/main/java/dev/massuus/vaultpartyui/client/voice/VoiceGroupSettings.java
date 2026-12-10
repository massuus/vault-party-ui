package dev.massuus.vaultpartyui.client.voice;

import dev.massuus.vaultpartyui.client.integration.voicechat.VoiceChatIntegration.VoiceGroupType;

public record VoiceGroupSettings(String name, String password, VoiceGroupType type) { }
