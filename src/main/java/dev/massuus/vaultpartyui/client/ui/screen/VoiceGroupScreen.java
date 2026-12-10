package dev.massuus.vaultpartyui.client.ui.screen;

import static dev.massuus.vaultpartyui.client.ui.component.NativeUi.*;

import java.util.Locale;
import java.util.UUID;

import dev.massuus.vaultpartyui.client.PartyUiClient;
import dev.massuus.vaultpartyui.client.integration.voicechat.VoiceChatIntegration;
import dev.massuus.vaultpartyui.client.integration.voicechat.VoiceChatIntegration.VoiceGroupType;
import dev.massuus.vaultpartyui.client.ui.component.InsetTextInput;
import dev.massuus.vaultpartyui.client.ui.component.PartyTooltipRenderer;
import dev.massuus.vaultpartyui.client.ui.component.PasswordInput;
import dev.massuus.vaultpartyui.client.ui.component.UiContainer;
import dev.massuus.vaultpartyui.client.ui.component.UiTheme;
import dev.massuus.vaultpartyui.client.voice.VoiceGroupSettings;
import iskallia.vault.client.gui.button.VaultButtonTint;
import iskallia.vault.client.gui.framework.ScreenRenderers;
import iskallia.vault.client.gui.framework.ScreenTextures;
import iskallia.vault.client.gui.framework.element.NineSliceElement;
import iskallia.vault.client.gui.framework.screen.AbstractElementScreen;
import iskallia.vault.client.gui.framework.spatial.Spatials;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Native create/join form. VoiceService owns the pending group operation. */
public final class VoiceGroupScreen extends AbstractElementScreen {
    private static final int WIDTH = 250;
    private static final int HEIGHT = 170;
    private static final int PADDING = 8;
    private static final int FORM_TOP = 27;
    private static final int INPUT_HEIGHT = 20;
    private static final int FIELD_GAP = 5;
    private static final int BUTTON_HEIGHT = 18;
    private static final int BUTTON_BOTTOM = 26;
    private static final int STATUS_BOTTOM = 48;
    private static final int NAME_MAX_LENGTH = 32;
    private static final int PASSWORD_MAX_LENGTH = 64;

    private final Screen parent;
    private final String inviteTarget;
    private final UUID groupToJoin;

    private VoiceGroupType type = VoiceGroupType.OPEN;
    private InsetTextInput nameInput;
    private InsetTextInput passwordInput;
    private String groupName = tr("voice_default_group_name").getString();
    private String groupPassword = "";
    private String error = "";
    private boolean submitted;

    public VoiceGroupScreen(Screen parent, String inviteTarget, UUID groupToJoin) {
        super(tr(groupToJoin == null ? "voice_group_create_title" : "voice_join_title"),
                ScreenRenderers.getBuffered(), PartyTooltipRenderer::new);
        this.parent = parent;
        this.inviteTarget = inviteTarget;
        this.groupToJoin = groupToJoin;
    }

    @Override
    protected void init() {
        super.init();
        removeAllElements();

        int windowWidth = Math.min(WIDTH, width - PADDING * 2);
        int windowHeight = Math.min(HEIGHT, height - PADDING * 2);
        UiContainer root = createWindow(windowWidth, windowHeight);
        root.put(label(PADDING, PADDING, () -> UiTheme.text(title.getString())));

        addFormFields(root, windowWidth);
        root.put(label(PADDING, windowHeight - STATUS_BOTTOM, () -> UiTheme.muted(statusText())));
        addFormButtons(root, windowWidth, windowHeight);
        requestLayout();
    }

    private UiContainer createWindow(int windowWidth, int windowHeight) {
        setGuiSize(Spatials.size(windowWidth, windowHeight));
        leftPos = (width - windowWidth) / 2;
        topPos = (height - windowHeight) / 2;

        var root = addElement(new UiContainer(Spatials.size(windowWidth, windowHeight)));
        root.layout(translateWorldSpatial());
        root.put(new NineSliceElement<>(
                Spatials.size(windowWidth, windowHeight), ScreenTextures.DEFAULT_WINDOW_BACKGROUND));
        return root;
    }

    private void addFormFields(UiContainer root, int windowWidth) {
        int fieldWidth = windowWidth - PADDING * 2;
        int passwordY = FORM_TOP;
        if (isCreatingGroup()) {
            addNameInput(root, fieldWidth);
            passwordY += INPUT_HEIGHT + FIELD_GAP;
        }

        addPasswordInput(root, fieldWidth, passwordY);
        if (isCreatingGroup()) {
            addGroupTypeButton(root, fieldWidth, passwordY + INPUT_HEIGHT + FIELD_GAP);
        }
    }

