package com.hearthandcrown.core;

import com.hearthandcrown.building.BuildingSavedData;
import com.hearthandcrown.core.village.VillageSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class SavedDataVersioningGameTests {

    @GameTest(template = "test_floor")
    public static void loadingVersionZeroTagUpgradesToCurrentVersion(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();

        // Build a legacy v0 VillageSavedData tag (no DataVersion, no Radius)
        CompoundTag legacyVillageTag = new CompoundTag();
        ListTag villagesList = new ListTag();
        CompoundTag vt = new CompoundTag();
        UUID vid = UUID.randomUUID();
        vt.putUUID("Id", vid);
        vt.putString("Name", "Legacyville");
        vt.put("Center", NbtUtils.writeBlockPos(new BlockPos(10, 64, 10)));
        vt.putInt("Treasury", 25);
        vt.putInt("Prestige", 3);
        villagesList.add(vt);
        legacyVillageTag.put("Villages", villagesList);

        helper.assertTrue(SavedDataMigration.readVersion(legacyVillageTag) == 0,
                "Legacy tag without DataVersion must report version 0");

        VillageSavedData loadedVillage = VillageSavedData.fromNbt(legacyVillageTag, registries);
        helper.assertTrue(SavedDataMigration.readVersion(legacyVillageTag) == VillageSavedData.DATA_VERSION,
                "VillageSavedData load should upgrade version-0 tag to current DataVersion");
        helper.assertTrue(loadedVillage.getRadius(vid) == VillageSavedData.DEFAULT_RADIUS,
                "Migration v0->v1 should populate default radius");
        CompoundTag reSavedVillage = loadedVillage.save(new CompoundTag(), registries);
        helper.assertTrue(SavedDataMigration.readVersion(reSavedVillage) == VillageSavedData.DATA_VERSION,
                "Re-saved VillageSavedData must include DataVersion");

        // Legacy v0 BuildingSavedData tag
        CompoundTag legacyBuildingTag = new CompoundTag();
        BuildingSavedData loadedBuilding = BuildingSavedData.fromNbt(legacyBuildingTag, registries);
        helper.assertTrue(SavedDataMigration.readVersion(legacyBuildingTag) == 1,
                "BuildingSavedData load should upgrade version-0 tag to DataVersion 1");
        CompoundTag reSavedBuilding = loadedBuilding.save(new CompoundTag(), registries);
        helper.assertTrue(SavedDataMigration.readVersion(reSavedBuilding) == 1,
                "Re-saved BuildingSavedData must include DataVersion 1");

        helper.succeed();
    }
}
