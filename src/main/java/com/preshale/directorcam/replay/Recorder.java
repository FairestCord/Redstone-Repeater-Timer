package com.preshale.directorcam.replay;

import com.preshale.directorcam.DirectorCam;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Records what's happening around the camera, one snapshot per game tick. */
public final class Recorder {
    private static final double RANGE = 96;
    private static final int MAX_TICKS = 20 * 60 * 30; // 30 minutes
    private static final int MAX_ENTITIES = 400;
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND,
            EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD};

    private static Recording rec;
    private static final Map<UUID, Integer> entityIndex = new HashMap<>();
    private static final Map<String, Integer> paletteIndex = new HashMap<>();

    private Recorder() {}

    public static boolean isRecording() {
        return rec != null;
    }

    public static int ticks() {
        return rec == null ? 0 : rec.length();
    }

    public static Path folder() {
        return FabricLoader.getInstance().getGameDir().resolve("directorcam").resolve("recordings");
    }

    public static void toggle() {
        if (rec != null) stop();
        else start();
    }

    public static void start() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (Editor.isOpen()) {
            DirectorCam.say("Close the editor before recording");
            return;
        }
        rec = new Recording();
        rec.dimension = mc.level.dimension().location().toString();
        rec.palette.add("");
        entityIndex.clear();
        paletteIndex.clear();
        paletteIndex.put("", 0);
        DirectorCam.say("Recording started");
    }

    public static void stop() {
        if (rec == null) return;
        Recording done = rec;
        rec = null;
        if (done.length() < 2) {
            DirectorCam.say("Recording too short, not saved");
            return;
        }
        String name = "Recording " + new SimpleDateFormat("yyyy-MM-dd HH-mm-ss").format(new Date()) + ".dcr";
        Path file = folder().resolve(name);
        DirectorCam.say("Saving recording...");
        Thread t = new Thread(() -> {
            try {
                done.write(file);
                Minecraft.getInstance().execute(() -> DirectorCam.say("Saved: " + name));
            } catch (Exception e) {
                Minecraft.getInstance().execute(() -> DirectorCam.say("Could not save recording: " + e.getMessage()));
            }
        }, "Director Cam save");
        t.setDaemon(false);
        t.start();
    }

    /** Called at the end of every client tick. */
    public static void tick(Minecraft mc) {
        if (rec == null) return;
        if (mc.level == null) {
            stop();
            return;
        }
        Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
        List<Recording.EntFrame> frames = new ArrayList<>();
        for (Entity e : mc.level.entitiesForRendering()) {
            if (frames.size() >= MAX_ENTITIES) break;
            if (Ghosts.isGhost(e) || Ghosts.isDecoration(e) || e.isRemoved()) continue;
            if (e.position().distanceToSqr(cam) > RANGE * RANGE) continue;
            frames.add(capture(e));
        }
        rec.ticks.add(frames.toArray(new Recording.EntFrame[0]));
        if (rec.length() >= MAX_TICKS) {
            DirectorCam.say("Recording reached 30 minutes");
            stop();
        }
    }

    private static Recording.EntFrame capture(Entity e) {
        Recording.EntFrame f = new Recording.EntFrame();
        f.entity = indexOf(e);
        f.x = e.getX();
        f.y = e.getY();
        f.z = e.getZ();
        f.yaw = e.getYRot();
        f.pitch = e.getXRot();
        f.headYaw = e.getYHeadRot();
        f.pose = (byte) e.getPose().ordinal();
        if (e instanceof LivingEntity le) {
            if (le.swinging && le.swingTime == 0) f.flags |= 1;
            f.equip = new int[6];
            for (int i = 0; i < 6; i++) f.equip[i] = paletteOf(le.getItemBySlot(SLOTS[i]));
        } else if (e instanceof ItemEntity item) {
            f.equip = new int[6];
            f.equip[0] = paletteOf(item.getItem());
        }
        return f;
    }

    private static int indexOf(Entity e) {
        Integer i = entityIndex.get(e.getUUID());
        if (i != null) return i;
        Recording.EntityInfo info = new Recording.EntityInfo();
        info.type = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString();
        info.player = e instanceof Player;
        info.name = e instanceof Player p ? p.getGameProfile().getName() : "";
        info.uuid = e.getUUID();
        rec.entities.add(info);
        int idx = rec.entities.size() - 1;
        entityIndex.put(e.getUUID(), idx);
        return idx;
    }

    private static int paletteOf(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 0;
        String s = stack.save(new CompoundTag()).toString();
        Integer i = paletteIndex.get(s);
        if (i != null) return i;
        rec.palette.add(s);
        int idx = rec.palette.size() - 1;
        paletteIndex.put(s, idx);
        return idx;
    }

    public static void onPyro(CompoundTag tag) {
        if (rec == null) return;
        Recording.PyroEvent p = new Recording.PyroEvent();
        p.tick = rec.length();
        p.snbt = tag.toString();
        rec.pyro.add(p);
    }

    public static void onSound(SoundInstance sound) {
        if (rec == null || sound == null) return;
        try {
            if (sound.isRelative()) return;
            SoundSource src = sound.getSource();
            if (src == SoundSource.MUSIC || src == SoundSource.MASTER) return;
            Recording.SoundEvent s = new Recording.SoundEvent();
            s.tick = rec.length();
            s.sound = sound.getLocation().toString();
            s.source = (byte) src.ordinal();
            s.x = sound.getX();
            s.y = sound.getY();
            s.z = sound.getZ();
            s.volume = 1f;
            s.pitch = 1f;
            if (sound instanceof AbstractSoundInstance a) {
                SoundAccess acc = (SoundAccess) a;
                s.volume = acc.directorcam$volume();
                s.pitch = acc.directorcam$pitch();
            }
            rec.sounds.add(s);
        } catch (Throwable ignored) {
        }
    }

    /** Implemented on AbstractSoundInstance by a mixin, to read its volume and pitch. */
    public interface SoundAccess {
        float directorcam$volume();

        float directorcam$pitch();
    }
}
