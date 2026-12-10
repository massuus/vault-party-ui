package dev.massuus.vaultpartyui.client.party;

import static java.util.Objects.requireNonNull;

import java.time.Duration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;
import java.util.regex.Pattern;

import dev.massuus.vaultpartyui.client.integration.vault.VaultInvites;
import dev.massuus.vaultpartyui.client.integration.vault.VaultPartyClient;
import iskallia.vault.client.data.ClientPartyData;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.network.chat.TranslatableComponent;

/** Coordinates an explicit offer, confirmed departure, and a normal VH invitation. */
public final class PartySwitchService {
    private static final long TIMEOUT_MS = Duration.ofSeconds(30).toMillis();
    private static final String LOCAL_COMMAND = "/vpui-switch";
    private static final String INCOMING_WHISPER = "commands.message.display.incoming";
    private static final String OUTGOING_WHISPER = "commands.message.display.outgoing";
    private static final String NAME = "[A-Za-z0-9_]{1,16}";
    private static final String TOKEN = "[a-f0-9]{16}";
    private static final Pattern REQUEST = Pattern.compile(
            "\\[VP7R:(?<sender>" + NAME + "):(?<recipient>" + NAME + "):(?<nonce>" + TOKEN + ")]$");
    private static final Pattern READY = Pattern.compile(
            "\\[VP7A:(?<sender>" + NAME + "):(?<nonce>" + TOKEN + ")]$");

    private final Map<String, Request> outbound = new HashMap<>();
    private final Set<String> receivedTokens = new HashSet<>();
    private final LongSupplier clock;
    private final BooleanSupplier acceptancePending;

    private Request inbound;
    private Stage stage = Stage.OFFERED;

    public PartySwitchService() {
        this(System::currentTimeMillis);
    }

    public PartySwitchService(LongSupplier clock) {
        this(clock, () -> false);
    }

    public PartySwitchService(LongSupplier clock, BooleanSupplier acceptancePending) {
        this.clock = clock;
        this.acceptancePending = acceptancePending;
    }

    public void sendRequest(String target) {
        var player = Minecraft.getInstance().player;
        if (player == null || !VaultPartyClient.validName(target)) {
            return;
        }

        expire();
        String nonce = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        outbound.put(key(target), new Request(target, nonce, nextDeadline()));

        String ownName = player.getGameProfile().getName();
        String explanation = translated("switch_whisper_request", ownName, ownName);
        String payload = " [VP7R:" + ownName + ":" + target + ":" + nonce + "]";
        VaultPartyClient.whisper(target, explanation + payload);
    }

    /** Only vanilla private-message components provide an attributable sender. */
    public boolean onChat(Component message) {
        expire();
        if (!(message instanceof TranslatableComponent translated)) {
            return false;
        }

        Object[] arguments = translated.getArgs();
        var player = Minecraft.getInstance().player;
        if (arguments.length != 2 || player == null) {
            return false;
        }

        String sender = text(arguments[0]);
        String body = text(arguments[1]);
        String ownName = player.getGameProfile().getName();
        if (OUTGOING_WHISPER.equals(translated.getKey())) {
            return isOwnProtocolEcho(sender, body, ownName);
        }
        if (INCOMING_WHISPER.equals(translated.getKey())) {
            return handleIncomingWhisper(sender, body, ownName);
        }
        return false;
    }

    private boolean isOwnProtocolEcho(String recipient, String body, String ownName) {
        var request = REQUEST.matcher(body);
        Request pending = outbound.get(key(recipient));
        if (request.find() && pending != null) {
            boolean matchingToken = pending.nonce().equals(request.group("nonce"));
            boolean matchingRecipient = recipient.equalsIgnoreCase(request.group("recipient"));
            boolean sentByUs = ownName.equalsIgnoreCase(request.group("sender"));
            if (matchingToken && matchingRecipient && sentByUs) {
                return true;
            }
        }

        var ready = READY.matcher(body);
        return ready.find()
                && inbound != null
                && recipient.equalsIgnoreCase(inbound.name())
                && inbound.nonce().equals(ready.group("nonce"))
                && ownName.equalsIgnoreCase(ready.group("sender"));
    }

    private boolean handleIncomingWhisper(String sender, String body, String ownName) {
        var request = REQUEST.matcher(body);
        if (request.find()
                && sender.equalsIgnoreCase(request.group("sender"))
                && ownName.equalsIgnoreCase(request.group("recipient"))) {
            return receiveOffer(sender, request.group("nonce"));
        }

        var ready = READY.matcher(body);
        if (ready.find() && sender.equalsIgnoreCase(ready.group("sender"))) {
            return receiveReady(sender, ready.group("nonce"));
        }
        return false;
    }

    private boolean receiveOffer(String sender, String nonce) {
        // A new offer must not replace a switch the player already accepted.
        if (isSwitching() || acceptancePending.getAsBoolean()) {
            return false;
        }
        if (!receivedTokens.add(key(sender) + ":" + nonce)) {
            return true;
        }

        inbound = new Request(sender, nonce, nextDeadline());
        stage = Stage.OFFERED;
        showOffer(sender, nonce);
        return true;
    }

