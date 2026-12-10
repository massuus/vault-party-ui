package dev.massuus.vaultpartyui.client;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.annotation.Nullable;

import dev.massuus.vaultpartyui.VaultPartyUiMod;
import iskallia.vault.client.data.ClientPartyData;
import dev.massuus.vaultpartyui.client.PartyInviteCompat;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientChatEvent;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Coordinates an optional client-only party switch through readable private messages. */
@Mod.EventBusSubscriber(modid = VaultPartyUiMod.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ClientPartySwitchRequests {
    private static final String REQUEST_MARKER = "[VP7R:";
    private static final String READY_MARKER = "[VP7A:";
    private static final Pattern REQUEST_PATTERN = Pattern.compile("\\[VP7R:([A-Za-z0-9_]{1,16}):([A-Za-z0-9_]{1,16}):([a-f0-9]{16})]");
    private static final Pattern READY_PATTERN = Pattern.compile("\\[VP7A:([A-Za-z0-9_]{1,16}):([a-f0-9]{16})]");
    private static final int TIMEOUT_TICKS = 20 * 30;
    private static final long REQUEST_TIMEOUT_MS = 30_000L;
    private static final Map<String, OutboundRequest> OUTBOUND_REQUESTS = new HashMap<>();

    @Nullable
    private static String switchInviter;
    @Nullable
    private static String switchNonce;
    private static int switchTimeoutTicks;
    private static boolean switchAccepted;
    private static boolean waitingToLeave;

    private ClientPartySwitchRequests() {
    }

    public static void sendSwitchRequest(String targetName) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || targetName == null || !targetName.matches("[A-Za-z0-9_]{1,16}")) {
            return;
        }

        String inviterName = player.getGameProfile().getName();
        // A 64-bit one-time token is compact enough for chat and unguessable during
        // the request's 30-second lifetime.
        String nonce = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        OUTBOUND_REQUESTS.put(normalizeName(targetName), new OutboundRequest(nonce, System.currentTimeMillis() + REQUEST_TIMEOUT_MS));
        player.chat("/msg " + targetName + " " + inviterName + " wants you to switch to their Vault party. "
                + "Leave your current party if you want to join. "
                + REQUEST_MARKER + inviterName + ":" + targetName + ":" + nonce + "]");
        player.displayClientMessage(new TranslatableComponent("screen.vaultpartyui.toast_switch_request_sent", targetName), false);
    }

    @SubscribeEvent
    public static void onChat(ClientChatReceivedEvent event) {
        String message = event.getMessage().getString();
        LocalPlayer localPlayer = Minecraft.getInstance().player;
        String localName = localPlayer == null ? "" : localPlayer.getGameProfile().getName();
        Matcher request = REQUEST_PATTERN.matcher(message);
        if (request.find()) {
            // Hide the transport whisper (including its one-time token) for UI users.
            // Clients without this mod still see the readable fallback text normally.
            event.setCanceled(true);
            String inviterName = request.group(1);
            String targetName = request.group(2);
            String nonce = request.group(3);
            // Most servers echo outgoing private messages back to the sender.
            if (!inviterName.equalsIgnoreCase(localName) && targetName.equalsIgnoreCase(localName)) {
                showSwitchChatActions(inviterName, nonce);
            }
            return;
        }

        Matcher ready = READY_PATTERN.matcher(message);
        if (ready.find()) {
            event.setCanceled(true);
            String readyPlayerName = ready.group(1);
            if (!readyPlayerName.equalsIgnoreCase(localName)) {
                inviteReadyPlayer(readyPlayerName, ready.group(2));
            }
        }
    }

    @SubscribeEvent
    public static void onOutgoingChat(ClientChatEvent event) {
        if ("/vpui-switch accept".equalsIgnoreCase(event.getMessage())) {
            event.setCanceled(true);
            acceptSwitchRequest();
        } else if ("/vpui-switch decline".equalsIgnoreCase(event.getMessage())) {
            event.setCanceled(true);
            declineSwitchRequest();
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || switchInviter == null) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        OUTBOUND_REQUESTS.entrySet().removeIf(entry -> entry.getValue().expiresAtMs < System.currentTimeMillis());
        if (player == null || --switchTimeoutTicks <= 0) {
            clearSwitch();
            return;
        }

        if (!switchAccepted) {
            return;
        }

        if (waitingToLeave) {
            if (ClientPartyData.getParty(player.getUUID()) != null) {
                return;
            }
            waitingToLeave = false;
            player.chat("/msg " + switchInviter + " I left my party and am ready for your Vault party invite. "
                    + READY_MARKER + player.getGameProfile().getName() + ":" + switchNonce + "]");
        }

        if (!PartyInviteCompat.hasPendingInvite()) {
            return;
        }

        String actualInviter = PartyInviteCompat.getInviterName();
        if (actualInviter != null && actualInviter.equalsIgnoreCase(switchInviter)) {
            java.util.UUID inviteId = PartyInviteCompat.getInviteId();
            if (inviteId != null) {
                PartyInviteCompat.send(inviteId, true);
                PartyInviteCompat.clearInvite();
                player.displayClientMessage(new TranslatableComponent("screen.vaultpartyui.toast_switching_party", switchInviter), false);
            }
            clearSwitch();
        }
    }

    private static void showSwitchChatActions(String inviterName, String nonce) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || ClientPartyData.getParty(player.getUUID()) == null) {
            return;
        }
        if (isTeamLocked(player)) {
            player.displayClientMessage(new TranslatableComponent("screen.vaultpartyui.team_locked"), false);
            return;
        }

        switchInviter = inviterName;
        switchNonce = nonce;
        switchTimeoutTicks = TIMEOUT_TICKS;
        switchAccepted = false;
        waitingToLeave = false;

        MutableComponent prompt = new TranslatableComponent("screen.vaultpartyui.switch_chat_prompt", inviterName)
                .withStyle(ChatFormatting.GOLD);
        prompt.append(new TextComponent(" "));
        prompt.append(Objects.requireNonNull(chatAction("[Switch Party]", "/vpui-switch accept", ChatFormatting.GREEN,
                Objects.requireNonNull(new TranslatableComponent("screen.vaultpartyui.switch_chat_accept_tooltip")))));
        prompt.append(new TextComponent(" "));
        prompt.append(Objects.requireNonNull(chatAction("[Decline]", "/vpui-switch decline", ChatFormatting.RED,
                Objects.requireNonNull(new TranslatableComponent("screen.vaultpartyui.switch_chat_decline_tooltip")))));
        player.displayClientMessage(prompt, false);
    }

    private static Component chatAction(String label, String command, ChatFormatting color, Component tooltip) {
        String safeLabel = Objects.requireNonNull(label);
        String safeCommand = Objects.requireNonNull(command);
        ChatFormatting safeColor = Objects.requireNonNull(color);
        Component safeTooltip = Objects.requireNonNull(tooltip);
        return Objects.requireNonNull(new TextComponent(safeLabel).withStyle(style -> style
                .withColor(safeColor)
                .withBold(true)
                .withClickEvent(new ClickEvent(Objects.requireNonNull(ClickEvent.Action.RUN_COMMAND), safeCommand))
                .withHoverEvent(new HoverEvent(Objects.requireNonNull(HoverEvent.Action.SHOW_TEXT), safeTooltip))));
    }

    private static void acceptSwitchRequest() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || switchInviter == null || ClientPartyData.getParty(player.getUUID()) == null) {
            clearSwitch();
            return;
        }

        if (isTeamLocked(player)) {
            player.displayClientMessage(new TranslatableComponent("screen.vaultpartyui.team_locked"), false);
            clearSwitch();
            return;
        }

        switchAccepted = true;
        waitingToLeave = true;
        switchTimeoutTicks = TIMEOUT_TICKS;
        player.chat("/party leave");
    }

    private static boolean isTeamLocked(LocalPlayer player) {
        var party = ClientPartyData.getParty(player.getUUID());
        var team = PartyTeamCompat.currentTeam();
        return PartyInviteCompat.usesUnifiedInvites() && party != null && team.contains(player.getUUID())
                && team.hasPairIn(party.getMembers());
    }

    private static void declineSwitchRequest() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && switchInviter != null) {
            player.chat("/msg " + switchInviter + " I declined your Vault party switch request.");
            player.displayClientMessage(new TranslatableComponent("screen.vaultpartyui.toast_switch_declined", switchInviter), false);
        }
        clearSwitch();
    }

    private static void inviteReadyPlayer(String playerName, String nonce) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer localPlayer = minecraft.player;
        if (localPlayer == null || ClientPartyData.getParty(localPlayer.getUUID()) == null) {
            return;
        }

        String key = normalizeName(playerName);
        OutboundRequest pending = OUTBOUND_REQUESTS.get(key);
        if (pending == null || pending.expiresAtMs < System.currentTimeMillis() || !pending.nonce.equals(nonce)) {
            return;
        }
        OUTBOUND_REQUESTS.remove(key);
        localPlayer.chat("/party invite " + playerName);
        localPlayer.displayClientMessage(new TranslatableComponent("screen.vaultpartyui.toast_switch_invite_sent", playerName), false);
    }

    private static void clearSwitch() {
        switchInviter = null;
        switchNonce = null;
        switchTimeoutTicks = 0;
        switchAccepted = false;
        waitingToLeave = false;
    }

    private static String normalizeName(String playerName) {
        return playerName.toLowerCase(Locale.ROOT);
    }

    private static final class OutboundRequest {
        private final String nonce;
        private final long expiresAtMs;

        private OutboundRequest(String nonce, long expiresAtMs) {
            this.nonce = nonce;
            this.expiresAtMs = expiresAtMs;
        }
    }
}
