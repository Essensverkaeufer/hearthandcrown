package com.hearthandcrown.economy;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.hearthandcrown.api.HearthServices;
import com.hearthandcrown.api.model.RoomInstance;
import com.hearthandcrown.api.model.RoomType;
import com.hearthandcrown.worldsim.VillageSeasons;
import com.hearthandcrown.worldsim.VillageSeasons.Season;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.conditions.ConditionalOps;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import java.util.WeakHashMap;

/** Shift-use an empty hand on a barrel in a validated market to open its trade window. */
@EventBusSubscriber(modid = "hearthandcrown")
public final class MarketStalls extends SimpleJsonResourceReloadListener {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String STOCK_KEY = "hearthandcrown:stall_stock";
    private static final Map<RecipeManager, MarketStalls> CATALOGS =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<BarrelBlockEntity, Stall> OPEN = new IdentityHashMap<>();
    private static final Codec<java.util.Optional<Trade>> CONDITIONAL_TRADE =
            ConditionalOps.createConditionalCodec(Trade.CODEC);
    private final DynamicOps<JsonElement> ops;
    private volatile Map<ResourceLocation, Trade> trades = Map.of();

    private MarketStalls(DynamicOps<JsonElement> ops) {
        super(new Gson(), "market_trades");
        this.ops = ops;
    }

    @SubscribeEvent
    public static void register(AddReloadListenerEvent event) {
        var catalog = new MarketStalls(new ConditionalOps<>(
                event.getRegistryAccess().createSerializationContext(JsonOps.INSTANCE), event.getConditionContext()));
        CATALOGS.put(event.getServerResources().getRecipeManager(), catalog);
        event.addListener(catalog);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> resources, ResourceManager manager,
                         ProfilerFiller profiler) {
        Map<ResourceLocation, Trade> loaded = new TreeMap<>();
        resources.forEach((id, json) -> CONDITIONAL_TRADE.parse(ops, json)
                .ifError(error -> LOGGER.error("Invalid market trade {}: {}", id, error.message()))
                .result().flatMap(java.util.function.Function.identity()).ifPresent(trade -> loaded.put(id, trade)));
        trades = Collections.unmodifiableMap(loaded);
        LOGGER.info("Loaded {} market trades", trades.size());
    }

    /** Trade availability is shared by market stalls and merchant villagers. */
    static Map<ResourceLocation, Trade> trades(ServerLevel level) {
        return trades(level, VillageSeasons.current(level));
    }

    static Map<ResourceLocation, Trade> trades(ServerLevel level, Season season) {
        var catalog = CATALOGS.get(level.getServer().getRecipeManager());
        if (catalog == null) {
            return Map.of();
        }
        var available = new TreeMap<ResourceLocation, Trade>();
        catalog.trades.forEach((id, trade) -> {
            if (trade.season().isEmpty() || trade.season().get() == season) {
                available.put(id, trade);
            }
        });
        return Collections.unmodifiableMap(available);
    }

    static boolean hasTrade(ServerLevel level, ResourceLocation id) {
        var catalog = CATALOGS.get(level.getServer().getRecipeManager());
        return catalog != null && catalog.trades.containsKey(id);
    }

    @SubscribeEvent
    public static void openMarket(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getHand() != InteractionHand.MAIN_HAND
                || !player.isShiftKeyDown() || !event.getItemStack().isEmpty() || player.isSpectator()
                || !(event.getLevel() instanceof ServerLevel level)
                || !(level.getBlockEntity(event.getPos()) instanceof BarrelBlockEntity barrel)) {
            return;
        }
        var village = HearthServices.villagesOrStub().getNearestVillage(level, event.getPos(), 256);
        if (village.isEmpty() || !isMarket(village.orElseThrow().villageId(), event.getPos())) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        Season season = VillageSeasons.current(level);
        var trades = trades(level, season);
        if (trades.isEmpty()) {
            player.displayClientMessage(Component.translatableWithFallback("message.hearthandcrown.market.empty",
                    "This stall has no trades."), true);
            return;
        }

