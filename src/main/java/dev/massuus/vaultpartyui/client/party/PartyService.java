package dev.massuus.vaultpartyui.client.party;

import dev.massuus.vaultpartyui.client.integration.vault.VaultPartyClient;

/** Party actions shared by UI entry points; server state confirms the outcome. */
public final class PartyService {
    public void create() { VaultPartyClient.create(); }
    public void leave() { VaultPartyClient.leave(); }
    public void disband() { VaultPartyClient.disband(); }
    public void removeMember(String name) { VaultPartyClient.remove(name); }
}
