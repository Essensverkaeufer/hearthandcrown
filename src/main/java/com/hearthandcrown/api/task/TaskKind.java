package com.hearthandcrown.api.task;

/** What physical work a {@link WorkTask} asks a villager to do. */
public enum TaskKind {
    /** Pick up {@code stack} from the container at {@code from}, deliver it to the container at {@code to}. */
    HAUL,
    /** Fetch {@code stack} from {@code from} (usually the warehouse) and bring it to the build site at {@code to}. */
    BUILD_FETCH,
    /** Walk to {@code to} and place {@code placeState} there, consuming {@code stack} from the villager's inventory. */
    BUILD_PLACE,
    /** Anything else; {@code customType} says what. The source must also register a goal via {@link com.hearthandcrown.api.task.IVillagerGoalProvider}. */
    CUSTOM
}
