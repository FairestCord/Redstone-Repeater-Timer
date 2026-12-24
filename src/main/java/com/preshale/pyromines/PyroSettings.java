package com.preshale.pyromines;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

/** Everything you can set on a Pyro Mine. Shared by the block entity, the screen and the packets. */
public class PyroSettings {

    public enum Style {
        MINE("Mine (arena burst)"),
        COMET("Comet (few big stars)"),
        GERB("Gerb (fountain spray)"),
        GLITTER("Glitter (hanging sparkle)"),
        CONCUSSION("Concussion (flash + blast)"),
        FLAME("Flame (fire burst)");
        public final String label;
        Style(String label) { this.label = label; }
    }

    public enum ColorMode {
        SOLID("Solid (colour 1)"),
        FADE("Fade 1 -> 2"),
        MIX("Mix 1 and 2"),
        RAINBOW("Rainbow");
        public final String label;
        ColorMode(String label) { this.label = label; }
    }

    public enum Sound {
        NONE("No sound", null, 1f),
        BOOM("Boom", SoundEvents.GENERIC_EXPLODE, 0.9f),
        BLAST("Firework blast", SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 0.8f),
        CRACKLE("Crackle", SoundEvents.FIREWORK_ROCKET_TWINKLE, 1f),
        WHOOSH("Whoosh", SoundEvents.FIREWORK_ROCKET_LAUNCH, 0.8f),
        FLAME("Flame roar", SoundEvents.FIRECHARGE_USE, 0.6f),
        THUNDER("Thunder", SoundEvents.LIGHTNING_BOLT_THUNDER, 1.4f);
        public final String label;
        public final SoundEvent event;
        public final float pitch;
        Sound(String label, SoundEvent event, float pitch) { this.label = label; this.event = event; this.pitch = pitch; }
    }

    public static final String[] LEAN_NAMES = {"North", "North-East", "East", "South-East", "South", "South-West", "West", "North-West"};

    // Position: relative offset from the top-centre of the mine, or absolute world coordinates.
    public boolean absolute = false;
    public double x = 0, y = 0, z = 0;
    // Shape
    public double height = 12;     // blocks
    public double spread = 8;      // cone half-angle, degrees
    public double tilt = 0;        // 0 = straight up, 90 = sideways
    public int lean = 0;           // index into LEAN_NAMES (which way the tilt points)
    public int duration = 4;       // ticks the mine keeps firing
    // Look
    public Style style = Style.MINE;
    public ColorMode colorMode = ColorMode.FADE;
    public int color1 = 0xFFC400;
    public int color2 = 0xFF3000;
    public int sparks = 100;       // percent
    public int burnOut = 0;        // ticks until sparks fade away; 0 = auto (they fall back down)
    // Sound
    public Sound sound = Sound.BOOM;
    public int volume = 100;       // percent
    // Smoke
    public int smoke = 100;        // percent
    public double smokeSpeed = 3;  // 0-10, how fast it spreads out
    public int smokeLife = 80;     // ticks before it is gone
    // Light
    public boolean light = true;
    public int lightLevel = 15;

    public PyroSettings copy() {
        PyroSettings s = new PyroSettings();
        s.load(save());
        return s;
    }

    public void clamp() {
        x = Mth.clamp(x, -30_000_000, 30_000_000);
        y = Mth.clamp(y, -2048, 2048);
        z = Mth.clamp(z, -30_000_000, 30_000_000);
        if (!absolute) {
            x = Mth.clamp(x, -128, 128);
            y = Mth.clamp(y, -128, 128);
            z = Mth.clamp(z, -128, 128);
        }
        height = Mth.clamp(height, 0.5, 128);
        spread = Mth.clamp(spread, 0, 90);
        tilt = Mth.clamp(tilt, 0, 90);
        lean = Math.floorMod(lean, 8);
        duration = Mth.clamp(duration, 1, 1200);
        color1 &= 0xFFFFFF;
        color2 &= 0xFFFFFF;
        sparks = Mth.clamp(sparks, 1, 300);
        burnOut = Mth.clamp(burnOut, 0, 1200);
        volume = Mth.clamp(volume, 0, 400);
        smoke = Mth.clamp(smoke, 0, 300);
        smokeSpeed = Mth.clamp(smokeSpeed, 0, 10);
        smokeLife = Mth.clamp(smokeLife, 1, 1200);
        lightLevel = Mth.clamp(lightLevel, 1, 15);
    }

