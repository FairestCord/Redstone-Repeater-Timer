package com.preshale.directorcam.mixin;

import com.preshale.directorcam.replay.Recorder;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Lets the recorder read a sound's volume and pitch. */
@Mixin(AbstractSoundInstance.class)
public abstract class AbstractSoundInstanceMixin implements Recorder.SoundAccess {
    @Shadow protected float volume;
    @Shadow protected float pitch;

    @Override
    public float directorcam$volume() {
        return volume;
    }

    @Override
    public float directorcam$pitch() {
        return pitch;
    }
}
