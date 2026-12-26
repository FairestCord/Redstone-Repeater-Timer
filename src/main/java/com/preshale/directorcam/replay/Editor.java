package com.preshale.directorcam.replay;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.preshale.directorcam.DirectorCam;
import com.preshale.directorcam.DirectorData;
import com.preshale.directorcam.View;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Plays a recording back in the current world and holds its camera timeline. */
public final class Editor {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static final double[] SPEEDS = {0.1, 0.25, 0.5, 1, 2, 4};

    /** A camera instruction on the timeline. */
    public static class CamEvent {
        public String type = "shot"; // shot, move, free, crash
        public double time;          // seconds into the recording
        public int index;            // shot or move number (0-8)
        public transient DirectorCam.Dolly dolly;
    }

    /** Saved next to the recording as <name>.dcr.json */
    public static class Track {
        public List<CamEvent> events = new ArrayList<>();
        public boolean cameraTrack = true;
        public boolean hideLive = true;
        public boolean nameTags = false;
    }

    private static Recording rec;
    private static Track track;
    private static Path file;
    private static double time;      // in ticks
    private static boolean playing;
    private static int speedIndex = 3;
    private static int lastEventTick = -1;
    private static final RandomSource random = RandomSource.create();

    private Editor() {}

    public static boolean isOpen() {
        return rec != null;
    }

    public static Track track() {
        return track;
    }

    public static String name() {
        return file == null ? "" : file.getFileName().toString().replace(".dcr", "");
    }

    public static double lengthSeconds() {
        return rec == null ? 0 : Math.max(0, rec.length() - 1) / 20.0;
    }

    public static double timeSeconds() {
        return time / 20.0;
    }

    public static boolean isPlaying() {
        return playing;
    }

    public static double speed() {
        return SPEEDS[speedIndex];
    }

    /** Editor time in seconds, smoothed between ticks for drawing. */
    public static double seconds(float partial) {
        double t = time + (playing ? partial * speed() : 0);
        return Math.min(t, Math.max(0, rec.length() - 1)) / 20.0;
    }

