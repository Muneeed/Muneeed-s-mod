package com.chaosmod;

import com.chaosmod.net.PoopPayload;
import com.chaosmod.net.ShakePayload;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ChaosMod implements ModInitializer {
	public static final String MOD_ID = "chaosmod";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		ModItems.init();
		ModEntities.init();

		PayloadTypeRegistry.playC2S().register(PoopPayload.TYPE, PoopPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(ShakePayload.TYPE, ShakePayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(PoopPayload.TYPE,
				(payload, context) -> ChaosDirector.throwPoop(context.player()));

		ServerTickEvents.END_SERVER_TICK.register(ChaosDirector::tick);
		ServerLivingEntityEvents.AFTER_DEATH.register(ChaosDirector::onDeath);
		ServerPlayerEvents.AFTER_RESPAWN.register(
				(oldPlayer, newPlayer, alive) -> ChaosDirector.onRespawn(oldPlayer, newPlayer));
		ServerPlayConnectionEvents.DISCONNECT.register(
				(handler, server) -> ChaosDirector.onLeave(handler.getPlayer()));
		ServerLifecycleEvents.SERVER_STOPPING.register(ChaosDirector::shutdown);
		CommandRegistrationCallback.EVENT.register(ChaosCommand::register);

		LOGGER.info("Total Chaos loaded. Nobody is safe.");
	}
}
