package com.hearthandcrown.villager.client;

import com.hearthandcrown.villager.net.DialogueSnapshot;
import net.minecraft.client.Minecraft;

/** Client entry point for dialogue snapshots. Only loaded on the client. */
public final class DialogueClient {

    private DialogueClient() {
    }

    public static void show(DialogueSnapshot snapshot) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof DialogueScreen open && open.entityId() == snapshot.entityId()) {
            open.update(snapshot);
        } else {
            mc.setScreen(new DialogueScreen(snapshot));
        }
    }
}
