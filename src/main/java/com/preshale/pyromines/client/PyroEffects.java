package com.preshale.pyromines.client;

import com.preshale.pyromines.PyroSettings;
import com.preshale.pyromines.PyroSettings.Style;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Runs the bursts on the client, one tick at a time. */
public final class PyroEffects {
    public static SpriteSet sparkSprites;
    public static SpriteSet smokeSprites;
    private static final List<Burst> ACTIVE = new ArrayList<>();

    private PyroEffects() {}

    /** Set by Director Cam (if installed) so bursts can be recorded. */
    public static java.util.function.Consumer<net.minecraft.nbt.CompoundTag> recorder = null;

    public static void start(Vec3 origin, PyroSettings settings, long seed) {
        if (ACTIVE.size() > 256) ACTIVE.remove(0);
        ACTIVE.add(new Burst(origin, settings, seed));
        if (recorder != null) {
            try {
                net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
                tag.putDouble("X", origin.x);
                tag.putDouble("Y", origin.y);
                tag.putDouble("Z", origin.z);
                tag.putLong("Seed", seed);
                tag.put("Settings", settings.save());
                recorder.accept(tag);
            } catch (Throwable ignored) {
            }
        }
    }

    /** Replays a recorded burst (used by Director Cam). Not recorded again. */
    public static void startFromTag(net.minecraft.nbt.CompoundTag tag) {
        PyroSettings s = new PyroSettings();
        s.load(tag.getCompound("Settings"));
        if (ACTIVE.size() > 256) ACTIVE.remove(0);
        ACTIVE.add(new Burst(new Vec3(tag.getDouble("X"), tag.getDouble("Y"), tag.getDouble("Z")), s, tag.getLong("Seed")));
    }

    public static void tick(Minecraft mc) {
        if (mc.level == null) {
            ACTIVE.clear();
            return;
        }
        if (mc.isPaused() || sparkSprites == null || smokeSprites == null) return;
        Iterator<Burst> it = ACTIVE.iterator();
        while (it.hasNext()) {
            Burst b = it.next();
            b.tick(mc, mc.level);
            if (b.done()) it.remove();
        }
    }

    /** How each style behaves. */
    private record StyleParams(float gravity, float drag, float size, int extraLife, int trail,
                               boolean twinkle, boolean whiteHot, boolean shrinkFast,
                               double speedMin, double speedMax, int burst, int perTick, double smokeMul) {
        static StyleParams of(Style style) {
            return switch (style) {
                case MINE -> new StyleParams(1.0f, 0.97f, 0.22f, 22, 2, false, true, false, 0.70, 1.02, 120, 25, 1.0);
                case COMET -> new StyleParams(1.0f, 0.98f, 0.35f, 14, 1, false, true, false, 0.94, 1.00, 5, 3, 0.6);
                case GERB -> new StyleParams(1.0f, 0.96f, 0.11f, 6, 0, false, true, false, 0.55, 1.00, 0, 32, 0.8);
                case GLITTER -> new StyleParams(0.12f, 0.90f, 0.10f, 45, 0, true, false, false, 0.55, 1.00, 150, 20, 0.7);
                case CONCUSSION -> new StyleParams(0.35f, 0.86f, 0.14f, 5, 0, false, true, false, 0.35, 1.00, 230, 10, 3.0);
                case FLAME -> new StyleParams(0.0f, 0.90f, 0.60f, 3, 0, false, true, true, 0.70, 1.00, 0, 20, 1.2);
            };
        }
    }

    private static final class Burst {
        final Vec3 origin;
        final PyroSettings s;
        final RandomSource rand;
        final StyleParams p;
        final double[] dir, u, v;
        final double coneRad;
        final double speed;     // start speed that reaches the chosen height
        final int apexTicks;
        double sparkCarry, smokeCarry;
        int age;

