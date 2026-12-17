package dev.duelist;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Scales down the knockback a melee hit adds to the victim's velocity.
 *
 * We remember the victim's velocity when damage is about to be dealt, then once vanilla has
 * applied damage + knockback we keep only a fraction of the velocity change.
 */
public final class KnockbackTuner {
	private static final Map<UUID, Vec3> VELOCITY_BEFORE = new HashMap<>();

	private KnockbackTuner() {
	}

	public static void register() {
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			if (shouldTune(source)) {
				VELOCITY_BEFORE.put(entity.getUUID(), entity.getDeltaMovement());
			}
			return true; // never cancels anything
		});

		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamageTaken, damageTaken, blocked) -> {
			Vec3 before = VELOCITY_BEFORE.remove(entity.getUUID());
			if (before == null) {
				return;
			}
			double multiplier = DuelistConfig.get().swordKnockbackMultiplier;
			Vec3 after = entity.getDeltaMovement();
			Vec3 scaled = before.add(after.subtract(before).scale(multiplier));
			entity.setDeltaMovement(scaled);
			// Make sure the adjusted velocity is what gets synced to clients.
			entity.hurtMarked = true;
		});

		// Entries only linger if a hit was cancelled by another mod; don't let them pile up.
		ServerTickEvents.END_SERVER_TICK.register(server -> VELOCITY_BEFORE.clear());
	}

	private static boolean shouldTune(DamageSource source) {
		if (DuelistConfig.get().swordKnockbackMultiplier == 1.0) {
			return false;
		}
		Entity attacker = source.getEntity();
		// Direct melee only: projectiles have a different direct entity than their owner.
		if (!(attacker instanceof LivingEntity livingAttacker) || source.getDirectEntity() != attacker) {
			return false;
		}
		return !DuelistConfig.get().onlySwords || livingAttacker.getMainHandItem().is(ItemTags.SWORDS);
	}
}
