package dev.massuus.vaultpartyui.client.screen;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import javax.annotation.Nullable;

import dev.massuus.vaultpartyui.VaultPartyUiMod;
import iskallia.vault.world.VaultDifficulty;
import iskallia.vault.world.data.ServerVaults;
import iskallia.vault.world.data.WorldSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Populates party-member difficulty labels using Vault Hunters' query command. */
@Mod.EventBusSubscriber(modid = VaultPartyUiMod.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class PartyDifficultyCache {
    private static final String QUERY_KEY = "commands.the_vault.player_difficulty.query";
    private static final String IN_VAULT_FAILURE_KEY = "commands.the_vault.player_difficulty.failure.in_vault";
    private static final long REFRESH_AFTER_MS = 5 * 60 * 1000L;
    private static final int QUERY_INTERVAL_TICKS = 10;
    private static final int QUERY_TIMEOUT_TICKS = 100;
    private static final Map<UUID, CachedDifficulty> CACHE = new HashMap<>();
    private static final Map<UUID, Long> LAST_ATTEMPT = new HashMap<>();
    private static final Set<UUID> WANTED = new HashSet<>();

    @Nullable private static UUID pendingId;
    @Nullable private static String pendingName;
    private static int queryCooldown;
    private static int pendingTicks;

    private PartyDifficultyCache() {
    }

    static void update(List<UUID> partyMembers) {
        WANTED.clear();
        if (partyMembers != null) {
            for (UUID memberId : partyMembers) {
                if (memberId != null && PartyPlayerLookup.isPlayerOnline(memberId)) WANTED.add(memberId);
            }
        }

        cacheLocalDifficulty();
        if (queryCooldown > 0) queryCooldown--;
        if (pendingId != null && ++pendingTicks > QUERY_TIMEOUT_TICKS) finishQuery();
        if (pendingId != null || queryCooldown > 0) return;

        Minecraft client = Minecraft.getInstance();
        if (client.level != null && ServerVaults.isInVault(client.level)) return;

        long now = System.currentTimeMillis();
        UUID localId = PartyPlayerLookup.getLocalPlayerId();
        for (UUID memberId : WANTED) {
            Long lastAttempt = LAST_ATTEMPT.get(memberId);
            if (memberId.equals(localId) || (lastAttempt != null && now - lastAttempt < REFRESH_AFTER_MS)) continue;

            LocalPlayer player = Minecraft.getInstance().player;
            String name = PartyPlayerLookup.resolvePlayerName(memberId);
            if (player != null && !name.isBlank()) {
                pendingId = memberId;
                pendingName = name;
                pendingTicks = 0;
                LAST_ATTEMPT.put(memberId, now);
                player.chat("/the_vault local_difficulty " + name);
            }
            break;
        }
    }

    @Nullable
    static String displayName(@Nullable UUID playerId) {
        CachedDifficulty cached = playerId == null ? null : CACHE.get(playerId);
        return cached == null ? null : cached.displayName;
    }

    @SubscribeEvent
    public static void onChatMessage(ClientChatReceivedEvent event) {
        if (pendingId == null || !(event.getMessage() instanceof TranslatableComponent message)) return;

        if (IN_VAULT_FAILURE_KEY.equals(message.getKey())) {
            // Vault Hunters blocks even read-only difficulty queries inside a vault.
            // Keep displaying any cached value and do not expose our automatic query error in chat.
            event.setCanceled(true);
            finishQuery();
            return;
        }
        if (!QUERY_KEY.equals(message.getKey())) return;

        Object[] args = message.getArgs();
        if (args.length < 2 || pendingName == null || !pendingName.equalsIgnoreCase(componentText(args[0]))) return;
        String difficulty = componentText(args[1]);
        if (!difficulty.isBlank()) CACHE.put(pendingId, new CachedDifficulty(difficulty));
        // This is the response to a query issued by the party UI, so consume it
        // after caching the value instead of filling the player's chat window.
        event.setCanceled(true);
        finishQuery();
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
