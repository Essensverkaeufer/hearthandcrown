package com.hearthandcrown.core;

import com.hearthandcrown.core.net.LecternActionPayload;
import com.hearthandcrown.core.net.LecternSnapshotPayload;
import com.hearthandcrown.core.village.VillageSavedData;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

@GameTestHolder(HearthAndCrownMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class LecternGameTests {

    @GameTest(template = "empty", templateNamespace = "minecraft")
    public static void lecternPayloadsSurviveNetwork(GameTestHelper helper) {
        UUID vid = UUID.randomUUID();
        UUID owner = UUID.randomUUID();
        UUID member = UUID.randomUUID();

        LecternSnapshotPayload snap = new LecternSnapshotPayload(
                vid, new BlockPos(10, 64, 10), "Oakvale", 55, true, true, "Bob",
                List.of(
                        new LecternSnapshotPayload.MemberInfo(owner, "Alice", true),
                        new LecternSnapshotPayload.MemberInfo(member, "Charlie", false)
                )
        );
        LecternActionPayload act = new LecternActionPayload(
                vid, new BlockPos(10, 64, 10), LecternActionPayload.ActionKind.RENAME, "New Oakvale", member);

        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(
                Unpooled.buffer(), helper.getLevel().registryAccess());
        try {
            LecternSnapshotPayload.CODEC.encode(buf, snap);
            LecternSnapshotPayload decSnap = LecternSnapshotPayload.CODEC.decode(buf);
            helper.assertTrue("Oakvale".equals(decSnap.villageName()), "snap name mismatch");
            helper.assertTrue(decSnap.treasuryEmeralds() == 55, "snap treasury mismatch");
            helper.assertTrue(decSnap.members().size() == 2, "snap members mismatch");

            LecternActionPayload.CODEC.encode(buf, act);
            LecternActionPayload decAct = LecternActionPayload.CODEC.decode(buf);
            helper.assertTrue(decAct.kind() == LecternActionPayload.ActionKind.RENAME, "act kind mismatch");
            helper.assertTrue("New Oakvale".equals(decAct.textArg()), "act text mismatch");
        } finally {
            buf.release();
        }
        helper.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "minecraft")
    public static void villageOwnerRenameWithdrawAndKick(GameTestHelper helper) {
        UUID owner = UUID.randomUUID();
        UUID guest = UUID.randomUUID();
        VillageSavedData data = VillageSavedData.get(helper.getLevel());
        UUID vid = data.createVillage("Oldtown", BlockPos.ZERO, owner).villageId();
        data.addMember(vid, guest);
        data.depositEmeralds(vid, 20);

        helper.assertTrue(data.isOwner(vid, owner), "owner check failed");
        helper.assertTrue(!data.isOwner(vid, guest), "guest should not be owner");
        helper.assertTrue(data.renameVillage(vid, "Newtown"), "rename failed");
        helper.assertTrue(data.withdrawEmeralds(vid, 16) == 16, "withdraw failed");
        helper.assertTrue(!data.removeMember(vid, owner), "should not kick owner");
        helper.assertTrue(data.removeMember(vid, guest), "should kick guest");
        helper.succeed();
    }
}