    public static void open(Path recordingFile) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (Recorder.isRecording()) {
            DirectorCam.say("Stop recording first");
            return;
        }
        close();
        try {
            Recording r = Recording.read(recordingFile);
            if (r.length() < 1) throw new Exception("empty recording");
            rec = r;
            file = recordingFile;
            track = loadTrack(trackFile(recordingFile));
            time = 0;
            playing = false;
            lastEventTick = -1;
            Ghosts.clear();
            show(true);
            String here = mc.level.dimension().location().toString();
            if (!here.equals(r.dimension)) {
                DirectorCam.say("Opened, but it was recorded in " + r.dimension + " (you're in " + here + ")");
            } else {
                DirectorCam.say("Editing " + name() + "  (O = play/pause, arrows = seek/speed)");
            }
        } catch (Exception e) {
            rec = null;
            DirectorCam.say("Could not open recording: " + e.getMessage());
        }
    }

    public static void close() {
        if (rec == null) return;
        saveTrack();
        Ghosts.clear();
        rec = null;
        track = null;
        file = null;
        playing = false;
    }

    /** Called when the world closes: ghosts are already gone with it. */
    public static void forget() {
        if (rec != null) saveTrack();
        Ghosts.clear();
        rec = null;
        track = null;
        file = null;
        playing = false;
    }

    public static void tick(Minecraft mc) {
        if (rec == null) return;
        if (mc.level == null) {
            forget();
            return;
        }
        if (playing) {
            time += speed();
            double end = rec.length() - 1;
            if (time >= end) {
                time = end;
                playing = false;
            }
            fireEvents();
            show(false);
        }
    }

    private static void show(boolean teleport) {
        int n = rec.length();
        int t0 = (int) Math.floor(time);
        t0 = Math.max(0, Math.min(n - 1, t0));
        int t1 = Math.min(n - 1, t0 + 1);
        double frac = time - t0;
        Ghosts.apply(rec, rec.ticks.get(t0), rec.ticks.get(t1), frac, teleport);
    }

    private static void fireEvents() {
        int now = (int) Math.floor(time);
        if (now <= lastEventTick) return;
        for (Recording.PyroEvent p : rec.pyro) {
            if (p.tick > lastEventTick && p.tick <= now) {
                try {
                    PyroLink.play(TagParser.parseTag(p.snbt));
                } catch (Exception ignored) {
                }
            }
        }
        SoundSource[] sources = SoundSource.values();
        for (Recording.SoundEvent s : rec.sounds) {
            if (s.tick > lastEventTick && s.tick <= now) {
                ResourceLocation loc = ResourceLocation.tryParse(s.sound);
                if (loc == null) continue;
                SoundSource src = s.source >= 0 && s.source < sources.length ? sources[s.source] : SoundSource.BLOCKS;
                Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(loc, src, s.volume, s.pitch,
                        random, false, 0, SoundInstance.Attenuation.LINEAR, s.x, s.y, s.z, false));
            }
        }
        lastEventTick = now;
    }

    // ---------- transport ----------

    public static void togglePlay() {
        if (rec == null) return;
        if (!playing && time >= rec.length() - 1) seekSeconds(0);
        playing = !playing;
        lastEventTick = (int) Math.floor(time) - 1;
    }

    public static void seekSeconds(double seconds) {
        if (rec == null) return;
        time = Math.max(0, Math.min(rec.length() - 1, seconds * 20.0));
        lastEventTick = (int) Math.floor(time);
        show(true);
    }

    public static void nudge(double seconds) {
        seekSeconds(timeSeconds() + seconds);
    }

    public static void changeSpeed(int dir) {
        speedIndex = Math.max(0, Math.min(SPEEDS.length - 1, speedIndex + dir));
        DirectorCam.say("Playback speed " + fmtSpeed());
    }

    public static void cycleSpeed() {
        speedIndex = (speedIndex + 1) % SPEEDS.length;
    }

    public static String fmtSpeed() {
        double s = speed();
        return (s == Math.rint(s) ? String.valueOf((int) s) : String.valueOf(s)) + "x";
    }

    // ---------- camera timeline ----------

    public static void addEvent(String type, int index) {
        if (track == null) return;
        CamEvent e = new CamEvent();
        e.type = type;
        e.index = index;
        e.time = Math.round(timeSeconds() * 100) / 100.0;
        track.events.add(e);
        track.events.sort(Comparator.comparingDouble(c -> c.time));
        saveTrack();
    }

    public static void removeEvent(CamEvent e) {
        if (track == null) return;
        track.events.remove(e);
        saveTrack();
    }

    /** The camera the timeline asks for at this time, or null for your own free camera. */
    public static View cameraView(double t) {
        if (track == null || !track.cameraTrack) return null;
        CamEvent current = null;
        for (CamEvent e : track.events) {
            if (e.time > t) break;
            if (!"crash".equals(e.type)) current = e;
        }
        if (current == null) return null;
        DirectorData data = DirectorCam.data;
        switch (current.type) {
            case "shot" -> {
                DirectorData.Shot s = data.shots[Math.floorMod(current.index, 9)];
                return s == null ? null : View.of(s);
            }
            case "move" -> {
                DirectorData.Move m = data.moves[Math.floorMod(current.index, 9)];
                if (m.keyframes.size() < 2) return null;
                double s = t - current.time;
                if (s > m.duration() && !m.holdEnd) return null;
                View v = DirectorCam.sample(m, Math.min(s, m.duration()));
                if (v != null && m.dolly) {
                    if (current.dolly == null) current.dolly = DirectorCam.setupDolly(m);
                    v = DirectorCam.applyDolly(v, current.dolly);
                }
                return v;
            }
            default -> {
                return null;
            }
        }
    }

    /** Zoom multiplier from crash-zoom events at this time. */
    public static double crashFactor(double t) {
        if (track == null || !track.cameraTrack) return 1;
        double f = 1;
        for (CamEvent e : track.events) {
            if (!"crash".equals(e.type)) continue;
            if (e.time > t) break;
            f = Math.min(f, DirectorCam.crashValue(t - e.time, false));
        }
        return f;
    }

    public static String describe(CamEvent e) {
        DirectorData data = DirectorCam.data;
        return switch (e.type) {
            case "shot" -> {
                DirectorData.Shot s = data.shots[Math.floorMod(e.index, 9)];
                yield "Cut to shot " + (e.index + 1) + (s == null ? " (empty!)" : ": " + s.name);
            }
            case "move" -> "Move " + (e.index + 1) + ": " + data.moves[Math.floorMod(e.index, 9)].name;
            case "crash" -> "Crash zoom";
            default -> "Free camera (your view)";
        };
    }

    // ---------- files ----------

    private static Path trackFile(Path recording) {
        return recording.resolveSibling(recording.getFileName().toString() + ".json");
    }

    private static Track loadTrack(Path f) {
        try {
            if (Files.exists(f)) {
                try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
                    Track t = GSON.fromJson(r, Track.class);
                    if (t != null) {
                        if (t.events == null) t.events = new ArrayList<>();
                        t.events.removeIf(e -> e == null || e.type == null);
                        t.events.sort(Comparator.comparingDouble(c -> c.time));
                        return t;
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return new Track();
    }

    public static void saveTrack() {
        if (track == null || file == null) return;
        try (Writer w = Files.newBufferedWriter(trackFile(file), StandardCharsets.UTF_8)) {
            GSON.toJson(track, w);
        } catch (Exception ignored) {
        }
    }

    public static void deleteRecording(Path f) {
        try {
            Files.deleteIfExists(f);
            Files.deleteIfExists(trackFile(f));
        } catch (Exception ignored) {
        }
    }
}
