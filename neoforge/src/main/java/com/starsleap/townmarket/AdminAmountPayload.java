package com.starsleap.townmarket;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record AdminAmountPayload(
        int menuId,
        String operation,
        double amount
) implements CustomPacketPayload {
    public static final Type<AdminAmountPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(
                    TownMarketMod.MOD_ID,
                    "admin_amount"
            ));
    public static final StreamCodec<RegistryFriendlyByteBuf, AdminAmountPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    AdminAmountPayload::menuId,
                    ByteBufCodecs.STRING_UTF8,
                    AdminAmountPayload::operation,
                    ByteBufCodecs.DOUBLE,
                    AdminAmountPayload::amount,
                    AdminAmountPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
