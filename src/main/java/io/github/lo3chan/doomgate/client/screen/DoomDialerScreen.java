package io.github.lo3chan.doomgate.client.screen;

import io.github.lo3chan.doomgate.blockentity.DoomDialerBlockEntity;
import io.github.lo3chan.doomgate.dialing.DialerStatus;
import io.github.lo3chan.doomgate.menu.DoomDialerMenu;
import io.github.lo3chan.doomgate.network.DialerPackets;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Doom Dialer screen (SPEC §12, THEME.md §3). Button-driven, no custom textures:
 * a 6x6 keypad of rune-numbered buttons (1..36), a 7-slot rune strip (6 entered runes +
 * PoO 0), and Local Gate / Dial / Clear / Close Wormhole buttons. All state comes from the
 * synced {@link DoomDialerBlockEntity} update tag; every button press sends a server-bound
 * {@link DialerPackets} payload and the server replies via BE sync.
 *
 * <p>Visual verification limit: this screen compiles and is registered via
 * {@code RegisterMenuScreensEvent}, but GameTests are headless and cannot verify layout,
 * legibility, or click handling in a real client (manual check required).
 */
public class DoomDialerScreen extends Screen implements MenuAccess<DoomDialerMenu> {

    // Theme palette ARGB (docs/THEME.md §2).
    private static final int COL_PANEL = 0xF015171A;
    private static final int COL_TRIM = 0xFF23262B;
    private static final int COL_GUNMETAL = 0xFF3A3E45;
    private static final int COL_EMERALD = 0xFF2FD47A;
    private static final int COL_HOT_CORE = 0xFF9BFFC4;
    private static final int COL_CRIMSON = 0xFFC83232;
    private static final int COL_AMBER = 0xFFD08B2A;
    private static final int COL_TEXT = 0xFFE0E4E8;
    private static final int COL_MUTED = 0xFF9BA1A8;
    private static final int COL_SLOT_BED = 0xFF1B7F4B;
    private static final int COL_DEEP = 0xFF0E3B32;

    private static final int PANEL_W = 300;
    private static final int PANEL_H = 216;
    private static final int GRID_COLS = 6;
    private static final int GRID_ROWS = 6;
    private static final int RUNE_BTN = 18;
    private static final int RUNE_GAP = 2;
    private static final int STRIP_SLOT = 18;
    private static final int STRIP_GAP = 2;
    private static final int CTRL_W = 124;
    private static final int CTRL_H = 17;
    private static final int CTRL_STEP = 20;
    private static final int KNOWN_ROWS = 10;
    private static final int KNOWN_ROW_H = 10;

    private final DoomDialerMenu menu;
    private final List<Button> runeButtons = new ArrayList<>();
    private Button localButton;
    private Button dialButton;
    private Button clearButton;
    private Button closeButton;
    private Button knownButton;
    private Button extendButton;
    private boolean showKnown;
    private int knownScroll;

    /** MenuScreens.ScreenConstructor signature used by RegisterMenuScreensEvent. */
    public DoomDialerScreen(DoomDialerMenu menu, net.minecraft.world.entity.player.Inventory inventory,
            Component title) {
        super(title);
        this.menu = menu;
    }

    @Override
    public DoomDialerMenu getMenu() {
        return menu;
    }

    @Nullable
    private DoomDialerBlockEntity dialer() {
        return menu.getDialer(this.minecraft == null ? null : this.minecraft.player);
    }

    private int panelLeft() {
        return (this.width - PANEL_W) / 2;
    }

    private int panelTop() {
        return (this.height - PANEL_H) / 2;
    }

    private int gridLeft() {
        return panelLeft() + 14;
    }

    private int gridTop() {
        return panelTop() + 62;
    }

    private int stripLeft() {
        return panelLeft() + (PANEL_W - (7 * STRIP_SLOT + 6 * STRIP_GAP)) / 2;
    }

    private int stripTop() {
        return panelTop() + 36;
    }

    private int controlsLeft() {
        return panelLeft() + 158;
    }

