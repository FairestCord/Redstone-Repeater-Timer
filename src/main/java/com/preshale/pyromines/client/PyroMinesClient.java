package com.preshale.pyromines.client;

import com.preshale.pyromines.PyroMineBlockEntity;
import com.preshale.pyromines.PyroMinesMod;
import com.preshale.pyromines.PyroSettings;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

public class PyroMinesClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ParticleFactoryRegistry.getInstance().register(PyroMinesMod.SPARK, sprites -> {
            PyroEffects.sparkSprites = sprites;
            return (type, level, x, y, z, xd, yd, zd) -> new PyroSparkParticle(level, x, y, z, xd, yd, zd,
                    sprites, 0xFFC400, 0xFF3000, 30, 0.15f, 1f, 0.97f, false, true, false, false, 0);
        });
        ParticleFactoryRegistry.getInstance().register(PyroMinesMod.SMOKE, sprites -> {
            PyroEffects.smokeSprites = sprites;
            return (type, level, x, y, z, xd, yd, zd) -> new PyroSmokeParticle(level, x, y, z, xd, yd, zd,
                    sprites, 60, 0.8f, 0.03f, 0.7f);
        });

        ClientTickEvents.END_CLIENT_TICK.register(PyroEffects::tick);

        ClientPlayNetworking.registerGlobalReceiver(PyroMinesMod.FIRE_PACKET, (client, handler, buf, sender) -> {
            double x = buf.readDouble();
            double y = buf.readDouble();
            double z = buf.readDouble();
            PyroSettings settings = PyroSettings.read(buf);
            long seed = buf.readLong();
            client.execute(() -> PyroEffects.start(new Vec3(x, y, z), settings, seed));
        });

        PyroMinesMod.openScreen = pos -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null && mc.level.getBlockEntity(pos) instanceof PyroMineBlockEntity mine) {
                mc.setScreen(new PyroMineScreen(pos, mine.getSettings().copy()));
            }
        };
    }
}
