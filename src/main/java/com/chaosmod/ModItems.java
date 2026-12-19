package com.chaosmod;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

public final class ModItems {
	private ModItems() {}

	public static final Item POOP = register("poop",
			new PoopItem(new Item.Properties().stacksTo(16)));

	public static final Item CRUNCH_CHIPS = register("crunch_chips",
			new ChipsItem(new Item.Properties()
					.stacksTo(16)
					.food(new FoodProperties.Builder()
							.nutrition(3)
							.saturationModifier(0.4F)
							.alwaysEdible()
							.fast()
							.build())));

	public static final Item PLASMA_BLADE = register("plasma_blade",
			new PlasmaBladeItem(new Item.Properties().rarity(Rarity.EPIC).fireResistant()));

	public static final Item SPIRIT_FIST = register("spirit_fist",
			new SpiritFistItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));

	private static Item register(String name, Item item) {
		return Registry.register(BuiltInRegistries.ITEM, ChaosMod.id(name), item);
	}

	public static void init() {
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.COMBAT).register(entries -> {
			entries.accept(PLASMA_BLADE);
			entries.accept(SPIRIT_FIST);
		});
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FOOD_AND_DRINKS).register(entries -> {
			entries.accept(CRUNCH_CHIPS);
			entries.accept(POOP);
		});
	}
}
