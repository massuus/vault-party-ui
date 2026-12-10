package dev.massuus.vaultpartyui.client.storage;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import dev.massuus.vaultpartyui.client.party.model.AutoAcceptMode;
import dev.massuus.vaultpartyui.client.party.model.RememberedPlayer;

/** Immutable persisted data; operation queues and session caches never belong here. */
public record PartyUiData(AutoAcceptMode autoAcceptMode, Set<UUID> favorites, List<RememberedPlayer> previousParty) {
    public PartyUiData {
        favorites = Collections.unmodifiableSet(new LinkedHashSet<>(favorites));
        previousParty = List.copyOf(previousParty);
    }
    public static PartyUiData defaults() { return new PartyUiData(AutoAcceptMode.OFF, Set.of(), List.of()); }
}
