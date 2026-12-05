package com.hearthandcrown.core.debug;

import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.IVillagerProfile;
import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.api.model.VillageData;
import com.hearthandcrown.building.BlueprintManager;
import com.hearthandcrown.building.BlueprintStructureLoader;
import com.hearthandcrown.building.RoomSignBlock;
import com.hearthandcrown.building.RoomSignBlockEntity;
import com.hearthandcrown.core.item.TownCharterItem;
import com.hearthandcrown.core.village.VillageSavedData;
import com.hearthandcrown.production.Storage;
import com.hearthandcrown.production.WorkshopStorage;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Playtest helpers (#226): {@code /hcdebug demovillage}, {@code /hcdebug time <phase>}, {@code /hcdebug needs}.
 * Operators only.
 */
@EventBusSubscriber(modid = "hearthandcrown")
public final class DemoVillage {

    /** Blueprints of the demo village, by catalog id path. */
    static final List<String> LAYOUT = List.of("peasant_cottage", "peasant_cottage", "farm_plot", "stone_bakery",
            "village_warehouse", "market_square");
    static final List<ProfessionType> WORKERS = List.of(ProfessionType.FARMER, ProfessionType.BAKER,
            ProfessionType.MERCHANT, ProfessionType.HAULER, ProfessionType.GUARD);
    private static final Map<String, Long> PHASES = Map.of("morning", 0L, "noon", 6_000L, "evening", 12_000L, "night", 18_000L);

    private DemoVillage() {
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("hcdebug").requires(src -> src.hasPermission(2))
                .then(Commands.literal("demovillage").executes(DemoVillage::demo))
                .then(Commands.literal("time").then(Commands.argument("phase", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(PHASES.keySet(), b))
                        .executes(DemoVillage::time)))
                .then(Commands.literal("needs").executes(DemoVillage::needs)));
    }

    private static int demo(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        Result r = build(ctx.getSource().getLevel(), player.blockPosition(), player);
        ctx.getSource().sendSuccess(() -> Component.literal("Demo village " + r.village().name() + ": "
                + r.validRooms() + "/" + r.rooms() + " rooms valid, " + r.villagers() + " villagers."), true);
        return r.validRooms();
    }

    public record Result(VillageData village, int rooms, int validRooms, int villagers) {
    }

    /** Builds the whole demo village around {@code center}. Public for tests. */
    public static Result build(ServerLevel level, BlockPos center, ServerPlayer founder) {
        VillageSavedData villages = VillageSavedData.get(level);
        VillageData village = TownCharterItem.foundVillage(villages, level, center, founder);
        UUID vid = village.villageId();
        List<BlueprintManager.BlueprintDefinition> catalog = new BlueprintManager().getCatalog();
        int rooms = 0;
        int valid = 0;
        int slot = 0;
        for (String name : LAYOUT) {
            var def = catalog.stream().filter(d -> d.id().getPath().endsWith(name)).findFirst().orElse(null);
            if (def == null) continue;
            BlockPos origin = slotOrigin(level, center, slot++);
            rooms++;
            if (place(level, def, origin, vid)) valid++;
        }
        stock(level, vid);
        var registry = HearthServices.villagerRegistryOrStub();
        for (ProfessionType job : WORKERS) {
            registry.spawnVillager(level, vid, center, job);
        }
        int people = registry.getVillagers(vid).size();
        return new Result(village, rooms, valid, people);
    }

    /** Six plots on a ring around the centre, 18 blocks apart, on the surface. */
    static BlockPos slotOrigin(ServerLevel level, BlockPos center, int slot) {
        int[][] offsets = {{-24, -24}, {2, -24}, {-24, 2}, {2, 2}, {-24, 28}, {2, 28}};
        int[] o = offsets[slot % offsets.length];
        BlockPos column = center.offset(o[0], 0, o[1]);
        return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
    }

    /** Levels the plot, places the blueprint and validates its room sign. */
    static boolean place(ServerLevel level, BlueprintManager.BlueprintDefinition def, BlockPos origin, UUID village) {
        var placements = BlueprintStructureLoader.resolvePlacements(level, def, origin);
        if (placements.isEmpty()) return false;
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        int maxY = origin.getY();
        for (var p : placements) {
            minX = Math.min(minX, p.worldPos().getX());
            maxX = Math.max(maxX, p.worldPos().getX());
            minZ = Math.min(minZ, p.worldPos().getZ());
            maxZ = Math.max(maxZ, p.worldPos().getZ());
            maxY = Math.max(maxY, p.worldPos().getY());
        }
        // Flat ground one block around the footprint, air above it.
        for (int x = minX - 1; x <= maxX + 1; x++) {
            for (int z = minZ - 1; z <= maxZ + 1; z++) {
                level.setBlock(new BlockPos(x, origin.getY() - 1, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                for (int y = origin.getY(); y <= maxY + 2; y++) {
                    level.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        BlockPos sign = null;
        for (var p : placements) {
            level.setBlock(p.worldPos(), p.state(), 2);
            if (p.state().getBlock() instanceof RoomSignBlock) sign = p.worldPos();
        }
        return sign != null && level.getBlockEntity(sign) instanceof RoomSignBlockEntity be
                && be.validateRoom(level, village).isValid();
    }

    /** Some food and materials so needs, haulers and the market have something to work with. */
    static void stock(ServerLevel level, UUID village) {
        var buildings = HearthServices.buildingsOrStub();
        List<Storage> stores = new ArrayList<>();
        for (RoomType t : List.of(RoomType.WAREHOUSE, RoomType.MARKET)) {
            for (var room : buildings.getRooms(village, t)) stores.addAll(WorkshopStorage.chests(level, room));
        }
        List<ItemStack> goods = List.of(new ItemStack(Items.BREAD, 48), new ItemStack(Items.WHEAT, 64),
                new ItemStack(Items.CARROT, 32), new ItemStack(Items.OAK_LOG, 32), new ItemStack(Items.COBBLESTONE, 64));
        int g = 0;
        for (Storage s : stores) {
            for (int i = 0; i < s.getContainerSize() && g < goods.size(); i++) {
                if (s.getItem(i).isEmpty()) s.setItem(i, goods.get(g++).copy());
            }
            s.setChanged();
        }
    }

    private static int time(CommandContext<CommandSourceStack> ctx) {
        String phase = StringArgumentType.getString(ctx, "phase").toLowerCase(Locale.ROOT);
        Long offset = PHASES.get(phase);
        if (offset == null) {
            ctx.getSource().sendFailure(Component.literal("Use morning, noon, evening or night."));
            return 0;
        }
        ServerLevel level = ctx.getSource().getLevel();
        long day = level.getDayTime() / 24_000L;
        level.setDayTime(day * 24_000L + offset);
        ctx.getSource().sendSuccess(() -> Component.literal("Time set to " + phase + "."), true);
        return 1;
    }

    private static int needs(CommandContext<CommandSourceStack> ctx) {
        ServerLevel level = ctx.getSource().getLevel();
        BlockPos at = BlockPos.containing(ctx.getSource().getPosition());
        var village = HearthServices.villagesOrStub().getNearestVillage(level, at, 256).orElse(null);
        if (village == null) {
            ctx.getSource().sendFailure(Component.literal("No village nearby."));
            return 0;
        }
        int unmet = 0;
        for (IVillagerProfile p : HearthServices.villagerRegistryOrStub().getVillagers(village.villageId())) {
            String needs = p.getUnmetNeeds().isEmpty() ? "all needs met"
                    : String.join(", ", p.getUnmetNeeds().stream().map(n -> n.needId()).toList());
            if (!p.getUnmetNeeds().isEmpty()) unmet++;
            ctx.getSource().sendSuccess(() -> Component.literal(p.getFullName() + " (" + p.getProfession()
                    .name().toLowerCase(Locale.ROOT) + ", mood " + Math.round(p.getHappiness()) + "): " + needs), false);
        }
        int total = unmet;
        ctx.getSource().sendSuccess(() -> Component.literal(total + " villagers with unmet needs."), false);
        return total;
    }
}
