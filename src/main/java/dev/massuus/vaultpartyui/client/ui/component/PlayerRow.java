package dev.massuus.vaultpartyui.client.ui.component;

import static dev.massuus.vaultpartyui.client.ui.layout.PartyLayout.*;
import static java.util.Objects.requireNonNull;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import dev.massuus.vaultpartyui.client.PartyUiClient;
import dev.massuus.vaultpartyui.client.integration.vault.VaultPartyClient;
import dev.massuus.vaultpartyui.client.integration.voicechat.VoiceChatIntegration;
import dev.massuus.vaultpartyui.client.players.FavoritePlayers;
import dev.massuus.vaultpartyui.client.ui.layout.PartyLayout;
import dev.massuus.vaultpartyui.client.ui.model.PlayerRowState;
import iskallia.vault.client.gui.button.VaultButtonTint;
import iskallia.vault.client.gui.framework.ScreenTextures;
import iskallia.vault.client.gui.framework.element.NineSliceElement;
import iskallia.vault.client.gui.framework.element.PlayerFaceElement;
import iskallia.vault.client.gui.framework.spatial.Spatials;
import iskallia.vault.client.gui.style.InsetInk;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextComponent;

/** One player: identity and status on the left, party/voice actions on the right. */
public final class PlayerRow extends UiContainer {
    private final NineSliceElement<?> selection;
    private final PlayerRowState player;
    private final boolean partyList;
    private final BooleanSupplier localPlayerIsLeader;
    private final Consumer<PlayerRowState> partyAction;

    public PlayerRow(int y, int width, PlayerRowState player, boolean partyList,
            BooleanSupplier localPlayerIsLeader, Consumer<PlayerRowState> partyAction,
            Consumer<PlayerRowState> voiceAction, Runnable changeDifficulty, Runnable favoritesChanged) {
        super(NativeUi.bounds(0, y, width, PartyLayout.rowHeight(width, player.self())));
        this.player = player;
        this.partyList = partyList;
        this.localPlayerIsLeader = localPlayerIsLeader;
        this.partyAction = partyAction;

        selection = addSelectionBackground(width);
        int textLeft = addPlayerIcons(favoritesChanged);
        addNameAndDifficulty(textLeft, width, changeDifficulty);
        if (!player.self()) {
            addActionButtons(width, voiceAction);
        }
    }

    private NineSliceElement<?> addSelectionBackground(int width) {
        int height = PartyLayout.rowHeight(width, player.self());
        var background = put(new NineSliceElement<>(
                NativeUi.bounds(0, 0, width, height), ScreenTextures.INSET_DARK_GREY_OUTLINE));
        background.setVisible(false);
        return background;
    }

    private int addPlayerIcons(Runnable favoritesChanged) {
        int x = ROW_LEFT;
        if (!partyList && !player.self()) {
            addFavoriteStar(x, favoritesChanged);
            x += STAR_WIDTH;
        }

        if (player.name() != null) {
            put(new PlayerFaceElement<>(Spatials.positionXY(x, ROW_HEAD_Y),
                    Spatials.size(HEAD_SIZE, HEAD_SIZE), player::name));
        }
        x += HEAD_SIZE + GAP;

        if (player.voice()) {
            put(new MicrophoneElement(x, ROW_TEXT_Y, ICON_SIZE));
            x += ICON_SIZE + GAP;
        }
        return x;
    }

    private void addFavoriteStar(int x, Runnable favoritesChanged) {
        String icon = player.favorite() ? "★" : "☆";
        var star = put(new InsetAction(x, ROW_TEXT_Y, icon, () -> {
            FavoritePlayers.toggleFavorite(player.id());
            favoritesChanged.run();
        }, false));
        star.tooltip(() -> NativeUi.tr(player.favorite() ? "tip_unfavorite" : "tip_favorite"));
    }

    private void addNameAndDifficulty(int x, int rowWidth, Runnable changeDifficulty) {
        var font = Minecraft.getInstance().font;
        int available = availableTextWidth(x, rowWidth);
        String difficulty = requireNonNull(difficultyText(available));
        int difficultySpace = showsDifficulty() ? font.width(difficulty) + GAP : 0;
        int nameWidth = Math.max(MIN_NAME_WIDTH, available - difficultySpace);

        String fullName = nameAndStatus();
        String visibleName = requireNonNull(font.plainSubstrByWidth(requireNonNull(fullName), nameWidth));
        addNameLabel(x, visibleName, fullName);

        if (showsDifficulty()) {
            int difficultyX = x + font.width(visibleName) + GAP;
            addDifficultyLabel(difficultyX, difficulty, changeDifficulty);
        }
    }

    private int availableTextWidth(int textX, int rowWidth) {
        int reserved = ROW_LEFT;
        if (hasInlineActions(rowWidth)) {
            reserved = ROW_ACTION_MAX_WIDTH * 2 + GAP * 2;
        }
        return Math.max(MIN_NAME_WIDTH, rowWidth - textX - reserved);
    }

    private String difficultyText(int availableWidth) {
        String difficulty = player.difficulty();
        if (difficulty == null) {
            difficulty = NativeUi.tr("difficulty_unknown").getString();
        }
        int width = Math.max(MIN_NAME_WIDTH, availableWidth - DIFFICULTY_NAME_RESERVE);
        return requireNonNull(Minecraft.getInstance().font.plainSubstrByWidth(requireNonNull(difficulty), width));
    }

