package com.chaosmod;

import com.chaosmod.net.ShakePayload;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

/**
 * The brain of the mod. Every few seconds it picks something awful and does it to every player.
 * The longer you live, the faster and nastier it gets.
 */
public final class ChaosDirector {
	private ChaosDirector() {}

	public static final String T_OGRE = "chaos_ogre";
	public static final String T_KNIGHT = "chaos_knight";
	public static final String T_BRAWLER = "chaos_brawler";
	private static final int MAX_MOBS = 36;

	// ---- settings (changed with /chaos) ----
	public static boolean enabled = true;
	public static boolean blockDamage = false;
	public static float levelMultiplier = 1.0F;

	// ---- state ----
	private static long tick = 0;
	private static final List<Task> tasks = new ArrayList<>();
	private static final List<Task> incoming = new ArrayList<>();
	private static final Map<UUID, PlayerState> states = new HashMap<>();
	private static final List<Tracked> tracked = new ArrayList<>();

	private record Task(long at, Runnable run) {}

	private static final class PlayerState {
		long start;
		long nextEvent;
		long lastPoop;
		ServerBossEvent bar;
		ServerLevel level;
	}

	private static final class Tracked {
		final Mob mob;
		final String faction;
		final Component baseName;
		long nextAbility;

		Tracked(Mob mob, String faction, Component baseName, long nextAbility) {
			this.mob = mob;
			this.faction = faction;
			this.baseName = baseName;
			this.nextAbility = nextAbility;
		}
	}

	@FunctionalInterface
	private interface EventAction {
		void run(ServerPlayer player, ServerLevel level, int intensity);
	}

	private record Ev(String id, String title, int weight, int minIntensity, EventAction action) {}

	private static final List<SoundEvent> SCREAMS = List.of(
			SoundEvents.GHAST_SCREAM,
			SoundEvents.ENDERMAN_SCREAM,
			SoundEvents.GOAT_SCREAMING_AMBIENT,
			SoundEvents.WARDEN_ROAR,
			SoundEvents.ELDER_GUARDIAN_CURSE,
			SoundEvents.VILLAGER_DEATH,
			SoundEvents.RAVAGER_ROAR,
			SoundEvents.ENDER_DRAGON_GROWL,
			SoundEvents.PLAYER_HURT,
			SoundEvents.WITHER_SPAWN);

	private static final List<Holder<MobEffect>> ROULETTE = List.of(
			MobEffects.MOVEMENT_SPEED,
			MobEffects.JUMP,
			MobEffects.LEVITATION,
			MobEffects.CONFUSION,
			MobEffects.BLINDNESS,
			MobEffects.GLOWING,
			MobEffects.SLOW_FALLING,
			MobEffects.MOVEMENT_SLOWDOWN,
			MobEffects.DAMAGE_BOOST,
			MobEffects.DIG_SPEED,
			MobEffects.HUNGER,
			MobEffects.NIGHT_VISION);

	private static final String[] TAUNTS = {
			"You call that surviving?",
			"I put a tiny bomb in your breakfast.",
			"Fun fact: the floor is NOT safe.",
			"Nothing personal. Okay, a little personal.",
			"I'm rooting for you. Against you.",
			"Have you tried not being here?",
			"Your base looks flammable.",
			"Oops. All explosions.",
			"Somewhere, a chicken is ticking.",
			"I'd say run, but they're faster.",
			"Stay hydrated. Or at least stay alive.",
			"That was only the warm-up.",
			"Chaos is a ladder. You're at the bottom.",
			"Is it just me or is it getting explosive in here?"
	};

	private static final List<Ev> EVENTS = List.of(
			new Ev("explosions", "EXPLOSIONS!", 12, 1, ChaosDirector::explosions),
			new Ev("screams", "SCREAMS FROM THE DARK", 8, 1, ChaosDirector::screams),
			new Ev("smoke", "SMOKE SCREEN", 6, 1, ChaosDirector::smoke),
			new Ev("poop_rain", "POOP BARRAGE", 7, 1, ChaosDirector::poopRain),
			new Ev("chip_storm", "CRUNCH CHIP STORM", 6, 1, ChaosDirector::chipStorm),
			new Ev("potions", "POTION ROULETTE", 6, 1, ChaosDirector::potions),
			new Ev("lightning", "LIGHTNING", 6, 2, ChaosDirector::lightning),
			new Ev("cluck_bombs", "CLUCK BOMBS", 6, 2, ChaosDirector::cluckBombs),
			new Ev("fakeout", "FAKE-OUT", 4, 2, ChaosDirector::fakeout),
			new Ev("launch", "ORBITAL LAUNCH", 4, 2, ChaosDirector::launch),
			new Ev("ogres", "SWAMP OGRES", 7, 2, (p, l, n) -> spawnOgres(p, l, n, 1 + n / 4, null)),
			new Ev("knights", "PLASMA KNIGHTS", 6, 3, (p, l, n) -> spawnKnights(p, l, n, 1 + n / 4, null)),
			new Ev("brawlers", "DRAMATIC BRAWLERS", 6, 3, (p, l, n) -> spawnBrawlers(p, l, n, 1 + n / 4, null)),
			new Ev("hop", "CHAOS HOP", 3, 3, ChaosDirector::hop),
			new Ev("war", "TOTAL WAR", 5, 4, ChaosDirector::war),
			new Ev("shuffle", "INVENTORY SHUFFLE", 3, 4, ChaosDirector::shuffle),
			new Ev("double", "DOUBLE TROUBLE", 3, 5, ChaosDirector::doubleTrouble));

