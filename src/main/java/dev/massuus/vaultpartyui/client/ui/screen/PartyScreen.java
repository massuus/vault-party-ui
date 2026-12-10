package dev.massuus.vaultpartyui.client.ui.screen;

import static dev.massuus.vaultpartyui.client.ui.component.NativeUi.*;
import static dev.massuus.vaultpartyui.client.ui.layout.PartyLayout.*;
import static java.util.Objects.requireNonNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import dev.massuus.vaultpartyui.ModLinks;
import dev.massuus.vaultpartyui.client.PartyUiClient;
import dev.massuus.vaultpartyui.client.difficulty.DifficultyService;
import dev.massuus.vaultpartyui.client.integration.vault.VaultInvites;
import dev.massuus.vaultpartyui.client.integration.vault.VaultPartyClient;
import dev.massuus.vaultpartyui.client.integration.voicechat.VoiceChatIntegration;
import dev.massuus.vaultpartyui.client.party.PartySettings;
import dev.massuus.vaultpartyui.client.ui.component.EmptyPartyPanel;
import dev.massuus.vaultpartyui.client.ui.component.InsetTextInput;
import dev.massuus.vaultpartyui.client.ui.component.PartyFooter;
import dev.massuus.vaultpartyui.client.ui.component.PartyTooltipRenderer;
import dev.massuus.vaultpartyui.client.ui.component.PlayerList;
import dev.massuus.vaultpartyui.client.ui.component.PlayerRow;
import dev.massuus.vaultpartyui.client.ui.component.UiContainer;
import dev.massuus.vaultpartyui.client.ui.component.UiTheme;
import dev.massuus.vaultpartyui.client.ui.layout.PartyLayout;
import dev.massuus.vaultpartyui.client.ui.model.PartyScreenState;
import dev.massuus.vaultpartyui.client.ui.model.PlayerRowState;
import dev.massuus.vaultpartyui.client.update.UpdateChecker;
import iskallia.vault.client.data.ClientPartyData;
import iskallia.vault.client.gui.button.VaultButtonTint;
import iskallia.vault.client.gui.framework.ScreenRenderers;
import iskallia.vault.client.gui.framework.ScreenTextures;
import iskallia.vault.client.gui.framework.element.ConfirmModalElement;
import iskallia.vault.client.gui.framework.element.NineSliceButtonElement;
import iskallia.vault.client.gui.framework.element.NineSliceElement;
import iskallia.vault.client.gui.framework.element.NineSliceTextInputElement;
import iskallia.vault.client.gui.framework.screen.AbstractElementScreen;
import iskallia.vault.client.gui.framework.spatial.Spatials;
import iskallia.vault.client.gui.style.InsetInk;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Assembles native controls; client services own party, voice, and persistence behavior. */
public final class PartyScreen extends AbstractElementScreen {
    private static final int MANAGE_BUTTON_WIDTH = 64;
    private static final int RESPONSE_BUTTON_WIDTH = 50;
    private static final int MODAL_DEPTH = 500;
    private static final int SEARCH_MAX_LENGTH = 16;

    private final Screen parent;
    private PartyScreenState state = new PartyScreenState(List.of(), List.of(), List.of(), false, false);

    private PartyLayout geometry;
    private UiContainer root;
    private UiContainer emptyPartyPanel;
    private PlayerList partyList;
    private PlayerList onlineList;
    private NineSliceTextInputElement<?> search;
    private ConfirmModalElement<?> modal;
    private PartyFooter footer;

    private String query = "";
    private UUID displayedInvite;
    private Object activeInk;
    private int selected;
    private UUID selectedId;
    private boolean keyboardSelection;

    public PartyScreen(Screen parent) {
        super(tr("title"), ScreenRenderers.getBuffered(), PartyTooltipRenderer::new);
        this.parent = parent;
    }

    @Override
    protected void init() {
        boolean searchWasFocused = search != null && search.isFocused();
        super.init();
        removeAllElements();

        prepareLayout();
        createWindow();
        addHeader();
        if (displayedInvite != null) {
            addIncomingInvitation();
        }
        addInviteActions();
        addPlayerPanels();
        addVoiceActions();
        addAutoAcceptButton();
        addFooterAndModal();

        UpdateChecker.ensureStarted(ModLinks.version(), ModLinks.RELEASES_API);
        refresh();
        search.setFocused(searchWasFocused);
        requestLayout();
    }

