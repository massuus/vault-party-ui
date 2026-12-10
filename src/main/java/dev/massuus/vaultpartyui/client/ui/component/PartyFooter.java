package dev.massuus.vaultpartyui.client.ui.component;

import static java.util.Objects.requireNonNull;

import dev.massuus.vaultpartyui.ModLinks;
import dev.massuus.vaultpartyui.client.update.UpdateChecker;
import iskallia.vault.client.gui.framework.element.ClickableLabelElement;
import iskallia.vault.client.gui.framework.spatial.Spatials;
import iskallia.vault.client.gui.framework.text.LabelTextStyle;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;

public final class PartyFooter extends UiContainer {
    private static final int HEIGHT = 16;
    private static final int EDGE_PADDING = 2;
    private static final int TEXT_TOP = 3;

    private final ClickableLabelElement update;

    public PartyFooter(Screen parent, int x, int y, int width) {
        super(NativeUi.bounds(x, y, width, HEIGHT));
        addVersionLink(parent);
        addCreatorLink(parent, width);
        update = addUpdateLink(parent, width);
        refresh();
    }

    private void addVersionLink(Screen parent) {
        var version = put(new ClickableLabelElement(
                Spatials.positionXY(EDGE_PADDING, TEXT_TOP),
                UiTheme.muted(versionLabel()), LabelTextStyle.defaultStyle(),
                () -> openLink(parent, ModLinks.MOD_PAGE)));
        version.setSupplier(() -> UiTheme.muted(versionLabel()));
        version.tooltip(() -> NativeUi.tr("mod_link"));
    }

    private void addCreatorLink(Screen parent, int width) {
        String credit = requireNonNull(NativeUi.tr("credit").getString());
        int creditX = width - Minecraft.getInstance().font.width(credit) - EDGE_PADDING;
        var creator = put(new ClickableLabelElement(
                Spatials.positionXY(creditX, TEXT_TOP),
                UiTheme.muted(credit), LabelTextStyle.defaultStyle(),
                () -> openLink(parent, ModLinks.CREATOR_PAGE)));
        creator.setSupplier(() -> UiTheme.muted(credit));
        creator.tooltip(() -> NativeUi.tr("credit_tooltip"));
    }

    private ClickableLabelElement addUpdateLink(Screen parent, int width) {
        String text = requireNonNull(NativeUi.tr("update_available").getString());
        int updateX = (width - Minecraft.getInstance().font.width(text)) / 2;
        var link = put(new ClickableLabelElement(
                Spatials.positionXY(updateX, TEXT_TOP),
                UiTheme.text(text), LabelTextStyle.defaultStyle(),
                () -> openLink(parent, ModLinks.MOD_PAGE)));
        link.setSupplier(() -> UiTheme.text(text));
        link.tooltip(() -> NativeUi.tr("update_available_tooltip"));
        return link;
    }

    private String versionLabel() {
        return "v" + ModLinks.version();
    }

    public void refresh() {
        update.setVisible(UpdateChecker.isUpdateAvailable());
    }

    private static void openLink(Screen parent, @javax.annotation.Nonnull String url) {
        var client = Minecraft.getInstance();
        client.setScreen(new ConfirmLinkScreen(accepted -> {
            if (accepted) {
                Util.getPlatform().openUri(url);
            }
            client.setScreen(parent);
        }, url, false));
    }
}
