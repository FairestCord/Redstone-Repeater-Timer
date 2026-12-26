package com.preshale.directorcam.replay;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.nbt.CompoundTag;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.function.Consumer;

/** Optional link to the Pyro Mines mod: records its bursts and replays them. */
public final class PyroLink {
    private static boolean tried, ok;
    private static Method startFromTag;

    private PyroLink() {}

    private static boolean init() {
        if (tried) return ok;
        tried = true;
        if (!FabricLoader.getInstance().isModLoaded("pyromines")) return false;
        try {
            Class<?> c = Class.forName("com.preshale.pyromines.client.PyroEffects");
            Field recorder = c.getField("recorder");
            Consumer<CompoundTag> hook = tag -> Recorder.onPyro(tag);
            recorder.set(null, hook);
            startFromTag = c.getMethod("startFromTag", CompoundTag.class);
            ok = true;
        } catch (Throwable t) {
            System.err.println("[Director Cam] Pyro Mines found but too old to record bursts (update Pyro Mines): " + t);
        }
        return ok;
    }

    public static void setup() {
        init();
    }

    public static void play(CompoundTag tag) {
        if (!init()) return;
        try {
            startFromTag.invoke(null, tag);
        } catch (Throwable ignored) {
        }
    }
}
