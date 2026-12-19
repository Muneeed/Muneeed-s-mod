package com.chaosmod;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Right-click to unleash a ridiculous barrage of spirit punches. */
public class SpiritFistItem extends Item {
	public SpiritFistItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
			ChaosDirector.startBarrage(serverPlayer);
		}
		player.getCooldowns().addCooldown(this, 80);
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
	}
}
