package com.preshale.directorcam;

import com.preshale.directorcam.DirectorData.Keyframe;
import com.preshale.directorcam.DirectorData.Move;
import com.preshale.directorcam.DirectorData.Shot;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** The live camera state: which shot/move is on, plus zoom, roll, shake and crash zooms. */
public final class DirectorCam {
    public static DirectorData data;

    // ---- live controls (changed every tick by held keys) ----
    static double zoomLog, zoomLogPrev;   // log of the zoom multiplier (0 = normal)
    static float roll, rollPrev;          // live roll, degrees
    static boolean shake;

    // ---- shot ----
    private static Shot activeShot;
    private static View transFrom;
    private static double transStart;

    // ---- move ----
    private static Move activeMove;
    private static double moveStart;
    private static boolean moveReplay;     // pinned to replay time?
    private static Vec3 dollyTarget;
    private static double dollyD0;
    private static float dollyFov0;

    // ---- crash zooms: {startTime, replay?1:0, held?1:0} ----
    private static final List<double[]> crashes = new ArrayList<>();

    // ---- results for the current frame (read by the mixins) ----
    public static View frameView;              // camera override for this frame, or null
    public static float frameYawOff, framePitchOff;
    public static float frameRoll;
    public static double frameZoom = 1;
    public static float frameFov = Float.NaN;  // FOV override, or NaN

    // ---- last real camera, for "save current view" ----
    public static Vec3 lastPos = Vec3.ZERO;
    public static float lastYaw, lastPitch, lastFov = 70;

    private DirectorCam() {}

    private static double realNow() {
        return System.nanoTime() / 1e9;
    }

    /** Called once per frame, before the world is drawn. */
    public static void beginFrame(float partial) {
        double replayNow = ReplayClock.seconds(partial);
        boolean inReplay = !Double.isNaN(replayNow);
        double moveNow = inReplay ? replayNow : realNow();

        View view = null;

        if (activeMove != null) {
            if (moveReplay != inReplay) {
                activeMove = null; // left/entered a replay: drop it
            } else {
                double s = moveNow - moveStart;
                double dur = activeMove.duration();
                if (s < 0) {
                    view = null; // replay is before the move's start
                } else if (s <= dur || activeMove.holdEnd) {
                    view = sample(activeMove, Math.min(s, dur));
                    if (view != null && activeMove.dolly && dollyTarget != null) {
                        double d = Math.max(0.05, view.pos().distanceTo(dollyTarget));
                        double half = Math.toRadians(dollyFov0) / 2;
                        float fov = (float) Math.toDegrees(2 * Math.atan(Math.tan(half) * dollyD0 / d));
                        view = new View(view.pos(), view.yaw(), view.pitch(), view.roll(), Mth.clamp(fov, 1f, 170f));
                    }
                } else if (!inReplay) {
                    activeMove = null; // finished: back to the player
                }
            }
        }

        if (view == null && activeShot != null) {
            View target = View.of(activeShot);
            double T = data.settings.transition;
            double e = realNow() - transStart;
            if (transFrom != null && T > 0 && e < T) {
                double k = e / T;
                k = k * k * (3 - 2 * k);
                view = View.lerp(transFrom, target, k);
            } else {
                view = target;
            }
        }

        frameView = view;
        frameFov = view != null ? view.fov() : Float.NaN;

        // live roll + shot/move roll
        float liveRoll = Mth.lerp(partial, rollPrev, roll);
        float r = liveRoll + (view != null ? view.roll() : 0);

        // handheld shake
        frameYawOff = framePitchOff = 0;
        if (shake && data.settings.shakeStrength > 0) {
            double t = (inReplay ? replayNow : realNow()) * data.settings.shakeSpeed * 2.0;
            double a = data.settings.shakeStrength;
            frameYawOff = (float) (a * noise(t, 0.0));
            framePitchOff = (float) (a * 0.7 * noise(t, 11.3));
            r += (float) (a * 0.5 * noise(t, 23.7));
        }
        frameRoll = r;

        double zoom = Math.exp(Mth.lerp(partial, zoomLogPrev, zoomLog));
        frameZoom = zoom * crashFactor(inReplay, moveNow);
    }

