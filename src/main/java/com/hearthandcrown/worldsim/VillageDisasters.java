package com.hearthandcrown.worldsim;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.event.DisasterEvent;
import com.hearthandcrown.api.model.DisasterType;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.api.model.VillageData;
import com.hearthandcrown.core.village.VillageSavedData;
import com.hearthandcrown.production.WorkshopStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.BaseFireBlock;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@EventBusSubscriber(modid = "hearthandcrown")
public final class VillageDisasters {
    private static final ResourceLocation ILLNESS = id("illness");
    private static final ResourceLocation REMEDY = id("herbal_remedy");
    private static final long DAY = 24_000;

    private VillageDisasters() {}

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        long now = level.getGameTime();
        if (now % 40 != 0) {
            return;
        }
        var rules = DisasterRules.get(level.getServer());
        var ledger = DisasterLedger.get(level);
        updateIllnesses(level, ledger, rules, now);
        DisasterInsurance.repairFires(level, ledger, now);
        if (ledger.fires.entrySet().removeIf(fire -> level.hasChunkAt(fire.getValue())
                && firstFire(level, fire.getValue(), fire.getValue()).isEmpty())) {
            ledger.setDirty();
        }
        if (!rules.enabled() || now % 200 != 0) {
            return;
        }
        var villages = VillageSavedData.get(level);
        for (var village : villages.allVillages()) {
            double radius = villages.getRadius(village.villageId());
            if (level.players().stream().noneMatch(player ->
                    player.distanceToSqr(village.centerPos().getCenter()) <= radius * radius)) {
                continue;
            }
            Long due = ledger.nextCheck.get(village.villageId());
            if (due == null || now >= due) {
                int span = Math.max(0, rules.maximumDays() - rules.minimumDays());
                ledger.nextCheck.put(village.villageId(), now + DAY * (rules.minimumDays()
                        + level.getRandom().nextInt(span + 1)));
                ledger.setDirty();
                if (due != null && level.getRandom().nextFloat() < rules.incidentChance()) {
                    if (level.getRandom().nextFloat() >= rules.fireChance() || !beginFire(level, ledger, village)) {
                        beginIllness(level, ledger, village, rules);
                    }
                }
            }
        }
    }

    static boolean beginFire(ServerLevel level, DisasterLedger ledger, VillageData village) {
        if (!level.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK)
                || ledger.fires.containsKey(village.villageId())) {
            return false;
        }
        var buildings = HearthServices.buildingsOrStub();
        List<RoomInstance> buildingsWithRoofs = new ArrayList<>();
        for (RoomType type : RoomType.values()) {
            if (!type.isOutdoor()) {
                buildings.getRooms(village.villageId(), type).stream().filter(RoomInstance::valid)
                        .forEach(buildingsWithRoofs::add);
            }
        }
        // Take a random starting room, then test each candidate at most once.
        if (!buildingsWithRoofs.isEmpty()) {
            Collections.rotate(buildingsWithRoofs, level.getRandom().nextInt(buildingsWithRoofs.size()));
        }
        for (var room : buildingsWithRoofs) {
            var roof = roofFirePosition(level, room);
            if (roof.isPresent()) {
                BlockPos at = roof.orElseThrow();
                if (level.setBlockAndUpdate(at, BaseFireBlock.getState(level, at))) {
                    ledger.fires.put(village.villageId(), at);
                    ledger.setDirty();
                    NeoForge.EVENT_BUS.post(new DisasterEvent(village.villageId(), DisasterType.FIRE, at));
                    DisasterInsurance.fundFire(level, village);
                    return true;
                }
            }
        }
        return false;
    }

    private static Optional<BlockPos> roofFirePosition(ServerLevel level, RoomInstance room) {
        var min = room.minCorner();
        var max = room.maxCorner();
        return BlockPos.betweenClosedStream(new BlockPos(min.getX(), max.getY() - 2, min.getZ()),
                        new BlockPos(max.getX(), max.getY() + 3, max.getZ()))
                .filter(pos -> level.hasChunkAt(pos) && level.getBlockState(pos).isFlammable(level, pos, Direction.UP)
                        && level.getBlockState(pos.above()).isAir()
                        && level.canSeeSky(pos.above()) && BaseFireBlock.canBePlacedAt(level, pos.above(), Direction.UP))
                .map(BlockPos::above)
                .findFirst();
    }

    static Optional<BlockPos> firstFire(ServerLevel level, BlockPos origin, BlockPos near) {
        return firePositions(level, origin).stream().min(Comparator.comparingDouble(near::distSqr));
    }

    static List<BlockPos> firePositions(ServerLevel level, BlockPos origin) {
        return BlockPos.betweenClosedStream(origin.offset(-6, -4, -6), origin.offset(6, 4, 6))
                .filter(pos -> level.hasChunkAt(pos) && level.getBlockState(pos).is(BlockTags.FIRE))
                .map(BlockPos::immutable).toList();
    }

    static boolean beginIllness(ServerLevel level, DisasterLedger ledger, VillageData village,
                                DisasterRules.Settings rules) {
        var citizens = HearthServices.villagerRegistryOrStub();
        List<LivingEntity> candidates = new ArrayList<>();
        for (var profile : citizens.getVillagers(village.villageId())) {
            UUID id = profile.getVillagerId();
            if (!citizens.isAway(id) && !ledger.sick.containsKey(id)
                    && citizens.findLoadedEntity(level, id).orElse(null) instanceof LivingEntity citizen
                    && citizen.isAlive()) {
                candidates.add(citizen);
            }
        }
        if (candidates.isEmpty()) {
            return false;
        }
        int index = level.getRandom().nextInt(candidates.size());
        int affected = Math.clamp((candidates.size() + 3) / 4, 1, 4);
        var epicenter = candidates.get(index).blockPosition();
        for (int i = 0; i < affected; i++) {
            var citizen = candidates.get((index + i) % candidates.size());
            long expires = level.getGameTime() + rules.illnessTicks();
            ledger.sick.put(citizen.getUUID(), new DisasterLedger.Illness(village.villageId(), expires));
            applyIllness(citizen, rules, rules.illnessTicks());
        }
        ledger.setDirty();
        NeoForge.EVENT_BUS.post(new DisasterEvent(village.villageId(), DisasterType.ILLNESS, epicenter));
        return true;
    }

    private static void updateIllnesses(ServerLevel level, DisasterLedger ledger, DisasterRules.Settings rules, long now) {
        var citizens = HearthServices.villagerRegistryOrStub();
        var iterator = ledger.sick.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            var citizen = citizens.findLoadedEntity(level, entry.getKey()).orElse(null);
            var outbreak = entry.getValue();
            boolean expired = now >= outbreak.expires();
            boolean treated = false;
            if (citizen instanceof LivingEntity living && citizen.isAlive()) {
                treated = !expired && applyRemedyFromApothecary(level, outbreak.village(), living.blockPosition());
                if (expired || treated) {
                    clearIllness(living);
                } else {
                    applyIllness(living, rules, outbreak.expires() - now);
                }
            }
            if (expired || treated) {
                citizens.clearHappinessModifier(entry.getKey(), ILLNESS);
                iterator.remove();
                ledger.setDirty();
            }
        }
    }

    private static void applyIllness(LivingEntity citizen, DisasterRules.Settings rules, long duration) {
        var citizens = HearthServices.villagerRegistryOrStub();
        // Refresh once when the entity enters this level. The transient speed
        // marker lets reloads restore the effect without stacking modifiers.
        var movement = citizen.getAttribute(Attributes.MOVEMENT_SPEED);
        if (movement != null && !movement.hasModifier(ILLNESS)) {
            citizens.setHappinessModifier(citizen.getUUID(), ILLNESS, -rules.illnessMood(), duration);
            movement.addTransientModifier(new AttributeModifier(ILLNESS, -rules.illnessSlow(),
                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    private static void clearIllness(LivingEntity citizen) {
        var movement = citizen.getAttribute(Attributes.MOVEMENT_SPEED);
        if (movement != null) {
            movement.removeModifier(ILLNESS);
        }
    }

    private static boolean applyRemedyFromApothecary(ServerLevel level, UUID village, BlockPos at) {
        if (!BuiltInRegistries.ITEM.containsKey(REMEDY)) {
            return false;
        }
        Item remedy = BuiltInRegistries.ITEM.get(REMEDY);
        for (var room : HearthServices.buildingsOrStub().getRooms(village, RoomType.APOTHECARY)) {
            if (!room.valid() || !inside(room, at)) {
                continue;
            }
            var ports = WorkshopStorage.ports(level, room).orElse(null);
            if (ports != null) {
                var output = ports.output();
                for (int slot = 0; slot < output.getContainerSize(); slot++) {
                    if (output.getItem(slot).is(remedy)) {
                        output.removeItem(slot, 1);
                        output.setChanged();
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean inside(RoomInstance room, BlockPos at) {
        var min = room.minCorner();
        var max = room.maxCorner();
        return at.getX() >= min.getX() && at.getX() <= max.getX()
                && at.getY() >= min.getY() && at.getY() <= max.getY()
                && at.getZ() >= min.getZ() && at.getZ() <= max.getZ();
    }

    @SubscribeEvent
    public static void remedy(PlayerInteractEvent.EntityInteract event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getLevel() instanceof ServerLevel level)
                || !(event.getTarget() instanceof LivingEntity citizen) || !BuiltInRegistries.ITEM.containsKey(REMEDY)
                || !event.getItemStack().is(BuiltInRegistries.ITEM.get(REMEDY))) {
            return;
        }
        if (cure(level, citizen.getUUID())) {
            if (!event.getEntity().getAbilities().instabuild) {
                event.getItemStack().shrink(1);
            }
            event.getEntity().displayClientMessage(Component.translatableWithFallback(
                    "message.hearthandcrown.remedy_applied", "Remedy applied."), true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
        }
    }

    /** Cures one villager (#99): used by the player remedy, the apothecary rounds and the API. */
    static boolean cure(ServerLevel level, UUID villager) {
        var ledger = DisasterLedger.get(level);
        if (ledger.sick.remove(villager) == null) {
            return false;
        }
        HearthServices.villagerRegistryOrStub().findLoadedEntity(level, villager)
                .filter(e -> e instanceof LivingEntity).map(e -> (LivingEntity) e)
                .ifPresent(VillageDisasters::clearIllness);
        HearthServices.villagerRegistryOrStub().clearHappinessModifier(villager, ILLNESS);
        ledger.setDirty();
        return true;
    }

    static boolean isRemedy(net.minecraft.world.item.ItemStack stack) {
        return BuiltInRegistries.ITEM.containsKey(REMEDY) && stack.is(BuiltInRegistries.ITEM.get(REMEDY));
    }

    private static ResourceLocation id(String key) {
        return ResourceLocation.fromNamespaceAndPath("hearthandcrown", key);
    }
}
