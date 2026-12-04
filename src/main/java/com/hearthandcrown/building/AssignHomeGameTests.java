package com.hearthandcrown.building;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.api.model.VillageData;
import com.hearthandcrown.building.net.AssignVillagerHomePayload;
import com.hearthandcrown.building.net.BlueprintNetwork;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.core.village.VillageSavedData;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Optional;
import java.util.UUID;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class AssignHomeGameTests {

    @GameTest(template = "test_floor")
    public static void assignHomeByRightClickValidatesMemberAndCapacity(GameTestHelper helper) {
        BlockPos origin = helper.absolutePos(new BlockPos(2, 1, 2));
        ServerPlayer member = helper.makeMockServerPlayerInLevel();
        ServerPlayer outsider = helper.makeMockServerPlayerInLevel();
        UUID villager1 = UUID.randomUUID();
        UUID villager2 = UUID.randomUUID();
        UUID villageId = VillageSavedData.get(helper.getLevel())
                .createVillage("Teststead", origin, member.getUUID()).villageId();
        UUID roomId = UUID.randomUUID();

        try {
            if (HearthServices.buildingsOrStub() instanceof BuildingRegistryImpl reg) {
                reg.registerOrUpdate(new RoomInstance(
                        roomId, villageId, RoomType.HOUSE_TIER_1, origin,
                        origin.offset(-1, 0, -1), origin.offset(1, 2, 1), 10, 1, true));
            }

            // Outsider is rejected
            Optional<BlockPos> denied = BlueprintNetwork.assignVillagerHome(outsider, villager1, origin);
            helper.assertTrue(denied.isEmpty(), "Non-member must not assign beds");

            // Member assigns villager1 -> succeeds
            Optional<BlockPos> assigned = BlueprintNetwork.assignVillagerHome(member, villager1, origin.offset(1, 0, 0));
            helper.assertTrue(assigned.isPresent(), "Member should assign bed in valid HOUSE");
            helper.assertTrue(
                    HearthServices.buildingsOrStub().getHome(villager1).map(RoomInstance::roomId).filter(roomId::equals).isPresent(),
                    "Villager1 home should be set to the clicked house");

            // Capacity is 1, so villager2 is rejected
            Optional<BlockPos> full = BlueprintNetwork.assignVillagerHome(member, villager2, origin);
            helper.assertTrue(full.isEmpty(), "Full house must reject second villager");

            // Codec round-trip
            AssignVillagerHomePayload payload = new AssignVillagerHomePayload(villager1, origin);
            RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(
                    Unpooled.buffer(), helper.getLevel().registryAccess());
            try {
                AssignVillagerHomePayload.CODEC.encode(buf, payload);
                AssignVillagerHomePayload decoded = AssignVillagerHomePayload.CODEC.decode(buf);
                helper.assertTrue(villager1.equals(decoded.villagerId()), "villagerId mismatch");
                helper.assertTrue(origin.equals(decoded.targetPos()), "targetPos mismatch");
            } finally {
                buf.release();
            }
        } finally {
            HearthServices.buildingsOrStub().releaseClaims(villager1);
            HearthServices.buildingsOrStub().releaseClaims(villager2);
            if (HearthServices.buildingsOrStub() instanceof BuildingRegistryImpl reg) {
                reg.remove(villageId, roomId);
            }
            helper.getLevel().getServer().getPlayerList().remove(member);
            helper.getLevel().getServer().getPlayerList().remove(outsider);
        }
        helper.succeed();
    }
}
