package com.hearthandcrown.core.net;

import com.hearthandcrown.core.HearthAndCrownMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Server-to-client notification triggering the first-join onboarding toast.
 */
public record OnboardingToastPayload() implements CustomPacketPayload {

    public static final Type<OnboardingToastPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HearthAndCrownMod.MOD_ID, "onboarding_toast"));

    public static final StreamCodec<RegistryFriendlyByteBuf, OnboardingToastPayload> CODEC =
            StreamCodec.unit(new OnboardingToastPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
