package com.preshale.directorcam;

import com.preshale.directorcam.DirectorData.Keyframe;
import com.preshale.directorcam.DirectorData.Move;
import com.preshale.directorcam.DirectorData.Shot;
import com.preshale.directorcam.replay.Editor;
import com.preshale.directorcam.replay.Recorder;
import com.preshale.directorcam.replay.Recording;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.stream.Stream;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;

public class DirectorScreen extends Screen {
    private static final String[] TABS = {"Shots", "Moves", "Effects", "Record & Edit"};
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

        int tw = (W - 12) / 4;
        for (int i = 0; i < 4; i++) {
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
            case 2 -> effectsTab(y);
            default -> {
                if (Editor.isOpen()) editTab(y);
                else recordTab(y);
            }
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
            int idx = data.selectedMove;
            onClose(); // close first: closing the screen returns the camera to you
            DirectorCam.playMove(idx);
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

    // ---------------- Record & Edit ----------------

    private static int recPage = 0;
    private static int evPage = 0;
    private static int pickShot = 0, pickMove = 0;
    private Path confirmDelete;
    private int barX, barY, barW;

    private void recordTab(int y) {
        boolean rec = Recorder.isRecording();
        addRenderableWidget(Button.builder(Component.literal(rec ? "Stop recording" : "Start recording"), b -> {
            Recorder.toggle();
            rebuildWidgets();
        }).bounds(left, y, 130, 20).build());
        text(rec ? "Recording " + Hud.clock(Recorder.ticks() / 20.0) + " (key: F6)" : "Key: F6. Records everything within 96 blocks.",
                left + 136, y + 6, rec ? 0xFF5050 : 0xA0A0A0);

        List<Path> files = listRecordings();
        int per = 6;
        int pages = Math.max(1, (files.size() + per - 1) / per);
        recPage = Math.min(recPage, pages - 1);
        if (files.isEmpty()) text("No recordings yet.", left + 4, y + ROW + 6, 0x808080);
        for (int r = 0; r < per; r++) {
            int i = recPage * per + r;
            if (i >= files.size()) break;
            Path f = files.get(i);
            int ry = y + ROW * (r + 1);
            String name = f.getFileName().toString().replace(".dcr", "");
            if (name.length() > 34) name = name.substring(0, 34) + "...";
            int len = Recording.peekLength(f);
            text(name, left + 4, ry + 6, 0xFFFFFF);
            text(len < 0 ? "?" : Hud.clock(len / 20.0), left + 214, ry + 6, 0xA0FFA0);
            Button open = Button.builder(Component.literal("Open"), b -> {
                onClose();
                Editor.open(f);
            }).bounds(left + 262, ry, 50, 20).build();
            open.active = !rec;
            addRenderableWidget(open);
            boolean confirming = f.equals(confirmDelete);
            addRenderableWidget(Button.builder(Component.literal(confirming ? "Sure?" : "Delete"), b -> {
                if (f.equals(confirmDelete)) {
                    Editor.deleteRecording(f);
                    confirmDelete = null;
                } else {
                    confirmDelete = f;
                }
                rebuildWidgets();
            }).bounds(left + 316, ry, 54, 20).build());
        }
        int ay = y + ROW * (per + 1);
        Button prev = Button.builder(Component.literal("<"), b -> {
            recPage--;
            rebuildWidgets();
        }).bounds(left, ay, 20, 20).build();
        prev.active = recPage > 0;
        addRenderableWidget(prev);
        text("Page " + (recPage + 1) + "/" + pages, left + 26, ay + 6, 0xFFFFFF);
        Button next = Button.builder(Component.literal(">"), b -> {
            recPage++;
            rebuildWidgets();
        }).bounds(left + 84, ay, 20, 20).build();
        next.active = recPage < pages - 1;
        addRenderableWidget(next);
        addRenderableWidget(Button.builder(Component.literal("Open folder"), b -> {
            try {
                Files.createDirectories(Recorder.folder());
            } catch (Exception ignored) {
            }
            Util.getPlatform().openFile(Recorder.folder().toFile());
        }).bounds(left + 270, ay, 100, 20).build());
        text("Open a recording in the same world it was made in.", left + 4, ay + ROW + 6, 0xA0A0A0);
    }

    private static List<Path> listRecordings() {
        List<Path> out = new ArrayList<>();
        try {
            if (!Files.isDirectory(Recorder.folder())) return out;
            try (Stream<Path> s = Files.list(Recorder.folder())) {
                s.filter(p -> p.getFileName().toString().endsWith(".dcr")).forEach(out::add);
            }
            out.sort(Comparator.comparing((Path p) -> p.getFileName().toString()).reversed());
        } catch (Exception ignored) {
        }
        return out;
    }

    private void editTab(int y) {
        Editor.Track tr = Editor.track();
        // Row 0: timeline bar (click to jump), drawn in render()
        barX = left;
        barY = y + 2;
        barW = W;
        // Row 1: transport
        y += ROW;
        addRenderableWidget(Button.builder(Component.literal("<< 5s"), b -> Editor.nudge(-5)).bounds(left, y, 50, 20).build());
        addRenderableWidget(Button.builder(Component.literal(Editor.isPlaying() ? "Pause" : "Play"), b -> {
            Editor.togglePlay();
            rebuildWidgets();
        }).bounds(left + 54, y, 60, 20).build());
        addRenderableWidget(Button.builder(Component.literal("5s >>"), b -> Editor.nudge(5)).bounds(left + 118, y, 50, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Speed " + Editor.fmtSpeed()), b -> {
            Editor.cycleSpeed();
            rebuildWidgets();
        }).bounds(left + 172, y, 80, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Exit editor"), b -> {
            Editor.close();
            rebuildWidgets();
        }).bounds(left + 270, y, 100, 20).build());

