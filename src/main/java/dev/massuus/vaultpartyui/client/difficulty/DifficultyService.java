package dev.massuus.vaultpartyui.client.difficulty;

import dev.massuus.vaultpartyui.client.players.PlayerDirectory;
import dev.massuus.vaultpartyui.client.integration.vault.VaultDifficultyClient;

import java.util.HashMap;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import javax.annotation.Nullable;

import dev.massuus.vaultpartyui.VaultPartyUiMod;
import iskallia.vault.world.VaultDifficulty;
import iskallia.vault.world.VaultDifficultyText;
import iskallia.vault.world.data.ServerVaults;
import iskallia.vault.world.data.WorldSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Populates party-member difficulty labels using Vault Hunters' query command. */
@Mod.EventBusSubscriber(modid = VaultPartyUiMod.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class DifficultyService {
    private static final String QUERY_KEY = "commands.the_vault.player_difficulty.query";
    private static final String IN_VAULT_FAILURE_KEY = "commands.the_vault.player_difficulty.failure.in_vault";
    private static final long REFRESH_AFTER_MS = 5 * 60 * 1000L;
    private static final int QUERY_INTERVAL_TICKS = 10;
    private static final int QUERY_TIMEOUT_TICKS = 100;
    private static final long QUERY_WINDOW_NANOS = java.util.concurrent.TimeUnit.SECONDS.toNanos(5);
    private static long queryDeadline;
    private static final long DESCRIPTION_WINDOW_NANOS = java.util.concurrent.TimeUnit.SECONDS.toNanos(2);
    private static final Deque<String> EXPECTED_DESCRIPTION = new ArrayDeque<>();
    private static long descriptionDeadline;
    private static final Map<UUID, CachedDifficulty> CACHE = new HashMap<>();
    private static final Map<UUID, Long> LAST_ATTEMPT = new HashMap<>();
    private static final Set<UUID> WANTED = new HashSet<>();

    @Nullable private static UUID pendingId;
    @Nullable private static String pendingName;
    private static int queryCooldown;
    private static int pendingTicks;

    private DifficultyService() {
    }

    public static boolean inVault() { return VaultDifficultyClient.inVault(); }
    public static VaultDifficulty current() { return VaultDifficultyClient.current(); }
    public static boolean change(VaultDifficulty difficulty) { return VaultDifficultyClient.change(difficulty); }

    public static void resetSession() {
        CACHE.clear();
        LAST_ATTEMPT.clear();
        WANTED.clear();
        EXPECTED_DESCRIPTION.clear();
        pendingId = null;
        pendingName = null;
        queryCooldown = 0;
        pendingTicks = 0;
    }

    public static void update(List<UUID> partyMembers) {
        updateWantedPlayers(partyMembers);
        cacheLocalDifficulty();
        advanceQueryTimers();

        if (pendingId != null || queryCooldown > 0) {
            return;
        }
        queryNextEligiblePlayer();
    }

    private static void updateWantedPlayers(List<UUID> partyMembers) {
        WANTED.clear();
        if (partyMembers == null) {
            return;
        }
        for (UUID memberId : partyMembers) {
            if (memberId != null && PlayerDirectory.online(memberId)) {
                WANTED.add(memberId);
            }
        }
    }

    private static void advanceQueryTimers() {
        if (queryCooldown > 0) {
            queryCooldown--;
        }
        if (pendingId != null && ++pendingTicks > QUERY_TIMEOUT_TICKS) {
            finishQuery();
        }
    }

    private static void queryNextEligiblePlayer() {
        Minecraft client = Minecraft.getInstance();
        if (client.level != null && ServerVaults.isInVault(client.level)) {
            return;
        }

        long now = System.currentTimeMillis();
        LocalPlayer localPlayer = client.player;
        UUID localId = localPlayer == null ? null : localPlayer.getUUID();
        for (UUID memberId : WANTED) {
            if (needsRefresh(memberId, localId, now)) {
                beginQuery(memberId, now);
                return;
            }
        }
    }

    private static boolean needsRefresh(UUID memberId, UUID localId, long now) {
        Long lastAttempt = LAST_ATTEMPT.get(memberId);
        boolean recentlyAttempted = lastAttempt != null && now - lastAttempt < REFRESH_AFTER_MS;
        return !memberId.equals(localId) && !recentlyAttempted;
    }

    private static void beginQuery(UUID memberId, long now) {
        LocalPlayer player = Minecraft.getInstance().player;
        String name = PlayerDirectory.name(memberId);
        if (player == null || name == null || name.isBlank()) {
            return;
        }

        pendingId = memberId;
        pendingName = name;
        pendingTicks = 0;
        LAST_ATTEMPT.put(memberId, now);
        queryDeadline = System.nanoTime() + QUERY_WINDOW_NANOS;
        VaultDifficultyClient.query(name);
    }

    @Nullable
    public static String displayName(@Nullable UUID playerId) {
        CachedDifficulty cached = playerId == null ? null : CACHE.get(playerId);
        return cached == null ? null : cached.displayName;
    }

    @SubscribeEvent
    public static void onChatMessage(ClientChatReceivedEvent event) {
        if (event.getType() != ChatType.SYSTEM) {
            return;
        }
        if (pendingId != null && System.nanoTime() >= queryDeadline) {
            finishQuery();
        }
        if (consumeQueryDescription(event.getMessage())) {
            event.setCanceled(true);
            return;
        }
        if (pendingId == null || !(event.getMessage() instanceof TranslatableComponent message)) {
            return;
        }

        if (IN_VAULT_FAILURE_KEY.equals(message.getKey())) {
            // Vault Hunters blocks even read-only difficulty queries inside a vault.
            // Keep displaying any cached value and do not expose our automatic query error in chat.
            event.setCanceled(true);
            finishQuery();
            return;
        }
        if (QUERY_KEY.equals(message.getKey()) && cacheMatchingResponse(message)) {
            // Hide only the response to the query this service initiated.
            event.setCanceled(true);
            finishQuery();
        }
    }

    /** Manual commands must retain their normal feedback, even during an automatic query. */
    public static void onCommand(String command) {
        if (VaultDifficultyClient.isDispatchingQuery()) {
            return;
        }
        String normalized = command.trim().toLowerCase(java.util.Locale.ROOT);
        if (!normalized.matches("/the_vault\\s+local_difficulty(?:\\s.*)?")) {
            return;
        }
        EXPECTED_DESCRIPTION.clear();
        finishQuery();
    }

    private static boolean cacheMatchingResponse(TranslatableComponent message) {
        Object[] args = message.getArgs();
        if (args.length < 2 || pendingName == null || !pendingName.equalsIgnoreCase(componentText(args[0]))) {
            return false;
        }

        String difficulty = componentText(args[1]);
        if (!difficulty.isBlank()) {
            CACHE.put(pendingId, new CachedDifficulty(difficulty));
            expectQueryDescription(difficulty);
        }
        return true;
    }

    private static void expectQueryDescription(String displayName) {
        EXPECTED_DESCRIPTION.clear();
        for (VaultDifficulty difficulty : VaultDifficulty.values()) {
            if (!difficulty.getDisplayName().getString().equals(displayName)) {
                continue;
            }
            // The pinned VH command sends describe() without its first (title) line.
            List<Component> description = VaultDifficultyText.describe(difficulty);
            for (int line = 1; line < description.size(); line++) {
                EXPECTED_DESCRIPTION.addLast(description.get(line).getString());
            }
            descriptionDeadline = System.nanoTime() + DESCRIPTION_WINDOW_NANOS;
            return;
        }
    }

    private static boolean consumeQueryDescription(Component message) {
        if (System.nanoTime() >= descriptionDeadline) {
            EXPECTED_DESCRIPTION.clear();
        }
        if (EXPECTED_DESCRIPTION.isEmpty()) {
            return false;
        }
        if (!EXPECTED_DESCRIPTION.peekFirst().equals(message.getString())) {
            // A different message ends the response; never hide unrelated chat.
            EXPECTED_DESCRIPTION.clear();
            return false;
        }
        EXPECTED_DESCRIPTION.removeFirst();
        return true;
    }

    private static String componentText(Object value) {
        return value instanceof Component component ? component.getString() : String.valueOf(value);
    }

    private static void cacheLocalDifficulty() {
        Minecraft client = Minecraft.getInstance();
        net.minecraft.client.multiplayer.ClientLevel level = client.level;
        LocalPlayer localPlayer = client.player;
        if (level == null || localPlayer == null) return;
        VaultDifficulty difficulty = WorldSettings.get(level).getPlayerDifficulty(localPlayer.getUUID());
        if (difficulty != null) {
            Component displayName = Objects.requireNonNull(difficulty.getDisplayName());
            CACHE.put(localPlayer.getUUID(), new CachedDifficulty(displayName.getString()));
        }
    }

    private static void finishQuery() {
        pendingId = null;
        pendingName = null;
        pendingTicks = 0;
        queryCooldown = QUERY_INTERVAL_TICKS;
    }

    private record CachedDifficulty(String displayName) {
    }
}
