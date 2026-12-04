package com.hearthandcrown.client.ui;

import com.hearthandcrown.building.net.BlueprintMaterialsPayload;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Client cache of the currently selected blueprint's required materials vs warehouse stock.
 */
public final class ClientBlueprintMaterials {
    private static ResourceLocation blueprintId;
    private static List<BlueprintMaterialsPayload.MaterialEntry> entries = List.of();

    private ClientBlueprintMaterials() {
    }

    public static void apply(BlueprintMaterialsPayload payload) {
        blueprintId = payload.blueprintId();
        entries = payload.materials();
    }

    public static void clear() {
        blueprintId = null;
        entries = List.of();
    }

    public static List<BlueprintMaterialsPayload.MaterialEntry> getEntriesFor(@Nullable ResourceLocation id) {
        if (id == null || !id.equals(blueprintId)) {
            return List.of();
        }
        return entries;
    }
}