    /** Current live zoom (log), for remembering the FOV of the current view. */
    public static double zoomLogValue() {
        return zoomLog;
    }

    private static double noise(double t, double seed) {
        return Math.sin(t * 1.7 + seed) * 0.55 + Math.sin(t * 3.3 + seed * 1.9) * 0.3 + Math.sin(t * 7.9 + seed * 3.1) * 0.15;
    }

    private static double crashFactor(boolean inReplay, double now) {
        DirectorData.Settings s = data.settings;
        double amount = Mth.clamp(s.crashAmount, 2, 100) / 100.0;
        double f = 1;
        crashes.removeIf(c -> (c[1] == 1) != inReplay);
        for (double[] c : crashes) {
            double e = now - c[0];
            if (e < 0) continue;
            double v;
            if (e < s.crashIn) {
                double k = e / Math.max(0.001, s.crashIn);
                k = 1 - (1 - k) * (1 - k); // fast start, soft landing
                v = 1 + (amount - 1) * k;
            } else if (c[2] == 1 || e < s.crashIn + s.crashHold) {
                v = amount;
            } else if (s.crashOut > 0 && e < s.crashIn + s.crashHold + s.crashOut) {
                double k = (e - s.crashIn - s.crashHold) / s.crashOut;
                k = k * k * (3 - 2 * k);
                v = amount + (1 - amount) * k;
            } else {
                v = 1;
            }
            f = Math.min(f, v);
        }
        if (!inReplay) { // tidy up finished live ones
            crashes.removeIf(c -> c[2] == 0 && now - c[0] > s.crashIn + s.crashHold + s.crashOut + 0.1);
        }
        return f;
    }

    /** Camera position along a move at time s (seconds). */
    static View sample(Move m, double s) {
        List<Keyframe> k = m.keyframes;
        int n = k.size();
        if (n == 0) return null;
        if (n == 1 || s <= k.get(0).t) return View.of(k.get(0));
        if (s >= k.get(n - 1).t) return View.of(k.get(n - 1));

        // unwrap yaw so the camera turns the short way
        float[] yaw = new float[n];
        yaw[0] = k.get(0).yaw;
        for (int i = 1; i < n; i++) yaw[i] = yaw[i - 1] + View.wrap(k.get(i).yaw - yaw[i - 1]);

        int i = 0;
        while (i < n - 2 && s >= k.get(i + 1).t) i++;
        Keyframe a = k.get(i), b = k.get(i + 1);
        double span = b.t - a.t;
        double u = span <= 0 ? 1 : (s - a.t) / span;

        if (!m.smooth) {
            View va = new View(new Vec3(a.x, a.y, a.z), yaw[i], a.pitch, a.roll, a.fov);
            View vb = new View(new Vec3(b.x, b.y, b.z), yaw[i + 1], b.pitch, b.roll, b.fov);
            return View.lerp(va, vb, u);
        }
        int i0 = Math.max(0, i - 1), i3 = Math.min(n - 1, i + 2);
        Keyframe p0 = k.get(i0), p3 = k.get(i3);
        double x = cr(p0.x, a.x, b.x, p3.x, u);
        double y = cr(p0.y, a.y, b.y, p3.y, u);
        double z = cr(p0.z, a.z, b.z, p3.z, u);
        float yw = (float) cr(yaw[i0], yaw[i], yaw[i + 1], yaw[i3], u);
        float pt = (float) cr(p0.pitch, a.pitch, b.pitch, p3.pitch, u);
        float rl = (float) cr(p0.roll, a.roll, b.roll, p3.roll, u);
        float fv = (float) cr(p0.fov, a.fov, b.fov, p3.fov, u);
        return new View(new Vec3(x, y, z), yw, Mth.clamp(pt, -90f, 90f), rl, Mth.clamp(fv, 1f, 170f));
    }

    /** Catmull-Rom curve through the keyframes. */
    private static double cr(double p0, double p1, double p2, double p3, double u) {
        double u2 = u * u, u3 = u2 * u;
        return 0.5 * (2 * p1 + (-p0 + p2) * u + (2 * p0 - 5 * p1 + 4 * p2 - p3) * u2 + (-p0 + 3 * p1 - 3 * p2 + p3) * u3);
    }

