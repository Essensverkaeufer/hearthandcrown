package com.hearthandcrown.core;

import com.hearthandcrown.api.HearthMilestones;
import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.building.BlueprintWorkTaskSource;
import com.hearthandcrown.building.BuildingRegistryImpl;
import com.hearthandcrown.building.RoomSignBlock;
import com.hearthandcrown.building.RoomSignBlockEntity;
import com.hearthandcrown.core.advancement.VillageMilestoneTrigger;
import com.hearthandcrown.core.block.TownHallLecternBlock;
import com.hearthandcrown.core.item.TownCharterItem;
import com.hearthandcrown.core.net.LecternNetwork;
import com.hearthandcrown.core.net.VillageNetwork;
import com.hearthandcrown.core.village.VillageServiceImpl;
import com.mojang.logging.LogUtils;
import net.minecraft.advancements.CriterionTrigger;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

@Mod(HearthAndCrownMod.MOD_ID)
public class HearthAndCrownMod {
    public static final String MOD_ID = "hearthandcrown";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MOD_ID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);
    public static final DeferredRegister<CriterionTrigger<?>> TRIGGERS =
            DeferredRegister.create(Registries.TRIGGER_TYPE, MOD_ID);

    public static final DeferredHolder<CriterionTrigger<?>, VillageMilestoneTrigger> VILLAGE_MILESTONE =
            TRIGGERS.register("village_milestone", VillageMilestoneTrigger::new);

    public static final DeferredItem<Item> TOWN_CHARTER = ITEMS.register("town_charter",
            () -> new TownCharterItem(new Item.Properties().stacksTo(1)));

    public static final DeferredItem<Item> MAYORS_SIGNET = ITEMS.register("mayors_signet",
            () -> new Item(new Item.Properties().stacksTo(1)));

    public static final DeferredBlock<TownHallLecternBlock> TOWN_HALL_LECTERN = BLOCKS.register("town_hall_lectern",
            () -> new TownHallLecternBlock(BlockBehaviour.Properties.of()
                    .strength(2.5f)
                    .sound(SoundType.WOOD)
                    .noOcclusion()));

    public static final DeferredItem<BlockItem> TOWN_HALL_LECTERN_ITEM = ITEMS.register("town_hall_lectern",
            () -> new BlockItem(TOWN_HALL_LECTERN.get(), new Item.Properties()));

    public static final Map<RoomType, DeferredBlock<RoomSignBlock>> ROOM_SIGNS = new EnumMap<>(RoomType.class);

    static {
        for (RoomType type : RoomType.values()) {
            String name = "room_sign_" + type.name().toLowerCase(Locale.ROOT);
            DeferredBlock<RoomSignBlock> block = BLOCKS.register(name,
                    () -> new RoomSignBlock(type, BlockBehaviour.Properties.of()
                            .strength(1.5f)
                            .sound(SoundType.WOOD)
                            .noOcclusion()));
            ITEMS.register(name, () -> new com.hearthandcrown.building.RoomSignBlockItem(block.get(), new Item.Properties()));
            ROOM_SIGNS.put(type, block);
        }
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RoomSignBlockEntity>> ROOM_SIGN_BE =
            BLOCK_ENTITIES.register("room_sign", () -> {
                Block[] validBlocks = ROOM_SIGNS.values().stream()
                        .map(DeferredHolder::get)
                        .toArray(Block[]::new);
                return BlockEntityType.Builder.of(RoomSignBlockEntity::new, validBlocks).build(null);
            });

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN_TAB = CREATIVE_TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.hearthandcrown.main"))
                    .icon(() -> TOWN_CHARTER.get().getDefaultInstance())
                    .displayItems((params, output) -> {
                        output.accept(TOWN_CHARTER.get());
                        output.accept(MAYORS_SIGNET.get());
                        output.accept(TOWN_HALL_LECTERN.get());
                        com.hearthandcrown.building.RoomSignBlockItem.sortedRoomTypes()
                                .forEach(t -> output.accept(ROOM_SIGNS.get(t).get()));
                    })
                    .build());

    public static final BlueprintWorkTaskSource BLUEPRINT_TASKS = new BlueprintWorkTaskSource();

    public HearthAndCrownMod(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.SERVER, HearthConfig.SERVER_SPEC);
        modContainer.registerConfig(ModConfig.Type.CLIENT, HearthConfig.CLIENT_SPEC);

        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        CREATIVE_TABS.register(modEventBus);
        TRIGGERS.register(modEventBus);

        HearthMilestones.registerSink((player, id) -> VILLAGE_MILESTONE.get().trigger(player, id));
        modEventBus.addListener(VillageNetwork::register);

        HearthServices.registerConfig(new HearthConfig());
        HearthServices.registerVillageService(new VillageServiceImpl());
        HearthServices.registerBuildingRegistry(new BuildingRegistryImpl());
        HearthServices.registerWorkTaskSource(BLUEPRINT_TASKS);
        com.hearthandcrown.villager.VillagerModule.init(modEventBus);
        LOGGER.info("Hearth & Crown initialized (MC 1.21.1 / NeoForge)");
    }
}
