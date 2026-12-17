package dev.duelist;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Duelist: softer sword knockback + a timed parry.
 *
 * Everything runs on the server through Fabric API events, so there are no mixins and no
 * client-side code. It works in singleplayer and on dedicated servers (clients do not need it).
 */
public class Duelist implements ModInitializer {
	public static final String MOD_ID = "duelist";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		DuelistConfig.load();
		// Parry registers first so a parried hit is cancelled before knockback tuning looks at it.
		ParryManager.register();
		KnockbackTuner.register();
		LOGGER.info("Duelist loaded: sword knockback x{}, parry window {} ticks",
				DuelistConfig.get().swordKnockbackMultiplier, DuelistConfig.get().parryWindowTicks);
	}
}
