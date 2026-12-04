package com.hearthandcrown.villager.net;

import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.villager.Thought;
import com.hearthandcrown.villager.TownVillager;
import com.hearthandcrown.villager.VillagerModule;
import com.hearthandcrown.villager.bond.FavorQuest;
import com.hearthandcrown.villager.bond.GiftTaste;
import com.hearthandcrown.villager.bond.PlayerBond;
import com.hearthandcrown.villager.bond.PlayerOrder;
import com.hearthandcrown.villager.profile.VillagerProfile;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.UUID;

/** Registers and handles the dialogue payloads (#23). */
public final class DialogueNetwork {

    private static final net.minecraft.resources.ResourceLocation REMEDY =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("hearthandcrown", "herbal_remedy");

    static boolean isRemedy(net.minecraft.world.item.ItemStack stack) {
        var items = net.minecraft.core.registries.BuiltInRegistries.ITEM;
        return items.containsKey(REMEDY) && stack.is(items.get(REMEDY));
    }

    /** Players must stay this close (squared) for their button presses to count. */
    private static final double REACH_SQR = 8 * 8;

    private DialogueNetwork() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(DialogueSnapshot.TYPE, DialogueSnapshot.CODEC,
                (payload, ctx) -> com.hearthandcrown.villager.client.DialogueClient.show(payload));
        registrar.playToServer(DialogueAction.TYPE, DialogueAction.CODEC, DialogueNetwork::onAction);
    }

    /** Right-click: start talking and open the screen with a greeting. */
    public static void open(ServerPlayer player, TownVillager villager) {
        villager.profile().ifPresent(p -> {
            villager.startTalking(player);
            villager.playSound(SoundEvents.VILLAGER_AMBIENT, 1f, villager.getVoicePitch());
            if (player.connection.hasChannel(DialogueSnapshot.TYPE)) player.connection.send(snapshot(villager, p, player, PlayerBond.greeting(p, player.getUUID(), villager.getRandom())));
        });
    }

    private static void onAction(DialogueAction action, IPayloadContext ctx) {
        if (!(ctx.player() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)) return;
        if (!(level.getEntity(action.entityId()) instanceof TownVillager villager) || !villager.isAlive()
                || villager.isBaby() || player.distanceToSqr(villager) > REACH_SQR) {
            return;
        }
        VillagerProfile p = villager.profile().orElse(null);
        if (p == null) return;
        villager.startTalking(player);
        if (action.kind() == DialogueAction.Kind.TRADE) {
            // The trading screen replaces the dialogue; only answer if the market had nothing.
            if (villager.openMarket(player)) return;
            if (player.connection.hasChannel(DialogueSnapshot.TYPE)) {
                player.connection.send(snapshot(villager, p, player,
                        Component.translatable("dialogue.hearthandcrown.trade.closed")));
            }
            return;
        }
        PlayerBond.Reply reply = apply(level, villager, p, player, action);
        if (reply.changed()) villager.playSound(SoundEvents.VILLAGER_YES, 1f, villager.getVoicePitch());
        else villager.playSound(SoundEvents.VILLAGER_NO, 1f, villager.getVoicePitch());
        if (player.connection.hasChannel(DialogueSnapshot.TYPE)) player.connection.send(snapshot(villager, p, player, reply.line()));
    }

    static PlayerBond.Reply apply(ServerLevel level, TownVillager villager, VillagerProfile p, ServerPlayer player,
                                  DialogueAction action) {
        return switch (action.kind()) {
            case CHAT -> {
                PlayerBond.Reply r = PlayerBond.chat(level, p, player, villager.getRandom());
                if (r.changed()) villager.showThought(Thought.SOCIAL, 60);
                yield r;
            }
            case GIFT -> {
                var stack = player.getItemInHand(InteractionHand.MAIN_HAND);
                if (stack.is(VillagerModule.PROMISE_RING.get())) {
                    PlayerBond.Reply r = PlayerBond.propose(level, p, player, stack);
                    if (r.changed()) villager.showThought(Thought.HAPPY, 200);
                    yield r;
                }
                var worldSim = com.hearthandcrown.api.HearthServices.worldSimOrStub();
                if (isRemedy(stack) && worldSim.isSick(p.getVillagerId()) && worldSim.cure(level, p.getVillagerId())) {
                    if (!player.getAbilities().instabuild) stack.shrink(1);
                    PlayerBond.addBond(p, player.getUUID(), 5);
                    villager.showThought(Thought.HAPPY, 100);
                    yield new PlayerBond.Reply(Component.translatable("dialogue.hearthandcrown.gift.remedy"), true);
                }
                GiftTaste.Reaction reaction = GiftTaste.react(p.getTraits(), stack);
                PlayerBond.Reply r = PlayerBond.gift(level, p, player, stack);
                if (r.changed() && reaction == GiftTaste.Reaction.LOVED) villager.showThought(Thought.HAPPY, 100);
                yield r;
            }
            case FOLLOW -> PlayerBond.order(level, p, player, PlayerOrder.FOLLOW, villager.blockPosition());
            case GUARD -> PlayerBond.order(level, p, player, PlayerOrder.GUARD, villager.blockPosition());
            case RELEASE -> PlayerBond.order(level, p, player, PlayerOrder.NONE, villager.blockPosition());
            case ASSIGN -> {
                ProfessionType[] jobs = ProfessionType.values();
                if (action.arg() < 0 || action.arg() >= jobs.length) yield new PlayerBond.Reply(Component.empty(), false);
                yield PlayerBond.assign(level, p, player, jobs[action.arg()]);
            }
            case TURN_IN -> PlayerBond.turnIn(level, p, player);
            case TRADE -> new PlayerBond.Reply(Component.empty(), false); // handled in onAction
            case MOVE_IN -> com.hearthandcrown.villager.bond.HomeAssignment.moveIn(level, p, player);
            case EQUIP -> com.hearthandcrown.villager.bond.Customization.equip(level, villager, p, player,
                    player.getItemInHand(InteractionHand.MAIN_HAND));
            case APOLOGY -> {
                PlayerBond.Reply r = PlayerBond.deliverApology(level, p, player);
                if (r != null) villager.showThought(Thought.HAPPY, 100);
                yield r != null ? r : new PlayerBond.Reply(Component.translatable("dialogue.hearthandcrown.quest.none"), false);
            }
        };
    }

    static DialogueSnapshot snapshot(TownVillager villager, VillagerProfile p, ServerPlayer player, Component line) {
        ServerLevel level = (ServerLevel) villager.level();
        UUID id = player.getUUID();
        var entry = p.getBondEntry(id);
        long today = PlayerBond.day(level);

        DialogueSnapshot.QuestState state = DialogueSnapshot.QuestState.NONE;
        Component questText = Component.empty();
        FavorQuest q = PlayerBond.activeQuest(level, p);
        VillagerProfile requester;
        if (q != null && q.player().equals(id)) {
            state = q.kind() == FavorQuest.Kind.FETCH ? DialogueSnapshot.QuestState.FETCH : DialogueSnapshot.QuestState.RECONCILE;
            questText = Component.translatable("dialogue.hearthandcrown.quest.text." + q.kind().name().toLowerCase(java.util.Locale.ROOT),
                    PlayerBond.questArgs(q));
        } else if ((requester = PlayerBond.apologyFrom(level, p, id)) != null) {
            state = DialogueSnapshot.QuestState.DELIVER;
            questText = Component.translatable("dialogue.hearthandcrown.quest.text.deliver", requester.getFullName());
        }
        VillagerModule.REGISTRY.markDirty();
        return new DialogueSnapshot(villager.getId(), p.getFullName(), p.getProfession().ordinal(), p.getTier().ordinal(),
                Math.round(p.getHappiness()), entry.bond(), PlayerBond.Tier.of(entry.bond()).key(), line,
                p.getOrderPlayer() != null && !p.getOrderPlayer().equals(id) ? -1 : p.getOrder().ordinal(),
                PlayerBond.canCommand(level, p, id), PlayerBond.isMember(level, p, id),
                p.getProfession() == ProfessionType.MERCHANT && p.getVillageId() != null,
                com.hearthandcrown.villager.bond.HomeAssignment.canMoveIn(level, p, player),
                entry.lastChatDay() == today, entry.lastGiftDay() == today, state, questText);
    }
}
