package com.offhandparry;

import com.offhandparry.net.ArmSelectPayload;
import com.offhandparry.net.ArmSwapPayload;
import com.offhandparry.net.KnuckleBlastPayload;
import com.offhandparry.net.KnuckleReleasePayload;
import com.offhandparry.net.ParryHitPayload;
import com.offhandparry.net.ParryPayload;
import com.offhandparry.net.ThrowAnvilPayload;
import com.offhandparry.net.WhiplashPayload;
import com.offhandparry.net.WhiplashSpawnPayload;
import com.offhandparry.parry.AnvilParry;
import com.offhandparry.parry.ParryManager;
import com.offhandparry.parry.ProjectileWindup;
import com.offhandparry.particle.ParriableParticleOptions;
import com.nethermaysquake.compat.BelowlandCompat;
import com.nethermaysquake.compat.EthanPrime;
import com.nethermaysquake.compat.SisyphusPrime;
import com.nethermaysquake.net.DesolationConfirmPayload;
import com.nethermaysquake.net.DesolationConfirmedPayload;
import com.nethermaysquake.net.EthanAnimPayload;
import com.nethermaysquake.net.EthanMusicPayload;

import com.mojang.serialization.MapCodec;
import com.nethermaysquake.NetherMaySquake;

import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import org.slf4j.Logger;

/**
 * The arms half of Nether May Squake: the parry window, the Feedbacker, the Knuckleblaster and the
 * Whiplash.
 *
 * <p>It used to be its own mod ({@code offhandparry}); the resource namespace is left as it was, so
 * the sounds, arm textures, particle and damage types all keep working untouched. It is started by
 * {@link NetherMaySquake} rather than by its own {@code @Mod}.</p>
 */
public final class OffhandParry {
	/** Resource namespace of everything this half registers: sounds, textures, damage types. */
	public static final String NAMESPACE = "offhandparry";
	public static final Logger LOGGER = NetherMaySquake.LOGGER;

