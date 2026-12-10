package dev.massuus.vaultpartyui.client.ui.component;

import static java.util.Objects.requireNonNull;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import dev.massuus.vaultpartyui.client.ui.layout.PartyLayout;
import dev.massuus.vaultpartyui.client.ui.model.PlayerRowState;
import iskallia.vault.client.gui.framework.element.VerticalScrollClipContainer;
import iskallia.vault.client.gui.framework.screen.layout.ScreenLayout;
import iskallia.vault.client.gui.framework.spatial.Padding;
import iskallia.vault.client.gui.style.InsetInk;

/** VH owns clipping, wheel input, dragging, and scrollbar rendering. */
public final class PlayerList extends VerticalScrollClipContainer<PlayerList> {
    private List<PlayerRowState> rows;
    private int sectionStart = -1;
    private final List<PlayerRow> rendered = new ArrayList<>();
    public PlayerList(int x, int y, int width, int height) { super(NativeUi.bounds(x, y, width, height), new Padding(PartyLayout.LIST_PADDING, PartyLayout.LIST_PADDING, PartyLayout.LIST_PADDING, PartyLayout.LIST_PADDING), InsetInk.current().inset()); }
    public void rows(List<PlayerRowState> next, BiFunction<Integer, PlayerRowState, PlayerRow> factory) {
        rows(next, -1, factory);
    }
    public void rows(List<PlayerRowState> next, int section, BiFunction<Integer, PlayerRowState, PlayerRow> factory) {
        if (next.equals(rows) && sectionStart == section) return;
        rows = next;
        sectionStart = section;
        innerContainerElement.getElementStore().removeAllElements();
        rendered.clear();
        if (next.isEmpty()) addElement(new InsetLabel(PartyLayout.ROW_LEFT, PartyLayout.LIST_EMPTY_Y, () -> NativeUi.tr("no_matching").getString(), true));
        int y = 0;
        for (int i = 0; i < next.size(); i++) {
            if (i == section) y += PartyLayout.HEADER_HEIGHT;
            if (i == section) addElement(new InsetLabel(PartyLayout.ROW_LEFT, y - PartyLayout.HEADER_HEIGHT + PartyLayout.ROW_TEXT_Y,
                    () -> net.minecraft.client.Minecraft.getInstance().font.plainSubstrByWidth(requireNonNull(NativeUi.tr("voice_not_party").getString()), rowWidth()), false));
            rendered.add(addElement(factory.apply(y, next.get(i))));
            y += PartyLayout.rowHeight(rowWidth(), next.get(i).self());
        }
        ScreenLayout.requestLayout();
    }
    public int rowWidth() { return getFixedSpatial().width() - verticalScrollBarElement.getFixedSpatial().width() - 1 - padding.horizontal(); }
    public void select(int index, boolean reveal) {
        for (int i = 0; i < rendered.size(); i++) rendered.get(i).selected(i == index);
        if (reveal && index >= 0) {
            int total = rows.stream().mapToInt(row -> PartyLayout.rowHeight(rowWidth(), row.self())).sum()
                    + (sectionStart >= 0 ? PartyLayout.HEADER_HEIGHT : 0);
            int rowHeight = PartyLayout.rowHeight(rowWidth(), rows.get(index).self());
            int overflow = total - innerHeight();
            if (overflow > 0) {
                float currentTop = verticalScrollBarElement.getValue() * overflow;
                int rowTop = rows.subList(0, index).stream().mapToInt(row -> PartyLayout.rowHeight(rowWidth(), row.self())).sum()
                        + (sectionStart >= 0 && index >= sectionStart ? PartyLayout.HEADER_HEIGHT : 0);
                if (rowTop < currentTop) verticalScrollBarElement.setValue(rowTop / (float)overflow);
                else if (rowTop + rowHeight > currentTop + innerHeight())
                    verticalScrollBarElement.setValue((rowTop + rowHeight - innerHeight()) / (float)overflow);
            }
        }
    }
}