    private void addNameInput(UiContainer root, int width) {
        nameInput = root.put(new InsetTextInput(PADDING, FORM_TOP, width, INPUT_HEIGHT));
        nameInput.setMaxLength(NAME_MAX_LENGTH);
        nameInput.setText(groupName);
        nameInput.onTextChanged(value -> groupName = value);
        nameInput.tooltip(() -> tr("voice_name_help"));
    }

    private void addPasswordInput(UiContainer root, int width, int y) {
        passwordInput = root.put(new PasswordInput(PADDING, y, width, INPUT_HEIGHT));
        passwordInput.setMaxLength(PASSWORD_MAX_LENGTH);
        passwordInput.setPlaceholderText(tr("voice_group_password").getString());
        passwordInput.setUsePlaceholder(true);
        passwordInput.setText(groupPassword);
        passwordInput.onTextChanged(value -> groupPassword = value);
    }

    private void addGroupTypeButton(UiContainer root, int width, int y) {
        var button = root.put(button(PADDING, y, width, BUTTON_HEIGHT,
                this::groupTypeLabel, () -> type = type.next(), VaultButtonTint.NEUTRAL));
        button.setDisabled(() -> submitted);
    }

    private Component groupTypeLabel() {
        String typeKey = "voice_group_type_" + type.name().toLowerCase(Locale.ROOT);
        return tr("voice_group_type", tr(typeKey).getString());
    }

    private void addFormButtons(UiContainer root, int width, int height) {
        int buttonWidth = (width - PADDING * 3) / 2;
        int buttonY = height - BUTTON_BOTTOM;
        var submitButton = root.put(button(PADDING, buttonY, buttonWidth, BUTTON_HEIGHT,
                this::submitLabel, this::submit, VaultButtonTint.CONFIRM));
        submitButton.setDisabled(this::cannotSubmit);

        int cancelX = width / 2 + PADDING / 4;
        root.put(button(cancelX, buttonY, buttonWidth, BUTTON_HEIGHT,
                () -> tr("disband_confirm_no"), this::onClose, VaultButtonTint.NEUTRAL));
    }

    private Component submitLabel() {
        return tr(isCreatingGroup() ? "voice_group_create_and_invite" : "join_voice_group");
    }

    private boolean cannotSubmit() {
        boolean missingName = isCreatingGroup() && groupName.isBlank();
        return submitted || !VoiceChatIntegration.isConnected() || missingName;
    }

    private String statusText() {
        if (!VoiceChatIntegration.isConnected()) {
            return tr("voice_disconnected").getString();
        }
        if (submitted) {
            return tr("voice_waiting").getString();
        }
        return error;
    }

    private boolean isCreatingGroup() {
        return groupToJoin == null;
    }

    private void submit() {
        if (isCreatingGroup()) {
            var settings = new VoiceGroupSettings(groupName, groupPassword, type);
            submitted = PartyUiClient.voice().createGroup(settings, inviteTarget);
        } else {
            submitted = PartyUiClient.voice().joinGroup(groupToJoin, groupPassword);
        }

        error = submitted ? "" : tr(isCreatingGroup() ? "voice_group_failed" : "voice_join_failed").getString();
        setInputsEnabled(!submitted);
    }

    private void setInputsEnabled(boolean enabled) {
        if (nameInput != null) {
            nameInput.setEnabled(enabled);
        }
        passwordInput.setEnabled(enabled);
    }

    @Override
    public void tick() {
        super.tick();
        updateInput(nameInput);
        updateInput(passwordInput);
        if (submitted) {
            checkSubmissionResult();
        }
    }

    private void updateInput(InsetTextInput input) {
        if (input != null) {
            input.onUpdate();
            input.setEnabled(!submitted);
        }
    }

    private void checkSubmissionResult() {
        if (VoiceChatIntegration.hasLocalVoiceGroup()) {
            Minecraft.getInstance().setScreen(parent);
            return;
        }
        if (!PartyUiClient.voice().isWaitingForGroup()) {
            submitted = false;
            error = tr("voice_group_timeout").getString();
        }
    }

    @Override
    public void onClose() {
        if (submitted) {
            PartyUiClient.voice().cancelPendingGroup();
        }
        groupPassword = "";
        Minecraft.getInstance().setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
