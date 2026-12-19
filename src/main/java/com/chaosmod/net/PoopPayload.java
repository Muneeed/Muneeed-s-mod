package com.chaosmod.net;

import com.chaosmod.ChaosMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client -> server: "I would like to throw poop now." */
public record PoopPayload() implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<PoopPayload> TYPE =
			new CustomPacketPayload.Type<>(ChaosMod.id("poop"));
	public static final StreamCodec<RegistryFriendlyByteBuf, PoopPayload> CODEC =
			StreamCodec.unit(new PoopPayload());

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
