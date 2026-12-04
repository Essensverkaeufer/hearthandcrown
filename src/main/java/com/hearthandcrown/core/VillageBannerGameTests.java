package com.hearthandcrown.core;

import com.hearthandcrown.core.net.VillageSnapshotPayload;
import com.hearthandcrown.core.village.VillageSavedData;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.BannerPatterns;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class VillageBannerGameTests {

    @GameTest(template = "test_floor")
    public static void bannerWithPatternsSurvivesSaveLoadAndSnapshot(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var patternLookup = registries.lookupOrThrow(Registries.BANNER_PATTERN);
        BannerPatternLayers layers = new BannerPatternLayers.Builder()
                .add(patternLookup.getOrThrow(BannerPatterns.STRIPE_CENTER), DyeColor.RED)
                .build();
        ItemStack banner = new ItemStack(Items.WHITE_BANNER);
        banner.set(DataComponents.BANNER_PATTERNS, layers);

        VillageSavedData data = VillageSavedData.get(helper.getLevel());
        UUID vid = data.createVillage("Bannerburg", new BlockPos(0, 64, 0), UUID.randomUUID()).villageId();
        data.setBanner(vid, banner);

        // Verify save/load persistence
        CompoundTag saved = data.save(new CompoundTag(), registries);
        VillageSavedData reloaded = VillageSavedData.fromNbt(saved, registries);
        ItemStack loadedBanner = reloaded.getBanner(vid);
        helper.assertFalse(loadedBanner.isEmpty(), "Reloaded banner must not be empty");
        helper.assertTrue(loadedBanner.is(Items.WHITE_BANNER), "Reloaded banner item mismatch");
        BannerPatternLayers loadedLayers = loadedBanner.get(DataComponents.BANNER_PATTERNS);
        helper.assertTrue(loadedLayers != null && loadedLayers.layers().size() == 1,
                "Banner pattern layers must survive save/load");

        // Verify snapshot network round-trip
        VillageSnapshotPayload payload = new VillageSnapshotPayload(
                true, vid, "Bannerburg", new BlockPos(0, 64, 0), 128, 0, 75, 0, "",
                List.of(), List.of(), loadedBanner);
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        try {
            VillageSnapshotPayload.CODEC.encode(buf, payload);
            VillageSnapshotPayload decoded = VillageSnapshotPayload.CODEC.decode(buf);
            helper.assertFalse(decoded.banner().isEmpty(), "Decoded snapshot banner must not be empty");
            BannerPatternLayers netLayers = decoded.banner().get(DataComponents.BANNER_PATTERNS);
            helper.assertTrue(netLayers != null && netLayers.layers().size() == 1,
                    "Banner pattern layers must survive network codec");
        } finally {
            buf.release();
        }
        helper.succeed();
    }
}
