package com.hearthandcrown.client;

import com.hearthandcrown.core.HearthAndCrownMod;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class RtsBoxSelectGameTests {

    @GameTest(template = "test_floor")
    public static void boxSelectAndShiftToggleManageMultiSelection(GameTestHelper helper) {
        UUID v1 = UUID.randomUUID();
        UUID v2 = UUID.randomUUID();
        UUID v3 = UUID.randomUUID();
        try {
            RtsSelectionState.selectVillagers(List.of(v1, v2));
            helper.assertTrue(RtsSelectionState.getSelectedCount() == 2, "Box select should hold 2 villagers");
            helper.assertTrue(RtsSelectionState.isSelected(v1) && RtsSelectionState.isSelected(v2),
                    "Both v1 and v2 must be selected");

            // Shift-click toggles v3 on and v1 off
            RtsSelectionState.toggleVillager(v3);
            RtsSelectionState.toggleVillager(v1);
            helper.assertTrue(RtsSelectionState.getSelectedCount() == 2, "Count should remain 2 after add+remove");
            helper.assertFalse(RtsSelectionState.isSelected(v1), "v1 should be toggled off");
            helper.assertTrue(RtsSelectionState.isSelected(v3), "v3 should be toggled on");

            // Single select replaces group
            RtsSelectionState.selectVillager(v1);
            helper.assertTrue(RtsSelectionState.getSelectedCount() == 1 && RtsSelectionState.isSelected(v1),
                    "Single select should replace multi-selection");
        } finally {
            RtsSelectionState.clear();
        }
        helper.succeed();
    }
}
