package com.preshale.pyromines.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;

/** Big soft smoke puff that grows (spreads) and fades out (dissipates). */
public class PyroSmokeParticle extends TextureSheetParticle {
    private final float growth;
    private final float startAlpha;

    public PyroSmokeParticle(ClientLevel level, double x, double y, double z,
                             double vx, double vy, double vz, SpriteSet sprites,
                             int life, float size, float growth, float grey) {
        super(level, x, y, z);
        this.xd = vx;
        this.yd = vy;
        this.zd = vz;
        this.lifetime = Math.max(1, life);
        this.quadSize = size;
        this.growth = growth;
        this.hasPhysics = false;
        this.startAlpha = 0.55f + random.nextFloat() * 0.2f;
        this.alpha = startAlpha;
        setColor(grey, grey, grey);
        pickSprite(sprites);
    }

    @Override
    public void tick() {
        xo = x;
        yo = y;
        zo = z;
        if (age++ >= lifetime) {
            remove();
            return;
        }
        yd += 0.0015; // smoke drifts upwards
        move(xd, yd, zd);
        xd *= 0.95;
        yd *= 0.95;
        zd *= 0.95;
        quadSize += growth;
        float t = (float) age / lifetime;
        alpha = startAlpha * (1f - t * t);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }
}
