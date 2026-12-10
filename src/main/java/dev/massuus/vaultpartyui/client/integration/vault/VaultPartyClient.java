package dev.massuus.vaultpartyui.client.integration.vault;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/** Command boundary for the pinned Vault Hunters party API. */
public final class VaultPartyClient {
    private static int dispatchDepth;
    private VaultPartyClient() { }

    public static boolean validName(String name) { return name != null && name.matches("[A-Za-z0-9_]{1,16}"); }
    public static boolean isDispatching() { return dispatchDepth > 0; }

    public static void create() { send("party create"); }
    public static void leave() { send("party leave"); }
    public static void disband() { send("party disband"); }
    public static void remove(String name) { if (validName(name)) send("party remove " + name); }
    public static void invite(String name) { if (validName(name)) send("party invite " + name); }
    public static void inviteAll() { send("party invite all"); }
    public static void inviteNearby() { send("party invite nearby"); }
    public static void whisper(String name, String message) { if (validName(name)) send("msg " + name + " " + message); }

    private static void send(String command) {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (client.getConnection() == null || player == null) return;
        dispatchDepth++;
        try {
            player.chat("/" + command);
        } finally {
            dispatchDepth--;
        }
    }
}