    private boolean showsDifficulty() {
        boolean eligiblePlayer = (partyList && player.member()) || player.self();
        return player.online() && "NORMAL".equals(player.status()) && eligiblePlayer;
    }

    private String nameAndStatus() {
        String name = player.name() == null ? NativeUi.tr("unknown_player").getString() : player.name();
        var text = new StringBuilder(name);
        if (player.self()) {
            text.append(" · ").append(NativeUi.tr("self").getString());
        }
        if (player.leader()) {
            text.append(" · ").append(NativeUi.tr("leader").getString());
        }
        if (!player.online()) {
            text.append(" · ").append(NativeUi.tr("offline").getString());
        } else if (!"NORMAL".equals(player.status())) {
            text.append(" · ").append(player.status());
        }
        return text.toString();
    }

    private void addNameLabel(int x, String visibleName, String fullName) {
        var label = put(new InsetLabel(x, ROW_TEXT_Y, () -> visibleName, this::nameColor));
        if (!visibleName.equals(fullName)) {
            label.tooltip(() -> new TextComponent(requireNonNull(fullName)));
        }
    }

    private int nameColor() {
        var ink = InsetInk.current();
        if (!player.online()) {
            return ink.name();
        }
        if (player.status().contains("DEAD")) {
            return ink.capped();
        }
        if (player.status().contains("DOWN")) {
            return ink.readable(requireNonNull(ChatFormatting.GOLD.getColor()));
        }
        return ink.header();
    }

    private void addDifficultyLabel(int x, String difficulty, Runnable changeDifficulty) {
        if (player.self()) {
            var action = put(new InsetAction(x, ROW_TEXT_Y, difficulty, changeDifficulty));
            action.tooltip(() -> NativeUi.tr("tip_change_difficulty"));
        } else {
            put(new InsetLabel(x, ROW_TEXT_Y, () -> difficulty, true));
        }
    }

    private boolean hasInlineActions(int width) {
        return width >= INLINE_ACTION_MIN_WIDTH && !player.self();
    }

    private void addActionButtons(int rowWidth, Consumer<PlayerRowState> voiceAction) {
        int y = hasInlineActions(rowWidth) ? ROW_HEAD_Y : ROW_STACKED_ACTION_Y;
        int width = Math.min(ROW_ACTION_MAX_WIDTH, Math.max(ROW_ACTION_MIN_WIDTH, (rowWidth - GAP) / 2));
        int x = Math.max(0, rowWidth - width * 2 - GAP);
        addPartyButton(x, y, width);
        if (VoiceChatIntegration.isVoiceChatLoaded()) {
            addVoiceButton(x + width + GAP, y, width, voiceAction);
        }
    }

    private void addPartyButton(int x, int y, int width) {
        var tint = player.member() ? VaultButtonTint.DANGER : VaultButtonTint.CONFIRM;
        var button = put(NativeUi.button(x, y, width, ROW_ACTION_HEIGHT,
                this::partyActionLabel, () -> partyAction.accept(player), tint));
        button.setDisabled(this::cannotPerformPartyAction);

        if (!VaultPartyClient.validName(player.name())) {
            button.tooltip(() -> NativeUi.tr("member_name_unknown"));
        } else if (player.member() && !localPlayerIsLeader.getAsBoolean()) {
            button.tooltip(() -> NativeUi.tr("tip_member"));
        }
    }

    private Component partyActionLabel() {
        if (player.member()) {
            return NativeUi.tr("remove");
        }
        if (PartyUiClient.invites().recentlyRequested(player.name())) {
            return NativeUi.tr("requested");
        }
        return NativeUi.tr("invite");
    }

    private boolean cannotPerformPartyAction() {
        if (!VaultPartyClient.validName(player.name())) {
            return true;
        }
        if (player.member()) {
            return !localPlayerIsLeader.getAsBoolean();
        }
        return !player.online() || PartyUiClient.invites().recentlyRequested(player.name());
    }

    private void addVoiceButton(int x, int y, int width, Consumer<PlayerRowState> voiceAction) {
        var button = put(NativeUi.button(x, y, width, ROW_ACTION_HEIGHT,
                this::voiceActionLabel, () -> voiceAction.accept(player), VaultButtonTint.NEUTRAL));
        button.setDisabled(() -> !VoiceChatIntegration.isConnected() || !player.online() || player.voice());
        button.tooltip(() -> NativeUi.tr(canJoinVoiceGroup() ? "tip_join_voice_group" : "tip_invite_to_voice"));
    }

    private Component voiceActionLabel() {
        if (player.voice()) {
            return NativeUi.tr("in_voice");
        }
        return NativeUi.tr(canJoinVoiceGroup() ? "join_voice_group" : "invite_to_voice_short");
    }

    private boolean canJoinVoiceGroup() {
        return !VoiceChatIntegration.hasLocalVoiceGroup() && player.joinableVoice();
    }

    public void selected(boolean selected) {
        selection.setVisible(selected);
    }

    @Override
    public boolean onMouseClicked(double mouseX, double mouseY, int button) {
        boolean insideRow = mouseX >= x() && mouseX < x() + width()
                && mouseY >= y() && mouseY < y() + height();
        boolean removableMember = partyList && player.member() && !player.self();
        if (button == 1 && insideRow && removableMember && localPlayerIsLeader.getAsBoolean()) {
            partyAction.accept(player);
            return true;
        }
        return super.onMouseClicked(mouseX, mouseY, button);
    }
}