    @Override
    protected void init() {
        super.init();
        runeButtons.clear();
        int gl = gridLeft();
        int gt = gridTop();
        for (int i = 0; i < 36; i++) {
            int rune = i + 1;
            int col = i % GRID_COLS;
            int row = i / GRID_COLS;
            int x = gl + col * (RUNE_BTN + RUNE_GAP);
            int y = gt + row * (RUNE_BTN + RUNE_GAP);
            Button button = Button.builder(Component.literal(String.valueOf(rune)), b -> {
                        sendRune(rune);
                        b.setFocused(false);
                    })
                    .bounds(x, y, RUNE_BTN, RUNE_BTN)
                    .build();
            runeButtons.add(button);
            addRenderableWidget(button);
        }

        int cx = controlsLeft();
        int cy = gt;
        localButton = Button.builder(Component.translatable("gui.doomgate.dialer.button.local_gate"), b -> {
                    DoomDialerBlockEntity be = dialer();
                    String address = be == null ? null : be.getLinkedAddress();
                    if (address != null && this.minecraft != null && this.minecraft.keyboardHandler != null) {
                        this.minecraft.keyboardHandler.setClipboard(address);
                    }
                    PacketDistributor.sendToServer(new DialerPackets.ReadLocalPayload(menu.getDialerPos()));
                })
                .bounds(cx, cy, CTRL_W, CTRL_H)
                .build();
        addRenderableWidget(localButton);

        dialButton = Button.builder(Component.translatable("gui.doomgate.dialer.button.dial"), b ->
                        PacketDistributor.sendToServer(new DialerPackets.DialPayload(menu.getDialerPos())))
                .bounds(cx, cy + CTRL_STEP, CTRL_W, CTRL_H)
                .build();
        addRenderableWidget(dialButton);

        clearButton = Button.builder(Component.translatable("gui.doomgate.dialer.button.clear"), b ->
                        PacketDistributor.sendToServer(new DialerPackets.ClearRunesPayload(menu.getDialerPos())))
                .bounds(cx, cy + 2 * CTRL_STEP, CTRL_W, CTRL_H)
                .build();
        addRenderableWidget(clearButton);

        closeButton = Button.builder(Component.translatable("gui.doomgate.dialer.button.close"), b ->
                        PacketDistributor.sendToServer(new DialerPackets.ClosePayload(menu.getDialerPos())))
                .bounds(cx, cy + 3 * CTRL_STEP, CTRL_W, CTRL_H)
                .build();
        addRenderableWidget(closeButton);

        knownButton = Button.builder(Component.translatable("gui.doomgate.dialer.button.known"), b -> {
                    showKnown = !showKnown;
                    if (showKnown) {
                        knownScroll = 0;
                        PacketDistributor.sendToServer(new DialerPackets.KnownListPayload(menu.getDialerPos()));
                    }
                })
                .bounds(cx, cy + 4 * CTRL_STEP, CTRL_W, CTRL_H)
                .build();
        addRenderableWidget(knownButton);

        extendButton = Button.builder(Component.translatable("gui.doomgate.dialer.button.extend"), b ->
                        PacketDistributor.sendToServer(new DialerPackets.ExtendPayload(menu.getDialerPos())))
                .bounds(cx, cy + 5 * CTRL_STEP, CTRL_W, CTRL_H)
                .build();
        addRenderableWidget(extendButton);
    }

    private void sendRune(int rune) {
        PacketDistributor.sendToServer(new DialerPackets.RunePressPayload(menu.getDialerPos(), rune));
    }

    private void refreshButtons() {
        DoomDialerBlockEntity be = dialer();
        int count = be == null ? 0 : be.getEnteredCount();
        for (int i = 0; i < runeButtons.size(); i++) {
            int rune = i + 1;
            boolean selected = be != null && be.hasEnteredRune(rune);
            runeButtons.get(i).active = be != null && !selected && count < 6;
        }
        boolean linked = be != null && be.getLinkedAddress() != null;
        if (dialButton != null) {
            dialButton.active = linked && count == 6;
        }
        if (clearButton != null) {
            clearButton.active = be != null && (count > 0 || be.getTargetAddress() != null);
        }
        if (closeButton != null) {
            closeButton.active = be != null && (be.getLastStatus() == DialerStatus.OPEN
                    || be.getLastStatus() == DialerStatus.GATEWARM
                    || be.getLastStatus() == DialerStatus.DIALING);
        }
        if (localButton != null) {
            localButton.active = be != null;
        }
        if (knownButton != null) {
            knownButton.active = be != null;
        }
        if (extendButton != null) {
            // Client-side hint only; server revalidates OPEN + linked gate reach/menu.
            extendButton.active = be != null && be.getLastStatus() == DialerStatus.OPEN;
        }
    }

    private int knownBoxLeft() {
        return gridLeft() - 2;
    }

    private int knownBoxTop() {
        return gridTop() - 2;
    }

    private int knownBoxWidth() {
        return GRID_COLS * RUNE_BTN + (GRID_COLS - 1) * RUNE_GAP + 4;
    }

    private int knownBoxHeight() {
        return GRID_ROWS * RUNE_BTN + (GRID_ROWS - 1) * RUNE_GAP + 4;
    }

    private boolean insideKnownBox(double mouseX, double mouseY) {
        int x = knownBoxLeft();
        int y = knownBoxTop();
        return mouseX >= x && mouseX <= x + knownBoxWidth()
                && mouseY >= y && mouseY <= y + knownBoxHeight();
    }

