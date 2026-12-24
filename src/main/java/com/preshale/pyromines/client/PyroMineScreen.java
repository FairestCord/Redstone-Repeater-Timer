package com.preshale.pyromines.client;

import com.preshale.pyromines.PyroMinesMod;
import com.preshale.pyromines.PyroSettings;
import com.preshale.pyromines.TimeParser;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.IntConsumer;
import java.util.function.Predicate;

public class PyroMineScreen extends Screen {
    private static final String[] PAGES = {"Position & Shape", "Look & Sound", "Burn-out, Smoke, Light"};
    private static final String[] PRESET_NAMES = {"Gold", "Red", "Orange", "White", "Silver", "Blue", "Cyan", "Green", "Purple", "Pink"};
    private static final int[] PRESETS = {0xFFC400, 0xFF2020, 0xFF7A00, 0xFFFFFF, 0xC8C8D8, 0x2060FF, 0x20E0FF, 0x30FF40, 0xB040FF, 0xFF50C0};
    private static final int PANEL_W = 340;
    private static final int ROW_H = 22;

    private static int lastPage = 0;

    private final BlockPos pos;
    private final PyroSettings s;
    private int page = lastPage;
    private final List<Label> labels = new ArrayList<>();
    private final Set<String> invalid = new HashSet<>();
    private Button doneButton, testButton;
    private int left, top, bottom;
    private int swatch1Y = -1, swatch2Y = -1, peakY = -1;

    private record Label(String text, int x, int y) {}

    public PyroMineScreen(BlockPos pos, PyroSettings settings) {
        super(Component.literal("Pyro Mine"));
        this.pos = pos;
        this.s = settings;
    }

