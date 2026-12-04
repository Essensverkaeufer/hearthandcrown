package com.hearthandcrown.villager;

import com.hearthandcrown.api.model.ProfessionType;
import com.hearthandcrown.villager.profile.VillagerProfile;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.Arrays;
import java.util.Locale;

/**
 * Debug/admin commands: {@code /hcvillager info <villager>} and
 * {@code /hcvillager profession <villager> <profession>}.
 */
final class VillagerCommands {

    private static final SimpleCommandExceptionType NOT_A_VILLAGER =
            new SimpleCommandExceptionType(Component.literal("That is not a Hearth & Crown villager"));
    private static final SimpleCommandExceptionType UNKNOWN_PROFESSION =
            new SimpleCommandExceptionType(Component.literal("Unknown profession"));

    private VillagerCommands() {
    }

    static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("hcvillager")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("info")
                        .then(Commands.argument("villager", EntityArgument.entity())
                                .executes(VillagerCommands::info)))
                .then(Commands.literal("profession")
                        .then(Commands.argument("villager", EntityArgument.entity())
                                .then(Commands.argument("profession", StringArgumentType.word())
                                        .suggests((ctx, b) -> SharedSuggestionProvider.suggest(
                                                Arrays.stream(ProfessionType.values()).map(p -> p.name().toLowerCase(Locale.ROOT)), b))
                                        .executes(VillagerCommands::setProfession)))));
    }

    private static int info(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Entity entity = EntityArgument.getEntity(ctx, "villager");
        VillagerProfile p = profileOf(entity);
        TownVillager tv = (TownVillager) entity;
        String activity = tv.getActivity().name().toLowerCase(Locale.ROOT)
                + (tv.getLastCommuteSeconds() >= 0 ? ", commute " + tv.getLastCommuteSeconds() + "s" : "")
                + (tv.getThought() != Thought.NONE ? ", thinking " + tv.getThought().textureName() : "");
        ctx.getSource().sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "%s | %s | %s | %s | skill %d (%d xp) | mood %.0f | traits %s | village %s | mood effects %s | unmet needs %s",
                p.getFullName(), activity, p.getProfession(), p.getTier(), p.getSkillLevel(p.getProfession()), p.getSkillXp(p.getProfession()), p.getHappiness(),
                p.getTraits(), p.getVillageId(), p.getMoodModifiers().keySet(),
                VillagerRegistryImpl.describeNeeds(p.getUnmetNeeds()))
                + " | " + describeFamily(p)), false);
        return 1;
    }

    private static String describeFamily(VillagerProfile p) {
        var registry = VillagerModule.REGISTRY;
        String partner = p.getPartner() == null ? "single"
                : (p.isMarried() ? "married to " : "courting ")
                + registry.profile(p.getPartner()).map(VillagerProfile::getFullName).orElse("?");
        String friend = p.getAffinities().entrySet().stream()
                .max(java.util.Map.Entry.comparingByValue())
                .map(e -> registry.profile(e.getKey()).map(VillagerProfile::getFullName).orElse("?") + " (" + e.getValue() + ")")
                .orElse("none");
        return partner + " | children " + p.getChildren().size() + " | closest " + friend;
    }

    private static int setProfession(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        VillagerProfile p = profileOf(EntityArgument.getEntity(ctx, "villager"));
        ProfessionType job;
        try {
            job = ProfessionType.valueOf(StringArgumentType.getString(ctx, "profession").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw UNKNOWN_PROFESSION.create();
        }
        p.setProfession(job);
        VillagerModule.REGISTRY.markDirty();
        ctx.getSource().sendSuccess(() -> Component.literal(p.getFullName() + " is now a " + job.name().toLowerCase(Locale.ROOT)), true);
        return 1;
    }

    private static VillagerProfile profileOf(Entity entity) throws CommandSyntaxException {
        if (!(entity instanceof TownVillager villager)) throw NOT_A_VILLAGER.create();
        return villager.profile().orElseThrow(NOT_A_VILLAGER::create);
    }
}