        // Row 2: options
        y += ROW;
        int ow = (W - 8) / 3;
        addRenderableWidget(CycleButton.<Boolean>builder(v -> Component.literal(v ? "Camera track: ON" : "Camera track: off (free)"))
                .withValues(true, false).withInitialValue(tr.cameraTrack).displayOnlyValue()
                .create(left, y, ow, 20, Component.literal("Track"), (b, v) -> {
                    tr.cameraTrack = v;
                    Editor.saveTrack();
                }));
        addRenderableWidget(CycleButton.<Boolean>builder(v -> Component.literal(v ? "Live world mobs: hidden" : "Live world mobs: shown"))
                .withValues(true, false).withInitialValue(tr.hideLive).displayOnlyValue()
                .create(left + ow + 4, y, ow, 20, Component.literal("Live"), (b, v) -> {
                    tr.hideLive = v;
                    Editor.saveTrack();
                }));
        addRenderableWidget(CycleButton.<Boolean>builder(v -> Component.literal(v ? "Name tags: shown" : "Name tags: hidden"))
                .withValues(false, true).withInitialValue(tr.nameTags).displayOnlyValue()
                .create(left + 2 * (ow + 4), y, ow, 20, Component.literal("Names"), (b, v) -> {
                    tr.nameTags = v;
                    Editor.saveTrack();
                }));

        // Row 3: add shot cut / move at the current time
        y += ROW;
        text("At " + Hud.clock(Editor.timeSeconds()) + ":", left + 4, y + 6, 0xFFD060);
        addRenderableWidget(CycleButton.<Integer>builder(i -> Component.literal("Shot " + (i + 1)))
                .withValues(0, 1, 2, 3, 4, 5, 6, 7, 8).withInitialValue(pickShot).displayOnlyValue()
                .create(left + 74, y, 60, 20, Component.literal("Shot"), (b, v) -> pickShot = v));
        addRenderableWidget(Button.builder(Component.literal("Add cut"), b -> {
            Editor.addEvent("shot", pickShot);
            rebuildWidgets();
        }).bounds(left + 136, y, 60, 20).build());
        addRenderableWidget(CycleButton.<Integer>builder(i -> Component.literal("Move " + (i + 1)))
                .withValues(0, 1, 2, 3, 4, 5, 6, 7, 8).withInitialValue(pickMove).displayOnlyValue()
                .create(left + 206, y, 64, 20, Component.literal("Move"), (b, v) -> pickMove = v));
        addRenderableWidget(Button.builder(Component.literal("Add move"), b -> {
            Editor.addEvent("move", pickMove);
            rebuildWidgets();
        }).bounds(left + 272, y, 98, 20).build());

