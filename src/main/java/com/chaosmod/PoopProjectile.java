package com.chaosmod;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.joml.Vector3f;

/** A thrown piece of poop. It splats, it stinks, it nauseates. */
public class PoopProjectile extends ThrowableItemProjectile {
	private static final DustParticleOptions BROWN =
			new DustParticleOptions(new Vector3f(0.40F, 0.24F, 0.09F), 1.6F);

	public PoopProjectile(EntityType<? extends PoopProjectile> type, Level level) {
		super(type, level);
	}

	public PoopProjectile(Level level, LivingEntity thrower) {
		super(ModEntities.POOP, thrower, level);
	}

	/** Throws one poop from the given entity along its line of sight. */
	public static void throwFrom(Level level, LivingEntity thrower) {
		PoopProjectile poop = new PoopProjectile(level, thrower);
		poop.shootFromRotation(thrower, thrower.getXRot(), thrower.getYRot(), 0.0F, 1.6F, 1.0F);
		level.addFreshEntity(poop);
	}

	@Override
	protected Item getDefaultItem() {
		return ModItems.POOP;
	}

	@Override
	protected void onHitEntity(EntityHitResult result) {
		super.onHitEntity(result);
		Entity target = result.getEntity();
		target.hurt(this.damageSources().thrown(this, this.getOwner()), 3.0F);
		if (target instanceof LivingEntity living) {
			living.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 120, 0));
			living.addEffect(new MobEffectInstance(MobEffects.HUNGER, 120, 1));
		}
	}

	@Override
	protected void onHit(HitResult result) {
		super.onHit(result);
		if (this.level() instanceof ServerLevel server) {
			server.sendParticles(BROWN, this.getX(), this.getY(), this.getZ(), 30, 0.35, 0.3, 0.35, 0.08);
			server.playSound(null, this.getX(), this.getY(), this.getZ(),
					SoundEvents.SLIME_SQUISH, SoundSource.NEUTRAL, 1.2F, 0.5F);

			// Leave a little stink cloud behind.
			AreaEffectCloud cloud = new AreaEffectCloud(server, this.getX(), this.getY(), this.getZ());
			cloud.setRadius(2.5F);
			cloud.setDuration(80);
			cloud.setParticle(BROWN);
			cloud.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 100, 0));
			cloud.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0));
			if (this.getOwner() instanceof LivingEntity owner) {
				cloud.setOwner(owner);
			}
			server.addFreshEntity(cloud);
			this.discard();
		}
	}
}
