package com.preshale.directorcam.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.preshale.directorcam.DirectorCam;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {

    /** Work out this frame's camera before anything is drawn. */
    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void directorcam$beginFrame(float partialTick, long finishNanoTime, PoseStack poseStack, CallbackInfo ci) {
        if (DirectorCam.data != null) DirectorCam.beginFrame(partialTick);
    }

    /** Field of view: shot/move FOV, live zoom and crash zoom. */
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void directorcam$fov(Camera camera, float partialTick, boolean useFovSetting, CallbackInfoReturnable<Double> cir) {
        if (DirectorCam.data == null || !useFovSetting) return;
        double fov = cir.getReturnValue();
        if (!Float.isNaN(DirectorCam.frameFov)) fov = DirectorCam.frameFov;
        double zoomOnly = Math.exp(DirectorCam.zoomLogValue());
        DirectorCam.lastFov = (float) (fov * zoomOnly);
        fov *= DirectorCam.frameZoom;
        cir.setReturnValue(Math.max(0.5, Math.min(175.0, fov)));
    }

    /** Camera roll (tilts the whole picture). Runs while the view is being set up. */
    @Inject(method = "bobHurt", at = @At("HEAD"))
    private void directorcam$roll(PoseStack poseStack, float partialTick, CallbackInfo ci) {
        if (DirectorCam.data != null && DirectorCam.frameRoll != 0) {
            poseStack.mulPose(Axis.ZP.rotationDegrees(DirectorCam.frameRoll));
        }
    }

    /** Hide your hand/held item while the camera is on a shot or move. */
    @Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
    private void directorcam$hideHand(PoseStack poseStack, Camera camera, float partialTick, CallbackInfo ci) {
        if (DirectorCam.data != null && (DirectorCam.frameView != null || com.preshale.directorcam.replay.Editor.isOpen())) ci.cancel();
    }
}
