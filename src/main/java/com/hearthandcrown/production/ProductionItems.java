package com.hearthandcrown.production;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

@EventBusSubscriber(modid = "hearthandcrown")
public final class ProductionItems {
    private ProductionItems() {}

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        event.register(Registries.ITEM, registry -> {
            registerItem(registry, "flour", "Flour");
            registerItem(registry, "dough", "Dough");
            registerItem(registry, "oak_beam", "Oak Beam");
            registerItem(registry, "herbal_remedy", "Herbal Remedy");
        });
    }

    private static void registerItem(RegisterEvent.RegisterHelper<Item> registry, String id, String displayName) {
        registry.register(ResourceLocation.fromNamespaceAndPath("hearthandcrown", id), new Item(new Item.Properties()) {
            @Override
            public Component getName(ItemStack stack) {
                return Component.translatableWithFallback(getDescriptionId(stack), displayName);
            }
        });
    }
}