    private void showOffer(String sender, String nonce) {
        Component accept = action("switch_action", "accept", nonce, ChatFormatting.GREEN);
        Component decline = action("decline_action", "decline", nonce, ChatFormatting.RED);
        Component prompt = new TranslatableComponent("screen.vaultpartyui.switch_chat_prompt", sender)
                .append(new TextComponent(" "))
                .append(accept)
                .append(new TextComponent(" "))
                .append(decline);

        var player = Minecraft.getInstance().player;
        if (player != null) {
            player.displayClientMessage(requireNonNull(prompt), false);
        }
    }

    private boolean receiveReady(String sender, String nonce) {
        Request pending = outbound.get(key(sender));
        if (pending == null || !pending.nonce().equals(nonce)) {
            return false;
        }

        outbound.remove(key(sender));
        // VH creates the sender's party if needed when this normal invite is sent.
        VaultPartyClient.invite(sender);
        return true;
    }

    /** Consume local switch commands even when their buttons are stale or malformed. */
    public boolean onCommand(String command) {
        if (!command.toLowerCase(Locale.ROOT).startsWith(LOCAL_COMMAND)) {
            return false;
        }

        expire();
        String[] parts = command.split(" ");
        if (!matchesCurrentOffer(parts)) {
            return true;
        }

        if (parts[1].equalsIgnoreCase("decline")) {
            declineOffer();
        } else if (parts[1].equalsIgnoreCase("accept")) {
            acceptOffer();
        }
        return true;
    }

    private boolean matchesCurrentOffer(String[] parts) {
        return parts.length == 3
                && inbound != null
                && inbound.nonce().equals(parts[2])
                && stage == Stage.OFFERED
                && !acceptancePending.getAsBoolean();
    }

    private void declineOffer() {
        VaultPartyClient.whisper(inbound.name(), translated("switch_whisper_declined"));
        inbound = null;
    }

    private void acceptOffer() {
        inbound = new Request(inbound.name(), inbound.nonce(), nextDeadline());
        stage = Stage.LEAVING;
        if (inParty()) {
            VaultPartyClient.leave();
        }
    }

    public void tick() {
        expire();
        if (inbound == null || stage == Stage.OFFERED) {
            return;
        }

        var player = Minecraft.getInstance().player;
        if (player == null) {
            resetSession();
            return;
        }

        if (stage == Stage.LEAVING) {
            if (inParty()) {
                return;
            }
            sendReady(player.getGameProfile().getName());
        }
        acceptMatchingInvitation();
    }

    private void sendReady(String ownName) {
        String payload = " [VP7A:" + ownName + ":" + inbound.nonce() + "]";
        VaultPartyClient.whisper(inbound.name(), translated("switch_whisper_ready") + payload);
        stage = Stage.WAITING_INVITE;
    }

    private void acceptMatchingInvitation() {
        if (inParty()) {
            inbound = null;
            return;
        }

        String inviter = VaultInvites.getInviterName();
        boolean matchesOffer = inviter != null && inviter.equalsIgnoreCase(inbound.name());
        if (matchesOffer && VaultInvites.respond(VaultInvites.getInviteId(), true)) {
            inbound = null;
        }
    }

    public boolean isSwitching() {
        expire();
        return inbound != null && stage != Stage.OFFERED;
    }

    public void resetSession() {
        inbound = null;
        stage = Stage.OFFERED;
        outbound.clear();
        receivedTokens.clear();
    }

    private long nextDeadline() {
        return clock.getAsLong() + TIMEOUT_MS;
    }

    private void expire() {
        long now = clock.getAsLong();
        outbound.values().removeIf(request -> now >= request.expiresAt());
        if (inbound != null && now >= inbound.expiresAt()) {
            inbound = null;
        }
    }

    private static boolean inParty() {
        var player = Minecraft.getInstance().player;
        return player != null && ClientPartyData.getParty(player.getUUID()) != null;
    }

    @javax.annotation.Nonnull
    private static Component action(String label, String verb, String nonce, ChatFormatting color) {
        String command = LOCAL_COMMAND + " " + verb + " " + nonce;
        String tooltipKey = "screen.vaultpartyui.switch_chat_" + verb + "_tooltip";
        var click = new ClickEvent(ClickEvent.Action.RUN_COMMAND, requireNonNull(command));
        var hover = new HoverEvent(requireNonNull(HoverEvent.Action.SHOW_TEXT), new TranslatableComponent(tooltipKey));

        return requireNonNull(new TranslatableComponent("screen.vaultpartyui." + label).withStyle(style -> style
                .withColor(color)
                .withClickEvent(click)
                .withHoverEvent(hover)));
    }

    private static String translated(String key, @javax.annotation.Nonnull Object... arguments) {
        return new TranslatableComponent("screen.vaultpartyui." + key, arguments).getString();
    }

    private static String text(Object value) {
        return value instanceof Component component ? component.getString() : String.valueOf(value);
    }

    private static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    private record Request(String name, String nonce, long expiresAt) { }

    private enum Stage {
        OFFERED,
        LEAVING,
        WAITING_INVITE
    }
}
