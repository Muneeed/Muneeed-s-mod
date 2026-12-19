package com.chaosmod;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class ModEntities {
	private ModEntities() {}

	public static final EntityType<PoopProjectile> POOP = Registry.register(
			BuiltInRegistries.ENTITY_TYPE,
			ChaosMod.id("poop"),
			EntityType.Builder.<PoopProjectile>of(PoopProjectile::new, MobCategory.MISC)
					.sized(0.25F, 0.25F)
					.clientTrackingRange(4)
					.updateInterval(10)
					.build("poop"));

	public static void init() {
		// Touching this class registers everything above.
	}
}