        // Row 4: crash zoom / free camera
        y += ROW;
        addRenderableWidget(Button.builder(Component.literal("Add crash zoom here"), b -> {
            Editor.addEvent("crash", 0);
            rebuildWidgets();
        }).bounds(left, y, 150, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Add 'back to free camera' here"), b -> {
            Editor.addEvent("free", 0);
            rebuildWidgets();
        }).bounds(left + 154, y, 216, 20).build());

        // Rows 5-7: events
        List<Editor.CamEvent> evs = tr.events;
        int per = 3;
        int pages = Math.max(1, (evs.size() + per - 1) / per);
        evPage = Math.min(evPage, pages - 1);
        if (evs.isEmpty()) text("No camera events yet. Pause where you want one and add it above.", left + 4, y + ROW + 6, 0x808080);
        for (int r = 0; r < per; r++) {
            int i = evPage * per + r;
            if (i >= evs.size()) break;
            Editor.CamEvent e = evs.get(i);
            int ry = y + ROW * (r + 1);
            text(Hud.clock(e.time), left + 4, ry + 6, 0xFFD060);
            String d = Editor.describe(e);
            if (d.length() > 36) d = d.substring(0, 36) + "...";
            text(d, left + 62, ry + 6, 0xFFFFFF);
            addRenderableWidget(Button.builder(Component.literal("Go to"), b -> {
                Editor.seekSeconds(e.time);
                rebuildWidgets();
            }).bounds(left + 280, ry, 50, 20).build());
            addRenderableWidget(Button.builder(Component.literal("X"), b -> {
                Editor.removeEvent(e);
                rebuildWidgets();
            }).bounds(left + 334, ry, 36, 20).build());
        }

        // Row 8: event pages
        int ay = y + ROW * (per + 1);
        Button prev = Button.builder(Component.literal("<"), b -> {
            evPage--;
            rebuildWidgets();
        }).bounds(left, ay, 20, 20).build();
        prev.active = evPage > 0;
        addRenderableWidget(prev);
        text("Events " + (evPage + 1) + "/" + pages, left + 26, ay + 6, 0xFFFFFF);
        Button next = Button.builder(Component.literal(">"), b -> {
            evPage++;
            rebuildWidgets();
        }).bounds(left + 96, ay, 20, 20).build();
        next.active = evPage < pages - 1;
        addRenderableWidget(next);
        text("Close (K) to fly around freely. O = play/pause.", left + 124, ay + 6, 0xA0A0A0);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (tab == 3 && Editor.isOpen() && button == 0 && mx >= barX && mx <= barX + barW && my >= barY - 4 && my <= barY + 10) {
            double frac = (mx - barX) / barW;
            Editor.seekSeconds(frac * Editor.lengthSeconds());
            rebuildWidgets();
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        boolean typing = getFocused() instanceof EditBox;
        if (!typing && DirectorCamClient.open != null && DirectorCamClient.open.matches(keyCode, scanCode)) {
            onClose(); // K closes the screen too
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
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
        if (tab == 3 && Editor.isOpen()) {
            double len = Math.max(0.05, Editor.lengthSeconds());
            double t = Editor.seconds(partialTick);
            g.fill(barX, barY, barX + barW, barY + 6, 0xFF404048);
            int px = barX + (int) (barW * Math.min(1, t / len));
            g.fill(barX, barY, px, barY + 6, 0xFFE0A020);
            for (Editor.CamEvent e : Editor.track().events) {
                int ex = barX + (int) (barW * Math.min(1, e.time / len));
                g.fill(ex, barY - 2, ex + 1, barY + 8, "crash".equals(e.type) ? 0xFFFF4040 : "move".equals(e.type) ? 0xFF40E0FF : 0xFFFFE060);
            }
            g.fill(px - 1, barY - 3, px + 1, barY + 9, 0xFFFFFFFF);
            g.drawString(font, Hud.clock(t) + " / " + Hud.clock(len) + "  (click the bar to jump)", barX, barY + 9, 0xFFFFFF);
        }
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public void onClose() {
        for (Move m : data.moves) m.sort();
        data.save();
        DirectorCam.stop(); // closing the screen always brings the camera back to you
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
