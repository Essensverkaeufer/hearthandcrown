package com.hearthandcrown.api.task;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * One unit of physical work handed from a module (economy, building, worldsim) to a villager.
 * The villager's AI (Claude's {@code ai/}) does the walking, carrying and placing; the source
 * that issued the task decides what needs doing and is told the result.
 *
 * @param taskId     unique id, chosen by the source
 * @param villageId  village the task belongs to
 * @param kind       what to do, see {@link TaskKind} for how each field is used
 * @param from       pickup position, or {@code null} if the kind has none
 * @param to         destination / work position
 * @param stack      items to move or place ({@link ItemStack#EMPTY} if none)
 * @param placeState block to place for {@link TaskKind#BUILD_PLACE}, otherwise {@code null}
 * @param customType id of the custom job for {@link TaskKind#CUSTOM}, otherwise {@code null}
 * @param priority   higher runs first when a villager can pick between sources
 */
public record WorkTask(
        UUID taskId,
        UUID villageId,
        TaskKind kind,
        @Nullable BlockPos from,
        BlockPos to,
        ItemStack stack,
        @Nullable BlockState placeState,
        @Nullable ResourceLocation customType,
        int priority
) {
}
