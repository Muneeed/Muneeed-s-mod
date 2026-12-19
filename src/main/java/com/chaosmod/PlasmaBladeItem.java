package com.chaosmod;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A humming blade of pure plasma. Right-click to shove everything in front of you away. */
public class PlasmaBladeItem extends SwordItem {
	public PlasmaBladeItem(Properties properties) {
		super(Tiers.NETHERITE,
				properties.attributes(SwordItem.createAttributes(Tiers.NETHERITE, 3, -2.0F)));
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!level.isClientSide && level instanceof ServerLevel server) {
			Vec3 look = player.getLookAngle();
			for (LivingEntity target : server.getEntitiesOfClass(LivingEntity.class,
					player.getBoundingBox().inflate(9.0), e -> e != player && e.isAlive())) {
				Vec3 to = target.position().subtract(player.position());
				double dist = to.length();
				if (dist > 0.01 && to.scale(1.0 / dist).dot(look) > 0.45) {
					target.setDeltaMovement(look.x * 2.4, 0.65, look.z * 2.4);
					target.hurtMarked = true;
					target.hurt(server.damageSources().playerAttack(player), 4.0F);
				}
			}
			Vec3 front = player.getEyePosition().add(look.scale(2.0));
			server.sendParticles(ParticleTypes.SONIC_BOOM, front.x, front.y, front.z, 1, 0, 0, 0, 0);
			server.sendParticles(ParticleTypes.ELECTRIC_SPARK, front.x, front.y, front.z, 40, 1.2, 0.8, 1.2, 0.3);
			server.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 1.0F, 1.6F);
		}
		player.getCooldowns().addCooldown(this, 40);
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
	}
}
