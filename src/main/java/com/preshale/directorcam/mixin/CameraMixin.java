package com.preshale.directorcam.mixin;

import com.preshale.directorcam.DirectorCam;
import com.preshale.directorcam.View;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow private boolean detached;

    @Shadow protected abstract void setPosition(Vec3 pos);

    @Shadow protected abstract void setRotation(float yRot, float xRot);

    @Shadow public abstract Vec3 getPosition();

    @Shadow public abstract float getXRot();

    @Shadow public abstract float getYRot();

    @Inject(method = "setup", at = @At("TAIL"))
    private void directorcam$setup(BlockGetter level, Entity entity, boolean detachedIn, boolean mirror,
                                   float partialTick, CallbackInfo ci) {
        if (DirectorCam.data == null) return;
        View v = DirectorCam.frameView;
        if (v != null) {
            setPosition(v.pos());
            setRotation(v.yaw(), v.pitch());
            if (DirectorCam.frameDetach) this.detached = true; // draws your own player (not in the editor)
        }
        // remember the clean camera (before shake) for "save current view"
        DirectorCam.lastPos = getPosition();
        DirectorCam.lastYaw = getYRot();
        DirectorCam.lastPitch = getXRot();
        if (DirectorCam.frameYawOff != 0 || DirectorCam.framePitchOff != 0) {
            setRotation(getYRot() + DirectorCam.frameYawOff, getXRot() + DirectorCam.framePitchOff);
        }
    }
}
