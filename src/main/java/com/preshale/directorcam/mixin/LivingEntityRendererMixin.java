package com.preshale.directorcam.mixin;

import com.preshale.directorcam.replay.Editor;
import com.preshale.directorcam.replay.Ghosts;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hide name tags on replayed players (they'd spoil the TV shot). */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
    @Inject(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;)Z", at = @At("HEAD"), cancellable = true)
    private void directorcam$noNames(LivingEntity entity, CallbackInfoReturnable<Boolean> cir) {
        if (Ghosts.isGhost(entity) && (Editor.track() == null || !Editor.track().nameTags)) {
            cir.setReturnValue(false);
        }
    }
}
