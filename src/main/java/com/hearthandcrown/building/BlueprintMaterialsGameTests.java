package com.hearthandcrown.building;

import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.building.net.BlueprintMaterialsPayload;
import com.hearthandcrown.building.net.BlueprintNetwork;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.core.village.VillageSavedData;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class BlueprintMaterialsGameTests {

    @GameTest(template = "test_field")
    public static void materialCountsAndWarehouseStockMatch(GameTestHelper helper) {
        // The catalog is data-driven (#155), so pick a blueprint that actually uses oak planks.
        BlueprintManager.BlueprintDefinition def = new BlueprintManager().getCatalog().stream()
                .filter(d -> BlueprintStructureLoader.countRequiredMaterials(helper.getLevel(), d)
                        .containsKey(Items.OAK_PLANKS))
                .findFirst().orElseThrow(() -> new AssertionError("no blueprint uses oak planks"));
        Map<Item, Integer> needed = BlueprintStructureLoader.countRequiredMaterials(helper.getLevel(), def);
        helper.assertTrue(!needed.isEmpty(), "Expected non-empty material counts");

        UUID vid = VillageSavedData.get(helper.getLevel())
                .createVillage("Stockburg", helper.absolutePos(new BlockPos(5, 2, 5)), UUID.randomUUID())
                .villageId();

        // Build a valid warehouse with 12 oak planks in a chest
        for (int x = 1; x <= 7; x++) {
            for (int z = 1; z <= 7; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE_BRICKS.defaultBlockState());
                helper.setBlock(new BlockPos(x, 5, z), Blocks.OAK_PLANKS.defaultBlockState());
                if (x == 1 || x == 7 || z == 1 || z == 7) {
                    for (int y = 2; y <= 4; y++) {
                        helper.setBlock(new BlockPos(x, y, z), Blocks.COBBLESTONE.defaultBlockState());
                    }
                }
            }
        }
        BlockPos signRel = new BlockPos(4, 2, 4);
        helper.setBlock(signRel, HearthAndCrownMod.ROOM_SIGNS.get(RoomType.WAREHOUSE).get().defaultBlockState());
        helper.setBlock(new BlockPos(2, 2, 2), Blocks.BARREL.defaultBlockState());
        helper.setBlock(new BlockPos(3, 2, 2), Blocks.BARREL.defaultBlockState());
        helper.setBlock(new BlockPos(2, 2, 3), Blocks.CHEST.defaultBlockState());
        helper.setBlock(new BlockPos(3, 2, 3), Blocks.CHEST.defaultBlockState());

        if (helper.getBlockEntity(new BlockPos(2, 2, 3)) instanceof ChestBlockEntity chest) {
            chest.setItem(0, new ItemStack(Items.OAK_PLANKS, 12));
        }
        if (helper.getBlockEntity(signRel) instanceof RoomSignBlockEntity signBe) {
            helper.assertTrue(signBe.validateRoom(helper.getLevel(), vid).isValid(), "Warehouse should validate");
        }

        List<BlueprintMaterialsPayload.MaterialEntry> mats =
                BlueprintNetwork.computeMaterials(helper.getLevel(), vid, def);
        helper.assertTrue(!mats.isEmpty(), "Expected computed materials");
        boolean foundOak = mats.stream().anyMatch(m -> m.inWarehouse() == 12);
        helper.assertTrue(foundOak, "Expected warehouse stock of 12 Oak Planks");

        // Network round-trip
        BlueprintMaterialsPayload payload = new BlueprintMaterialsPayload(def.id(), mats);
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        try {
            BlueprintMaterialsPayload.CODEC.encode(buf, payload);
            BlueprintMaterialsPayload decoded = BlueprintMaterialsPayload.CODEC.decode(buf);
            helper.assertTrue(decoded.materials().size() == mats.size(), "Payload size mismatch");
        } finally {
            buf.release();
        }
        helper.succeed();
    }
}