        Burst(Vec3 origin, PyroSettings s, long seed) {
            this.origin = origin;
            this.s = s;
            this.rand = RandomSource.create(seed);
            this.p = StyleParams.of(s.style);
            this.dir = s.direction();
            // two vectors at right angles to the firing direction, for the cone
            double[] helper = Math.abs(dir[1]) < 0.9 ? new double[]{0, 1, 0} : new double[]{1, 0, 0};
            this.u = normalize(cross(dir, helper));
            this.v = cross(dir, u);
            double spread = s.style == Style.CONCUSSION ? Math.max(s.spread, 55) : s.spread;
            if (s.style == Style.COMET) spread *= 0.35;
            this.coneRad = Math.toRadians(spread);
            double[] solved = solveSpeed(s.height, 0.04 * p.gravity, p.drag);
            this.speed = solved[0];
            this.apexTicks = (int) solved[1];
        }

        boolean done() {
            return age >= s.duration;
        }

        void tick(Minecraft mc, ClientLevel level) {
            double mul = s.sparks / 100.0;
            sparkCarry += ((age == 0 ? p.burst : 0) + p.perTick) * mul;
            int sparks = (int) sparkCarry;
            sparkCarry -= sparks;
            for (int i = 0; i < sparks; i++) spawnSpark(mc, level);

            if (age == 0 && (s.style == Style.MINE || s.style == Style.CONCUSSION)) {
                level.addParticle(ParticleTypes.FLASH, origin.x, origin.y + 0.3, origin.z, 0, 0, 0);
                if (s.style == Style.CONCUSSION) {
                    level.addParticle(ParticleTypes.FLASH, origin.x, origin.y + 1.2, origin.z, 0, 0, 0);
                    level.addParticle(ParticleTypes.EXPLOSION, origin.x, origin.y + 0.5, origin.z, 0, 0, 0);
                }
            }

            if (s.smoke > 0) {
                smokeCarry += (age == 0 ? 8 : 2.5) * p.smokeMul * s.smoke / 100.0;
                int puffs = (int) smokeCarry;
                smokeCarry -= puffs;
                for (int i = 0; i < puffs; i++) spawnSmoke(mc, level);
            }
            age++;
        }

        void spawnSpark(Minecraft mc, ClientLevel level) {
            double[] d = randomInCone();
            double sp = speed * (p.speedMin + rand.nextDouble() * (p.speedMax - p.speedMin));
            int[] colors = pickColors();
            int life = apexTicks + p.extraLife + rand.nextInt(10);
            if (s.style == Style.GERB) life = Math.max(4, (int) (apexTicks * 0.9) + p.extraLife + rand.nextInt(4));
            if (s.style == Style.FLAME) life = 15 + rand.nextInt(6); // reaches ~80-85% of the height, then burns out
            boolean burn = s.burnOut > 0;
            if (burn) life = burnOutLife();
            float size = p.size * (0.8f + rand.nextFloat() * 0.4f);
            double jx = (rand.nextDouble() - 0.5) * 0.15, jz = (rand.nextDouble() - 0.5) * 0.15;
            mc.particleEngine.add(new PyroSparkParticle(level,
                    origin.x + jx, origin.y, origin.z + jz,
                    d[0] * sp, d[1] * sp, d[2] * sp, sparkSprites,
                    colors[0], colors[1], life, size, p.gravity, p.drag,
                    p.twinkle, p.whiteHot, p.shrinkFast, burn, p.trail));
            // Mines throw a little falling glitter as well
            if (s.style == Style.MINE && rand.nextInt(3) == 0) {
                double gs = sp * 0.85;
                mc.particleEngine.add(new PyroSparkParticle(level, origin.x, origin.y, origin.z,
                        d[0] * gs, d[1] * gs, d[2] * gs, sparkSprites, colors[0], colors[1],
                        burn ? burnOutLife() : life + 15, 0.08f, 0.6f, 0.96f, true, false, false, burn, 0));
            }
        }