    private void prepareLayout() {
        activeInk = InsetInk.current();
        displayedInvite = VaultInvites.getInviteId();
        geometry = PartyLayout.fit(width, height, displayedInvite != null);
        setGuiSize(Spatials.size(geometry.width(), geometry.height()));
        leftPos = (width - geometry.width()) / 2;
        topPos = (height - geometry.height()) / 2;
    }

    private void createWindow() {
        root = addElement(new UiContainer(Spatials.size(geometry.width(), geometry.height())));
        root.layout(translateWorldSpatial());
        root.put(new NineSliceElement<>(
                Spatials.size(geometry.width(), geometry.height()), ScreenTextures.DEFAULT_WINDOW_BACKGROUND));
    }

    private void addHeader() {
        root.put(label(PADDING, PADDING + 4, () -> UiTheme.text(tr("title").getString())));

        int leaveX = geometry.width() - PADDING - MANAGE_BUTTON_WIDTH * 2 - GAP;
        var leave = root.put(button(leaveX, PADDING, MANAGE_BUTTON_WIDTH, BUTTON_HEIGHT,
                () -> tr("leave_short"), () -> PartyUiClient.party().leave(), VaultButtonTint.NEUTRAL));
        leave.setVisible(() -> state.inParty());

        int disbandX = geometry.width() - PADDING - MANAGE_BUTTON_WIDTH;
        var disband = root.put(button(disbandX, PADDING, MANAGE_BUTTON_WIDTH, BUTTON_HEIGHT,
                () -> tr("disband_short"), this::confirmDisband, VaultButtonTint.DANGER));
        disband.setVisible(() -> state.inParty());
        disband.setDisabled(() -> !state.leader());
        disband.tooltip(() -> tr("leader_only"));
    }

    private void addIncomingInvitation() {
        String inviter = VaultInvites.getInviterName();
        UUID inviteId = displayedInvite;
        int responseWidth = RESPONSE_BUTTON_WIDTH * 2 + GAP;
        int acceptX = geometry.width() - PADDING - responseWidth;
        int declineX = geometry.width() - PADDING - RESPONSE_BUTTON_WIDTH;

        root.put(label(PADDING, TITLE_HEIGHT + 5, () -> incomingInvitationLabel(inviter, responseWidth)));
        root.put(button(acceptX, TITLE_HEIGHT, RESPONSE_BUTTON_WIDTH, BUTTON_HEIGHT,
                () -> tr("accept_short"), () -> acceptInvitation(inviteId, inviter), VaultButtonTint.CONFIRM));
        root.put(button(declineX, TITLE_HEIGHT, RESPONSE_BUTTON_WIDTH, BUTTON_HEIGHT,
                () -> tr("decline_short"), () -> PartyUiClient.invites().respond(inviteId, false), VaultButtonTint.NEUTRAL));
    }

    private Component incomingInvitationLabel(String inviter, int responseWidth) {
        int availableWidth = geometry.width() - responseWidth - PADDING * 2 - GAP;
        String text = requireNonNull(tr("pending_invite", inviter).getString());
        return UiTheme.text(font.plainSubstrByWidth(text, availableWidth));
    }

    private void addInviteActions() {
        boolean hasVoiceChat = VoiceChatIntegration.isVoiceChatLoaded();
        int buttonCount = hasVoiceChat ? 4 : 3;
        int buttonWidth = (geometry.width() - PADDING * 2 - GAP * (buttonCount - 1)) / buttonCount;

        addBulkInviteButton(0, buttonWidth, "invite_nearby_short", () -> PartyUiClient.invites().inviteNearby());
        addBulkInviteButton(1, buttonWidth, "invite_all_short", () -> PartyUiClient.invites().inviteAll());
        addBulkInviteButton(2, buttonWidth, "invite_favorites_short", () -> PartyUiClient.invites().inviteFavorites());

        if (hasVoiceChat) {
            var voice = addBulkInviteButton(3, buttonWidth, "invite_voice_group_short",
                    () -> PartyUiClient.invites().inviteVoiceGroup());
            voice.setDisabled(() -> !VoiceChatIntegration.hasLocalVoiceGroup());
            voice.tooltip(() -> tr(VoiceChatIntegration.hasLocalVoiceGroup()
                    ? "voicechat_party_tooltip" : "no_voice_group"));
        }
    }

