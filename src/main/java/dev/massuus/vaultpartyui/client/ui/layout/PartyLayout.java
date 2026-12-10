package dev.massuus.vaultpartyui.client.ui.layout;

/** Geometry in Minecraft GUI units. Both lists remain side by side at every GUI scale. */
public record PartyLayout(int width, int height, int left, int right, int panelWidth, int panelTop,
        int panelHeight, int toolbarY, int inviteY, int footerY) {
    public static final int MARGIN = 8;
    public static final int GAP = 4;
    public static final int PADDING = 6;
    public static final int BUTTON_HEIGHT = 18;
    public static final int ROW_HEIGHT = 34;
    public static final int INLINE_ROW_HEIGHT = 20;
    public static final int INLINE_ACTION_MIN_WIDTH = 260;
    public static final int HEAD_SIZE = 14;
    public static final int STAR_WIDTH = 12;
    public static final int ICON_SIZE = 9;
    public static final int ROW_LEFT = 2;
    public static final int ROW_TEXT_Y = 3;
    public static final int ROW_HEAD_Y = 1;
    public static final int ROW_ACTION_HEIGHT = 15;
    public static final int ROW_ACTION_MIN_WIDTH = 36;
    public static final int ROW_ACTION_MAX_WIDTH = 70;
    public static final int ROW_STACKED_ACTION_Y = 17;
    public static final int MIN_NAME_WIDTH = 12;
    public static final int DIFFICULTY_NAME_RESERVE = 24;
    public static final int LIST_PADDING = 3;
    public static final int LIST_EMPTY_Y = 4;
    public static final int HEADER_HEIGHT = 18;
    public static final int TITLE_HEIGHT = PADDING + BUTTON_HEIGHT + GAP;
    public static final int SEARCH_HEIGHT = 20;
    public static final int FOOTER_HEIGHT = 16;
    public static final int TARGET_WIDTH = 760;
    public static final int TARGET_HEIGHT = 480;

    public static int rowHeight(int width) {
        return width >= INLINE_ACTION_MIN_WIDTH ? INLINE_ROW_HEIGHT : ROW_HEIGHT;
    }

    public static int rowHeight(int width, boolean self) {
        return self ? INLINE_ROW_HEIGHT : rowHeight(width);
    }

    public static PartyLayout fit(int screenWidth, int screenHeight, boolean incoming) {
        int width = Math.min(TARGET_WIDTH, screenWidth - MARGIN * 2);
        int height = Math.min(TARGET_HEIGHT, screenHeight - MARGIN * 2);
        int header = TITLE_HEIGHT;
        int inviteY = header + (incoming ? BUTTON_HEIGHT + GAP : 0);
        int top = inviteY + BUTTON_HEIGHT + GAP;
        int footerY = height - FOOTER_HEIGHT;
        int toolbarY = footerY - BUTTON_HEIGHT - GAP;
        int panelWidth = (width - PADDING * 2 - GAP) / 2;
        return new PartyLayout(width, height, PADDING, PADDING + panelWidth + GAP, panelWidth, top,
                toolbarY - GAP - top, toolbarY, inviteY, footerY);
    }
}
