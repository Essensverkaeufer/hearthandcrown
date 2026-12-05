package com.hearthandcrown.client;

import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.client.ui.ClientVillageSnapshot;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.villager.TownVillager;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.common.util.TriState;

/**
 * Enhances TownVillager overhead nameplates with a profession badge and mood-colored name (#230).
 * Only displays within 8 blocks when the local player is not sneaking.
 */
@EventBusSubscriber(modid = HearthAndCrownMod.MOD_ID, value = Dist.CLIENT)
public final class VillagerNameplateRenderer {

    private VillagerNameplateRenderer() {
    }

    @SubscribeEvent
    public static void onRenderNameTag(RenderNameTagEvent event) {
        if (!(event.getEntity() instanceof TownVillager villager)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        double distSqr = mc.player.distanceToSqr(villager);
        if (!VillagerNameplateFormat.shouldShowNameplate(distSqr, mc.player.isShiftKeyDown())) {
            event.setCanRender(TriState.FALSE);
            return;
        }
        ProfessionType profession = villager.getSyncedProfession();
        int mood = VillagerNameplateFormat.resolveMood(villager.getUUID(), ClientVillageSnapshot.getRoster());
        String baseName = event.getContent().getString();
        event.setContent(VillagerNameplateFormat.formatNameplate(baseName, profession, mood));
        event.setCanRender(TriState.TRUE);
    }
}
