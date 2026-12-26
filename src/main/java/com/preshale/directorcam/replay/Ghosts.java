package com.preshale.directorcam.replay;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Client-only copies of recorded entities, placed in the current world. */
public final class Ghosts {
    private static final int ID_BASE = -1_000_000;
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND,
            EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD};

    private static final Map<Integer, Entity> byIndex = new HashMap<>();
    private static final Set<Integer> ids = new HashSet<>();
    private static final Map<Integer, ItemStack> stackCache = new HashMap<>();
    private static int nextId = ID_BASE;

    private Ghosts() {}

    /** Decorations stay part of the live world: they are not recorded and never hidden. */
    public static boolean isDecoration(Entity e) {
        return e instanceof net.minecraft.world.entity.decoration.HangingEntity
                || e instanceof net.minecraft.world.entity.decoration.ArmorStand
                || e instanceof net.minecraft.world.entity.Display;
    }

    public static boolean isGhost(Entity e) {
        return ids.contains(e.getId());
    }

    public static void clear() {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null) {
            for (Entity e : byIndex.values()) level.removeEntity(e.getId(), Entity.RemovalReason.DISCARDED);
        }
        byIndex.clear();
        ids.clear();
        stackCache.clear();
    }

    /**
     * Shows the recording at a moment between two ticks.
     * @param teleport true when jumping (seek), false for normal smooth playback
     */
    public static void apply(Recording rec, Recording.EntFrame[] a, Recording.EntFrame[] b, double frac, boolean teleport) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;

        Map<Integer, Recording.EntFrame> next = new HashMap<>();
        if (b != null) for (Recording.EntFrame f : b) next.put(f.entity, f);

        Set<Integer> seen = new HashSet<>();
        for (Recording.EntFrame f : a) {
            seen.add(f.entity);
            Entity g = byIndex.get(f.entity);
            boolean fresh = false;
            if (g == null) {
                g = create(rec, f.entity, level);
                if (g == null) continue;
                fresh = true;
            }
            Recording.EntFrame n = next.getOrDefault(f.entity, f);
            double x = Mth.lerp(frac, f.x, n.x);
            double y = Mth.lerp(frac, f.y, n.y);
            double z = Mth.lerp(frac, f.z, n.z);
            float yaw = f.yaw + Mth.wrapDegrees(n.yaw - f.yaw) * (float) frac;
            float pitch = Mth.lerp((float) frac, f.pitch, n.pitch);
            float head = f.headYaw + Mth.wrapDegrees(n.headYaw - f.headYaw) * (float) frac;

            if (fresh || teleport) {
                g.moveTo(x, y, z, yaw, pitch);
                g.setYHeadRot(head);
                if (g instanceof LivingEntity le) le.setYBodyRot(yaw);
            } else {
                g.lerpTo(x, y, z, yaw, pitch, 1, false);
                if (g instanceof LivingEntity le) le.lerpHeadTo(head, 1);
            }

            Pose[] poses = Pose.values();
            if (f.pose >= 0 && f.pose < poses.length) g.setPose(poses[f.pose]);

            if (f.equip != null) {
                if (g instanceof LivingEntity le) {
                    for (int i = 0; i < 6; i++) {
                        ItemStack want = stack(rec, f.equip[i]);
                        if (!ItemStack.matches(le.getItemBySlot(SLOTS[i]), want)) le.setItemSlot(SLOTS[i], want.copy());
                    }
                } else if (g instanceof ItemEntity item) {
                    ItemStack want = stack(rec, f.equip[0]);
                    if (!ItemStack.matches(item.getItem(), want)) item.setItem(want.copy());
                }
            }
            if (!teleport && (f.flags & 1) != 0 && g instanceof LivingEntity le) le.swing(InteractionHand.MAIN_HAND);
        }

        // remove ghosts that are not in this tick
        Iterator<Map.Entry<Integer, Entity>> it = byIndex.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, Entity> en = it.next();
            if (!seen.contains(en.getKey())) {
                level.removeEntity(en.getValue().getId(), Entity.RemovalReason.DISCARDED);
                ids.remove(en.getValue().getId());
                it.remove();
            }
        }
    }

    private static Entity create(Recording rec, int index, ClientLevel level) {
        if (index < 0 || index >= rec.entities.size()) return null;
        Recording.EntityInfo info = rec.entities.get(index);
        int id = nextId--;
        if (nextId < ID_BASE - 5_000_000) nextId = ID_BASE;
        try {
            if (info.player) {
                GameProfile profile = new GameProfile(UUID.randomUUID(), info.name.isEmpty() ? "Player" : info.name);
                GhostPlayer p = new GhostPlayer(level, profile, info.uuid);
                p.setId(id);
                level.addPlayer(id, p);
                byIndex.put(index, p);
                ids.add(id);
                return p;
            }
            ResourceLocation key = ResourceLocation.tryParse(info.type);
            if (key == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(key)) return null;
            EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(key);
            Entity e = type.create(level);
            if (e == null) return null;
            e.setId(id);
            e.setUUID(UUID.randomUUID());
            e.setNoGravity(true);
            level.putNonPlayerEntity(id, e);
            byIndex.put(index, e);
            ids.add(id);
            return e;
        } catch (Throwable t) {
            return null;
        }
    }

    private static ItemStack stack(Recording rec, int idx) {
        if (idx <= 0 || idx >= rec.palette.size()) return ItemStack.EMPTY;
        return stackCache.computeIfAbsent(idx, i -> {
            try {
                return ItemStack.of(TagParser.parseTag(rec.palette.get(i)));
            } catch (Exception e) {
                return ItemStack.EMPTY;
            }
        });
    }
}
