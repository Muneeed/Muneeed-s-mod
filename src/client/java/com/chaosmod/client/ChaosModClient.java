package com.chaosmod.client;

import com.chaosmod.ModEntities;
import com.chaosmod.net.PoopPayload;
import com.chaosmod.net.ShakePayload;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.lwjgl.glfw.GLFW;

public class ChaosModClient implements ClientModInitializer {
	private static KeyMapping poopKey;
	private static int shakeTicks = 0;
	private static float shakeStrength = 0.0F;

	@Override
	public void onInitializeClient() {
		EntityRendererRegistry.register(ModEntities.POOP, ThrownItemRenderer::new);

		poopKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
				"key.chaosmod.poop", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, "key.categories.chaosmod"));

		ClientPlayNetworking.registerGlobalReceiver(ShakePayload.TYPE, (payload, context) -> {
			shakeTicks = Math.max(shakeTicks, payload.ticks());
			shakeStrength = Math.max(shakeStrength, payload.strength());
		});

		ClientTickEvents.END_CLIENT_TICK.register(ChaosModClient::onClientTick);
	}

	private static void onClientTick(Minecraft mc) {
		while (poopKey.consumeClick()) {
			if (mc.player != null && mc.getConnection() != null) {
				ClientPlayNetworking.send(new PoopPayload());
			}
		}

		if (shakeTicks > 0) {
			if (mc.player != null && !mc.isPaused()) {
				RandomSource r = mc.player.getRandom();
				float fade = Math.min(1.0F, shakeTicks / 10.0F);
				float s = shakeStrength * fade;
				mc.player.setYRot(mc.player.getYRot() + (r.nextFloat() - 0.5F) * s);
				mc.player.setXRot(Mth.clamp(mc.player.getXRot() + (r.nextFloat() - 0.5F) * s, -90.0F, 90.0F));
			}
			shakeTicks--;
			if (shakeTicks <= 0) {
				shakeStrength = 0.0F;
			}
		}
	}
}
