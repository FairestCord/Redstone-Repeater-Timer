package com.preshale.directorcam.mixin;

import com.preshale.directorcam.replay.Editor;
import com.preshale.directorcam.replay.Ghosts;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** In the editor, hide the live world's entities so only the recording is seen. */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void directorcam$hideLive(Entity entity, Frustum frustum, double x, double y, double z,
                                      CallbackInfoReturnable<Boolean> cir) {
        if (Editor.isOpen() && Editor.track() != null && Editor.track().hideLive && !Ghosts.isGhost(entity) && !Ghosts.isDecoration(entity)) {
            cir.setReturnValue(false);
        }
    }
}
