package com.chaosmod.net;

import com.chaosmod.ChaosMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server -> client: shake the camera for a while. */
public record ShakePayload(int ticks, float strength) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ShakePayload> TYPE =
			new CustomPacketPayload.Type<>(ChaosMod.id("shake"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ShakePayload> CODEC =
			StreamCodec.composite(
					ByteBufCodecs.VAR_INT, ShakePayload::ticks,
					ByteBufCodecs.FLOAT, ShakePayload::strength,
					ShakePayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