        Stall existing = OPEN.get(barrel);
        if (existing != null && existing.getTradingPlayer() != null) {
            player.displayClientMessage(Component.translatableWithFallback("message.hearthandcrown.market.busy",
                    "Someone is already trading at this stall."), true);
            return;
        }
        if (existing != null) {
            existing.close();
        }
        var stall = new Stall(level, village.orElseThrow().villageId(), barrel, player, season, trades);
        OPEN.put(barrel, stall);
        stall.openTradingScreen(player, Component.translatableWithFallback("menu.hearthandcrown.market_stall",
                "Market Stall"), 1);
    }

    @SubscribeEvent
    public static void closeInvalid(ServerTickEvent.Post event) {
        if (!OPEN.isEmpty()) {
            for (Stall stall : new ArrayList<>(OPEN.values())) {
                if (stall.getTradingPlayer() == null) {
                    stall.close();
                }
            }
        }
    }

    @SubscribeEvent
    public static void reset(ServerStoppedEvent event) {
        OPEN.clear();
    }

    static boolean isMarket(UUID village, BlockPos pos) {
        return HearthServices.buildingsOrStub().getRooms(village, RoomType.MARKET).stream()
                .anyMatch(room -> room.valid() && contains(room, pos));
    }

    private static boolean contains(RoomInstance room, BlockPos pos) {
        var min = room.minCorner();
        var max = room.maxCorner();
        return pos.getX() >= min.getX() && pos.getX() <= max.getX()
                && pos.getY() >= min.getY() && pos.getY() <= max.getY()
                && pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ();
    }

    record Trade(ItemCost payment, ItemStack result, int dailyStock, Optional<Season> season) {
        private static final Codec<Season> SEASON_CODEC = Codec.STRING.comapFlatMap(name -> {
            try {
                return DataResult.success(Season.valueOf(name.toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException exception) {
                return DataResult.error(() -> "Unknown market season: " + name);
            }
        }, season -> season.name().toLowerCase(Locale.ROOT));

        private static final Codec<Trade> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ItemCost.CODEC.fieldOf("payment").forGetter(Trade::payment),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(Trade::result),
                Codec.intRange(1, 64).fieldOf("daily_stock").forGetter(Trade::dailyStock),
                SEASON_CODEC.optionalFieldOf("season").forGetter(Trade::season)
        ).apply(instance, Trade::new));
    }

    private static final class Stall implements Merchant {
        private final ServerLevel level;
        private final UUID village;
        private final BarrelBlockEntity barrel;
        private final BlockPos pos;
        private final RecipeManager recipes;
        private final long day;
        private final Season season;
        private final MerchantOffers offers = new MerchantOffers();
        private final Map<MerchantOffer, String> stockIds = new HashMap<>();
        private Player trader;

        Stall(ServerLevel level, UUID village, BarrelBlockEntity barrel, ServerPlayer player, Season season,
              Map<ResourceLocation, Trade> trades) {
            this.level = level;
            this.village = village;
            this.barrel = barrel;
            this.pos = barrel.getBlockPos();
            this.recipes = level.getServer().getRecipeManager();
            this.day = MarketPriceMemory.day(level);
            this.season = season;
            this.trader = player;
            var uses = dailyStock();
            var prices = MarketPriceMemory.get(level);
            trades.forEach((id, trade) -> {
                int used = Math.clamp(uses.getInt(id.toString()), 0, trade.dailyStock());
                var offer = prices.quote(village, day, trade, used, trade.dailyStock(), 0);
                offers.add(offer);
                stockIds.put(offer, id.toString());
            });
        }

        private CompoundTag dailyStock() {
            CompoundTag stock = barrel.getPersistentData().getCompound(STOCK_KEY);
            if (!stock.contains("day", Tag.TAG_LONG) || stock.getLong("day") < day) {
                stock = new CompoundTag();
                stock.putLong("day", day);
            }
            return stock;
        }

        private void close() {
            if (trader instanceof ServerPlayer player) {
                player.closeContainer();
            }
            OPEN.remove(barrel, this);
        }

        @Override public Player getTradingPlayer() {
            return trader != null && trader.isAlive() && trader.level() == level
                    && trader.distanceToSqr(pos.getCenter()) <= 64 && MarketPriceMemory.day(level) == day
                    && VillageSeasons.current(level) == season && level.getServer().getRecipeManager() == recipes && level.hasChunkAt(pos)
                    && level.getBlockEntity(pos) == barrel && isMarket(village, pos) ? trader : null;
        }

        @Override public void setTradingPlayer(Player player) {
            trader = player;
            if (player == null) {
                OPEN.remove(barrel, this);
            }
        }

        @Override public MerchantOffers getOffers() { return offers; }
        @Override public void overrideOffers(MerchantOffers ignored) {}
        @Override public void notifyTradeUpdated(ItemStack stack) {}
        @Override public int getVillagerXp() { return 0; }
        @Override public void overrideXp(int ignored) {}
        @Override public boolean showProgressBar() { return false; }
        @Override public SoundEvent getNotifyTradeSound() { return SoundEvents.VILLAGER_YES; }
        @Override public boolean isClientSide() { return false; }

        @Override
        public void notifyTrade(MerchantOffer offer) {
            String id = stockIds.get(offer);
            if (id != null) {
                offer.increaseUses();
                CompoundTag stock = dailyStock();
                stock.putInt(id, offer.getUses());
                barrel.getPersistentData().put(STOCK_KEY, stock);
                barrel.setChanged();
                MarketPriceMemory.get(level).record(village, day, offer);
            }
        }
    }
}
