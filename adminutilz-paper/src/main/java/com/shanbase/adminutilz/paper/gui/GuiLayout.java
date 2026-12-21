package com.shanbase.adminutilz.paper.gui;

/**
 * Layout constants and slot maps so every menu type has consistent, readable
 * placement.  Slots are grouped by purpose: header, sections, content, nav.
 *
 * <p>54-slot hubs:
 * <pre>
 *  0  1  2  3  [4]  6  7  8      border
 *  9 [H] 11 12 [13] 14 [15] 16 17  categories / quick actions
 * 18 [19] 20 [21] 22 [23] 24 [25] 26  items
 * 27 [28] 29 [30] [31] 32 [33] 34  status row
 * 35 ... 43                    filler
 * [45] [48] [50]              Back | Refresh | Close
 * </pre>
 *
 * <p>54-slot lists:
 * <pre>
 *  0..8      border
 *  9..44     content (36 per page)
 * [45] [46] [47] [48] [49] [50] [52] [53]  Back | Search | Clear | Prev | Page | Next | List | Close
 * </pre>
 *
 * <p>36-slot submenus:
 * <pre>
 *  0..8   border
 *   [13]  header
 *  19..25 action items
 * [27] [31] [34]  Back | Refresh | Close
 * </pre>
 *
 * <p>27-slot confirm:
 * <pre>
 *   [11] [13] [15]  Confirm | Message | Cancel
 * </pre>
 */
public final class GuiLayout {
    /* ---------------------------------------------------------------- sizes */
    public static final int HUB_SIZE = 54;
    public static final int LIST_SIZE = 54;
    public static final int SUBMENU_SIZE = 36;
    public static final int CONFIRM_SIZE = 27;
    public static final int LIST_PER_PAGE = 36;
    public static final int LIST_CONTENT_START = 9;

    /* ---------------------------------------------------------------- hub slots (54) */
    public static final int HUB_HEADER_SLOT = 4;
    public static final int HUB_CATEGORY_ROW = 9;
    public static final int HUB_CATEGORY_1 = 11;
    public static final int HUB_CATEGORY_2 = 13;
    public static final int HUB_CATEGORY_3 = 15;
    public static final int HUB_CATEGORY_4 = 17;
    public static final int HUB_QUICK_ROW = 18;
    public static final int HUB_QUICK_1 = 20;
    public static final int HUB_QUICK_2 = 22;
    public static final int HUB_QUICK_3 = 24;
    public static final int HUB_STATUS_ROW = 27;
    public static final int HUB_STATUS_1 = 29;
    public static final int HUB_STATUS_2 = 31;
    public static final int HUB_STATUS_3 = 33;

    /* ---------------------------------------------------------------- nav slots */
    /** 54-slot nav: back / refresh / close. */
    public static final int NAV_BACK_54 = 45;
    public static final int NAV_REFRESH_54 = 48;
    public static final int NAV_CLOSE_54 = 50;

    /** 36-slot nav: back / refresh / close. */
    public static final int NAV_BACK_36 = 27;
    public static final int NAV_REFRESH_36 = 31;
    public static final int NAV_CLOSE_36 = 34;

    /** List nav (54): back / search / clear / prev / page / next / list / close. */
    public static final int LIST_BACK = 45;
    public static final int LIST_SEARCH = 46;
    public static final int LIST_CLEAR = 47;
    public static final int LIST_PAGE_LABEL = 48;
    public static final int LIST_PREV = 49;
    public static final int LIST_NEXT = 50;
    public static final int LIST_PLAYERS = 52;
    public static final int LIST_CLOSE = 53;

    /* ---------------------------------------------------------------- submenu slots (36) */
    public static final int SUBMENU_HEADER = 13;

    /* ---------------------------------------------------------------- confirm slots (27) */
    public static final int CONFIRM_YES = 11;
    public static final int CONFIRM_MESSAGE = 13;
    public static final int CONFIRM_NO = 15;

    private GuiLayout() {
    }
}