	public static final DeferredRegister<SoundEvent> SOUNDS =
			DeferredRegister.create(Registries.SOUND_EVENT, NAMESPACE);
	public static final DeferredHolder<SoundEvent, SoundEvent> PARRY_SOUND =
			SOUNDS.register("parry", () -> SoundEvent.createVariableRangeEvent(id("parry")));
	public static final DeferredHolder<SoundEvent, SoundEvent> INDICATOR_SOUND =
			SOUNDS.register("indicator", () -> SoundEvent.createVariableRangeEvent(id("indicator")));
	/** The blue flash of an attack that cannot be parried, such as an unparryable creeper blast. */
	public static final DeferredHolder<SoundEvent, SoundEvent> BLUE_FLASH =
			SOUNDS.register("blue_flash", () -> SoundEvent.createVariableRangeEvent(id("blue_flash")));
	/** The swing noise of a punch that caught nothing. */
	public static final DeferredHolder<SoundEvent, SoundEvent> PUNCH_SOUND =
			SOUNDS.register("punch", () -> SoundEvent.createVariableRangeEvent(id("punch")));
	/** The Feedbacker landing on a mob. */
	public static final DeferredHolder<SoundEvent, SoundEvent> PUNCH_MOB =
			SOUNDS.register("punch_mob", () -> SoundEvent.createVariableRangeEvent(id("punch_mob")));
	/** The Feedbacker landing on a block or anything that is not a mob. */
	public static final DeferredHolder<SoundEvent, SoundEvent> BLOCK_PUNCH_FEEDBACKER =
			SOUNDS.register("block_punch_feedbacker",
					() -> SoundEvent.createVariableRangeEvent(id("block_punch_feedbacker")));
	/** The Knuckleblaster landing on a mob. */
	public static final DeferredHolder<SoundEvent, SoundEvent> KNUCKLE_MOB_HIT =
			SOUNDS.register("knuckle_mob_hit",
					() -> SoundEvent.createVariableRangeEvent(id("knuckle_mob_hit")));
	/** The Knuckleblaster landing on a block or anything that is not a mob. */
	public static final DeferredHolder<SoundEvent, SoundEvent> BLOCK_PUNCH_KNUCKLEBLASTER =
			SOUNDS.register("block_punch_knuckleblaster",
					() -> SoundEvent.createVariableRangeEvent(id("block_punch_knuckleblaster")));
	/** The whiplash hitting something it cannot attach to, and a landed mace hit. */
	public static final DeferredHolder<SoundEvent, SoundEvent> WHIPLASH_CLINK =
			SOUNDS.register("whiplash_clink",
					() -> SoundEvent.createVariableRangeEvent(id("whiplash_clink")));
	/** The heavy swing of the knuckleblaster, whether or not it connects. */
	public static final DeferredHolder<SoundEvent, SoundEvent> KNUCKLE_PUNCH =
			SOUNDS.register("knuckle_punch", () -> SoundEvent.createVariableRangeEvent(id("knuckle_punch")));
	/** The knuckleblaster re-cocking itself while it cools down. */
	public static final DeferredHolder<SoundEvent, SoundEvent> KNUCKLE_RELOAD =
			SOUNDS.register("knuckle_reload", () -> SoundEvent.createVariableRangeEvent(id("knuckle_reload")));
	/** The shockwave the knuckleblaster leaves 0.7s after the punch. */
	public static final DeferredHolder<SoundEvent, SoundEvent> KNUCKLE_BLAST =
			SOUNDS.register("knuckle_blast", () -> SoundEvent.createVariableRangeEvent(id("knuckle_blast")));
	/** The whiplash spear leaving the arm. */
	public static final DeferredHolder<SoundEvent, SoundEvent> WHIPLASH_THROW =
			SOUNDS.register("whiplash_throw", () -> SoundEvent.createVariableRangeEvent(id("whiplash_throw")));
	/** The whoosh of the spear flying out; only as long as it takes to reach. */
	public static final DeferredHolder<SoundEvent, SoundEvent> WHIPLASH_WHOOSH =
			SOUNDS.register("whiplash_whoosh",
					() -> SoundEvent.createVariableRangeEvent(id("whiplash_whoosh")));
	/** The spear biting onto whatever it caught. */
	public static final DeferredHolder<SoundEvent, SoundEvent> WHIPLASH_CATCH =
			SOUNDS.register("whiplash_catch", () -> SoundEvent.createVariableRangeEvent(id("whiplash_catch")));
	/** The winch reeling in. */
	public static final DeferredHolder<SoundEvent, SoundEvent> WHIPLASH_PULL =
			SOUNDS.register("whiplash_pull", () -> SoundEvent.createVariableRangeEvent(id("whiplash_pull")));
	/** Ethan Prime's intro speech music. */
	public static final DeferredHolder<SoundEvent, SoundEvent> ETHAN_PRIME_INTRO =
			SOUNDS.register("ethan_prime_intro",
					() -> SoundEvent.createVariableRangeEvent(id("ethan_prime_intro")));
	/** Ethan Prime's boss fight theme song. */
	public static final DeferredHolder<SoundEvent, SoundEvent> ETHAN_PRIME_FIGHT =
			SOUNDS.register("ethan_prime_fight",
					() -> SoundEvent.createVariableRangeEvent(id("ethan_prime_fight")));
	/** Ethan Prime's distorted scream from the outro ("Agh!"). */
	public static final DeferredHolder<SoundEvent, SoundEvent> ETHAN_PRIME_SCREAM =
			SOUNDS.register("ethan_prime_scream",
					() -> SoundEvent.createVariableRangeEvent(id("ethan_prime_scream")));
	/** The complete spoken intro track, played together with the intro song. */
	public static final DeferredHolder<SoundEvent, SoundEvent> ETHAN_PRIME_INTRO_VOCALS =
			SOUNDS.register("ethan_prime_intro_vocals",
					() -> SoundEvent.createVariableRangeEvent(id("ethan_prime_intro_vocals")));
	/** The complete spoken death outro: "Agh!" and the three lines. */
	public static final DeferredHolder<SoundEvent, SoundEvent> ETHAN_PRIME_OUTRO =
			SOUNDS.register("ethan_prime_outro",
					() -> SoundEvent.createVariableRangeEvent(id("ethan_prime_outro")));
	/** Fight voice lines; each event picks one of its recorded takes. */
	public static final DeferredHolder<SoundEvent, SoundEvent> ETHAN_VOICE_THY_END =
			SOUNDS.register("ethan_voice_thy_end",
					() -> SoundEvent.createVariableRangeEvent(id("ethan_voice_thy_end")));
	public static final DeferredHolder<SoundEvent, SoundEvent> ETHAN_VOICE_PREPARE =
			SOUNDS.register("ethan_voice_prepare",
					() -> SoundEvent.createVariableRangeEvent(id("ethan_voice_prepare")));
	public static final DeferredHolder<SoundEvent, SoundEvent> ETHAN_VOICE_JUDGEMENT =
			SOUNDS.register("ethan_voice_judgement",
					() -> SoundEvent.createVariableRangeEvent(id("ethan_voice_judgement")));
	public static final DeferredHolder<SoundEvent, SoundEvent> ETHAN_VOICE_DIE =
			SOUNDS.register("ethan_voice_die",
					() -> SoundEvent.createVariableRangeEvent(id("ethan_voice_die")));
	public static final DeferredHolder<SoundEvent, SoundEvent> ETHAN_VOICE_CRUSH =
			SOUNDS.register("ethan_voice_crush",
					() -> SoundEvent.createVariableRangeEvent(id("ethan_voice_crush")));
	public static final DeferredHolder<SoundEvent, SoundEvent> ETHAN_VOICE_USELESS =
			SOUNDS.register("ethan_voice_useless",
					() -> SoundEvent.createVariableRangeEvent(id("ethan_voice_useless")));
	public static final DeferredHolder<SoundEvent, SoundEvent> ETHAN_VOICE_WEAK =
			SOUNDS.register("ethan_voice_weak",
					() -> SoundEvent.createVariableRangeEvent(id("ethan_voice_weak")));
	public static final DeferredHolder<SoundEvent, SoundEvent> ETHAN_VOICE_HURT =
			SOUNDS.register("ethan_voice_hurt",
					() -> SoundEvent.createVariableRangeEvent(id("ethan_voice_hurt")));
	/** Pheely Prime's intro speech music. */
	public static final DeferredHolder<SoundEvent, SoundEvent> PHEELY_PRIME_INTRO =
			SOUNDS.register("pheely_prime_intro",
					() -> SoundEvent.createVariableRangeEvent(id("pheely_prime_intro")));
	/** Pheely Prime's fight theme. */
	public static final DeferredHolder<SoundEvent, SoundEvent> PHEELY_PRIME_FIGHT =
			SOUNDS.register("pheely_prime_fight",
					() -> SoundEvent.createVariableRangeEvent(id("pheely_prime_fight")));
	public static final DeferredHolder<SoundEvent, SoundEvent> PHEELY_PRIME_INTRO_VOCALS =
			SOUNDS.register("pheely_prime_intro_vocals",
					() -> SoundEvent.createVariableRangeEvent(id("pheely_prime_intro_vocals")));
	public static final DeferredHolder<SoundEvent, SoundEvent> PHEELY_PRIME_THIS_PRISON =
			SOUNDS.register("pheely_prime_this_prison",
					() -> SoundEvent.createVariableRangeEvent(id("pheely_prime_this_prison")));
	public static final DeferredHolder<SoundEvent, SoundEvent> PHEELY_PRIME_OUTRO_VOCALS =
			SOUNDS.register("pheely_prime_outro_vocals",
					() -> SoundEvent.createVariableRangeEvent(id("pheely_prime_outro_vocals")));
	public static final DeferredHolder<SoundEvent, SoundEvent> PHEELY_PRIME_LAUGH =
			SOUNDS.register("pheely_prime_laugh",
					() -> SoundEvent.createVariableRangeEvent(id("pheely_prime_laugh")));
	public static final DeferredHolder<SoundEvent, SoundEvent> PHEELY_VOICE_YOU_CANT_ESCAPE =
			SOUNDS.register("pheely_voice_you_cant_escape",
					() -> SoundEvent.createVariableRangeEvent(id("pheely_voice_you_cant_escape")));
	public static final DeferredHolder<SoundEvent, SoundEvent> PHEELY_VOICE_DESTROY =
			SOUNDS.register("pheely_voice_destroy",
					() -> SoundEvent.createVariableRangeEvent(id("pheely_voice_destroy")));
	public static final DeferredHolder<SoundEvent, SoundEvent> PHEELY_VOICE_BE_GONE =
			SOUNDS.register("pheely_voice_be_gone",
					() -> SoundEvent.createVariableRangeEvent(id("pheely_voice_be_gone")));
	public static final DeferredHolder<SoundEvent, SoundEvent> PHEELY_VOICE_THIS_WILL_HURT =
			SOUNDS.register("pheely_voice_this_will_hurt",
					() -> SoundEvent.createVariableRangeEvent(id("pheely_voice_this_will_hurt")));
	public static final DeferredHolder<SoundEvent, SoundEvent> PHEELY_VOICE_NICE_TRY =
			SOUNDS.register("pheely_voice_nice_try",
					() -> SoundEvent.createVariableRangeEvent(id("pheely_voice_nice_try")));
	public static final DeferredHolder<SoundEvent, SoundEvent> PHEELY_VOICE_YES_THAT_SIT =
			SOUNDS.register("pheely_voice_yes_that_sit",
					() -> SoundEvent.createVariableRangeEvent(id("pheely_voice_yes_that_sit")));
	public static final DeferredHolder<SoundEvent, SoundEvent> PHEELY_VOICE_KEEP_THEM_COMING =
			SOUNDS.register("pheely_voice_keep_them_coming",
					() -> SoundEvent.createVariableRangeEvent(id("pheely_voice_keep_them_coming")));

