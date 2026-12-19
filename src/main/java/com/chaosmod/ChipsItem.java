package com.chaosmod;

import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** A tube of crunch chips. Extremely loud, extremely unpredictable. */
public class ChipsItem extends Item {
	private static final List<Holder<MobEffect>> EFFECTS = List.of(
			MobEffects.MOVEMENT_SPEED,
			MobEffects.JUMP,
			MobEffects.DAMAGE_BOOST,
			MobEffects.REGENERATION,
			MobEffects.NIGHT_VISION,
			MobEffects.LEVITATION,
			MobEffects.CONFUSION,
			MobEffects.BLINDNESS,
			MobEffects.GLOWING,
			MobEffects.SLOW_FALLING);

	public ChipsItem(Properties properties) {
		super(properties);
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
		ItemStack result = super.finishUsingItem(stack, level, entity);
		if (!level.isClientSide) {
			for (int i = 0; i < 3; i++) {
				level.playSound(null, entity.getX(), entity.getY(), entity.getZ(),
						SoundEvents.GENERIC_EAT, SoundSource.PLAYERS, 3.0F,
						0.5F + level.getRandom().nextFloat());
			}
			Holder<MobEffect> effect = EFFECTS.get(level.getRandom().nextInt(EFFECTS.size()));
			entity.addEffect(new MobEffectInstance(effect, 20 * (6 + level.getRandom().nextInt(10)),
					level.getRandom().nextInt(3)));
		}
		return result;
	}
}