    private NineSliceButtonElement<?> addBulkInviteButton(int index, int width, String key, Runnable action) {
        int x = PADDING + index * (width + GAP);
        var button = root.put(button(x, geometry.inviteY(), width, BUTTON_HEIGHT,
                () -> tr(key), action, VaultButtonTint.NEUTRAL));
        button.tooltip(() -> tr("bulk_invite_help"));
        return button;
    }

    private void addPlayerPanels() {
        int top = geometry.panelTop();
        root.put(label(PADDING, top + 4,
                () -> UiTheme.text(tr("party").getString() + " (" + state.members().size() + ")")));
        root.put(label(geometry.right() + PADDING, top + 4,
                () -> UiTheme.text(tr("players").getString() + " (" + state.online().size() + ")")));

        int listTop = top + HEADER_HEIGHT;
        int listHeight = geometry.panelHeight() - HEADER_HEIGHT;
        partyList = root.put(new PlayerList(geometry.left(), listTop, geometry.panelWidth(), listHeight));
        addSearchField(listTop);
        onlineList = root.put(new PlayerList(
                geometry.right(), listTop + SEARCH_HEIGHT + GAP, geometry.panelWidth(),
                listHeight - SEARCH_HEIGHT - GAP));
        addEmptyPartyPanel(listTop, listHeight);
    }

    private void addSearchField(int y) {
        search = root.put(new InsetTextInput(geometry.right(), y, geometry.panelWidth(), SEARCH_HEIGHT));
        search.setMaxLength(SEARCH_MAX_LENGTH);
        search.setPlaceholderText(tr("search_hint").getString());
        search.setUsePlaceholder(true);
        search.setText(query);
        search.onTextChanged(this::searchChanged);
        search.onEnterPressed(value -> performSelectedAction());
    }

    private void searchChanged(String value) {
        query = value;
        selected = 0;
        selectedId = null;
        keyboardSelection = false;
        refresh();
    }

    private void addEmptyPartyPanel(int y, int height) {
        emptyPartyPanel = root.put(new EmptyPartyPanel(
                geometry.left(), y, geometry.panelWidth(), height,
                () -> PartyUiClient.previous().members(localId()),
                () -> PartyUiClient.party().create(), this::restorePreviousParty));
    }

    private void restorePreviousParty() {
        PartyUiClient.previous().restore(
                localId(), state.inParty(), PartyUiClient.invites()::inviteWithoutSwitch);
    }

    private void addVoiceActions() {
        if (!VoiceChatIntegration.isVoiceChatLoaded()) {
            return;
        }

        int buttonWidth = (geometry.panelWidth() - GAP) / 2;
        var inviteParty = root.put(button(geometry.left(), geometry.toolbarY(), buttonWidth, BUTTON_HEIGHT,
                () -> tr("invite_party_voice_group_short"), this::invitePartyToVoice, VaultButtonTint.NEUTRAL));
        inviteParty.setDisabled(() -> !VoiceChatIntegration.isConnected()
                || !state.inParty() || state.members().size() < 2);
        inviteParty.tooltip(() -> tr("invite_party_voice_group"));

        int groupX = geometry.left() + buttonWidth + GAP;
        var group = root.put(button(groupX, geometry.toolbarY(), buttonWidth, BUTTON_HEIGHT,
                () -> tr(VoiceChatIntegration.hasLocalVoiceGroup() ? "leave_voice_short" : "create_voice_short"),
                this::createOrLeaveVoiceGroup, VaultButtonTint.NEUTRAL));
        group.setDisabled(() -> !VoiceChatIntegration.isConnected());
    }

    private void invitePartyToVoice() {
        if (VoiceChatIntegration.hasLocalVoiceGroup()) {
            PartyUiClient.voice().inviteParty();
        } else {
            Minecraft.getInstance().setScreen(new VoiceGroupScreen(this, null, null));
        }
    }

