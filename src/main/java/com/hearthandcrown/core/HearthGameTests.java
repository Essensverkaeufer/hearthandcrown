package com.hearthandcrown.core;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.api.model.VillageData;
import com.hearthandcrown.building.RoomScanner;
import com.hearthandcrown.building.RoomSignBlockEntity;
import com.hearthandcrown.core.village.VillageSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class HearthGameTests {

    @GameTest(template = "empty", templateNamespace = "minecraft")
    public static void registriesAndItemsPresent(GameTestHelper helper) {
        helper.assertTrue(HearthAndCrownMod.TOWN_CHARTER.get() != null, "town_charter missing");
        helper.assertTrue(HearthAndCrownMod.TOWN_HALL_LECTERN.get() != null, "town_hall_lectern missing");
        helper.assertTrue(HearthAndCrownMod.ROOM_SIGNS.size() == RoomType.values().length, "room_signs count mismatch");
        helper.assertTrue(
                net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(
                        ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, "town_villager_spawn_egg")),
                "town_villager_spawn_egg missing");
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "minecraft")
    public static void charterAndOutdoorRoomValidation(GameTestHelper helper) {
        BlockPos center = helper.absolutePos(new BlockPos(2, 2, 2));
        UUID founder = UUID.randomUUID();
        VillageSavedData data = VillageSavedData.get(helper.getLevel());
        VillageData village = data.createVillage("Testburg", center, founder);

        helper.assertTrue(
                HearthServices.villagesOrStub().getVillage(helper.getLevel(), village.villageId()).isPresent(),
                "Village not found via IVillageService");

        BlockPos signRel = new BlockPos(2, 2, 2);
        helper.setBlock(signRel, HearthAndCrownMod.ROOM_SIGNS.get(RoomType.GUARD_POST).get().defaultBlockState());
        helper.setBlock(new BlockPos(3, 2, 2), Blocks.LANTERN.defaultBlockState());

        if (helper.getBlockEntity(signRel) instanceof RoomSignBlockEntity signBe) {
            RoomScanner.ScanResult result = signBe.validateRoom(helper.getLevel(), village.villageId());
            helper.assertTrue(result.isValid(), "Guard post should validate with lantern: " + result.missingRequirements());
        } else {
            helper.fail("RoomSignBlockEntity missing");
        }
        helper.succeed();
    }
}
