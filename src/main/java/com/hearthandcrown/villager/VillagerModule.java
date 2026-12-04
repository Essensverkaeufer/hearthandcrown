package com.hearthandcrown.villager;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.villager.client.VillagerClientSetup;
import com.hearthandcrown.villager.profile.NameGenerator;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import static com.hearthandcrown.core.HearthAndCrownMod.MOD_ID;

/**
 * Entry point of Claude's villager/ module: registers the TownVillager entity, the villager
 * registry service and all villager event listeners. Called once from the mod constructor.
 */
public final class VillagerModule {

    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<TownVillager>> TOWN_VILLAGER =
            ENTITIES.register("town_villager", () -> EntityType.Builder.<TownVillager>of(TownVillager::new, MobCategory.CREATURE)
                    .sized(0.6f, 1.95f)
                    .eyeHeight(1.62f)
                    .clientTrackingRange(10)
                    .build("town_villager"));

    /** Offered at Devoted bond, a villager may marry the player (#113). */
    public static final DeferredItem<Item> PROMISE_RING = ITEMS.registerSimpleItem("promise_ring",
            new Item.Properties().stacksTo(1));

    public static final DeferredItem<Item> TOWN_VILLAGER_SPAWN_EGG = ITEMS.register("town_villager_spawn_egg",
            () -> new DeferredSpawnEggItem(TOWN_VILLAGER, 0x5E4632, 0xC9A66B, new Item.Properties()));

    public static final VillagerRegistryImpl REGISTRY = new VillagerRegistryImpl();

    private VillagerModule() {
    }

    public static void init(IEventBus modBus) {
        ENTITIES.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent e) -> e.put(TOWN_VILLAGER.get(), TownVillager.createAttributes().build()));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.SPAWN_EGGS) e.accept(TOWN_VILLAGER_SPAWN_EGG.get());
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) e.accept(PROMISE_RING.get());
        });

        HearthServices.registerVillagerRegistry(REGISTRY);

        modBus.addListener(com.hearthandcrown.villager.net.DialogueNetwork::register);
        IEventBus game = NeoForge.EVENT_BUS;
        game.addListener(REGISTRY::onServerStarting);
        game.addListener(REGISTRY::onServerStopped);
        game.addListener(REGISTRY::onServerTick);
        game.addListener(REGISTRY::onTierChanged);
        game.addListener(StarterVillagers::onVillageFounded);
        com.hearthandcrown.villager.bond.PlayerDeeds.register(game);
        game.addListener(VillageMilestones::onCaravan);
        game.addListener((AddReloadListenerEvent e) -> e.addListener(new NameGenerator()));
        game.addListener(VillagerCommands::register);

        if (FMLEnvironment.dist == Dist.CLIENT) {
            VillagerClientSetup.init(modBus);
        }
    }
}