    // ---------------- actions ----------------

    /** What the camera is showing right now (without shake/crash), for saving shots and keyframes. */
    public static View currentView() {
        float liveRoll = roll + (frameView != null ? frameView.roll() : 0);
        return new View(lastPos, lastYaw, lastPitch, liveRoll, lastFov);
    }

    public static void cutToShot(int i) {
        Shot s = data.shots[i];
        if (s == null) {
            say("Shot " + (i + 1) + " is empty. Open the Director screen to save one.");
            return;
        }
        transFrom = currentView();
        transStart = realNow();
        activeShot = s;
        activeMove = null;
        say("Shot " + (i + 1) + ": " + s.name);
    }

    public static void playMove(int i) {
        Move m = data.moves[i];
        if (m.keyframes.size() < 2) {
            say(m.name + " needs at least 2 keyframes");
            return;
        }
        double replayNow = ReplayClock.seconds(0);
        moveReplay = !Double.isNaN(replayNow);
        moveStart = moveReplay ? replayNow : realNow();
        activeMove = m;
        activeShot = null;
        dollyTarget = null;
        if (m.dolly) setupDolly(m);
        say("Playing " + m.name + (moveReplay ? " (pinned to the replay at " + String.format(java.util.Locale.ROOT, "%.2f", replayNow) + "s)" : ""));
    }

    private static void setupDolly(Move m) {
        Keyframe k = m.keyframes.get(0);
        Vec3 from = new Vec3(k.x, k.y, k.z);
        Vec3 dir = Vec3.directionFromRotation(k.pitch, k.yaw);
        double d0 = 16;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.player != null) {
            HitResult hit = mc.level.clip(new ClipContext(from, from.add(dir.scale(256)),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
            if (hit.getType() != HitResult.Type.MISS) d0 = Math.max(1, hit.getLocation().distanceTo(from));
        }
        dollyD0 = d0;
        dollyFov0 = k.fov;
        dollyTarget = from.add(dir.scale(d0));
    }

    public static void stop() {
        boolean any = activeShot != null || activeMove != null || !crashes.isEmpty();
        activeShot = null;
        activeMove = null;
        crashes.clear();
        if (any) say("Back to player view");
    }

    public static void crashZoom() {
        double replayNow = ReplayClock.seconds(0);
        boolean inReplay = !Double.isNaN(replayNow);
        double now = inReplay ? replayNow : realNow();
        if (data.settings.crashOut <= 0) {
            // toggle: press to zoom in and stay, press again to snap back
            if (crashes.removeIf(c -> c[2] == 1)) return;
            crashes.add(new double[]{now, inReplay ? 1 : 0, 1});
        } else {
            crashes.add(new double[]{now, inReplay ? 1 : 0, 0});
        }
    }

    public static void toggleShake() {
        shake = !shake;
        say("Handheld shake " + (shake ? "ON" : "OFF"));
    }

    public static void addKeyframe() {
        Move m = data.moves[data.selectedMove];
        View v = currentView();
        Keyframe k = new Keyframe();
        k.t = m.keyframes.isEmpty() ? 0 : m.duration() + 2.0;
        k.x = v.pos().x;
        k.y = v.pos().y;
        k.z = v.pos().z;
        k.yaw = v.yaw();
        k.pitch = v.pitch();
        k.roll = v.roll();
        k.fov = v.fov();
        m.keyframes.add(k);
        data.save();
        say(m.name + ": keyframe " + m.keyframes.size() + " added at " + String.format(java.util.Locale.ROOT, "%.1f", k.t) + "s");
    }

    /** Preview a single view (used by the screen's Go buttons). */
    public static void previewView(View v, String label) {
        Shot s = new Shot();
        s.name = label;
        s.x = v.pos().x;
        s.y = v.pos().y;
        s.z = v.pos().z;
        s.yaw = v.yaw();
        s.pitch = v.pitch();
        s.roll = v.roll();
        s.fov = v.fov();
        transFrom = null;
        activeShot = s;
        activeMove = null;
    }

    public static void say(String text) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui != null) mc.gui.setOverlayMessage(Component.literal(text), false);
    }
}
