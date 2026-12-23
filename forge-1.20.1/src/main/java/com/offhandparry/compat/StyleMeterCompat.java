package com.offhandparry.compat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.text.DecimalFormat;
import java.util.function.Supplier;

import com.offhandparry.OffhandParry;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.fml.ModList;

/**
 * Optional bridge to RollingDice's S-Style Meter (mod id {@code style_meter}).
 *
 * <p>That mod is an MCreator project with no public API, so its per-player style data is reached
 * reflectively: {@code StyleMeterModVariables.PLAYER_VARIABLES} is a NeoForge data attachment and
 * its {@code PlayerVariables} holds the plain public fields that the mod's own bonuses (CRIT,
 * BLOCKED, ...) write to. A parry is awarded the same way: raise Combo, push a "PARRY" entry onto
 * the style bonus list and sync the result to the client, which renders it as "+ PARRY".</p>
 *
 * <p>Everything is guarded: if the mod is absent, or its internals ever change, parrying simply
 * works without the bonus.</p>
 */
public final class StyleMeterCompat {
	private static final String MOD_ID = "style_meter";
	private static final String VARIABLES_CLASS = "net.mcreator.style_meter.network.StyleMeterModVariables";

	/** Combo gained by a parry; a critical hit is worth 0.5 and a shield block 0.2. */
	private static final double PARRY_COMBO = 0.5D;
	/** Combo gained by boosting one of your own projectiles. */
	private static final double BOOST_COMBO = 0.5D;
	/** Combo gained by knocking a shield guard open with the knuckleblaster. */
	private static final double GUARD_BREAK_COMBO = 0.6D;
	/** Combo gained by hitting a mob with a parried anvil. */
	private static final double ANVILED_COMBO = 0.8D;
	/** Combo gained by punching a tall or health-bar mob without parrying it. */
	private static final double DISRESPECT_COMBO = 0.3D;
	/** Decay-timer time a parry buys, added on top of the current timer like the other bonuses. */
	private static final double PARRY_STACKING_TICKS = 60.0D;
	private static final double MAX_STACKING_TICKS = 259.0D;
	private static final double PARRY_PICKED_TICKS = 15.0D;
	private static final String PARRY = "PARRY";
	private static final String PROJECTILE_BOOST = "PROJECTILE BOOST";
	private static final String GUARD_BREAK = "GUARD BREAK";
	private static final String ANVILED = "ANVILED";
	private static final String DISRESPECT = "DISRESPECT";

	private static boolean unavailable;
	private static Object variablesSupplier;
	private static Method getData;
	private static Method syncPlayerVariables;

	private StyleMeterCompat() {
	}

	/** Awards a "+ PARRY" style bonus, if S-Style Meter is installed. */
	public static void onParry(ServerPlayer player) {
		award(player, PARRY, PARRY_COMBO);
	}

	/** Awards a "+ PROJECTILE BOOST" style bonus for parrying your own shot onward. */
	public static void onProjectileBoost(ServerPlayer player) {
		award(player, PROJECTILE_BOOST, BOOST_COMBO);
	}

	/** Awards a "+ GUARD BREAK" style bonus for knocking a shield open. */
	public static void onGuardBreak(ServerPlayer player) {
		award(player, GUARD_BREAK, GUARD_BREAK_COMBO);
	}

	/** Awards a "+ ANVILED" style bonus for hitting a mob with an anvil, whether or not it kills. */
	public static void onAnviled(ServerPlayer player) {
		award(player, ANVILED, ANVILED_COMBO);
	}

	/** Awards a "+ DISRESPECT" style bonus for punching a tall or health-bar mob without parrying it. */
	public static void onDisrespect(ServerPlayer player) {
		award(player, DISRESPECT, DISRESPECT_COMBO);
	}

	private static void award(ServerPlayer player, String label, double combo) {
		if (unavailable || !ModList.get().isLoaded(MOD_ID)) {
			return;
		}

		try {
			addBonus(player, label, combo);
		} catch (ReflectiveOperationException | RuntimeException exception) {
			unavailable = true;
			OffhandParry.LOGGER.warn("S-Style Meter parry bonus disabled: {}", exception.toString());
		}
	}

	private static void addBonus(ServerPlayer player, String label, double combo)
			throws ReflectiveOperationException {
		Object data = playerData(player);

		// Mirrors the style meter's own CRIT / BLOCKED bonus bookkeeping.
		setDouble(data, "RunOuts", 0.0D);
		setDouble(data, "StackingTimer", Math.min(MAX_STACKING_TICKS,
				PARRY_STACKING_TICKS + getDouble(data, "StackingTimer")));
		setDouble(data, "Combo", getDouble(data, "Combo") + combo);
		setDouble(data, "PickedTimer", PARRY_PICKED_TICKS);

		if (label.equals(getString(data, "LastKillType"))) {
			double repeats = getDouble(data, "RepeatCount") + 1.0D;
			setDouble(data, "RepeatCount", repeats);
			setString(data, "LastBuff1", label + " X" + new DecimalFormat("##").format(repeats));
		} else {
			setDouble(data, "RepeatCount", 1.0D);
			setString(data, "LastKillType", label);
			setString(data, "LastBuff5", getString(data, "LastBuff4"));
			setString(data, "LastBuff4", getString(data, "LastBuff3"));
			setString(data, "LastBuff3", getString(data, "LastBuff2"));
			setString(data, "LastBuff2", getString(data, "LastBuff1"));
			setString(data, "LastBuff1", label);
		}

		if (syncPlayerVariables == null) {
			syncPlayerVariables = data.getClass().getMethod("syncPlayerVariables", Entity.class);
		}

		syncPlayerVariables.invoke(data, player);
	}

	private static Object playerData(ServerPlayer player) throws ReflectiveOperationException {
		if (variablesSupplier == null) {
			variablesSupplier = variablesClass().getField("PLAYER_VARIABLES").get(null);
			getData = player.getClass().getMethod("getData", Supplier.class);
		}

		return getData.invoke(player, variablesSupplier);
	}

	private static Class<?> variablesClass() throws ClassNotFoundException {
		ClassLoader own = StyleMeterCompat.class.getClassLoader();

		try {
			return Class.forName(VARIABLES_CLASS, true, own);
		} catch (ClassNotFoundException ignored) {
			return Class.forName(VARIABLES_CLASS, true, Thread.currentThread().getContextClassLoader());
		}
	}

	private static Field field(Object data, String name) throws NoSuchFieldException {
		return data.getClass().getField(name);
	}

	private static double getDouble(Object data, String name) throws ReflectiveOperationException {
		return field(data, name).getDouble(data);
	}

	private static void setDouble(Object data, String name, double value) throws ReflectiveOperationException {
		field(data, name).setDouble(data, value);
	}

	private static String getString(Object data, String name) throws ReflectiveOperationException {
		Object value = field(data, name).get(data);
		return value == null ? "" : value.toString();
	}

	private static void setString(Object data, String name, String value) throws ReflectiveOperationException {
		field(data, name).set(data, value);
	}
}
