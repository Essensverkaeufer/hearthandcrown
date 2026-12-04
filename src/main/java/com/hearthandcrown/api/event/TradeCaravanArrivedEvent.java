package com.hearthandcrown.api.event;

import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.Event;

import java.util.List;
import java.util.UUID;

public class TradeCaravanArrivedEvent extends Event {
    private final UUID villageId;
    private final String partnerVillageName;
    private final List<ItemStack> goods;

    public TradeCaravanArrivedEvent(UUID villageId, String partnerVillageName, List<ItemStack> goods) {
        this.villageId = villageId;
        this.partnerVillageName = partnerVillageName;
        this.goods = List.copyOf(goods);
    }

    public UUID getVillageId() {
        return villageId;
    }

    public String getPartnerVillageName() {
        return partnerVillageName;
    }

    public List<ItemStack> getGoods() {
        return goods;
    }
}
