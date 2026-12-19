package com.chaosmod;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** /chaos ... Available to everyone, so it works in singleplayer worlds without cheats. */
public final class ChaosCommand {
	private ChaosCommand() {}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher,
			CommandBuildContext context, Commands.CommandSelection selection) {
		dispatcher.register(Commands.literal("chaos")
				.then(Commands.literal("on").executes(c -> {
					ChaosDirector.enabled = true;
					say(c.getSource(), "Chaos is ON. Good luck.");
					return 1;
				}))
				.then(Commands.literal("off").executes(c -> {
					ChaosDirector.enabled = false;
					say(c.getSource(), "Chaos is OFF. Coward.");
					return 1;
				}))
				.then(Commands.literal("calm").executes(c -> {
					ChaosDirector.resetIntensity();
					say(c.getSource(), "Chaos level reset. You get five seconds.");
					return 1;
				}))
				.then(Commands.literal("level")
						.then(Commands.argument("multiplier", FloatArgumentType.floatArg(0.2F, 5.0F))
								.executes(c -> {
									ChaosDirector.levelMultiplier = FloatArgumentType.getFloat(c, "multiplier");
									say(c.getSource(), "Chaos multiplier set to " + ChaosDirector.levelMultiplier
											+ " (1.0 = default, 0.5 = gentle, 3.0 = unreasonable)");
									return 1;
								})))
				.then(Commands.literal("blocks")
						.then(Commands.literal("on").executes(c -> {
							ChaosDirector.blockDamage = true;
							say(c.getSource(), "Explosions now destroy terrain. Back up your world!");
							return 1;
						}))
						.then(Commands.literal("off").executes(c -> {
							ChaosDirector.blockDamage = false;
							say(c.getSource(), "Explosions no longer destroy terrain.");
							return 1;
						})))
				.then(Commands.literal("now").executes(c -> {
					ServerPlayer player = c.getSource().getPlayerOrException();
					ChaosDirector.forceEvent(player, null);
					return 1;
				}))
				.then(Commands.literal("event")
						.then(Commands.argument("name", StringArgumentType.word())
								.suggests((c, builder) -> SharedSuggestionProvider.suggest(ChaosDirector.eventIds(), builder))
								.executes(c -> {
									ServerPlayer player = c.getSource().getPlayerOrException();
									String name = StringArgumentType.getString(c, "name");
									if (!ChaosDirector.forceEvent(player, name)) {
										say(c.getSource(), "Unknown event. Try tab-completing.");
										return 0;
									}
									return 1;
								})))
				.then(Commands.literal("kit").executes(c -> {
					ServerPlayer player = c.getSource().getPlayerOrException();
					player.addItem(new ItemStack(ModItems.PLASMA_BLADE));
					player.addItem(new ItemStack(ModItems.SPIRIT_FIST));
					player.addItem(new ItemStack(ModItems.CRUNCH_CHIPS, 16));
					player.addItem(new ItemStack(ModItems.POOP, 16));
					say(c.getSource(), "One chaos starter kit. No refunds.");
					return 1;
				})));
	}

	private static void say(CommandSourceStack source, String text) {
		source.sendSuccess(() -> Component.literal(text), true);
	}
}
