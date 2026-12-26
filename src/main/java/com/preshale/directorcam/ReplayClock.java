package com.preshale.directorcam;

import net.fabricmc.loader.api.FabricLoader;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * If a Replay Mod replay is open, gives the replay's own time, so camera moves follow the replay
 * timeline (pausing, scrubbing and video rendering included). Uses reflection so Replay Mod is optional.
 */
public final class ReplayClock {
    private static boolean broken = false;
    private static boolean ready = false;
    private static Field instanceField;
    private static Method getHandler, getSender, currentTimeStamp, getSpeed, paused;

    private ReplayClock() {}

    /** Replay time in seconds, or NaN when no replay is open. */
    public static double seconds(float partialTick) {
        if (broken || !FabricLoader.getInstance().isModLoaded("replaymod")) return Double.NaN;
        try {
            if (!ready) {
                Class<?> modClass = Class.forName("com.replaymod.replay.ReplayModReplay");
                instanceField = modClass.getField("instance");
                getHandler = modClass.getMethod("getReplayHandler");
                Class<?> handlerClass = Class.forName("com.replaymod.replay.ReplayHandler");
                getSender = handlerClass.getMethod("getReplaySender");
                Class<?> senderClass = Class.forName("com.replaymod.replay.ReplaySender");
                currentTimeStamp = senderClass.getMethod("currentTimeStamp");
                getSpeed = senderClass.getMethod("getReplaySpeed");
                paused = senderClass.getMethod("paused");
                ready = true;
            }
            Object mod = instanceField.get(null);
            if (mod == null) return Double.NaN;
            Object handler = getHandler.invoke(mod);
            if (handler == null) return Double.NaN;
            Object sender = getSender.invoke(handler);
            if (sender == null) return Double.NaN;
            int ms = ((Number) currentTimeStamp.invoke(sender)).intValue();
            boolean isPaused = (Boolean) paused.invoke(sender);
            double speed = ((Number) getSpeed.invoke(sender)).doubleValue();
            double extra = isPaused ? 0 : partialTick * 0.05 * speed;
            return ms / 1000.0 + extra;
        } catch (Throwable t) {
            broken = true; // different Replay Mod version: fall back to normal time
            System.err.println("[Director Cam] Replay Mod time sync unavailable: " + t);
            return Double.NaN;
        }
    }
}
