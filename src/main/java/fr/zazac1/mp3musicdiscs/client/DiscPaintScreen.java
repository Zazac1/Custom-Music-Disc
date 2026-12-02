package fr.zazac1.mp3musicdiscs.client;

import net.minecraft.client.util.InputMappings;

import fr.zazac1.mp3musicdiscs.DiscDefinition;
import fr.zazac1.mp3musicdiscs.DiscPixels;

import fr.zazac1.mp3musicdiscs.client.compat.GuiGraphics;
import fr.zazac1.mp3musicdiscs.client.compat.Button;
import fr.zazac1.mp3musicdiscs.client.compat.Tooltip;
import net.minecraft.client.gui.screen.Screen;
import fr.zazac1.mp3musicdiscs.client.input.KeyEvent;
import fr.zazac1.mp3musicdiscs.client.input.MouseButtonEvent;
import net.minecraft.item.ItemStack;

import java.util.Arrays;
import java.util.EnumMap;

/** Pixel painting workspace, using the companion mods' panels, native buttons and drafts. */
final class DiscPaintScreen extends MusicScreen {
    private static final int[] PALETTE = {
        0xFF1D1D21, 0xFF474F52, 0xFF9D9D97, 0xFFF9FFFE,
        0xFFB02E26, 0xFFF9801D, 0xFFFED83D, 0xFF80C71F,
        0xFF5E7C16, 0xFF169C9C, 0xFF3AB3DA, 0xFF3C44AA,
        0xFF8932B8, 0xFFC74EBD, 0xFFF38BAA, 0xFF835432
    };
    private final Screen parent;
    private final DiscDefinition.Appearance target;
    private final DiscPaintCanvas canvas;
    private final int[] initial;
    private final EnumMap<DiscPaintCanvas.Tool, Button> toolButtons =
            new EnumMap<>(DiscPaintCanvas.Tool.class);
    private DiscPaintCanvas.Tool tool = DiscPaintCanvas.Tool.PENCIL;
    private int colour = 0xFFF9FFFE, brushSize = 1;
    private boolean grid = true, drawing;
    private Button undo, redo, sizeButton, gridButton, colourButton;
    private ItemStack preview = ItemStack.EMPTY;
    private final DiscDefinition.Appearance previewAppearance = new DiscDefinition.Appearance();

    DiscPaintScreen(Screen parent, DiscDefinition.Appearance target) {
        super("paint.title");
        this.parent = parent;
        this.target = target;
        initial = DiscPixels.copy(target);
        canvas = new DiscPaintCanvas(initial);
    }

    private int sideW() {
        return Math.min(164, Math.max(148, width / 3));
    }

    private int sideX() {
        return width - 8 - sideW();
    }

    private int cell() {
        return Math.max(1, Math.min(sideX() - 32, height - 120) / 16);
    }

    private int boardSize() {
        return cell() * 16;
    }

    private int boardX() {
        return 8 + (sideX() - 16 - boardSize()) / 2;
    }

    private int boardY() {
        return 78 + Math.max(0, (height - 120 - boardSize()) / 2);
    }

