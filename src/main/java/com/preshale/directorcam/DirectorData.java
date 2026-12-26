package com.preshale.directorcam;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Everything saved to config/directorcam.json. */
public class DirectorData {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static class Shot {
        public String name = "Shot";
        public double x, y, z;
        public float yaw, pitch, roll;
        public float fov = 70;
    }

    public static class Keyframe {
        public double t;          // seconds from the start of the move
        public double x, y, z;
        public float yaw, pitch, roll;
        public float fov = 70;
    }

    public static class Move {
        public String name = "Move";
        public boolean smooth = true;   // curved path (true) or straight lines (false)
        public boolean dolly = false;   // dolly zoom: FOV changes so the subject stays the same size
        public boolean holdEnd = false; // stay on the last frame instead of returning to the player
        public List<Keyframe> keyframes = new ArrayList<>();

        public double duration() {
            return keyframes.isEmpty() ? 0 : keyframes.get(keyframes.size() - 1).t;
        }

        public void sort() {
            keyframes.sort(Comparator.comparingDouble(k -> k.t));
        }
    }

    public static class Settings {
        public double shakeStrength = 0.8; // degrees
        public double shakeSpeed = 1.0;
        public double zoomSpeed = 1.0;
        public double rollSpeed = 30;      // degrees per second
        public double crashAmount = 35;    // % of normal FOV at full zoom (lower = tighter)
        public double crashIn = 0.12;      // seconds
        public double crashHold = 0.30;
        public double crashOut = 0.25;     // 0 = stay zoomed until pressed again
        public double transition = 0;      // seconds to glide between shots, 0 = hard cut
    }

    public Shot[] shots = new Shot[9];
    public Move[] moves = new Move[9];
    public Settings settings = new Settings();
    public int selectedMove = 0;

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("directorcam.json");
    }

    public static DirectorData load() {
        DirectorData d = null;
        try {
            if (Files.exists(file())) {
                try (Reader r = Files.newBufferedReader(file(), StandardCharsets.UTF_8)) {
                    d = GSON.fromJson(r, DirectorData.class);
                }
            }
        } catch (Exception e) {
            System.err.println("[Director Cam] Could not read config, starting fresh: " + e);
        }
        if (d == null) d = new DirectorData();
        d.fix();
        return d;
    }

    public void save() {
        try {
            Files.createDirectories(file().getParent());
            try (Writer w = Files.newBufferedWriter(file(), StandardCharsets.UTF_8)) {
                GSON.toJson(this, w);
            }
        } catch (Exception e) {
            System.err.println("[Director Cam] Could not save config: " + e);
        }
    }

    private void fix() {
        if (shots == null || shots.length != 9) {
            Shot[] s = new Shot[9];
            if (shots != null) System.arraycopy(shots, 0, s, 0, Math.min(9, shots.length));
            shots = s;
        }
        if (moves == null || moves.length != 9) {
            Move[] m = new Move[9];
            if (moves != null) System.arraycopy(moves, 0, m, 0, Math.min(9, moves.length));
            moves = m;
        }
        for (int i = 0; i < 9; i++) {
            if (moves[i] == null) {
                moves[i] = new Move();
                moves[i].name = "Move " + (i + 1);
            }
            if (moves[i].keyframes == null) moves[i].keyframes = new ArrayList<>();
            moves[i].keyframes.removeIf(k -> k == null);
            moves[i].sort();
        }
        if (settings == null) settings = new Settings();
        selectedMove = Math.floorMod(selectedMove, 9);
    }
}
