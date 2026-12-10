package dev.massuus.vaultpartyui.client.ui.component;

import iskallia.vault.client.gui.framework.element.VerticalScrollClipContainer;
import iskallia.vault.client.gui.framework.element.spi.IElement;
import iskallia.vault.client.gui.framework.spatial.Padding;
import iskallia.vault.client.gui.style.InsetInk;

public final class ScrollingContent extends VerticalScrollClipContainer<ScrollingContent> {
    public ScrollingContent(int x, int y, int width, int height) {
        super(NativeUi.bounds(x, y, width, height), new Padding(3, 3, 3, 3), InsetInk.current().inset());
    }
    public <T extends IElement> T put(T element) { return addElement(element); }
    public int contentWidth() { return getFixedSpatial().width() - verticalScrollBarElement.getFixedSpatial().width() - 1 - padding.horizontal(); }
}