    private void createOrLeaveVoiceGroup() {
        if (VoiceChatIntegration.hasLocalVoiceGroup()) {
            PartyUiClient.voice().leaveGroup();
        } else {
            Minecraft.getInstance().setScreen(new VoiceGroupScreen(this, null, null));
        }
    }

    private void addAutoAcceptButton() {
        var autoAccept = root.put(button(
                geometry.right(), geometry.toolbarY(), geometry.panelWidth(), BUTTON_HEIGHT,
                this::autoAcceptLabel, PartySettings::cycleAutoAcceptMode, VaultButtonTint.NEUTRAL));
        autoAccept.tooltip(() -> tr("auto_accept_help"));
    }

    private Component autoAcceptLabel() {
        String modeKey = "mode_" + PartySettings.getAutoAcceptMode().name().toLowerCase(Locale.ROOT);
        return tr("auto_accept_short", tr(modeKey).getString());
    }

    private void addFooterAndModal() {
        footer = root.put(new PartyFooter(this, PADDING, geometry.footerY(), geometry.width() - PADDING * 2));
        var modalBounds = bounds(0, 0, geometry.width(), geometry.height()).positionZ(MODAL_DEPTH);
        modal = addElement(new ConfirmModalElement<>(modalBounds));
        modal.layout(translateWorldSpatial());
    }

    private void refresh() {
        if (partyList == null || onlineList == null) {
            return;
        }

        state = PartyScreenState.capture(query);
        preserveSelection();
        refreshPartyRows();
        onlineList.rows(state.online(), (y, player) -> createPlayerRow(y, player, onlineList, false));
        refreshSelection();
    }

    private void refreshPartyRows() {
        partyList.setVisible(state.inParty());
        emptyPartyPanel.setVisible(!state.inParty());

        var rows = new ArrayList<>(state.members());
        rows.addAll(state.voiceGuests());
        int guestSection = state.voiceGuests().isEmpty() ? -1 : state.members().size();
        partyList.rows(rows, guestSection, (y, player) -> createPlayerRow(y, player, partyList, true));
    }

    private void preserveSelection() {
        if (selectedId == null) {
            return;
        }
        for (int index = 0; index < state.online().size(); index++) {
            if (state.online().get(index).id().equals(selectedId)) {
                selected = index;
                return;
            }
        }
    }

    private void refreshSelection() {
        if (state.online().isEmpty()) {
            selected = -1;
            selectedId = null;
        } else {
            selected = Math.max(0, Math.min(selected, state.online().size() - 1));
            selectedId = state.online().get(selected).id();
        }
        onlineList.select(keyboardSelection ? selected : -1, false);
    }

    private PlayerRow createPlayerRow(int y, PlayerRowState player, PlayerList list, boolean party) {
        return new PlayerRow(y, list.rowWidth(), player, party, () -> state.leader(),
                this::performPartyAction, this::performVoiceAction,
                () -> Minecraft.getInstance().setScreen(new DifficultyScreen(this)), this::refresh);
    }

    private void performPartyAction(PlayerRowState player) {
        boolean listedOnline = state.online().stream().anyMatch(online -> online.id().equals(player.id()));
        if (listedOnline) {
            selectedId = player.id();
        }
        if (player.self() || !VaultPartyClient.validName(player.name())) {
            return;
        }

        if (player.member()) {
            removeMemberIfLeader(player);
        } else if (player.online() && !PartyUiClient.invites().recentlyRequested(player.name())) {
            PartyUiClient.invites().invitePlayer(player.name());
        }
    }

    private void removeMemberIfLeader(PlayerRowState player) {
        UUID local = localId();
        var party = local == null ? null : ClientPartyData.getParty(local);
        if (party != null && party.isLeader(local) && party.hasMember(player.id())) {
            PartyUiClient.party().removeMember(player.name());
        }
    }

    private void performVoiceAction(PlayerRowState player) {
        if (!player.online() || player.voice()) {
            return;
        }
        if (VoiceChatIntegration.hasLocalVoiceGroup()) {
            PartyUiClient.voice().invitePlayer(player.name());
        } else if (player.joinableVoice()) {
            UUID groupId = VoiceChatIntegration.getPlayerVoiceGroupId(player.id());
            Minecraft.getInstance().setScreen(new VoiceGroupScreen(this, null, groupId));
        } else {
            Minecraft.getInstance().setScreen(new VoiceGroupScreen(this, player.name(), null));
        }
    }