    @Override
    protected void init() {
        canvas.end();
        drawing = false;
        toolButtons.clear();
        addLegacyRenderable(this::drawWorkspace);
        int w = Math.min(88, (width - 42) / 4), start = (width - (4 * w + 18)) / 2;
        int i = 0;
        for (DiscPaintCanvas.Tool value : DiscPaintCanvas.Tool.values()) {
            Button button =
                    button(
                            "paint.tool." + value.name().toLowerCase(java.util.Locale.ROOT),
                            start + i++ * (w + 6),
                            30,
                            w,
                            () -> {
                                tool = value;
                                updateActions();
                            });
            button.setTooltip(
                    Tooltip.create(
                            text("paint.hint." + value.name().toLowerCase(java.util.Locale.ROOT))));
            toolButtons.put(value, button);
        }
        int x = sideX() + 6, wSide = sideW() - 12, half = (wSide - 4) / 2;
        undo =
                button(
                        "paint.undo",
                        x,
                        62,
                        half,
                        () -> {
                            canvas.undo();
                            changed();
                        });
        redo =
                button(
                        "paint.redo",
                        x + half + 4,
                        62,
                        half,
                        () -> {
                            canvas.redo();
                            changed();
                        });
        undo.setTooltip(Tooltip.create(text("paint.undo_hint")));
        redo.setTooltip(Tooltip.create(text("paint.redo_hint")));
        sizeButton =
                button(
                        "paint.size",
                        x,
                        86,
                        half,
                        () -> {
                            brushSize = brushSize % 3 + 1;
                            updateActions();
                        });
        sizeButton.setTooltip(Tooltip.create(text("paint.size_hint")));
        gridButton = button("paint.grid", x + half + 4, 86, half, this::toggleGrid);
        gridButton.setTooltip(Tooltip.create(text("paint.grid_hint")));
        colourButton =
                button(
                        "paint.colour",
                        x,
                        110,
                        wSide,
                        () ->
                                minecraft.setScreen(
                                        new DiscColourScreen(this, colour, next -> colour = next)));
        colourButton.setTooltip(Tooltip.create(text("paint.colour_hint")));
        int tile = wSide / 8;
        for (int p = 0; p < PALETTE.length; p++) {
            int value = PALETTE[p], bx = x + (p % 8) * tile, by = 134 + (p / 8) * 18;
            Button swatch =
                    addRenderableWidget(
                            Button.builder(
                                            fr.zazac1.mp3musicdiscs.Texts.empty(),
                                            b -> {
                                                colour = value;
                                                updateActions();
                                            })
                                    .createNarration(s ->
                                            fr.zazac1.mp3musicdiscs.Texts.literal(
                                                    String.format("#%06X", value & 0xFFFFFF)))
                                    .bounds(bx, by, tile - 2, 16)
                                    .build());
            swatch.setTooltip(
                    Tooltip.create(
                            fr.zazac1.mp3musicdiscs.Texts.literal(
                                    String.format("#%06X", value & 0xFFFFFF))));
            addLegacyRenderable((g, mx, my, d) -> {
                g.pose().translate(0, 0, 1);
                g.fill(bx + 3, by + 3, bx + tile - 5, by + 13, value);
                if (colour == value) g.renderOutline(bx, by, tile - 2, 16, MusicScreenStyle.ACCENT);
            });
        }
        Button reset =
                button(
                        "paint.reset",
                        x,
                        174,
                        half,
                        () -> {
                            canvas.replace(DiscPixels.base());
                            changed();
                        });
        reset.setTooltip(Tooltip.create(text("paint.reset_hint")));
        Button clear =
                button(
                        "paint.clear",
                        x + half + 4,
                        174,
                        half,
                        () -> {
                            canvas.replace(new int[256]);
                            changed();
                        });
        clear.setTooltip(Tooltip.create(text("paint.clear_hint")));
        iconButton(
                "cancel",
                MusicSprites.REJECT,
                width / 2 - 104,
                height - 28,
                100,
                20,
                this::onClose);
        iconButton("apply", MusicSprites.ACCEPT, width / 2 + 4, height - 28, 100, 20, this::apply);
        changed();
        addLegacyRenderable((g, mx, my, d) -> {
            g.pose().translate(0, 0, 1);
            g.fill(sideX() + 10, 115, sideX() + 24, 125, colour);
        });
    }

    private void changed() {
        DiscDefinition disc = new DiscDefinition();
        previewAppearance.pixels = canvas.copy();
        disc.appearance = previewAppearance;
        preview = MusicDisplayStacks.disc(disc);
        updateActions();
    }

    private void updateActions() {
        if (undo == null) return;
        undo.active = canvas.canUndo();
        redo.active = canvas.canRedo();
        sizeButton.active =
                tool == DiscPaintCanvas.Tool.PENCIL || tool == DiscPaintCanvas.Tool.ERASER;
        sizeButton.setMessage(text("paint.size_value", brushSize));
        gridButton.setMessage(text("paint.grid").withStyle(style -> style.withColor(net.minecraft.util.text.Color.fromRgb(grid ? 0x55FF55 : 0xAAAAAA))));
        colourButton.setMessage(
                fr.zazac1.mp3musicdiscs.Texts.literal(
                        String.format("#%06X", colour & 0xFFFFFF)));
        toolButtons.forEach((value, button) ->
                button.setMessage(
                        text("paint.tool." + value.name().toLowerCase(java.util.Locale.ROOT))
                                .withStyle(style -> style.withColor(net.minecraft.util.text.Color.fromRgb(value == tool ? 0xFFFF55 : 0xFFFFFF)))));
    }

    private void toggleGrid() {
        grid = !grid;
        updateActions();
    }

