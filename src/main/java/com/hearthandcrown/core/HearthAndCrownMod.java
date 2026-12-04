package com.hearthandcrown.core;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.core.item.TownCharterItem;
import com.hearthandcrown.core.village.VillageServiceImpl;
import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

@Mod(HearthAndCrownMod.MOD_ID)
public class HearthAndCrownMod {
    public static final String MOD_ID = "hearthandcrown";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);

    public static final DeferredItem<Item> TOWN_CHARTER = ITEMS.register("town_charter",
            () -> new TownCharterItem(new Item.Properties().stacksTo(1)));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN_TAB = CREATIVE_TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.hearthandcrown.main"))
                    .icon(() -> TOWN_CHARTER.get().getDefaultInstance())
                    .displayItems((params, output) -> output.accept(TOWN_CHARTER.get()))
                    .build());

    public HearthAndCrownMod(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        CREATIVE_TABS.register(modEventBus);

        HearthServices.registerVillageService(new VillageServiceImpl());
        LOGGER.info("Hearth & Crown initialized (MC 1.21.1 / NeoForge)");
    }
}