    private void confirmDisband() {
        if (!state.leader()) {
            return;
        }

        var confirm = ConfirmModalElement.Choice.of(tr("disband_confirm_yes"), this::disbandIfLeader)
                .tinted(VaultButtonTint.DANGER);
        var cancel = ConfirmModalElement.Choice.of(tr("disband_confirm_no"), () -> {});
        var content = new ConfirmModalElement.Content(
                tr("disband_confirm_title"), List.of(tr("disband_confirm_message")),
                List.of(confirm, cancel), Optional::empty, null);
        modal.open(content);
    }

    private void disbandIfLeader() {
        UUID local = localId();
        var party = local == null ? null : ClientPartyData.getParty(local);
        if (party != null && party.isLeader(local)) {
            PartyUiClient.party().disband();
        }
    }

    private void acceptInvitation(UUID inviteId, String inviter) {
        if (!state.inParty()) {
            PartyUiClient.invites().respond(inviteId, true);
            return;
        }

        var confirm = ConfirmModalElement.Choice.of(tr("switch_party_confirm_yes"),
                () -> PartyUiClient.invites().respond(inviteId, true));
        var cancel = ConfirmModalElement.Choice.of(tr("switch_party_confirm_no"), () -> {});
        var content = new ConfirmModalElement.Content(
                tr("switch_party_confirm_title"), List.of(tr("switch_party_confirm_message", inviter)),
                List.of(confirm, cancel), Optional::empty, null);
        modal.open(content);
    }

    @Override
    public void tick() {
        super.tick();
        var client = minecraft;
        if (client == null || client.player == null) {
            onClose();
            return;
        }

        search.onUpdate();
        if (shouldRebuildScreen()) {
            init();
            return;
        }
        DifficultyService.update(state.members().stream().map(player -> player.id()).toList());
        refresh();
        footer.refresh();
    }

    private boolean shouldRebuildScreen() {
        if (isModalOpen()) {
            return false;
        }
        boolean themeChanged = activeInk != InsetInk.current();
        boolean invitationChanged = !Objects.equals(displayedInvite, VaultInvites.getInviteId());
        return themeChanged || invitationChanged;
    }

    private boolean isModalOpen() {
        return modal != null && modal.isOpen();
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (isModalOpen()) {
            modal.onMouseClicked(x, y, button);
            return true;
        }

        keyboardSelection = false;
        onlineList.select(-1, false);
        if (search != null && search.containsMouse(x, y)) {
            return search.mouseClicked(x, y, button);
        }
        if (search != null) {
            search.setFocused(false);
        }
        return super.mouseClicked(x, y, button);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double delta) {
        return isModalOpen() || super.mouseScrolled(x, y, delta);
    }

    @Override
    public boolean charTyped(char character, int modifiers) {
        if (isModalOpen()) {
            return true;
        }
        if (search != null && search.canConsumeInput()) {
            return search.charTyped(character, modifiers);
        }
        return super.charTyped(character, modifiers);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (isModalOpen()) {
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                modal.close();
            }
            return true;
        }
        if (search != null && search.canConsumeInput() && key != GLFW.GLFW_KEY_ESCAPE) {
            return search.keyPressed(key, scan, modifiers);
        }
        if ((key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN) && !state.online().isEmpty()) {
            moveSelection(key == GLFW.GLFW_KEY_UP ? -1 : 1);
            return true;
        }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            performSelectedAction();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    private void moveSelection(int direction) {
        keyboardSelection = true;
        selected = Math.max(0, Math.min(state.online().size() - 1, selected + direction));
        selectedId = state.online().get(selected).id();
        onlineList.select(selected, true);
    }

    private void performSelectedAction() {
        if (selected >= 0 && selected < state.online().size()) {
            performPartyAction(state.online().get(selected));
        }
    }

    private UUID localId() {
        var player = Minecraft.getInstance().player;
        return player == null ? null : player.getUUID();
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
