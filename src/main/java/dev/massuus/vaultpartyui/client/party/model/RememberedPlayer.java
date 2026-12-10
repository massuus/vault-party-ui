package dev.massuus.vaultpartyui.client.party.model;

import java.util.UUID;

public record RememberedPlayer(UUID id, String name) {
    public boolean isValid() { return id != null && name != null && name.matches("[A-Za-z0-9_]{1,16}") && !name.equalsIgnoreCase("offline"); }
}
