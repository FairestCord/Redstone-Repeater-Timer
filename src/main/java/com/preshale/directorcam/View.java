package com.preshale.directorcam;

import net.minecraft.world.phys.Vec3;

/** A camera view: where it is, where it looks, roll and field of view. */
public record View(Vec3 pos, float yaw, float pitch, float roll, float fov) {

    public static View of(DirectorData.Shot s) {
        return new View(new Vec3(s.x, s.y, s.z), s.yaw, s.pitch, s.roll, s.fov);
    }

    public static View of(DirectorData.Keyframe k) {
        return new View(new Vec3(k.x, k.y, k.z), k.yaw, k.pitch, k.roll, k.fov);
    }

    /** Straight blend, taking the short way round for yaw. */
    public static View lerp(View a, View b, double t) {
        float yawB = a.yaw + wrap(b.yaw - a.yaw);
        return new View(a.pos.lerp(b.pos, t),
                (float) (a.yaw + (yawB - a.yaw) * t),
                (float) (a.pitch + (b.pitch - a.pitch) * t),
                (float) (a.roll + (b.roll - a.roll) * t),
                (float) (a.fov + (b.fov - a.fov) * t));
    }

    public static float wrap(float degrees) {
        float d = degrees % 360f;
        if (d >= 180f) d -= 360f;
        if (d < -180f) d += 360f;
        return d;
    }
}
