package dev.massuus.vaultpartyui.client.integration.vault;

import iskallia.vault.world.VaultDifficulty;
import iskallia.vault.world.data.ServerVaults;
import iskallia.vault.world.data.WorldSettings;
import net.minecraft.client.Minecraft;

/** Personal difficulty only; the similarly named global-difficulty packet is intentionally unused. */
public final class VaultDifficultyClient {
    private static boolean dispatchingQuery;
    private VaultDifficultyClient() { }
    public static boolean inVault() {
        var client = Minecraft.getInstance();
        return client.level != null && ServerVaults.isInVault(client.level);
    }
    public static VaultDifficulty current() {
        var client = Minecraft.getInstance();
        var player = client.player;
        var level = client.level;
        return player == null || level == null ? null : WorldSettings.get(level).getPlayerDifficulty(player.getUUID());
    }
    public static void query(String name) {
        var player = Minecraft.getInstance().player;
        if (player == null || inVault() || !VaultPartyClient.validName(name)) return;
        dispatchingQuery = true;
        try {
            player.chat("/the_vault local_difficulty " + name);
        } finally {
            dispatchingQuery = false;
        }
    }
    public static boolean isDispatchingQuery() { return dispatchingQuery; }
    public static boolean change(VaultDifficulty difficulty) {
        var client = Minecraft.getInstance();
        var player = client.player;
        if (player == null || client.getConnection() == null || inVault() || difficulty == null) return false;
        player.chat("/the_vault local_difficulty " + player.getGameProfile().getName() + " " + difficulty.getKey());
        return true;
    }
}
