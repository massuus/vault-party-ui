package dev.massuus.vaultpartyui.client.ui.component;

import static dev.massuus.vaultpartyui.client.ui.component.NativeUi.*;
import static dev.massuus.vaultpartyui.client.ui.layout.PartyLayout.*;
import static java.util.Objects.requireNonNull;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import dev.massuus.vaultpartyui.client.party.model.RememberedPlayer;
import iskallia.vault.client.gui.button.VaultButtonTint;
import iskallia.vault.client.gui.framework.element.NineSliceElement;
import iskallia.vault.client.gui.framework.render.Tooltips;
import iskallia.vault.client.gui.framework.spatial.Spatials;
import iskallia.vault.client.gui.style.InsetInk;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextComponent;

/** Centers the empty-state message and wraps its actions only when necessary. */
public final class EmptyPartyPanel extends UiContainer {
    private static final int MESSAGE_TOP = 14;
    private static final int ACTIONS_TOP = 31;

    public EmptyPartyPanel(int x, int y, int width, int height,
            Supplier<List<RememberedPlayer>> previous, Runnable create, Runnable restore) {
        super(bounds(x, y, width, height));
        put(new NineSliceElement<>(Spatials.size(width, height), InsetInk.current().inset()));
        addMessage(width);
        addPartyActions(width, previous, create, restore);
    }

    private void addMessage(int width) {
        var font = Minecraft.getInstance().font;
        String message = requireNonNull(tr("no_party").getString());
        int messageX = Math.max(PADDING, (width - font.width(message)) / 2);
        put(new InsetLabel(messageX, MESSAGE_TOP, () -> message, false));
    }

    private void addPartyActions(int width, Supplier<List<RememberedPlayer>> previous,
            Runnable create, Runnable restore) {
        var font = Minecraft.getInstance().font;
        int createWidth = font.width(tr("create")) + PADDING * 2;
        int restoreWidth = font.width(tr("restore_previous")) + PADDING * 2;
        int groupWidth = createWidth + restoreWidth + GAP;
        boolean stackButtons = groupWidth > width - PADDING * 2;

        int groupLeft = (width - groupWidth) / 2;
        int createX = stackButtons ? (width - createWidth) / 2 : groupLeft;
        int restoreX = stackButtons ? (width - restoreWidth) / 2 : groupLeft + createWidth + GAP;
        int restoreY = stackButtons ? ACTIONS_TOP + BUTTON_HEIGHT + GAP : ACTIONS_TOP;

        put(button(createX, ACTIONS_TOP, createWidth, BUTTON_HEIGHT,
                () -> tr("create"), create, VaultButtonTint.CONFIRM));
        addRestoreButton(restoreX, restoreY, restoreWidth, previous, restore);
    }

    private void addRestoreButton(int x, int y, int width,
            Supplier<List<RememberedPlayer>> previous, Runnable restore) {
        var restoreButton = put(button(x, y, width, BUTTON_HEIGHT,
                () -> tr("restore_previous"), restore, VaultButtonTint.NEUTRAL));
        restoreButton.setDisabled(() -> previous.get().isEmpty());
        restoreButton.tooltip(Tooltips.multi(() -> previousPartyPreview(previous.get())));
    }

    private List<Component> previousPartyPreview(List<RememberedPlayer> previous) {
        var lines = new ArrayList<Component>();
        lines.add(tr("restore_previous_tooltip"));
        for (RememberedPlayer member : previous) {
            lines.add(new TextComponent(requireNonNull(member.name())));
        }
        return lines;
    }
}
