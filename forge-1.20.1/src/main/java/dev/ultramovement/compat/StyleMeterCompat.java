package dev.ultramovement.compat;

import dev.ultramovement.UltraMovement;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.text.DecimalFormat;
import java.util.function.Supplier;

/**
 * Optional bridge to RollingDice's S-Style Meter (mod id {@code style_meter}).
 *
 * <p>That mod is an MCreator project with no public API, so its per-player style data is reached
 * reflectively: {@code StyleMeterModVariables.PLAYER_VARIABLES} is a NeoForge data attachment and
 * its {@code PlayerVariables} holds the plain public fields that the mod's own bonuses (CRIT,
 * BLOCKED, ...) write to. A slam kill is awarded the same way: raise Combo, push a "SLAMMED" entry
 * onto the style bonus list and sync the result to the client, which renders it as "+ SLAMMED".</p>
 *
 * <p>Everything is guarded: if the mod is absent, or its internals ever change, slamming simply
 * works without the bonus.</p>
 */
public final class StyleMeterCompat {
    private static final String MOD_ID = "style_meter";
    private static final String VARIABLES_CLASS = "net.mcreator.style_meter.network.StyleMeterModVariables";

    /** Combo gained by a slam kill; a critical hit is worth 0.5 and a shield block 0.2. */
    private static final double SLAM_COMBO = 0.6D;
    /** Decay-timer time a slam kill buys, added on top of the current timer like other bonuses. */
    private static final double SLAM_STACKING_TICKS = 60.0D;
    private static final double MAX_STACKING_TICKS = 259.0D;
    private static final double SLAM_PICKED_TICKS = 15.0D;
    private static final String SLAMMED = "SLAMMED";

    private static boolean unavailable;
    private static Object variablesSupplier;
    private static Method getData;
    private static Method syncPlayerVariables;

    private StyleMeterCompat() {
    }

    /** Awards a "+ SLAMMED" style bonus for a slam that finished a mob off, if the meter is installed. */
    public static void onSlammed(ServerPlayer player) {
        if (unavailable || !ModList.get().isLoaded(MOD_ID)) {
            return;
        }

        try {
            addBonus(player, SLAMMED, SLAM_COMBO);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            unavailable = true;
            UltraMovement.LOGGER.warn("S-Style Meter slam bonus disabled: {}", exception.toString());
        }
    }

    private static void addBonus(ServerPlayer player, String label, double combo)
            throws ReflectiveOperationException {
        Object data = playerData(player);

        // Mirrors the style meter's own CRIT / BLOCKED bonus bookkeeping.
        setDouble(data, "RunOuts", 0.0D);
        setDouble(data, "StackingTimer", Math.min(MAX_STACKING_TICKS,
                SLAM_STACKING_TICKS + getDouble(data, "StackingTimer")));
        setDouble(data, "Combo", getDouble(data, "Combo") + combo);
        setDouble(data, "PickedTimer", SLAM_PICKED_TICKS);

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
