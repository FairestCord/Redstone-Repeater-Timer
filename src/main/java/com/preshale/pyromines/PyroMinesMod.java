package com.preshale.pyromines;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.Vec3;

import java.util.function.Consumer;

public class PyroMinesMod implements ModInitializer {
    public static final String MODID = "pyromines";

    public static ResourceLocation id(String path) {
        return new ResourceLocation(MODID, path);
    }

    /** Client -> server: save settings (and optionally test-fire). */
    public static final ResourceLocation SAVE_PACKET = id("save");
    /** Server -> client: a mine went off, draw it. */
    public static final ResourceLocation FIRE_PACKET = id("fire");

    public static final Block PYRO_MINE = Registry.register(BuiltInRegistries.BLOCK, id("pyro_mine"),
            new PyroMineBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(1.5f, 6.0f)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    // Pass redstone through like a solid block (e.g. a command block),
                    // so repeaters and dust on the far side get powered too.
                    .isRedstoneConductor((state, level, pos) -> true)));

    public static final Item PYRO_MINE_ITEM = Registry.register(BuiltInRegistries.ITEM, id("pyro_mine"),
            new BlockItem(PYRO_MINE, new Item.Properties()));

    @SuppressWarnings("DataFlowIssue")
    public static final BlockEntityType<PyroMineBlockEntity> PYRO_MINE_BE = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, id("pyro_mine"),
            BlockEntityType.Builder.of(PyroMineBlockEntity::new, PYRO_MINE).build(null));

    public static final SimpleParticleType SPARK = Registry.register(BuiltInRegistries.PARTICLE_TYPE, id("spark"),
            FabricParticleTypes.simple(true));
    public static final SimpleParticleType SMOKE = Registry.register(BuiltInRegistries.PARTICLE_TYPE, id("smoke"),
            FabricParticleTypes.simple(true));

    /** Opens the settings screen. Replaced by the client entrypoint; does nothing on a server. */
    public static Consumer<BlockPos> openScreen = pos -> { };

    @Override
    public void onInitialize() {
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.REDSTONE_BLOCKS)
                .register(entries -> entries.accept(PYRO_MINE_ITEM));

        ServerPlayNetworking.registerGlobalReceiver(SAVE_PACKET, (server, player, handler, buf, sender) -> {
            BlockPos pos = buf.readBlockPos();
            PyroSettings settings = PyroSettings.read(buf);
            boolean testFire = buf.readBoolean();
            server.execute(() -> handleSave(player, pos, settings, testFire));
        });
    }

    private static void handleSave(ServerPlayer player, BlockPos pos, PyroSettings settings, boolean testFire) {
        if (!player.getAbilities().mayBuild) return;
        if (!(player.level() instanceof ServerLevel level) || !level.isLoaded(pos)) return;
        if (player.distanceToSqr(Vec3.atCenterOf(pos)) > 64.0) return; // within 8 blocks
        if (!(level.getBlockEntity(pos) instanceof PyroMineBlockEntity mine)) return;

        settings.clamp();
        if (settings.absolute) { // keep the burst within 128 blocks of the mine
            settings.x = Math.max(pos.getX() - 128, Math.min(pos.getX() + 128, settings.x));
            settings.y = Math.max(pos.getY() - 128, Math.min(pos.getY() + 128, settings.y));
            settings.z = Math.max(pos.getZ() - 128, Math.min(pos.getZ() + 128, settings.z));
        }
        mine.setSettings(settings);
        Vec3 o = mine.origin();
        player.displayClientMessage(Component.literal(String.format(java.util.Locale.ROOT,
                "Pyro Mine saved - fires at %.2f %.2f %.2f", o.x, o.y, o.z)), true);
        if (testFire) mine.fire(level);
    }
}
