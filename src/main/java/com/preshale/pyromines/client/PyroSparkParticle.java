package com.preshale.pyromines.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;

/** A glowing coloured spark/star. Full-bright, so it shines in the dark. */
public class PyroSparkParticle extends TextureSheetParticle {
    private final SpriteSet sprites;
    private final float r1, g1, b1, r2, g2, b2;
    private final float drag;
    private final float startSize;
    private final boolean twinkle;
    private final boolean whiteHot;
    private final boolean shrinkFast;
    private final boolean fadeOut;
    private final int trailEvery;

    public PyroSparkParticle(ClientLevel level, double x, double y, double z,
                             double vx, double vy, double vz, SpriteSet sprites,
                             int color1, int color2, int life, float size, float gravity, float drag,
                             boolean twinkle, boolean whiteHot, boolean shrinkFast, boolean fadeOut, int trailEvery) {
        super(level, x, y, z);
        this.xd = vx;
        this.yd = vy;
        this.zd = vz;
        this.sprites = sprites;
        this.r1 = ((color1 >> 16) & 255) / 255f;
        this.g1 = ((color1 >> 8) & 255) / 255f;
        this.b1 = (color1 & 255) / 255f;
        this.r2 = ((color2 >> 16) & 255) / 255f;
        this.g2 = ((color2 >> 8) & 255) / 255f;
        this.b2 = (color2 & 255) / 255f;
        this.lifetime = Math.max(1, life);
        this.quadSize = size;
        this.startSize = size;
        this.gravity = gravity;
        this.drag = drag;
        this.twinkle = twinkle;
        this.whiteHot = whiteHot;
        this.shrinkFast = shrinkFast;
        this.fadeOut = fadeOut;
        this.trailEvery = trailEvery;
        this.hasPhysics = false;
        setSpriteFromAge(sprites);
        updateColor();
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
        yd -= 0.04 * gravity;
        move(xd, yd, zd);
        xd *= drag;
        yd *= drag;
        zd *= drag;

        setSpriteFromAge(sprites);
        updateColor();

        float t = (float) age / lifetime;
        if (shrinkFast) {
            quadSize = startSize * (1f - t * 0.85f);
        } else {
            quadSize = t < 0.7f ? startSize : startSize * (1f - (t - 0.7f) / 0.3f * 0.8f);
        }
        alpha = (twinkle && t > 0.3f && random.nextInt(3) == 0) ? 0.12f : 1f;
        if (fadeOut && t > 0.6f) alpha *= Math.max(0f, (1f - t) / 0.4f); // burn out smoothly

        if (trailEvery > 0 && age % trailEvery == 0) {
            Minecraft.getInstance().particleEngine.add(new PyroSparkParticle(level, x, y, z,
                    0, -0.01, 0, sprites, currentColor(), currentColor(),
                    5 + random.nextInt(6), startSize * 0.55f, 0.05f, 0.9f,
                    false, false, false, fadeOut, 0));
        }
    }

    private void updateColor() {
        float t = (float) age / lifetime;
        float r = r1 + (r2 - r1) * t;
        float g = g1 + (g2 - g1) * t;
        float b = b1 + (b2 - b1) * t;
        if (whiteHot && age < 4) { // starts white-hot, like real pyro
            float w = 1f - age / 4f;
            r += (1f - r) * w;
            g += (1f - g) * w;
            b += (1f - b) * w;
        }
        setColor(r, g, b);
    }

    private int currentColor() {
        return ((int) (rCol * 255) << 16) | ((int) (gCol * 255) << 8) | (int) (bCol * 255);
    }

    @Override
    protected int getLightColor(float partialTick) {
        return 0xF000F0; // full bright
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }
}