    private void drawWorkspace(GuiGraphics g, int mx, int my, float delta) {
        heading(g);
        MusicScreenStyle.panel(g, 8, 58, sideX() - 8, height - 36);
        MusicScreenStyle.panel(g, sideX(), 58, width - 8, height - 36);
        g.drawString(font, text("paint.canvas"), 14, 64, MusicScreenStyle.ACCENT, false);
        int x = boardX(), y = boardY(), cell = cell(), size = boardSize();
        for (int py = 0; py < 16; py++)
            for (int px = 0; px < 16; px++) {
                int left = x + px * cell, top = y + py * cell;
                g.fill(
                        left,
                        top,
                        left + cell,
                        top + cell,
                        ((px + py) & 1) == 0 ? 0xFF777777 : 0xFF555555);
                int pixel = canvas.colour(px, py);
                if (pixel >>> 24 != 0) g.fill(left, top, left + cell, top + cell, pixel);
            }
        if (grid)
            for (int n = 1; n < 16; n++) {
                g.vLine(x + n * cell, y, y + size - 1, 0x55333333);
                g.hLine(x, x + size - 1, y + n * cell, 0x55333333);
            }
        g.renderOutline(x - 1, y - 1, size + 2, size + 2, MusicScreenStyle.BORDER);
        if (inside(mx, my, x, y, size, size))
            g.renderOutline(
                    x + (mx - x) / cell * cell, y + (my - y) / cell * cell, cell, cell, 0xFFFFFFFF);

        if (height >= 320) {
            g.drawString(
                    font,
                    text("paint.in_game"),
                    sideX() + 8,
                    height - 104,
                    MusicScreenStyle.MUTED,
                    false);
            int previewX = sideX() + (sideW() - 16) / 2;
            if (!preview.isEmpty()) g.renderItem(preview, previewX, height - 84);
            else DiscPreview.draw(g, previewX, height - 84, 16, previewAppearance);
        }
    }

    private boolean onCanvas(double x, double y) {
        return inside(x, y, boardX(), boardY(), boardSize(), boardSize());
    }

    private void paint(double mouseX, double mouseY) {
        if (!onCanvas(mouseX, mouseY)) {
            canvas.disconnect();
            return;
        }
        int x = (int) (mouseX - boardX()) / cell(), y = (int) (mouseY - boardY()) / cell();
        canvas.draw(x, y, tool == DiscPaintCanvas.Tool.ERASER ? 0 : colour, brushSize);
        changed();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
        if (super.mouseClicked(e, twice)) return true;
        if (!onCanvas(e.x(), e.y())) return false;
        int x = (int) (e.x() - boardX()) / cell(), y = (int) (e.y() - boardY()) / cell();
        if (e.button() == org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_RIGHT
                || tool == DiscPaintCanvas.Tool.PICKER) {
            int picked = canvas.colour(x, y);
            if (picked >>> 24 != 0) colour = picked;
            if (tool == DiscPaintCanvas.Tool.PICKER) tool = DiscPaintCanvas.Tool.PENCIL;
            updateActions();
            return true;
        }
        if (e.button() != org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;
        if (tool == DiscPaintCanvas.Tool.FILL) {
            canvas.fill(x, y, colour);
            changed();
        } else {
            canvas.begin();
            drawing = true;
            paint(e.x(), e.y());
        }
        setFocused((net.minecraft.client.gui.IGuiEventListener) null);
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        if (drawing) {
            paint(e.x(), e.y());
            return true;
        }
        return super.mouseDragged(e, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent e) {
        if (drawing) {
            drawing = false;
            canvas.end();
            changed();
            return true;
        }
        return super.mouseReleased(e);
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        if (e.hasControlDown() && e.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_Z) {
            if (e.hasShiftDown()) canvas.redo();
            else canvas.undo();
            changed();
            return true;
        }
        if (e.hasControlDown() && e.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_Y) {
            canvas.redo();
            changed();
            return true;
        }
        DiscPaintCanvas.Tool next =
                switch (e.key()) {
                    case org.lwjgl.glfw.GLFW.GLFW_KEY_B -> DiscPaintCanvas.Tool.PENCIL;
                    case org.lwjgl.glfw.GLFW.GLFW_KEY_E -> DiscPaintCanvas.Tool.ERASER;
                    case org.lwjgl.glfw.GLFW.GLFW_KEY_F -> DiscPaintCanvas.Tool.FILL;
                    case org.lwjgl.glfw.GLFW.GLFW_KEY_I -> DiscPaintCanvas.Tool.PICKER;
                    default -> null;
                };
        if (next != null) {
            tool = next;
            updateActions();
            return true;
        }
        if (e.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_G) {
            toggleGrid();
            return true;
        }
        return super.keyPressed(e);
    }

    private void apply() {
        canvas.end();
        target.pixels = canvas.copy();
        minecraft.setScreen(parent);
    }

    @Override
    public void onClose() {
        canvas.end();
        drawing = false;
        if (Arrays.equals(initial, canvas.copy())) minecraft.setScreen(parent);
        else
            minecraft.setScreen(
                    MusicConfirmationScreen.unsaved(
                            this, this::apply, () -> minecraft.setScreen(parent)));
    }
}