        void spawnSmoke(Minecraft mc, ClientLevel level) {
            double along = rand.nextDouble() * s.height * 0.5;
            double px = origin.x + dir[0] * along + (rand.nextDouble() - 0.5) * 0.6;
            double py = origin.y + dir[1] * along + (rand.nextDouble() - 0.5) * 0.6;
            double pz = origin.z + dir[2] * along + (rand.nextDouble() - 0.5) * 0.6;
            double out = s.smokeSpeed * 0.012;
            double vx = (rand.nextDouble() - 0.5) * 2 * out;
            double vz = (rand.nextDouble() - 0.5) * 2 * out;
            double vy = 0.01 + rand.nextDouble() * out * 0.5;
            int life = (int) (s.smokeLife * (0.7 + rand.nextDouble() * 0.6));
            float growth = (float) (0.008 + s.smokeSpeed * 0.01);
            float grey = 0.55f + rand.nextFloat() * 0.25f;
            mc.particleEngine.add(new PyroSmokeParticle(level, px, py, pz, vx, vy, vz, smokeSprites,
                    life, 0.6f + rand.nextFloat() * 0.4f, growth, grey));
        }

        /** Burn-out time with a little randomness so sparks don't all vanish on the same tick. */
        int burnOutLife() {
            int jitter = Math.max(1, s.burnOut / 6);
            return Math.max(1, s.burnOut - jitter / 2 + rand.nextInt(jitter));
        }

        int[] pickColors() {
            return switch (s.colorMode) {
                case SOLID -> new int[]{s.color1, s.color1};
                case FADE -> new int[]{s.color1, s.color2};
                case MIX -> {
                    int c = rand.nextBoolean() ? s.color1 : s.color2;
                    yield new int[]{c, c};
                }
                case RAINBOW -> {
                    int c = Mth.hsvToRgb(rand.nextFloat(), 0.85f, 1f);
                    yield new int[]{c, c};
                }
            };
        }

        /** Random direction inside the cone around dir. */
        double[] randomInCone() {
            double a = coneRad * Math.sqrt(rand.nextDouble());
            double b = rand.nextDouble() * Math.PI * 2;
            double ca = Math.cos(a), sa = Math.sin(a), cb = Math.cos(b), sb = Math.sin(b);
            return new double[]{
                    dir[0] * ca + (u[0] * cb + v[0] * sb) * sa,
                    dir[1] * ca + (u[1] * cb + v[1] * sb) * sa,
                    dir[2] * ca + (u[2] * cb + v[2] * sb) * sa};
        }
    }

    /** Ticks for this mine's sparks to reach the top of the burst (shown in the settings screen). */
    public static int peakTicks(PyroSettings s) {
        StyleParams p = StyleParams.of(s.style);
        if (s.style == Style.FLAME) return 15;
        return (int) solveSpeed(s.height, 0.04 * p.gravity, p.drag)[1];
    }

    /**
     * Finds the start speed so a spark travels `height` blocks before stopping/turning,
     * using the same gravity and drag as the particle. Returns {speed, ticks to reach the top}.
     */
    static double[] solveSpeed(double height, double gravity, double drag) {
        double lo = 0, hi = 20;
        int ticks = 1;
        for (int i = 0; i < 40; i++) {
            double mid = (lo + hi) / 2;
            double[] r = simulate(mid, gravity, drag);
            if (r[0] < height) lo = mid;
            else hi = mid;
        }
        double[] r = simulate(hi, gravity, drag);
        ticks = (int) Math.max(1, r[1]);
        return new double[]{hi, ticks};
    }

    private static double[] simulate(double v, double gravity, double drag) {
        double y = 0, max = 0;
        int t = 0, top = 0;
        for (; t < 400; t++) {
            v -= gravity;
            y += v;
            v *= drag;
            if (y > max) {
                max = y;
                top = t + 1;
            }
            if (v <= 0.0005) break;
        }
        return new double[]{max, top};
    }

    private static double[] cross(double[] a, double[] b) {
        return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    private static double[] normalize(double[] a) {
        double l = Math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]);
        return new double[]{a[0] / l, a[1] / l, a[2] / l};
    }
}
