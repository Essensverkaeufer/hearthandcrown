package com.hearthandcrown.building;

import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.api.task.TaskKind;
import com.hearthandcrown.api.task.WorkTask;
import com.hearthandcrown.building.net.PlaceBlueprintPayload;
import com.hearthandcrown.core.HearthAndCrownMod;
import com.hearthandcrown.core.village.VillageSavedData;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Optional;
import java.util.UUID;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class BlueprintGameTests {

    @GameTest(template = "test_floor")
    public static void placeBlueprintPayloadAndTaskQueue(GameTestHelper helper) {
        ResourceLocation bpId = ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, "blueprints/peasant_cottage");
        PlaceBlueprintPayload payload = new PlaceBlueprintPayload(bpId, new BlockPos(5, 64, 5), 2);
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        try {
            PlaceBlueprintPayload.CODEC.encode(buf, payload);
            PlaceBlueprintPayload decoded = PlaceBlueprintPayload.CODEC.decode(buf);
            helper.assertTrue(bpId.equals(decoded.blueprintId()), "blueprintId mismatch");
            helper.assertTrue(decoded.rotationSteps() == 2, "rotationSteps mismatch");
        } finally {
            buf.release();
        }

        UUID vid = VillageSavedData.get(helper.getLevel())
                .createVillage("Buildtown", helper.absolutePos(new BlockPos(2, 2, 2)), UUID.randomUUID())
                .villageId();
        BlueprintManager.BlueprintDefinition def = new BlueprintManager().getCatalog().getFirst();
        BlueprintWorkTaskSource source = new BlueprintWorkTaskSource();
        BlockPos origin = helper.absolutePos(new BlockPos(1, 2, 1));
        source.enqueueSite(helper.getLevel(), vid, def, origin, 1);

        Optional<WorkTask> task = source.claimNext(helper.getLevel(), vid, UUID.randomUUID(), ProfessionType.BUILDER, origin);
        helper.assertTrue(task.isPresent(), "Expected Builder task after enqueueSite");
        helper.assertTrue(task.get().kind() == TaskKind.BUILD_PLACE || task.get().kind() == TaskKind.BUILD_FETCH,
                "Expected BUILD_PLACE or BUILD_FETCH");
        helper.succeed();
    }
}
