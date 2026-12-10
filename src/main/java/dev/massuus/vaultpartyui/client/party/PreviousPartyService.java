package dev.massuus.vaultpartyui.client.party;

import java.time.Duration;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import dev.massuus.vaultpartyui.client.party.model.RememberedPlayer;
import dev.massuus.vaultpartyui.client.storage.PartyUiStorage;

/** Remembers confirmed non-solo rosters independently of screen lifetime. */
public final class PreviousPartyService {
    private static final long CREATION_TIMEOUT_MS = Duration.ofSeconds(30).toMillis();
    private final PartyUiStorage storage;
    private final LongSupplier clock;
    private final Map<UUID, String> knownNames = new HashMap<>();
    private Set<UUID> restoring = Set.of();
    private boolean sawRestoredParty;
    private long creationDeadline;

    public PreviousPartyService(PartyUiStorage storage) { this(storage, System::currentTimeMillis); }
    public PreviousPartyService(PartyUiStorage storage, LongSupplier clock) { this.storage = storage; this.clock = clock; }

    public List<RememberedPlayer> members(UUID localId) {
        var uniqueNames = new LinkedHashMap<String, RememberedPlayer>();
        storage.data().previousParty().stream().filter(member -> !member.id().equals(localId))
                .forEach(member -> uniqueNames.putIfAbsent(member.name().toLowerCase(Locale.ROOT), member));
        return List.copyOf(uniqueNames.values());
    }

    public void observe(UUID localId, List<UUID> roster, Map<UUID, String> onlineNames) {
        onlineNames.forEach((id, name) -> { if (new RememberedPlayer(id, name).isValid()) knownNames.put(id, name); });
        if (localId == null) return;
        if (roster == null) {
            if (sawRestoredParty || clock.getAsLong() >= creationDeadline) cancelRestoration();
            return;
        }
        var others = new LinkedHashSet<>(roster);
        others.remove(null);
        others.remove(localId);
        if (!restoring.isEmpty()) {
            sawRestoredParty = true;
            if (restoring.containsAll(others) && !others.containsAll(restoring)) return;
            // All requested members joined, or a different group started.
            cancelRestoration();
        }
        if (others.isEmpty()) return;
        Map<UUID, String> rememberedNames = new HashMap<>();
        storage.data().previousParty().forEach(member -> rememberedNames.put(member.id(), member.name()));
        var snapshot = new LinkedHashMap<UUID, RememberedPlayer>();
        for (UUID id : others) {
            var member = new RememberedPlayer(id, knownNames.getOrDefault(id, rememberedNames.get(id)));
            if (!member.isValid()) return; // Do not save an incomplete roster with unresolved offline names.
            snapshot.put(id, member);
        }
        storage.rememberParty(List.copyOf(snapshot.values()));
    }

    public int restore(UUID localId, boolean alreadyPartied, Consumer<String> invite) {
        if (localId == null || alreadyPartied || !restoring.isEmpty()) return 0;
        List<RememberedPlayer> targets = members(localId);
        if (targets.isEmpty()) return 0;
        var ids = new LinkedHashSet<UUID>();
        targets.forEach(member -> ids.add(member.id()));
        restoring = Set.copyOf(ids);
        creationDeadline = clock.getAsLong() + CREATION_TIMEOUT_MS;
        sawRestoredParty = false;
        targets.forEach(member -> invite.accept(member.name()));
        return targets.size();
    }

    public void cancelRestoration() { restoring = Set.of(); sawRestoredParty = false; creationDeadline = 0; }
    public void resetSession() { knownNames.clear(); cancelRestoration(); }
}