	public static List<String> eventIds() {
		List<String> ids = new ArrayList<>();
		for (Ev e : EVENTS) {
			ids.add(e.id());
		}
		return ids;
	}

	// =====================================================================
	//  Scheduler + main tick
	// =====================================================================

	public static void schedule(long delayTicks, Runnable run) {
		incoming.add(new Task(tick + Math.max(0, delayTicks), run));
	}

	public static void tick(MinecraftServer server) {
		tick++;

		if (!incoming.isEmpty()) {
			tasks.addAll(incoming);
			incoming.clear();
		}
		if (!tasks.isEmpty()) {
			List<Task> due = new ArrayList<>();
			Iterator<Task> it = tasks.iterator();
			while (it.hasNext()) {
				Task t = it.next();
				if (t.at() <= tick) {
					due.add(t);
					it.remove();
				}
			}
			for (Task t : due) {
				try {
					t.run().run();
				} catch (Exception ex) {
					ChaosMod.LOGGER.warn("A chaos task failed (the chaos continues)", ex);
				}
			}
		}

		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (p.isSpectator() || !p.isAlive()) {
				continue;
			}
			PlayerState s = states.computeIfAbsent(p.getUUID(), id -> newState(p));
			if (tick % 10 == 0) {
				updateBar(p, s);
			}
			if (!enabled || tick < s.nextEvent) {
				continue;
			}
			int n = intensity(s);
			fireRandom(p, p.serverLevel(), n);
			s.nextEvent = tick + Math.max(18, 85 - n * 6) + p.getRandom().nextInt(16);
		}

