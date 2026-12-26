package com.preshale.directorcam;

import com.preshale.directorcam.DirectorData.Keyframe;
import com.preshale.directorcam.DirectorData.Move;
import com.preshale.directorcam.DirectorData.Shot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;

public class DirectorScreen extends Screen {
    private static final String[] TABS = {"Shots", "Moves", "Effects"};
    private static final int W = 370;
    private static final int ROW = 22;
    private static final int KF_PER_PAGE = 4;

    private static int tab = 0;
    private static int kfPage = 0;

    private final DirectorData data = DirectorCam.data;
    private final String[] pendingNames = new String[9];
    private final List<Text> texts = new ArrayList<>();
    private int left, top;

    private record Text(String text, int x, int y, int color) {}

    public DirectorScreen() {
        super(Component.literal("Director Cam"));
    }

    @Override
    protected void init() {
        texts.clear();
        left = width / 2 - W / 2;
        top = Math.max(4, height / 2 - 128);

        int tw = (W - 8) / 3;
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            Button b = Button.builder(Component.literal(TABS[i]), x -> {
                tab = idx;
                rebuildWidgets();
            }).bounds(left + i * (tw + 4), top, tw, 20).build();
            b.active = i != tab;
            addRenderableWidget(b);
        }

        int y = top + 26;
        switch (tab) {
            case 0 -> shotsTab(y);
            case 1 -> movesTab(y);
            default -> effectsTab(y);
        }

        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
                .bounds(width / 2 - 50, top + 26 + ROW * 9 + 4, 100, 20).build());
    }

    // ---------------- Shots ----------------

    private void shotsTab(int y) {
        for (int i = 0; i < 9; i++) {
            final int idx = i;
            Shot s = data.shots[i];
            int ry = y + i * ROW;
            text(String.valueOf(i + 1), left + 4, ry + 6, 0xFFD060);
            EditBox name = new EditBox(font, left + 16, ry, 120, 20, Component.literal("Name"));
            name.setMaxLength(40);
            name.setValue(s != null ? s.name : (pendingNames[i] != null ? pendingNames[i] : "Shot " + (i + 1)));
            name.setResponder(t -> {
                if (data.shots[idx] != null) data.shots[idx].name = t;
                else pendingNames[idx] = t;
            });
            addRenderableWidget(name);
            addRenderableWidget(Button.builder(Component.literal("Save view"), b -> {
                View v = DirectorCam.currentView();
                Shot n = new Shot();
                n.name = name.getValue().isBlank() ? "Shot " + (idx + 1) : name.getValue();
                n.x = v.pos().x;
                n.y = v.pos().y;
                n.z = v.pos().z;
                n.yaw = v.yaw();
                n.pitch = v.pitch();
                n.roll = v.roll();
                n.fov = v.fov();
                data.shots[idx] = n;
                data.save();
                DirectorCam.say("Saved shot " + (idx + 1) + ": " + n.name);
                rebuildWidgets();
            }).bounds(left + 140, ry, 70, 20).build());
            Button go = Button.builder(Component.literal("Go"), b -> DirectorCam.cutToShot(idx))
                    .bounds(left + 214, ry, 34, 20).build();
            go.active = s != null;
            addRenderableWidget(go);
            Button clear = Button.builder(Component.literal("Clear"), b -> {
                data.shots[idx] = null;
                data.save();
                rebuildWidgets();
            }).bounds(left + 252, ry, 44, 20).build();
            clear.active = s != null;
            addRenderableWidget(clear);
            text(s == null ? "empty" : String.format(Locale.ROOT, "FOV %.0f", s.fov), left + 302, ry + 6, s == null ? 0x808080 : 0xA0FFA0);
        }
    }

    // ---------------- Moves ----------------

    private void movesTab(int y) {
        Move m = data.moves[data.selectedMove];

        // Row 0: pick move, name, play
        addRenderableWidget(Button.builder(Component.literal("<"), b -> {
            data.selectedMove = Math.floorMod(data.selectedMove - 1, 9);
            kfPage = 0;
            rebuildWidgets();
        }).bounds(left, y, 20, 20).build());
        text("Move " + (data.selectedMove + 1), left + 26, y + 6, 0xFFD060);
        addRenderableWidget(Button.builder(Component.literal(">"), b -> {
            data.selectedMove = Math.floorMod(data.selectedMove + 1, 9);
            kfPage = 0;
            rebuildWidgets();
        }).bounds(left + 70, y, 20, 20).build());
        EditBox name = new EditBox(font, left + 96, y, 170, 20, Component.literal("Move name"));
        name.setMaxLength(40);
        name.setValue(m.name);
        name.setResponder(t -> m.name = t);
        addRenderableWidget(name);
        addRenderableWidget(Button.builder(Component.literal("Play"), b -> {
            m.sort();
            data.save();
            DirectorCam.playMove(data.selectedMove);
        }).bounds(left + 270, y, 100, 20).build());

        // Row 1: options
        y += ROW;
        int ow = (W - 8) / 3;
        addRenderableWidget(CycleButton.<Boolean>builder(v -> Component.literal(v ? "Path: smooth curve" : "Path: straight"))
                .withValues(true, false).withInitialValue(m.smooth).displayOnlyValue()
                .create(left, y, ow, 20, Component.literal("Path"), (b, v) -> m.smooth = v));
        addRenderableWidget(CycleButton.<Boolean>builder(v -> Component.literal(v ? "Dolly zoom: ON" : "Dolly zoom: off"))
                .withValues(false, true).withInitialValue(m.dolly).displayOnlyValue()
                .create(left + ow + 4, y, ow, 20, Component.literal("Dolly"), (b, v) -> m.dolly = v));
        addRenderableWidget(CycleButton.<Boolean>builder(v -> Component.literal(v ? "End: hold last frame" : "End: back to player"))
                .withValues(false, true).withInitialValue(m.holdEnd).displayOnlyValue()
                .create(left + 2 * (ow + 4), y, ow, 20, Component.literal("End"), (b, v) -> m.holdEnd = v));

        // Row 2: column headings
        y += ROW;
        text("Keyframe", left + 4, y + 8, 0xA0A0A0);
        text("Time (s)", left + 62, y + 8, 0xA0A0A0);
        text("FOV", left + 122, y + 8, 0xA0A0A0);
        text("Roll", left + 172, y + 8, 0xA0A0A0);
        text(m.keyframes.size() + " keyframes, " + fmt(m.duration()) + "s long", left + 222, y + 8, 0xA0FFA0);

        // Rows 3-6: keyframes
        int pages = Math.max(1, (m.keyframes.size() + KF_PER_PAGE - 1) / KF_PER_PAGE);
        kfPage = Math.min(kfPage, pages - 1);
        for (int r = 0; r < KF_PER_PAGE; r++) {
            int idx = kfPage * KF_PER_PAGE + r;
            int ry = y + ROW * (r + 1);
            if (idx >= m.keyframes.size()) {
                if (idx == 0 && r == 0) text("No keyframes yet: fly to a spot and press 'Add current view'.", left + 4, ry + 6, 0x808080);
                continue;
            }
            Keyframe k = m.keyframes.get(idx);
            text("#" + (idx + 1), left + 4, ry + 6, 0xFFFFFF);
            numberBox(left + 60, ry, 54, fmt(k.t), 0, 3600, v -> k.t = v);
            numberBox(left + 118, ry, 46, fmt(k.fov), 1, 170, v -> k.fov = (float) v);
            numberBox(left + 168, ry, 46, fmt(k.roll), -180, 180, v -> k.roll = (float) v);
            addRenderableWidget(Button.builder(Component.literal("Set view"), b -> {
                View v = DirectorCam.currentView();
                k.x = v.pos().x;
                k.y = v.pos().y;
                k.z = v.pos().z;
                k.yaw = v.yaw();
                k.pitch = v.pitch();
                k.roll = v.roll();
                k.fov = v.fov();
                data.save();
                rebuildWidgets();
            }).bounds(left + 220, ry, 64, 20).build());
            addRenderableWidget(Button.builder(Component.literal("Go"), b -> DirectorCam.previewView(View.of(k), "Keyframe " + (idx + 1)))
                    .bounds(left + 288, ry, 40, 20).build());
            addRenderableWidget(Button.builder(Component.literal("X"), b -> {
                m.keyframes.remove(k);
                data.save();
                rebuildWidgets();
            }).bounds(left + 332, ry, 38, 20).build());
        }

        // Row 7: actions
        int ay = y + ROW * (KF_PER_PAGE + 1);
        addRenderableWidget(Button.builder(Component.literal("Add current view"), b -> {
            m.sort();
            DirectorCam.addKeyframe();
            int count = m.keyframes.size();
            kfPage = (count - 1) / KF_PER_PAGE;
            rebuildWidgets();
        }).bounds(left, ay, 120, 20).build());
        Button prev = Button.builder(Component.literal("<"), b -> {
            kfPage--;
            rebuildWidgets();
        }).bounds(left + 126, ay, 20, 20).build();
        prev.active = kfPage > 0;
        addRenderableWidget(prev);
        text("Page " + (kfPage + 1) + "/" + pages, left + 152, ay + 6, 0xFFFFFF);
        Button next = Button.builder(Component.literal(">"), b -> {
            kfPage++;
            rebuildWidgets();
        }).bounds(left + 210, ay, 20, 20).build();
        next.active = kfPage < pages - 1;
        addRenderableWidget(next);
        addRenderableWidget(Button.builder(Component.literal("Sort by time"), b -> {
            m.sort();
            data.save();
            rebuildWidgets();
        }).bounds(left + 236, ay, 74, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Clear"), b -> {
            m.keyframes.clear();
            data.save();
            kfPage = 0;
            rebuildWidgets();
        }).bounds(left + 314, ay, 56, 20).build());

        text("Plays on the 'Play selected move' key, or bind 'Play move " + (data.selectedMove + 1) + "' in Controls.",
                left + 4, ay + ROW + 6, 0xA0A0A0);
    }

    // ---------------- Effects ----------------

    private void effectsTab(int y) {
        DirectorData.Settings s = data.settings;
        row(y, "Shake strength (degrees)", fmt(s.shakeStrength), 0, 10, v -> s.shakeStrength = v);
        row(y += ROW, "Shake speed", fmt(s.shakeSpeed), 0.1, 10, v -> s.shakeSpeed = v);
        row(y += ROW, "Zoom speed (hold keys)", fmt(s.zoomSpeed), 0.1, 10, v -> s.zoomSpeed = v);
        row(y += ROW, "Roll speed (degrees/s)", fmt(s.rollSpeed), 1, 360, v -> s.rollSpeed = v);
        row(y += ROW, "Crash zoom: zoom to (% of FOV)", fmt(s.crashAmount), 2, 100, v -> s.crashAmount = v);
        row(y += ROW, "Crash zoom: zoom-in time (s)", fmt(s.crashIn), 0.01, 10, v -> s.crashIn = v);
        row(y += ROW, "Crash zoom: hold (s)", fmt(s.crashHold), 0, 30, v -> s.crashHold = v);
        row(y += ROW, "Crash zoom: zoom-out (s, 0 = stay)", fmt(s.crashOut), 0, 10, v -> s.crashOut = v);
        row(y += ROW, "Shot change: glide time (s, 0 = cut)", fmt(s.transition), 0, 30, v -> s.transition = v);
    }

    private void row(int y, String label, String value, double min, double max, DoubleConsumer set) {
        text(label, left + 4, y + 6, 0xFFFFFF);
        numberBox(left + 230, y, W - 230, value, min, max, set);
    }

    // ---------------- helpers ----------------

    private void numberBox(int x, int y, int w, String value, double min, double max, DoubleConsumer set) {
        EditBox b = new EditBox(font, x, y, w, 20, Component.literal("Number"));
        b.setMaxLength(16);
        b.setValue(value);
        b.setResponder(t -> {
            try {
                double d = Double.parseDouble(t.trim());
                if (d >= min && d <= max) {
                    set.accept(d);
                    b.setTextColor(0xE0E0E0);
                    return;
                }
            } catch (NumberFormatException ignored) {
            }
            b.setTextColor(0xFF5555);
        });
        addRenderableWidget(b);
    }

    private void text(String s, int x, int y, int color) {
        texts.add(new Text(s, x, y, color));
    }

    private static String fmt(double d) {
        if (d == Math.rint(d) && Math.abs(d) < 1e9) return String.valueOf((long) d);
        String t = String.format(Locale.ROOT, "%.2f", d);
        while (t.endsWith("0")) t = t.substring(0, t.length() - 1);
        if (t.endsWith(".")) t = t.substring(0, t.length() - 1);
        return t;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // see-through panel so you can watch the camera while you work
        g.fill(left - 8, top - 4, left + W + 8, top + 26 + ROW * 9 + 28, 0xC0101018);
        for (Text t : texts) g.drawString(font, t.text, t.x, t.y, t.color);
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public void onClose() {
        for (Move m : data.moves) m.sort();
        data.save();
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
