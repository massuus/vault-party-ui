package dev.massuus.vaultpartyui.client.party;

import java.time.Duration;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** Correlates only recent individual invitations with VH's exact rejection text. */
public final class InviteResponseTracker {
    private static final long RESPONSE_WINDOW_MS = Duration.ofSeconds(5).toMillis();
    private static final String ALREADY_PARTIED = " is already in a party.";
    private final Map<String, Attempt> pending = new HashMap<>();

    public void sent(String name, String displayName, long now) {
        expire(now);
        pending.put(name.toLowerCase(Locale.ROOT), new Attempt(name, displayName + ALREADY_PARTIED, now + RESPONSE_WINDOW_MS));
    }

    public Optional<String> rejected(String text, boolean serverLiteral, long now) {
        expire(now);
        if (!serverLiteral) return Optional.empty();
        var matches = pending.entrySet().stream().filter(entry -> entry.getValue().rejection().equals(text)).toList();
        if (matches.size() != 1) return Optional.empty();
        Attempt attempt = pending.remove(matches.get(0).getKey());
        return Optional.of(attempt.name());
    }

    public void expire(long now) { pending.values().removeIf(attempt -> now >= attempt.expiresAt()); }
    public void clear() { pending.clear(); }
    private record Attempt(String name, String rejection, long expiresAt) { }
}