	public static final DeferredRegister<ParticleType<?>> PARTICLES =
			DeferredRegister.create(Registries.PARTICLE_TYPE, NAMESPACE);
	/** The "parryable attack" icon that pops up in front of a shooter's face. */
	public static final DeferredHolder<ParticleType<?>, ParticleType<ParriableParticleOptions>> PARRIABLE =
			PARTICLES.register("parriable", () -> new ParticleType<>(false) {
				@Override
				public MapCodec<ParriableParticleOptions> codec() {
					return ParriableParticleOptions.CODEC;
				}

				@Override
				public StreamCodec<? super RegistryFriendlyByteBuf, ParriableParticleOptions> streamCodec() {
					return ParriableParticleOptions.STREAM_CODEC;
				}
			});

	private OffhandParry() {
	}

	public static void init(IEventBus modBus) {
		SOUNDS.register(modBus);
		PARTICLES.register(modBus);

		modBus.addListener(OffhandParry::registerPayloads);

		NeoForge.EVENT_BUS.addListener(OffhandParry::onLevelTick);
		NeoForge.EVENT_BUS.addListener(OffhandParry::onServerTick);
		NeoForge.EVENT_BUS.addListener(OffhandParry::onServerStopped);
		NeoForge.EVENT_BUS.addListener(OffhandParry::onPlayerLogin);
		NeoForge.EVENT_BUS.addListener(OffhandParry::onPlayerRespawn);
		NeoForge.EVENT_BUS.addListener(OffhandParry::onStartTracking);
		NeoForge.EVENT_BUS.addListener(OffhandParry::onEntityJoinLevel);
		NeoForge.EVENT_BUS.addListener(OffhandParry::onProjectileImpact);
		NeoForge.EVENT_BUS.addListener(OffhandParry::onIncomingDamage);
		NeoForge.EVENT_BUS.addListener(BelowlandCompat::scaleVanillaBossDamage);
		NeoForge.EVENT_BUS.addListener(AnvilParry::onIncomingDamage);
		NeoForge.EVENT_BUS.addListener(EthanPrime::onServerTick);
		NeoForge.EVENT_BUS.addListener(EthanPrime::onExplosionDetonate);
		NeoForge.EVENT_BUS.addListener(EthanPrime::onLivingDeath);
		NeoForge.EVENT_BUS.addListener(EthanPrime::onIncomingDamage);
		NeoForge.EVENT_BUS.addListener(EthanPrime::onLivingDamagePost);
		NeoForge.EVENT_BUS.addListener(EthanPrime::onRegisterCommands);
		NeoForge.EVENT_BUS.addListener(EthanPrime::onPlayerRespawn);
		NeoForge.EVENT_BUS.addListener(SisyphusPrime::onServerTick);
		NeoForge.EVENT_BUS.addListener(SisyphusPrime::onEntityJoin);
		NeoForge.EVENT_BUS.addListener(SisyphusPrime::onBlockPlaced);
		NeoForge.EVENT_BUS.addListener(SisyphusPrime::onLivingDeath);
		NeoForge.EVENT_BUS.addListener(SisyphusPrime::onIncomingDamage);
		NeoForge.EVENT_BUS.addListener(SisyphusPrime::onLivingDamagePost);
		NeoForge.EVENT_BUS.addListener(SisyphusPrime::onPlayerRespawn);

		if (FMLEnvironment.dist.isClient()) {
			com.offhandparry.client.OffhandParryClient.init(modBus);
		}
	}

