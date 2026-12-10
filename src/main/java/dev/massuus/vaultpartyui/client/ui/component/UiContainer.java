package dev.massuus.vaultpartyui.client.ui.component;

import iskallia.vault.client.gui.framework.element.ContainerElement;
import iskallia.vault.client.gui.framework.element.spi.IElement;
import iskallia.vault.client.gui.framework.element.NineSliceTextInputElement;
import iskallia.vault.client.gui.framework.spatial.spi.ISpatial;

/** Public composition surface for small, independently owned native VH components. */
public class UiContainer extends ContainerElement<UiContainer> {
    public UiContainer(ISpatial spatial) { super(spatial); }
    public <T extends IElement> T put(T element) { return addElement(element); }

    private NineSliceTextInputElement<?> focusedInput() {
        for (var element : getElementStore().getGuiEventElementList())
            if (element instanceof NineSliceTextInputElement<?> input && input.canConsumeInput()) return input;
        return null;
    }

    @Override public boolean onMouseClicked(double x, double y, int button) {
        for (var element : getElementStore().getGuiEventElementList())
            if (element instanceof NineSliceTextInputElement<?> input && !input.containsMouse(x, y)) input.setFocused(false);
        return super.onMouseClicked(x, y, button);
    }

    @Override public boolean onCharTyped(char character, int modifiers) {
        var input = focusedInput();
        return input != null ? input.charTyped(character, modifiers) : super.onCharTyped(character, modifiers);
    }

    @Override public boolean onKeyPressed(int key, int scan, int modifiers) {
        var input = focusedInput();
        return input != null ? input.keyPressed(key, scan, modifiers) : super.onKeyPressed(key, scan, modifiers);
    }
}