    @Nullable
    private String knownEntryAt(double mouseX, double mouseY) {
        DoomDialerBlockEntity be = dialer();
        if (be == null || !insideKnownBox(mouseX, mouseY)) {
            return null;
        }
        List<String> list = be.getKnownList();
        int row = (int) ((mouseY - (knownBoxTop() + 15)) / KNOWN_ROW_H);
        if (row < 0 || row >= KNOWN_ROWS) {
            return null;
        }
        int index = knownScroll + row;
        return index >= 0 && index < list.size() ? list.get(index) : null;
    }

    private void fillFromKnown(String address) {
        String[] parts = address.split("-");
        if (parts.length != 7) {
            return;
        }
        int[] runes = new int[6];
        try {
            for (int i = 0; i < 6; i++) {
                runes[i] = Integer.parseInt(parts[i]);
            }
        } catch (NumberFormatException ignored) {
            return;
        }
        // Clear then press the six runes via existing RunePress packets (server validates).
        PacketDistributor.sendToServer(new DialerPackets.ClearRunesPayload(menu.getDialerPos()));
        for (int rune : runes) {
            sendRune(rune);
        }
        showKnown = false;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (showKnown && button == 0) {
            String entry = knownEntryAt(mouseX, mouseY);
            if (entry != null) {
                fillFromKnown(entry);
                return true;
            }
            if (insideKnownBox(mouseX, mouseY)) {
                return true; // swallow clicks over the overlay instead of hidden keypad buttons
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (showKnown && insideKnownBox(mouseX, mouseY)) {
            DoomDialerBlockEntity be = dialer();
            int size = be == null ? 0 : be.getKnownList().size();
            int maxScroll = Math.max(0, size - KNOWN_ROWS);
            knownScroll = Math.max(0, Math.min(maxScroll, knownScroll - (int) Math.signum(scrollY)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void renderBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(guiGraphics, mouseX, mouseY, partialTick);
        int left = panelLeft();
        int top = panelTop();
        guiGraphics.fill(left, top, left + PANEL_W, top + PANEL_H, COL_PANEL);
        // Frame: gunmetal edge + dark steel inner trim + emerald hairline accent.
        guiGraphics.renderOutline(left, top, PANEL_W, PANEL_H, COL_GUNMETAL);
        guiGraphics.renderOutline(left + 1, top + 1, PANEL_W - 2, PANEL_H - 2, COL_TRIM);
        guiGraphics.fill(left + 12, top + 31, left + PANEL_W - 12, top + 32, COL_EMERALD);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        refreshButtons();
        super.render(guiGraphics, mouseX, mouseY, partialTick);

        DoomDialerBlockEntity be = dialer();
        int left = panelLeft();
        int top = panelTop();

        // Title (THEME.md verbatim: "Doom Dialer").
        guiGraphics.drawCenteredString(this.font, this.title, left + PANEL_W / 2, top + 8, COL_TEXT);

        // Bound gate address / unlinked line.
        Component boundLine;
        if (be != null && be.isLinked() && be.getLinkedAddress() != null) {
            boundLine = Component.translatable("gui.doomgate.dialer.bound_address", be.getLinkedAddress());
        } else {
            boundLine = Component.translatable("gui.doomgate.dialer.unlinked");
        }
        guiGraphics.drawCenteredString(this.font, boundLine, left + PANEL_W / 2, top + 19, COL_MUTED);

        drawRuneStrip(guiGraphics, be);
        drawRuneButtonHighlights(guiGraphics, be);
        if (showKnown && be != null) {
            drawKnownList(guiGraphics, be);
        }
        drawStatus(guiGraphics, be, left, top);
    }

    private void drawKnownList(GuiGraphics guiGraphics, DoomDialerBlockEntity be) {
        int x = knownBoxLeft();
        int y = knownBoxTop();
        int w = knownBoxWidth();
        int h = knownBoxHeight();
        guiGraphics.fill(x, y, x + w, y + h, COL_PANEL);
        guiGraphics.renderOutline(x, y, w, h, COL_GUNMETAL);
        guiGraphics.renderOutline(x + 1, y + 1, w - 2, h - 2, COL_TRIM);
        Component header = Component.translatable("gui.doomgate.dialer.button.known");
        guiGraphics.drawCenteredString(this.font, header, x + w / 2, y + 4, COL_HOT_CORE);

        List<String> list = be.getKnownList();
        int maxScroll = Math.max(0, list.size() - KNOWN_ROWS);
        if (knownScroll > maxScroll) {
            knownScroll = maxScroll;
        }
        if (list.isEmpty()) {
            guiGraphics.drawCenteredString(this.font, Component.literal("-"), x + w / 2, y + 18, COL_MUTED);
            return;
        }
        for (int row = 0; row < KNOWN_ROWS; row++) {
            int index = knownScroll + row;
            if (index >= list.size()) {
                break;
            }
            int rowY = y + 15 + row * KNOWN_ROW_H;
            String address = list.get(index);
            boolean isTarget = address.equals(be.getTargetAddress());
            if (isTarget) {
                guiGraphics.fill(x + 2, rowY - 1, x + w - 2, rowY + 9, 0x552FD47A);
            }
            guiGraphics.drawString(this.font, address, x + 6, rowY, isTarget ? COL_HOT_CORE : COL_TEXT, false);
        }
    }

    private void drawRuneStrip(GuiGraphics guiGraphics, @Nullable DoomDialerBlockEntity be) {
        int left = stripLeft();
        int top = stripTop();
        int count = be == null ? 0 : be.getEnteredCount();
        for (int i = 0; i < 7; i++) {
            int x = left + i * (STRIP_SLOT + STRIP_GAP);
            boolean isPoo = (i == 6);
            boolean filled = isPoo || i < count;
            int bed = filled ? COL_SLOT_BED : COL_TRIM;
            guiGraphics.fill(x, top, x + STRIP_SLOT, top + STRIP_SLOT, bed);
            guiGraphics.renderOutline(x, top, STRIP_SLOT, STRIP_SLOT, filled ? COL_EMERALD : COL_GUNMETAL);
            String label;
            int color;
            if (isPoo) {
                label = "0";
                color = COL_HOT_CORE;
            } else if (i < count && be != null) {
                label = String.valueOf(be.runeAt(i));
                color = COL_HOT_CORE;
            } else {
                label = "-";
                color = COL_MUTED;
            }
            int textX = x + (STRIP_SLOT - this.font.width(label)) / 2;
            int textY = top + (STRIP_SLOT - 8) / 2;
            guiGraphics.drawString(this.font, label, textX, textY, color, false);
        }
        // Target line under strip when a dial is pending/retained.
        if (be != null && be.getTargetAddress() != null) {
            Component target = Component.translatable("gui.doomgate.dialer.target_address", be.getTargetAddress());
            guiGraphics.drawCenteredString(this.font, target, panelLeft() + PANEL_W / 2, top + 21, COL_EMERALD);
        }
    }

    private void drawRuneButtonHighlights(GuiGraphics guiGraphics, @Nullable DoomDialerBlockEntity be) {
        if (be == null) {
            return;
        }
        int gl = gridLeft();
        int gt = gridTop();
        for (int i = 0; i < 36; i++) {
            int rune = i + 1;
            if (!be.hasEnteredRune(rune)) {
                continue;
            }
            int col = i % GRID_COLS;
            int row = i / GRID_COLS;
            int x = gl + col * (RUNE_BTN + RUNE_GAP);
            int y = gt + row * (RUNE_BTN + RUNE_GAP);
            guiGraphics.fill(x, y, x + RUNE_BTN, y + RUNE_BTN, 0x552FD47A);
            guiGraphics.renderOutline(x, y, RUNE_BTN, RUNE_BTN, COL_EMERALD);
        }
    }

    private void drawStatus(GuiGraphics guiGraphics, @Nullable DoomDialerBlockEntity be, int left, int top) {
        Component statusText;
        int color = COL_TEXT;
        if (be == null) {
            statusText = Component.translatable("gui.doomgate.dialer.unlinked");
            color = COL_AMBER;
        } else {
            DialerStatus status = be.getLastStatus();
            statusText = status.describe(be.getStatusNumber(), be.getStatusDetail());
            if (statusText == null) {
                statusText = Component.translatable("gui.doomgate.dialer.status.idle");
                color = COL_MUTED;
            } else if (status.isError()) {
                color = status.isOfflineTone() ? COL_AMBER : COL_CRIMSON;
            } else if (status == DialerStatus.OPEN) {
                color = COL_EMERALD;
            } else if (status == DialerStatus.GATEWARM || status == DialerStatus.LOCAL_READOUT) {
                color = COL_HOT_CORE;
            } else if (status == DialerStatus.DIALING) {
                color = COL_EMERALD;
            }
        }
        int y = top + PANEL_H - 30;
        // Dark readout bed in deep horizon green accent (green-dominant palette).
        guiGraphics.fill(left + 12, y - 3, left + PANEL_W - 12, top + PANEL_H - 10, COL_DEEP);
        guiGraphics.drawWordWrap(this.font, statusText, left + 16, y, PANEL_W - 32, color);
    }
}