	public static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath(NAMESPACE, path);
	}

	private static void registerPayloads(RegisterPayloadHandlersEvent event) {
		PayloadRegistrar registrar = event.registrar("1");

		registrar.playToServer(ParryPayload.TYPE, ParryPayload.STREAM_CODEC, (payload, context) -> {
			context.enqueueWork(() -> {
				if (context.player() instanceof ServerPlayer player) {
					ParryManager.requestParry(player, payload.arm());
				}
			});
		});

		// Swapping arms without punching, so the other clients can repaint that player's arm.
		registrar.playToServer(ArmSwapPayload.TYPE, ArmSwapPayload.STREAM_CODEC, (payload, context) -> {
			context.enqueueWork(() -> {
				if (context.player() instanceof ServerPlayer player) {
					ParryManager.requestSwap(player, payload.arm());
				}
			});
		});

		// The whiplash key: the server aims it, latches it, and does the pulling itself.
		registrar.playToServer(WhiplashPayload.TYPE, WhiplashPayload.STREAM_CODEC,
				(payload, context) -> {
					context.enqueueWork(() -> {
						if (context.player() instanceof ServerPlayer player) {
							if (payload.cancel()) {
								ParryManager.cancelWhiplash(player);
							} else {
								ParryManager.requestWhiplash(player);
							}
						}
					});
				});

		// Letting the punch button go before the blast cancels the knuckleblaster's shockwave.
		registrar.playToServer(KnuckleReleasePayload.TYPE, KnuckleReleasePayload.STREAM_CODEC,
				(payload, context) -> {
					context.enqueueWork(() -> {
						if (context.player() instanceof ServerPlayer player) {
							ParryManager.releaseKnuckle(player);
						}
					});
				});

		// The shockwave went off: the arm can jolt back and reload.
		registrar.playToClient(KnuckleBlastPayload.TYPE, KnuckleBlastPayload.STREAM_CODEC,
				(payload, context) -> {
					if (FMLEnvironment.dist.isClient()) {
						context.enqueueWork(() -> com.offhandparry.client.OffhandParryClient.onKnuckleBlast());
					}
				});

		// Registered on both sides (the server needs the codec to encode it); the body only runs client-side.
		registrar.playToClient(ParryHitPayload.TYPE, ParryHitPayload.STREAM_CODEC, (payload, context) -> {
			if (FMLEnvironment.dist.isClient()) {
				context.enqueueWork(() -> com.offhandparry.client.OffhandParryClient.onParriedHit(
						payload.deflect(), payload.arm()));
			}
		});

		// Everyone who can see the thrower gets the chain, so it shows in the world too.
		registrar.playToClient(WhiplashSpawnPayload.TYPE, WhiplashSpawnPayload.STREAM_CODEC,
				(payload, context) -> {
					if (FMLEnvironment.dist.isClient()) {
						context.enqueueWork(() -> com.offhandparry.client.WhiplashClient.onSpawn(payload));
					}
				});

		// Right click with an anvil item let go after charging: throw it as a falling anvil.
		registrar.playToServer(ThrowAnvilPayload.TYPE, ThrowAnvilPayload.STREAM_CODEC,
				(payload, context) -> {
					context.enqueueWork(() -> {
						if (context.player() instanceof ServerPlayer player) {
							AnvilParry.throwAnvil(player, payload.chargeTicks());
						}
					});
				});

		registrar.playToClient(ArmSelectPayload.TYPE, ArmSelectPayload.STREAM_CODEC, (payload, context) -> {
			if (FMLEnvironment.dist.isClient()) {
				context.enqueueWork(() -> com.offhandparry.client.ArmClientState.set(
						payload.player(), payload.arm()));
			}
		});

		// Desolation near Ethan's Ingot asks first before waking phase 2 Ethan.
		registrar.playToClient(DesolationConfirmPayload.TYPE, DesolationConfirmPayload.STREAM_CODEC,
				(payload, context) -> {
					if (FMLEnvironment.dist.isClient()) {
						context.enqueueWork(com.nethermaysquake.client.DesolationConfirmClient::open);
					}
				});

		registrar.playToServer(DesolationConfirmedPayload.TYPE, DesolationConfirmedPayload.STREAM_CODEC,
				(payload, context) -> {
					context.enqueueWork(() -> {
						if (context.player() instanceof ServerPlayer player) {
							BelowlandCompat.runDesolationConfirmed(player);
						}
					});
				});

		// Attack animation cue for Ethan Prime's humanoid model.
		registrar.playToClient(EthanAnimPayload.TYPE, EthanAnimPayload.STREAM_CODEC,
				(payload, context) -> {
					if (FMLEnvironment.dist.isClient()) {
						context.enqueueWork(() -> com.nethermaysquake.client.EthanAnimClient.play(payload));
					}
				});

		// Intro and fight music for Ethan Prime.
		registrar.playToClient(EthanMusicPayload.TYPE, EthanMusicPayload.STREAM_CODEC,
				(payload, context) -> {
					if (FMLEnvironment.dist.isClient()) {
						context.enqueueWork(() -> com.nethermaysquake.client.EthanMusicClient.handle(payload));
					}
				});
	}

	private static void onLevelTick(LevelTickEvent.Post event) {
		if (event.getLevel() instanceof ServerLevel level) {
			ProjectileWindup.tick(level);
		}
	}

	private static void onServerTick(ServerTickEvent.Post event) {
		ParryManager.tick();
	}

	/** Every projectile a player spawns is remembered here, so a parry can boost the latest one. */
	private static void onEntityJoinLevel(EntityJoinLevelEvent event) {
		// A projectile coming back with a loaded chunk is not a shot being fired, however young the
		// entity looks: loading a world brought an old arrow back as the player's "last shot" once.
		if (!event.getLevel().isClientSide() && !event.loadedFromDisk()) {
			ParryManager.rememberShot(event.getEntity());
			AnvilParry.onEntityJoin(event.getEntity());
		}
	}

	/**
	 * A boosted shot bursts on impact. Against a mob the vanilla hit is left alone, so the arrow's
	 * own damage still lands on top of the blast.
	 */
	private static void onProjectileImpact(ProjectileImpactEvent event) {
		Projectile projectile = event.getProjectile();

		if (!ParryManager.isBoostedProjectile(projectile)) {
			return;
		}

		boolean hitEntity = event.getRayTraceResult().getType() == HitResult.Type.ENTITY;

		if (!hitEntity) {
			event.setCanceled(true);
		}

		ParryManager.impactBoosted(projectile, !hitEntity);
	}

	/** Every parry type hits back at the configured multiple: riposte, reflected shot, TNT, boost. */
	private static void onIncomingDamage(LivingIncomingDamageEvent event) {
		ParryManager.scaleParriedDamage(event);
	}

	/** Nothing left over from an earlier session may keep a parry window open on join. */
	private static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
		if (event.getEntity() instanceof ServerPlayer player) {
			ParryManager.forgetPlayer(player);
			ParryManager.sendSelection(player, player);
		}
	}

	/** A respawned player starts with a full punch meter and no pending arm lock. */
	private static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
		if (event.getEntity() instanceof ServerPlayer player) {
			ParryManager.resetOnRespawn(player);
		}
	}

	/** A player who has just become visible gets the arm the other one has out. */
	private static void onStartTracking(PlayerEvent.StartTracking event) {
		if (event.getEntity() instanceof ServerPlayer viewer
				&& event.getTarget() instanceof ServerPlayer target) {
			ParryManager.sendSelection(viewer, target);
		}
	}

	private static void onServerStopped(ServerStoppedEvent event) {
		ParryManager.clear();
		ProjectileWindup.clear();
		dev.ultramovement.combat.MaceSpeedDamage.clear();
		EthanPrime.clear();
		SisyphusPrime.clear();
	}
}
