package dev.massuus.vaultpartyui.client.ui.model;

import java.util.UUID;

public record PlayerRowState(UUID id, String name, boolean online, boolean member, boolean self,
        boolean leader, boolean favorite, boolean voice, boolean joinableVoice, String difficulty, String status) { }
