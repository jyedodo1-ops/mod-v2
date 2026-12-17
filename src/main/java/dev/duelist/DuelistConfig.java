package dev.duelist;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

/** Simple JSON config stored at config/duelist.json. Restart the game/server to apply changes. */
public class DuelistConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static DuelistConfig instance = new DuelistConfig();

	// --- Knockback -------------------------------------------------------------------------
	/** 1.0 = vanilla knockback, 0.0 = none. Applied to melee hits made with a sword. */
	public double swordKnockbackMultiplier = 0.4;
	/** If true, only attackers holding a sword in their main hand get the reduced knockback. */
	public boolean onlySwords = true;

	// --- Parry -----------------------------------------------------------------------------
	public boolean parryEnabled = true;
	/** How long the parry stays active after right-clicking, in ticks (20 ticks = 1 second). */
	public int parryWindowTicks = 8;
	/** Cooldown after a whiffed parry (counted after the window ends). */
	public int parryCooldownTicks = 30;
	/** Short cooldown after a successful parry, as a reward for good timing. */
	public int parrySuccessCooldownTicks = 6;
	/** Knockback strength applied to the attacker on a successful parry. */
	public double parryAttackerKnockback = 0.6;
	/** Attacker must be within this cone in front of you. 1 = dead ahead, 0 = 90 degrees, -1 = anywhere. */
	public double parryMinDot = 0.0;
	/** Also reset a player attacker's attack-strength meter on a successful parry. */
	public boolean parryResetsAttackerCooldown = true;
	/** Parry arrows and other projectiles too, knocking them back the way you're looking. */
	public boolean parryProjectiles = true;
	/** How far around you (in blocks) incoming projectiles are caught during the window. */
	public double projectileParryReach = 3.0;
	/** Speed of a deflected projectile relative to how fast it arrived. */
	public double projectileDeflectSpeedScale = 1.0;

	public static DuelistConfig get() {
		return instance;
	}

	public static void load() {
		Path path = FabricLoader.getInstance().getConfigDir().resolve("duelist.json");
		if (Files.exists(path)) {
			try (Reader reader = Files.newBufferedReader(path)) {
				DuelistConfig loaded = GSON.fromJson(reader, DuelistConfig.class);
				if (loaded != null) {
					instance = loaded;
				}
			} catch (Exception e) {
				Duelist.LOGGER.warn("Could not read duelist.json, using defaults", e);
			}
		}
		instance.sanitize();
		// Write back so new options appear in existing files.
		try (Writer writer = Files.newBufferedWriter(path)) {
			GSON.toJson(instance, writer);
		} catch (IOException e) {
			Duelist.LOGGER.warn("Could not write duelist.json", e);
		}
	}

	private void sanitize() {
		swordKnockbackMultiplier = Math.max(0.0, swordKnockbackMultiplier);
		parryWindowTicks = Math.max(1, parryWindowTicks);
		parryCooldownTicks = Math.max(0, parryCooldownTicks);
		parrySuccessCooldownTicks = Math.max(0, parrySuccessCooldownTicks);
		parryAttackerKnockback = Math.max(0.0, parryAttackerKnockback);
		parryMinDot = Math.max(-1.0, Math.min(1.0, parryMinDot));
	}
}