    @Override
    protected void init() {
        labels.clear();
        invalid.clear();
        swatch1Y = swatch2Y = peakY = -1;
        left = width / 2 - PANEL_W / 2;
        top = Math.max(6, height / 2 - 112);

        // Page tabs
        int tabW = (PANEL_W - 8) / 3;
        for (int i = 0; i < PAGES.length; i++) {
            final int idx = i;
            Button tab = Button.builder(Component.literal(PAGES[i]), b -> switchPage(idx))
                    .bounds(left + i * (tabW + 4), top, tabW, 20).build();
            tab.active = i != page;
            addRenderableWidget(tab);
        }

        int y = top + 28;
        int lx = left + 4;
        int wx = left + 132;
        int ww = PANEL_W - 136;

        switch (page) {
            case 0 -> {
                label("Coordinates", lx, y);
                addRenderableWidget(CycleButton.<Boolean>builder(b -> Component.literal(b ? "Absolute (world X Y Z)" : "Relative to the mine"))
                        .withValues(false, true).withInitialValue(s.absolute).displayOnlyValue()
                        .create(wx, y, ww, 20, Component.literal("Coordinates"), (btn, val) -> {
                            convertCoords(val);
                            rebuildWidgets();
                        }));
                y += ROW_H;
                label(s.absolute ? "X / Y / Z" : "Offset X / Y / Z", lx, y);
                int bw = (ww - 8) / 3;
                numberBox("x", wx, y, bw, fmt(s.x), -30_000_000, 30_000_000, d -> s.x = d);
                numberBox("y", wx + bw + 4, y, bw, fmt(s.y), -2048, 2048, d -> s.y = d);
                numberBox("z", wx + 2 * (bw + 4), y, bw, fmt(s.z), -30_000_000, 30_000_000, d -> s.z = d);
                y += ROW_H;
                label("Height (blocks)", lx, y);
                numberBox("height", wx, y, ww, fmt(s.height), 0.5, 128, d -> s.height = d);
                y += ROW_H;
                label("Spread (0-90 deg)", lx, y);
                numberBox("spread", wx, y, ww, fmt(s.spread), 0, 90, d -> s.spread = d);
                y += ROW_H;
                label("Tilt (0 = straight up)", lx, y);
                numberBox("tilt", wx, y, ww, fmt(s.tilt), 0, 90, d -> s.tilt = d);
                y += ROW_H;
                label("Tilt towards", lx, y);
                addRenderableWidget(CycleButton.<Integer>builder(i -> Component.literal(PyroSettings.LEAN_NAMES[i]))
                        .withValues(0, 1, 2, 3, 4, 5, 6, 7).withInitialValue(s.lean).displayOnlyValue()
                        .create(wx, y, ww, 20, Component.literal("Tilt towards"), (btn, val) -> s.lean = val));
                y += ROW_H;
                label("Duration (20 = 1s, or 2s)", lx, y);
                timeBox("duration", wx, y, ww, s.duration, 1200, t -> s.duration = t);
                y += ROW_H;
            }
            case 1 -> {
                label("Style", lx, y);
                addRenderableWidget(CycleButton.<PyroSettings.Style>builder(st -> Component.literal(st.label))
                        .withValues(PyroSettings.Style.values()).withInitialValue(s.style).displayOnlyValue()
                        .create(wx, y, ww, 20, Component.literal("Style"), (btn, val) -> s.style = val));
                y += ROW_H;
                label("Colour mode", lx, y);
                addRenderableWidget(CycleButton.<PyroSettings.ColorMode>builder(m -> Component.literal(m.label))
                        .withValues(PyroSettings.ColorMode.values()).withInitialValue(s.colorMode).displayOnlyValue()
                        .create(wx, y, ww, 20, Component.literal("Colour mode"), (btn, val) -> s.colorMode = val));
                y += ROW_H;
                label("Colour 1 (hex)", lx, y);
                swatch1Y = y;
                colorRow("color1", wx, y, ww, s.color1, c -> s.color1 = c);
                y += ROW_H;
                label("Colour 2 (hex)", lx, y);
                swatch2Y = y;
                colorRow("color2", wx, y, ww, s.color2, c -> s.color2 = c);
                y += ROW_H;
                label("Spark amount (%)", lx, y);
                intBox("sparks", wx, y, ww, s.sparks, 1, 300, i -> s.sparks = i);
                y += ROW_H;
                label("Sound", lx, y);
                addRenderableWidget(CycleButton.<PyroSettings.Sound>builder(so -> Component.literal(so.label))
                        .withValues(PyroSettings.Sound.values()).withInitialValue(s.sound).displayOnlyValue()
                        .create(wx, y, ww, 20, Component.literal("Sound"), (btn, val) -> s.sound = val));
                y += ROW_H;
                label("Volume (%)", lx, y);
                intBox("volume", wx, y, ww, s.volume, 0, 400, i -> s.volume = i);
                y += ROW_H;
            }
            default -> {
                label("Sparks burn out after", lx, y);
                box("burnOut", wx, y, ww, s.burnOut == 0 ? "auto" : String.valueOf(s.burnOut), text -> {
                    String t = text.trim().toLowerCase(Locale.ROOT);
                    if (t.equals("auto") || t.equals("0") || t.isEmpty()) {
                        s.burnOut = 0;
                        return true;
                    }
                    int ticks = TimeParser.parse(t, 1200);
                    if (ticks < 1) return false;
                    s.burnOut = ticks;
                    return true;
                });
                y += ROW_H;
                peakY = y;
                y += ROW_H;
                label("Smoke amount (%, 0 = off)", lx, y);
                intBox("smoke", wx, y, ww, s.smoke, 0, 300, i -> s.smoke = i);
                y += ROW_H;
                label("Smoke spread speed (0-10)", lx, y);
                numberBox("smokeSpeed", wx, y, ww, fmt(s.smokeSpeed), 0, 10, d -> s.smokeSpeed = d);
                y += ROW_H;
                label("Smoke lasts (ticks or 4s)", lx, y);
                timeBox("smokeLife", wx, y, ww, s.smokeLife, 1200, t -> s.smokeLife = t);
                y += ROW_H;
                label("Light along the path", lx, y);
                addRenderableWidget(CycleButton.onOffBuilder(s.light).displayOnlyValue()
                        .create(wx, y, ww, 20, Component.literal("Light"), (btn, val) -> s.light = val));
                y += ROW_H;
                label("Light strength (1-15)", lx, y);
                intBox("lightLevel", wx, y, ww, s.lightLevel, 1, 15, i -> s.lightLevel = i);
                y += ROW_H;
            }
        }

        bottom = top + 28 + ROW_H * 7 + 6;
        int bw = (PANEL_W - 8) / 3;
        testButton = addRenderableWidget(Button.builder(Component.literal("Test fire"), b -> send(true))
                .bounds(left, bottom, bw, 20).build());
        doneButton = addRenderableWidget(Button.builder(Component.literal("Save"), b -> {
            send(false);
            onClose();
        }).bounds(left + bw + 4, bottom, bw, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Cancel"), b -> onClose())
                .bounds(left + 2 * (bw + 4), bottom, bw, 20).build());
        updateButtons();
    }

    private void switchPage(int newPage) {
        page = newPage;
        lastPage = newPage;
        rebuildWidgets();
    }

    private void send(boolean testFire) {
        if (!invalid.isEmpty()) return;
        FriendlyByteBuf buf = PacketByteBufs.create();
        buf.writeBlockPos(pos);
        s.write(buf);
        buf.writeBoolean(testFire);
        ClientPlayNetworking.send(PyroMinesMod.SAVE_PACKET, buf);
    }

    /** Switching between relative and absolute keeps the burst in the same place. */
    private void convertCoords(boolean toAbsolute) {
        double bx = pos.getX() + 0.5, by = pos.getY() + 0.4375, bz = pos.getZ() + 0.5;
        if (toAbsolute && !s.absolute) {
            s.x = round2(bx + s.x);
            s.y = round2(by + s.y);
            s.z = round2(bz + s.z);
        } else if (!toAbsolute && s.absolute) {
            s.x = round2(s.x - bx);
            s.y = round2(s.y - by);
            s.z = round2(s.z - bz);
        }
        s.absolute = toAbsolute;
    }

    // ---------- widget helpers ----------

    private void label(String text, int x, int y) {
        labels.add(new Label(text, x, y + 6));
    }

    private EditBox box(String key, int x, int y, int w, String value, Predicate<String> apply) {
        EditBox b = new EditBox(font, x, y, w, 20, Component.literal(key));
        b.setMaxLength(32);
        b.setValue(value);
        b.setResponder(text -> {
            boolean ok = apply.test(text);
            b.setTextColor(ok ? 0xE0E0E0 : 0xFF5555);
            if (ok) invalid.remove(key);
            else invalid.add(key);
            updateButtons();
        });
        addRenderableWidget(b);
        return b;
    }

    private interface DoubleSetter { void set(double d); }

    private void numberBox(String key, int x, int y, int w, String value, double min, double max, DoubleSetter set) {
        box(key, x, y, w, value, text -> {
            try {
                double d = Double.parseDouble(text.trim());
                if (Double.isNaN(d) || d < min || d > max) return false;
                set.set(d);
                return true;
            } catch (NumberFormatException e) {
                return false;
            }
        });
    }

    private void intBox(String key, int x, int y, int w, int value, int min, int max, IntConsumer set) {
        box(key, x, y, w, String.valueOf(value), text -> {
            try {
                int i = Integer.parseInt(text.trim());
                if (i < min || i > max) return false;
                set.accept(i);
                return true;
            } catch (NumberFormatException e) {
                return false;
            }
        });
    }

    private void timeBox(String key, int x, int y, int w, int ticks, int max, IntConsumer set) {
        box(key, x, y, w, String.valueOf(ticks), text -> {
            int t = TimeParser.parse(text, max);
            if (t < 1) return false;
            set.accept(t);
            return true;
        });
    }

    private void colorRow(String key, int x, int y, int w, int color, IntConsumer set) {
        int boxW = w - 24 - 90;
        EditBox hex = box(key, x + 24, y, boxW, String.format(Locale.ROOT, "%06X", color), text -> {
            String t = text.trim();
            if (t.startsWith("#")) t = t.substring(1);
            if (t.length() != 6) return false;
            try {
                set.accept(Integer.parseInt(t, 16));
                return true;
            } catch (NumberFormatException e) {
                return false;
            }
        });
        addRenderableWidget(Button.builder(Component.literal("Preset >"), b -> {
            int current = key.equals("color1") ? s.color1 : s.color2;
            int next = 0;
            for (int i = 0; i < PRESETS.length; i++) if (PRESETS[i] == current) next = (i + 1) % PRESETS.length;
            hex.setValue(String.format(Locale.ROOT, "%06X", PRESETS[next]));
            b.setMessage(Component.literal(PRESET_NAMES[next] + " >"));
        }).bounds(x + w - 86, y, 86, 20).build());
    }

    private void updateButtons() {
        boolean ok = invalid.isEmpty();
        if (doneButton != null) doneButton.active = ok;
        if (testButton != null) testButton.active = ok;
    }

    // ---------- drawing ----------

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Semi-transparent panel instead of the full dark background, so you can watch Test fire.
        g.fill(left - 8, top - 6, left + PANEL_W + 8, bottom + 38, 0xC0101018);
        for (Label l : labels) g.drawString(font, l.text, l.x, l.y, 0xFFFFFF);
        if (swatch1Y >= 0) swatch(g, left + 132, swatch1Y, s.color1);
        if (swatch2Y >= 0) swatch(g, left + 132, swatch2Y, s.color2);
        if (page == 0 && invalid.isEmpty()) {
            double ox = s.absolute ? s.x : pos.getX() + 0.5 + s.x;
            double oy = s.absolute ? s.y : pos.getY() + 0.4375 + s.y;
            double oz = s.absolute ? s.z : pos.getZ() + 0.5 + s.z;
            g.drawString(font, String.format(Locale.ROOT, "Fires from world position: %.2f  %.2f  %.2f", ox, oy, oz),
                    left + 4, bottom + 26, 0xFFD060);
        }
        if (peakY >= 0) {
            int peak = PyroEffects.peakTicks(s);
            g.drawString(font, "Sparks reach the top after ~" + peak + " ticks (" + String.format(Locale.ROOT, "%.1f", peak / 20.0) + "s).", left + 4, peakY + 1, 0xFFD060);
            g.drawString(font, "Use that time to vanish at the top. auto = fall back.", left + 4, peakY + 11, 0xA0A0A0);
        }
        if (!invalid.isEmpty()) {
            g.drawCenteredString(font, "Fix the red fields to save", width / 2, bottom + 26, 0xFF5555);
        }
        super.render(g, mouseX, mouseY, partialTick);
    }

    private static void swatch(GuiGraphics g, int x, int y, int color) {
        g.fill(x, y, x + 20, y + 20, 0xFFFFFFFF);
        g.fill(x + 1, y + 1, x + 19, y + 19, 0xFF000000 | color);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static double round2(double d) {
        return Math.round(d * 100.0) / 100.0;
    }

    private static String fmt(double d) {
        if (d == Math.rint(d) && Math.abs(d) < 1e15) return String.valueOf((long) d);
        String t = String.format(Locale.ROOT, "%.2f", d);
        while (t.endsWith("0")) t = t.substring(0, t.length() - 1);
        if (t.endsWith(".")) t = t.substring(0, t.length() - 1);
        return t;
    }
}