    /** Direction the mine fires, as a unit vector. */
    public double[] direction() {
        double t = Math.toRadians(tilt);
        double yaw = Math.toRadians(lean * 45.0); // 0 = north (-Z), 90 = east (+X)
        return new double[]{Math.sin(t) * Math.sin(yaw), Math.cos(t), -Math.sin(t) * Math.cos(yaw)};
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putBoolean("Absolute", absolute);
        t.putDouble("X", x);
        t.putDouble("Y", y);
        t.putDouble("Z", z);
        t.putDouble("Height", height);
        t.putDouble("Spread", spread);
        t.putDouble("Tilt", tilt);
        t.putInt("Lean", lean);
        t.putInt("Duration", duration);
        t.putString("Style", style.name());
        t.putString("ColorMode", colorMode.name());
        t.putInt("Color1", color1);
        t.putInt("Color2", color2);
        t.putInt("Sparks", sparks);
        t.putInt("BurnOut", burnOut);
        t.putString("Sound", sound.name());
        t.putInt("Volume", volume);
        t.putInt("Smoke", smoke);
        t.putDouble("SmokeSpeed", smokeSpeed);
        t.putInt("SmokeLife", smokeLife);
        t.putBoolean("Light", light);
        t.putInt("LightLevel", lightLevel);
        return t;
    }

    public void load(CompoundTag t) {
        PyroSettings d = new PyroSettings();
        absolute = t.contains("Absolute") ? t.getBoolean("Absolute") : d.absolute;
        x = t.contains("X") ? t.getDouble("X") : d.x;
        y = t.contains("Y") ? t.getDouble("Y") : d.y;
        z = t.contains("Z") ? t.getDouble("Z") : d.z;
        height = t.contains("Height") ? t.getDouble("Height") : d.height;
        spread = t.contains("Spread") ? t.getDouble("Spread") : d.spread;
        tilt = t.contains("Tilt") ? t.getDouble("Tilt") : d.tilt;
        lean = t.contains("Lean") ? t.getInt("Lean") : d.lean;
        duration = t.contains("Duration") ? t.getInt("Duration") : d.duration;
        style = byName(Style.values(), t.getString("Style"), d.style);
        colorMode = byName(ColorMode.values(), t.getString("ColorMode"), d.colorMode);
        color1 = t.contains("Color1") ? t.getInt("Color1") : d.color1;
        color2 = t.contains("Color2") ? t.getInt("Color2") : d.color2;
        sparks = t.contains("Sparks") ? t.getInt("Sparks") : d.sparks;
        burnOut = t.contains("BurnOut") ? t.getInt("BurnOut") : d.burnOut;
        sound = byName(Sound.values(), t.getString("Sound"), d.sound);
        volume = t.contains("Volume") ? t.getInt("Volume") : d.volume;
        smoke = t.contains("Smoke") ? t.getInt("Smoke") : d.smoke;
        smokeSpeed = t.contains("SmokeSpeed") ? t.getDouble("SmokeSpeed") : d.smokeSpeed;
        smokeLife = t.contains("SmokeLife") ? t.getInt("SmokeLife") : d.smokeLife;
        light = t.contains("Light") ? t.getBoolean("Light") : d.light;
        lightLevel = t.contains("LightLevel") ? t.getInt("LightLevel") : d.lightLevel;
        clamp();
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeNbt(save());
    }

    public static PyroSettings read(FriendlyByteBuf buf) {
        PyroSettings s = new PyroSettings();
        CompoundTag t = buf.readNbt();
        if (t != null) s.load(t);
        return s;
    }

    private static <E extends Enum<E>> E byName(E[] values, String name, E fallback) {
        for (E e : values) if (e.name().equals(name)) return e;
        return fallback;
    }
}
