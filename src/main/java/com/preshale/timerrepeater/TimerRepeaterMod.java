package com.preshale.timerrepeater;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(TimerRepeaterMod.MODID)
public class TimerRepeaterMod {
    public static final String MODID = "timerrepeater";

    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, MODID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, MODID);

    public static final RegistryObject<Block> TIMER_REPEATER = BLOCKS.register("timer_repeater",
            () -> new TimerRepeaterBlock(BlockBehaviour.Properties.copy(Blocks.REPEATER)));

    public static final RegistryObject<Item> TIMER_REPEATER_ITEM = ITEMS.register("timer_repeater",
            () -> new BlockItem(TIMER_REPEATER.get(), new Item.Properties()));

    @SuppressWarnings("DataFlowIssue")
    public static final RegistryObject<BlockEntityType<TimerRepeaterBlockEntity>> TIMER_REPEATER_BE =
            BLOCK_ENTITIES.register("timer_repeater",
                    () -> BlockEntityType.Builder.of(TimerRepeaterBlockEntity::new, TIMER_REPEATER.get()).build(null));

    // NeoForge 47.1.x needs a no-argument constructor.
    public TimerRepeaterMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener(this::addToCreativeTab);
        Network.register();
    }

    private void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.REDSTONE_BLOCKS) {
            event.accept(TIMER_REPEATER_ITEM.get());
        }
    }
}