		if (tick % 10 == 0) {
			tickMobs();
		}
	}

	private static PlayerState newState(ServerPlayer p) {
		PlayerState s = new PlayerState();
		s.start = tick;
		s.nextEvent = tick + 100; // five seconds to breathe. Enjoy it.
		s.level = p.serverLevel();
		s.bar = new ServerBossEvent(Component.literal("CHAOS LEVEL"),
				BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
		s.bar.addPlayer(p);
		return s;
	}

	private static int intensity(PlayerState s) {
		double base = 2.0 + (tick - s.start) / 200.0; // +1 level every 10 seconds
		return Math.max(1, Math.min(14, (int) Math.round(base * levelMultiplier)));
	}

	private static void updateBar(ServerPlayer p, PlayerState s) {
		if (s.level != p.serverLevel()) { // changed dimension: re-attach the bar
			s.level = p.serverLevel();
			s.bar.removePlayer(p);
			s.bar.addPlayer(p);
		}
		int n = intensity(s);
		s.bar.setVisible(enabled);
		s.bar.setName(Component.literal("CHAOS LEVEL " + n + "  |  survived "
				+ (tick - s.start) / 20 + "s"));
		s.bar.setProgress(Math.min(1.0F, n / 14.0F));
	}

	public static void onRespawn(ServerPlayer oldPlayer, ServerPlayer newPlayer) {
		PlayerState s = states.get(newPlayer.getUUID());
		if (s != null) {
			s.bar.removePlayer(oldPlayer);
			s.bar.removePlayer(newPlayer);
			s.bar.addPlayer(newPlayer);
			s.level = newPlayer.serverLevel();
			s.start = tick;
			s.nextEvent = tick + 100;
		}
	}

	public static void onLeave(ServerPlayer p) {
		PlayerState s = states.remove(p.getUUID());
		if (s != null) {
			s.bar.removePlayer(p);
		}
	}

	public static void shutdown(MinecraftServer server) {
		for (Tracked t : tracked) {
			release(t);
			t.mob.discard();
		}
		tracked.clear();
		tasks.clear();
		incoming.clear();
		states.clear();
		tick = 0;
	}

	public static void resetIntensity() {
		for (PlayerState s : states.values()) {
			s.start = tick;
			s.nextEvent = tick + 100;
		}
	}

	public static void onDeath(LivingEntity e, DamageSource source) {
		if (e instanceof ServerPlayer sp) {
			PlayerState s = states.get(sp.getUUID());
			long secs = s == null ? 0 : (tick - s.start) / 20;
			String verdict = secs < 60 ? " Not even a minute!" : " A whole minute? Impressive. Annoying.";
			sp.sendSystemMessage(Component.literal("<Chaos Goblin> You survived " + secs + " seconds." + verdict)
					.withStyle(ChatFormatting.GOLD));
			return;
		}
		if (!(e.level() instanceof ServerLevel l)) {
			return;
		}
		RandomSource r = l.getRandom();
		Set<String> tags = e.getTags();
		if (tags.contains(T_OGRE)) {
			drop(l, e, new ItemStack(ModItems.POOP, 2 + r.nextInt(3)));
			if (r.nextInt(2) == 0) {
				drop(l, e, new ItemStack(ModItems.CRUNCH_CHIPS, 1 + r.nextInt(2)));
			}
		} else if (tags.contains(T_KNIGHT)) {
			if (r.nextInt(8) == 0) {
				drop(l, e, new ItemStack(ModItems.PLASMA_BLADE));
			}
		} else if (tags.contains(T_BRAWLER)) {
			drop(l, e, new ItemStack(ModItems.CRUNCH_CHIPS, 1 + r.nextInt(3)));
			if (r.nextInt(8) == 0) {
				drop(l, e, new ItemStack(ModItems.SPIRIT_FIST));
			}
		}
	}

	private static void drop(ServerLevel l, LivingEntity e, ItemStack stack) {
		l.addFreshEntity(new ItemEntity(l, e.getX(), e.getY() + 0.5, e.getZ(), stack));
	}

	// =====================================================================
	//  Picking and announcing events
	// =====================================================================

	private static void fireRandom(ServerPlayer p, ServerLevel l, int n) {
		int total = 0;
		for (Ev e : EVENTS) {
			if (e.minIntensity() <= n) {
				total += e.weight();
			}
		}
		int roll = l.getRandom().nextInt(total);
		for (Ev e : EVENTS) {
			if (e.minIntensity() > n) {
				continue;
			}
			roll -= e.weight();
			if (roll < 0) {
				run(e, p, l, n);
				return;
			}
		}
	}

	private static void run(Ev e, ServerPlayer p, ServerLevel l, int n) {
		p.displayClientMessage(Component.literal("\u2620 " + e.title())
				.withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
		e.action().run(p, l, n);
		if (l.getRandom().nextInt(5) == 0) {
			p.sendSystemMessage(Component.literal("<Chaos Goblin> "
					+ TAUNTS[l.getRandom().nextInt(TAUNTS.length)]).withStyle(ChatFormatting.GOLD));
		}
	}

	/** Used by /chaos now and /chaos event. */
	public static boolean forceEvent(ServerPlayer p, String id) {
		PlayerState s = states.computeIfAbsent(p.getUUID(), x -> newState(p));
		int n = intensity(s);
		if (id == null) {
			fireRandom(p, p.serverLevel(), n);
			return true;
		}
		for (Ev e : EVENTS) {
			if (e.id().equalsIgnoreCase(id)) {
				run(e, p, p.serverLevel(), n);
				return true;
			}
		}
		return false;
	}

	private static void title(ServerPlayer p, String main, String sub, ChatFormatting color) {
		p.connection.send(new ClientboundSetTitlesAnimationPacket(4, 30, 10));
		p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(sub).withStyle(ChatFormatting.WHITE)));
		p.connection.send(new ClientboundSetTitleTextPacket(Component.literal(main).withStyle(color, ChatFormatting.BOLD)));
	}

	public static void shake(ServerPlayer p, int ticks, float strength) {
		ServerPlayNetworking.send(p, new ShakePayload(ticks, strength));
	}

	private static Level.ExplosionInteraction mode() {
		return blockDamage ? Level.ExplosionInteraction.TNT : Level.ExplosionInteraction.NONE;
	}

	// =====================================================================
	//  Events
	// =====================================================================

	private static void explosions(ServerPlayer p, ServerLevel l, int n) {
		RandomSource r = l.getRandom();
		int count = 2 + n / 2;
		for (int i = 0; i < count; i++) {
			schedule(i * 3L + r.nextInt(4), () -> {
				if (p.isRemoved()) {
					return;
				}
				double a = r.nextDouble() * Math.PI * 2;
				double d = 3 + r.nextDouble() * 10;
				double x = p.getX() + Math.cos(a) * d;
				double z = p.getZ() + Math.sin(a) * d;
				double y = p.getY() + r.nextInt(4) - 1;
				float power = Math.min(4.5F, 1.5F + r.nextFloat() * 1.5F + n * 0.12F);
				l.explode(null, x, y, z, power, mode());
			});
		}
		shake(p, 25, 4.0F);
	}

	private static void screams(ServerPlayer p, ServerLevel l, int n) {
		RandomSource r = l.getRandom();
		int count = 5 + n;
		for (int i = 0; i < count; i++) {
			schedule(i * 4L + r.nextInt(5), () -> {
				double a = r.nextDouble() * Math.PI * 2;
				double d = 4 + r.nextDouble() * 10;
				SoundEvent sound = SCREAMS.get(r.nextInt(SCREAMS.size()));
				l.playSound(null, p.getX() + Math.cos(a) * d, p.getY(), p.getZ() + Math.sin(a) * d,
						sound, SoundSource.HOSTILE, 3.0F, 0.6F + r.nextFloat() * 0.9F);
			});
		}
		p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 80 + n * 5, 0));
		shake(p, 15, 2.0F);
	}

	private static void smoke(ServerPlayer p, ServerLevel l, int n) {
		AreaEffectCloud cloud = new AreaEffectCloud(l, p.getX(), p.getY(), p.getZ());
		cloud.setRadius(5.0F);
		cloud.setDuration(20 * 8);
		cloud.setParticle(ParticleTypes.LARGE_SMOKE);
		cloud.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0));
		l.addFreshEntity(cloud);
		for (int i = 0; i < 24; i++) {
			schedule(i * 5L, () -> {
				if (!p.isRemoved()) {
					l.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE,
							p.getX(), p.getY() + 0.5, p.getZ(), 40, 3.0, 1.0, 3.0, 0.03);
					l.sendParticles(ParticleTypes.LARGE_SMOKE,
							p.getX(), p.getY() + 1.0, p.getZ(), 25, 2.5, 1.5, 2.5, 0.02);
				}
			});
		}
	}

	private static void poopRain(ServerPlayer p, ServerLevel l, int n) {
		RandomSource r = l.getRandom();
		int count = 6 + n;
		for (int i = 0; i < count; i++) {
			schedule(i * 2L, () -> {
				if (p.isRemoved()) {
					return;
				}
				PoopProjectile poop = new PoopProjectile(ModEntities.POOP, l);
				double x = p.getX() + (r.nextDouble() - 0.5) * 14;
				double z = p.getZ() + (r.nextDouble() - 0.5) * 14;
				poop.setPos(x, p.getY() + 14 + r.nextInt(6), z);
				poop.setDeltaMovement((p.getX() - x) * 0.02, -0.5, (p.getZ() - z) * 0.02);
				l.addFreshEntity(poop);
			});
		}
	}

	private static void chipStorm(ServerPlayer p, ServerLevel l, int n) {
		RandomSource r = l.getRandom();
		int count = 6 + n;
		for (int i = 0; i < count; i++) {
			ItemEntity chips = new ItemEntity(l,
					p.getX() + (r.nextDouble() - 0.5) * 12,
					p.getY() + 10 + r.nextDouble() * 5,
					p.getZ() + (r.nextDouble() - 0.5) * 12,
					new ItemStack(ModItems.CRUNCH_CHIPS));
			chips.setDeltaMovement((r.nextDouble() - 0.5) * 0.1, -0.2, (r.nextDouble() - 0.5) * 0.1);
			l.addFreshEntity(chips);
		}
		for (int i = 0; i < 4; i++) {
			schedule(i * 6L, () -> l.playSound(null, p.getX(), p.getY(), p.getZ(),
					SoundEvents.GENERIC_EAT, SoundSource.HOSTILE, 3.0F, 0.5F + r.nextFloat()));
		}
	}

	private static void potions(ServerPlayer p, ServerLevel l, int n) {
		RandomSource r = l.getRandom();
		for (int i = 0; i < 3; i++) {
			Holder<MobEffect> effect = ROULETTE.get(r.nextInt(ROULETTE.size()));
			p.addEffect(new MobEffectInstance(effect, 20 * (6 + r.nextInt(8)), r.nextInt(3)));
		}
	}

	private static void lightning(ServerPlayer p, ServerLevel l, int n) {
		RandomSource r = l.getRandom();
		int count = 2 + n / 2;
		for (int i = 0; i < count; i++) {
			schedule(i * 5L + r.nextInt(4), () -> {
				if (p.isRemoved()) {
					return;
				}
				double a = r.nextDouble() * Math.PI * 2;
				double d = 2 + r.nextDouble() * 8;
				double x = p.getX() + Math.cos(a) * d;
				double z = p.getZ() + Math.sin(a) * d;
				LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(l);
				if (bolt != null) {
					bolt.moveTo(x, p.getY(), z);
					bolt.setVisualOnly(true);
					l.addFreshEntity(bolt);
				}
				l.explode(null, x, p.getY(), z, 1.8F, mode());
			});
		}
		shake(p, 20, 3.0F);
	}

	private static void cluckBombs(ServerPlayer p, ServerLevel l, int n) {
		RandomSource r = l.getRandom();
		int count = 4 + n / 2;
		for (int i = 0; i < count; i++) {
			Chicken chicken = EntityType.CHICKEN.create(l);
			if (chicken == null) {
				continue;
			}
			chicken.moveTo(p.getX() + (r.nextDouble() - 0.5) * 12, p.getY() + 8 + r.nextInt(6),
					p.getZ() + (r.nextDouble() - 0.5) * 12, r.nextFloat() * 360F, 0F);
			chicken.setCustomName(Component.literal("Cluck Bomb").withStyle(ChatFormatting.RED));
			chicken.setCustomNameVisible(true);
			chicken.setGlowingTag(true);
			chicken.setPersistenceRequired();
			l.addFreshEntity(chicken);
			l.playSound(null, chicken.getX(), chicken.getY(), chicken.getZ(),
					SoundEvents.CHICKEN_HURT, SoundSource.HOSTILE, 2.0F, 0.8F);
			schedule(40 + r.nextInt(50), () -> {
				if (!chicken.isRemoved()) {
					l.explode(null, chicken.getX(), chicken.getY(), chicken.getZ(), 2.2F, mode());
					chicken.discard();
				}
			});
		}
	}

	private static void fakeout(ServerPlayer p, ServerLevel l, int n) {
		l.playSound(null, p.blockPosition(), SoundEvents.CREEPER_PRIMED, SoundSource.HOSTILE, 2.0F, 1.0F);
		schedule(30, () -> {
			if (p.isRemoved()) {
				return;
			}
			Vec3 behind = p.position().subtract(p.getLookAngle().multiply(4, 0, 4));
			l.explode(null, behind.x, p.getY(), behind.z, 3.5F, mode());
			shake(p, 20, 5.0F);
		});
	}

	private static void launch(ServerPlayer p, ServerLevel l, int n) {
		RandomSource r = l.getRandom();
		p.setDeltaMovement(r.nextGaussian() * 0.4, 1.3 + n * 0.08, r.nextGaussian() * 0.4);
		p.hurtMarked = true;
		p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 20 * 8, 0));
		l.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY(), p.getZ(), 40, 0.5, 0.2, 0.5, 0.2);
		l.playSound(null, p.getX(), p.getY(), p.getZ(),
				SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 2.0F, 0.7F);
	}

	private static void hop(ServerPlayer p, ServerLevel l, int n) {
		if (l.dimensionType().hasCeiling()) {
			explosions(p, l, n);
			return;
		}
		RandomSource r = l.getRandom();
		double a = r.nextDouble() * Math.PI * 2;
		double d = 12 + r.nextDouble() * 18;
		int x = (int) (p.getX() + Math.cos(a) * d);
		int z = (int) (p.getZ() + Math.sin(a) * d);
		if (!l.hasChunkAt(new BlockPos(x, 64, z))) {
			return;
		}
		int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
		if (!l.getFluidState(new BlockPos(x, y - 1, z)).isEmpty()) {
			return;
		}
		l.sendParticles(ParticleTypes.PORTAL, p.getX(), p.getY() + 1, p.getZ(), 60, 0.4, 0.8, 0.4, 0.5);
		p.connection.teleport(x + 0.5, y, z + 0.5, p.getYRot(), p.getXRot());
		l.playSound(null, x + 0.5, y, z + 0.5, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 0.6F);
	}

	private static void shuffle(ServerPlayer p, ServerLevel l, int n) {
		Inventory inv = p.getInventory();
		List<ItemStack> items = new ArrayList<>();
		for (int i = 0; i < 36; i++) {
			items.add(inv.getItem(i));
		}
		Collections.shuffle(items, new java.util.Random(l.getRandom().nextLong()));
		for (int i = 0; i < 36; i++) {
			inv.setItem(i, items.get(i));
		}
		l.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENDER_CHEST_OPEN, SoundSource.PLAYERS, 1.0F, 0.5F);
	}

	private static void doubleTrouble(ServerPlayer p, ServerLevel l, int n) {
		for (int i = 0; i < 2; i++) {
			Ev e;
			do {
				e = EVENTS.get(l.getRandom().nextInt(EVENTS.size()));
			} while (e.id().equals("double") || e.minIntensity() > n);
			e.action().run(p, l, n);
		}
	}

	private static void war(ServerPlayer p, ServerLevel l, int n) {
		BlockPos center = findSpot(l, p.blockPosition(), 10, 16);
		int each = 1 + n / 6;
		spawnOgres(p, l, n, each, center);
		spawnKnights(p, l, n, each, center);
		spawnBrawlers(p, l, n, each, center);
		title(p, "TOTAL WAR", "everyone hates everyone", ChatFormatting.DARK_RED);
	}

	// =====================================================================
	//  Mob factions (all original: ogres, plasma knights, dramatic brawlers)
	// =====================================================================

	private static void spawnOgres(ServerPlayer p, ServerLevel l, int n, int count, BlockPos around) {
		for (int i = 0; i < count; i++) {
			Zombie z = EntityType.ZOMBIE.create(l);
			if (z == null) {
				continue;
			}
			z.setBaby(false);
			attr(z, Attributes.MAX_HEALTH, 36 + n * 3);
			z.setHealth(z.getMaxHealth());
			attr(z, Attributes.SCALE, 1.6);
			attr(z, Attributes.ATTACK_DAMAGE, 4 + n * 0.3);
			attr(z, Attributes.KNOCKBACK_RESISTANCE, 0.6);
			z.setItemSlot(EquipmentSlot.HEAD, dyed(Items.LEATHER_HELMET, 0x5D8A2B));
			z.setItemSlot(EquipmentSlot.CHEST, dyed(Items.LEATHER_CHESTPLATE, 0x5D8A2B));
			z.setItemSlot(EquipmentSlot.LEGS, dyed(Items.LEATHER_LEGGINGS, 0x6B4A2B));
			z.setItemSlot(EquipmentSlot.FEET, dyed(Items.LEATHER_BOOTS, 0x5D8A2B));
			register(l, z, around == null ? findSpot(l, p.blockPosition(), 8, 14) : jitter(l, around),
					T_OGRE, Component.literal("Swamp Ogre").withStyle(ChatFormatting.GREEN),
					ChatFormatting.GREEN);
			z.setTarget(p);
		}
		if (around == null) {
			title(p, "SWAMP OGRES", "who's stomping through my bog?!", ChatFormatting.GREEN);
		}
	}

	private static void spawnKnights(ServerPlayer p, ServerLevel l, int n, int count, BlockPos around) {
		for (int i = 0; i < count; i++) {
			Skeleton s = EntityType.SKELETON.create(l);
			if (s == null) {
				continue;
			}
			attr(s, Attributes.MAX_HEALTH, 26 + n * 2);
			s.setHealth(s.getMaxHealth());
			attr(s, Attributes.MOVEMENT_SPEED, 0.32);
			s.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
			s.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
			s.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.PLASMA_BLADE));
			register(l, s, around == null ? findSpot(l, p.blockPosition(), 8, 14) : jitter(l, around),
					T_KNIGHT, Component.literal("Plasma Knight").withStyle(ChatFormatting.AQUA),
					ChatFormatting.AQUA);
			s.setTarget(p);
		}
		if (around == null) {
			title(p, "PLASMA KNIGHTS", "hums of doom approach", ChatFormatting.AQUA);
		}
	}

	private static void spawnBrawlers(ServerPlayer p, ServerLevel l, int n, int count, BlockPos around) {
		for (int i = 0; i < count; i++) {
			Zombie z = EntityType.ZOMBIE.create(l);
			if (z == null) {
				continue;
			}
			z.setBaby(false);
			attr(z, Attributes.MAX_HEALTH, 30 + n * 2);
			z.setHealth(z.getMaxHealth());
			attr(z, Attributes.SCALE, 1.15);
			attr(z, Attributes.MOVEMENT_SPEED, 0.3);
			z.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
			z.setItemSlot(EquipmentSlot.CHEST, dyed(Items.LEATHER_CHESTPLATE, 0x8E3FBF));
			z.setItemSlot(EquipmentSlot.LEGS, dyed(Items.LEATHER_LEGGINGS, 0xE060A0));
			register(l, z, around == null ? findSpot(l, p.blockPosition(), 8, 14) : jitter(l, around),
					T_BRAWLER, Component.literal("Dramatic Brawler").withStyle(ChatFormatting.LIGHT_PURPLE),
					ChatFormatting.LIGHT_PURPLE);
			z.setTarget(p);
		}
		if (around == null) {
			p.displayClientMessage(Component.literal("\u30B4 \u30B4 \u30B4 \u30B4 \u30B4")
					.withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD), true);
			title(p, "DRAMATIC BRAWLERS", "they pose. then they punch.", ChatFormatting.LIGHT_PURPLE);
		}
	}

	private static ItemStack dyed(Item item, int rgb) {
		ItemStack stack = new ItemStack(item);
		stack.set(DataComponents.DYED_COLOR, new DyedItemColor(rgb, false));
		return stack;
	}

	private static void attr(LivingEntity e, Holder<Attribute> attribute, double value) {
		AttributeInstance inst = e.getAttribute(attribute);
		if (inst != null) {
			inst.setBaseValue(value);
		}
	}

	private static void register(ServerLevel l, Mob mob, BlockPos pos, String faction,
			Component name, ChatFormatting color) {
		mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, l.getRandom().nextFloat() * 360F, 0F);
		mob.setCustomName(name);
		mob.setCustomNameVisible(true);
		mob.addTag(faction);
		mob.setPersistenceRequired();
		mob.setCanPickUpLoot(false);
		mob.setGlowingTag(true);
		for (EquipmentSlot slot : EquipmentSlot.values()) {
			mob.setDropChance(slot, 0.0F);
		}
		mob.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 20 * 100, 0, false, false));

		Scoreboard sb = l.getScoreboard();
		String teamName = "cx_" + faction.substring(6);
		PlayerTeam team = sb.getPlayerTeam(teamName);
		if (team == null) {
			team = sb.addPlayerTeam(teamName);
			team.setColor(color);
		}
		sb.addPlayerToTeam(mob.getScoreboardName(), team);

		l.addFreshEntity(mob);
		tracked.add(new Tracked(mob, faction, name, tick + 40 + l.getRandom().nextInt(40)));
		if (tracked.size() > MAX_MOBS) {
			Tracked oldest = tracked.remove(0);
			release(oldest);
			oldest.mob.discard();
		}
		schedule(20 * 90, () -> {
			if (!mob.isRemoved()) {
				mob.discard();
			}
		});
	}

	private static void release(Tracked t) {
		if (!(t.mob.level() instanceof ServerLevel l)) {
			return;
		}
		Scoreboard sb = l.getScoreboard();
		PlayerTeam team = sb.getPlayersTeam(t.mob.getScoreboardName());
		if (team != null) {
			sb.removePlayerFromTeam(t.mob.getScoreboardName(), team);
		}
	}

	private static BlockPos jitter(ServerLevel l, BlockPos pos) {
		BlockPos spot = findSpot(l, pos, 0, 4);
		return spot == null ? pos : spot;
	}

	/** Finds a standable air pocket in a ring around a point. Falls back to the point itself. */
	private static BlockPos findSpot(ServerLevel l, BlockPos center, int minR, int maxR) {
		RandomSource r = l.getRandom();
		for (int i = 0; i < 24; i++) {
			double a = r.nextDouble() * Math.PI * 2;
			double d = minR + r.nextDouble() * Math.max(1, maxR - minR);
			int x = center.getX() + (int) (Math.cos(a) * d);
			int z = center.getZ() + (int) (Math.sin(a) * d);
			if (!l.hasChunkAt(new BlockPos(x, center.getY(), z))) {
				continue;
			}
			for (int dy = 6; dy >= -6; dy--) {
				BlockPos pos = new BlockPos(x, center.getY() + dy, z);
				if (l.getBlockState(pos).isAir()
						&& l.getBlockState(pos.above()).isAir()
						&& l.getFluidState(pos).isEmpty()
						&& !l.getBlockState(pos.below()).isAir()
						&& l.getFluidState(pos.below()).isEmpty()) {
					return pos;
				}
			}
		}
		return center;
	}

	// ---- per-mob behaviour, runs twice a second ----

	private static void tickMobs() {
		Iterator<Tracked> it = tracked.iterator();
		while (it.hasNext()) {
			Tracked t = it.next();
			Mob m = t.mob;
			if (m.isRemoved() || !m.isAlive()) {
				release(t);
				it.remove();
				continue;
			}
			if (!(m.level() instanceof ServerLevel l)) {
				continue;
			}
			if (tick % 20 == 0) {
				retarget(l, t);
			}
			LivingEntity target = m.getTarget();
			if (tick < t.nextAbility || target == null || !target.isAlive()) {
				continue;
			}
			double dist = m.distanceTo(target);
			switch (t.faction) {
				case T_OGRE -> {
					if (dist < 7) {
						stomp(l, t);
						t.nextAbility = tick + 90 + l.getRandom().nextInt(60);
					}
				}
				case T_KNIGHT -> {
					if (dist < 10) {
						forcePush(l, t, target);
						t.nextAbility = tick + 70 + l.getRandom().nextInt(40);
					}
				}
				case T_BRAWLER -> {
					if (dist < 4) {
						rush(l, t, target);
						t.nextAbility = tick + 60 + l.getRandom().nextInt(30);
					}
				}
				default -> { }
			}
		}
	}

	/** Mostly they chase the nearest rival faction, otherwise the player. Fights break out on their own. */
	private static void retarget(ServerLevel l, Tracked t) {
		Mob m = t.mob;
		RandomSource r = l.getRandom();
		LivingEntity current = m.getTarget();
		if (current != null && current.isAlive() && r.nextInt(3) != 0) {
			return;
		}
		Mob best = null;
		double bestDist = 20 * 20;
		for (Tracked other : tracked) {
			if (other.faction.equals(t.faction) || other.mob.isRemoved() || other.mob.level() != l) {
				continue;
			}
			double d = m.distanceToSqr(other.mob);
			if (d < bestDist) {
				bestDist = d;
				best = other.mob;
			}
		}
		if (best != null && r.nextInt(100) < 65) {
			m.setTarget(best);
			return;
		}
		Player nearest = l.getNearestPlayer(m, 40);
		if (nearest != null) {
			m.setTarget(nearest);
		}
	}

	private static boolean sameFaction(LivingEntity e, String faction) {
		return e.getTags().contains(faction);
	}

	private static void stomp(ServerLevel l, Tracked t) {
		Mob m = t.mob;
		l.sendParticles(ParticleTypes.POOF, m.getX(), m.getY() + 0.2, m.getZ(), 40, 2.0, 0.1, 2.0, 0.1);
		l.playSound(null, m.getX(), m.getY(), m.getZ(), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 2.0F, 0.5F);
		for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, m.getBoundingBox().inflate(4.0, 1.5, 4.0),
				e -> e != m && !sameFaction(e, t.faction))) {
			e.hurt(l.damageSources().mobAttack(m), 3.0F);
			e.setDeltaMovement(e.getDeltaMovement().add(0, 0.7, 0));
			e.hurtMarked = true;
			if (e instanceof ServerPlayer sp) {
				shake(sp, 12, 3.0F);
			}
		}
	}

	private static void forcePush(ServerLevel l, Tracked t, LivingEntity target) {
		Mob m = t.mob;
		Vec3 dir = target.position().subtract(m.position());
		dir = new Vec3(dir.x, 0, dir.z).normalize();
		target.setDeltaMovement(dir.x * 1.7, 0.55, dir.z * 1.7);
		target.hurtMarked = true;
		l.sendParticles(ParticleTypes.ELECTRIC_SPARK, m.getX(), m.getY() + 1.2, m.getZ(), 30, 0.6, 0.6, 0.6, 0.3);
		l.playSound(null, m.getX(), m.getY(), m.getZ(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 1.0F, 1.7F);
	}

	private static void rush(ServerLevel l, Tracked t, LivingEntity target) {
		Mob m = t.mob;
		m.setCustomName(Component.literal("RUSH! RUSH! RUSH!").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
		for (int i = 0; i < 10; i++) {
			schedule(i, () -> {
				if (m.isRemoved() || !m.isAlive() || !target.isAlive() || m.distanceTo(target) > 5) {
					return;
				}
				target.invulnerableTime = 0;
				target.hurt(l.damageSources().mobAttack(m), 1.5F);
				l.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + 1.0, target.getZ(), 6, 0.3, 0.4, 0.3, 0.3);
				l.playSound(null, target.getX(), target.getY(), target.getZ(),
						SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.HOSTILE, 1.0F, 0.8F + l.getRandom().nextFloat() * 0.5F);
			});
		}
		schedule(14, () -> {
			if (!m.isRemoved()) {
				m.setCustomName(t.baseName);
			}
		});
	}

	// =====================================================================
	//  Player powers
	// =====================================================================

	/** Bound to the G key. Infinite ammo. */
	public static void throwPoop(ServerPlayer p) {
		PlayerState s = states.computeIfAbsent(p.getUUID(), id -> newState(p));
		if (tick - s.lastPoop < 4 || p.isSpectator()) {
			return;
		}
		s.lastPoop = tick;
		ServerLevel l = p.serverLevel();
		PoopProjectile.throwFrom(l, p);
		l.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PUFFER_FISH_BLOW_OUT, SoundSource.PLAYERS, 0.8F, 0.6F);
		l.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 0.8F, 0.5F);
	}

	/** The Spirit Fist's barrage: 36 ticks of punches in a cone in front of you. */
	public static void startBarrage(ServerPlayer p) {
		ServerLevel l = p.serverLevel();
		final int total = 36;
		for (int i = 0; i < total; i++) {
			final int index = i;
			schedule(i, () -> punch(p, l, index, total));
		}
	}

	private static void punch(ServerPlayer p, ServerLevel l, int index, int total) {
		if (p.isRemoved() || !p.isAlive()) {
			return;
		}
		boolean last = index == total - 1;
		Vec3 look = p.getLookAngle();
		Vec3 eye = p.getEyePosition();
		boolean hit = false;
		for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(4.5),
				e -> e != p && e.isAlive())) {
			Vec3 to = e.getEyePosition().subtract(eye);
			double dist = to.length();
			if (dist > 0.01 && dist < 4.5 && to.scale(1.0 / dist).dot(look) > 0.55) {
				e.invulnerableTime = 0;
				e.hurt(l.damageSources().playerAttack(p), last ? 8.0F : 2.0F);
				if (last) {
					e.setDeltaMovement(look.x * 2.2, 0.5, look.z * 2.2);
					e.hurtMarked = true;
				}
				hit = true;
			}
		}
		Vec3 front = eye.add(look.scale(1.8));
		l.sendParticles(ParticleTypes.CRIT, front.x, front.y, front.z, 4, 0.5, 0.4, 0.5, 0.2);
		if (index % 3 == 0) {
			l.sendParticles(ParticleTypes.ENCHANTED_HIT, front.x, front.y, front.z, 6, 0.6, 0.5, 0.6, 0.3);
			l.playSound(null, p.getX(), p.getY(), p.getZ(),
					hit ? SoundEvents.PLAYER_ATTACK_STRONG : SoundEvents.PLAYER_ATTACK_SWEEP,
					SoundSource.PLAYERS, 1.0F, 0.8F + l.getRandom().nextFloat() * 0.6F);
		}
		if (index % 4 == 0) {
			p.displayClientMessage(Component.literal(last ? "FINISHER!!" : (index % 8 == 0 ? "RUSH! RUSH!" : "RUSH RUSH RUSH!"))
					.withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD), true);
		}
		if (last) {
			l.sendParticles(ParticleTypes.EXPLOSION, front.x, front.y, front.z, 2, 0.3, 0.3, 0.3, 0);
			shake(p, 8, 2.0F);
		}
	}
}
