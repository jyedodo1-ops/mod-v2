package dev.duelist;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Right-click with a sword to slash and open a short parry window. During the window:
 * - a melee hit from the front is cancelled and the attacker is shoved back;
 * - an arrow (or any projectile) that comes at you from the front is knocked back the way you're looking.
 * A successful parry gives a flash, ring and smoke, and your cooldown resets quickly. Whiff it and you wait.
 */
public final class ParryManager {
	/** Game tick (inclusive) until which the player's parry is active. */
	private static final Map<UUID, Long> PARRY_UNTIL = new HashMap<>();
	/** Game tick from which the player may start another parry. */
	private static final Map<UUID, Long> READY_AT = new HashMap<>();

	private ParryManager() {
	}

	public static void register() {
		UseItemCallback.EVENT.register(ParryManager::onUseItem);
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(ParryManager::onDamage);
		ServerTickEvents.END_SERVER_TICK.register(ParryManager::onTick);
	}

	private static boolean isParrying(UUID id, long now) {
		return now <= PARRY_UNTIL.getOrDefault(id, -1L);
	}

	private static boolean inFront(ServerPlayer player, Vec3 pos, double minDot) {
		double ax = pos.x - player.getX();
		double az = pos.z - player.getZ();
		double attackerLen = Math.sqrt(ax * ax + az * az);
		Vec3 look = player.getLookAngle();
		double lookLen = Math.sqrt(look.x * look.x + look.z * look.z);
		if (attackerLen < 1.0E-4 || lookLen < 1.0E-4) {
			return true;
		}
		return (ax * look.x + az * look.z) / (attackerLen * lookLen) >= minDot;
	}

	private static InteractionResult onUseItem(Player player, Level level, InteractionHand hand) {
		DuelistConfig cfg = DuelistConfig.get();
		if (!cfg.parryEnabled
				|| hand != InteractionHand.MAIN_HAND
				|| !(level instanceof ServerLevel serverLevel)
				|| !(player instanceof ServerPlayer serverPlayer)
				|| player.isSpectator()) {
			return InteractionResult.PASS;
		}

		ItemStack stack = player.getItemInHand(hand);
		if (!stack.is(ItemTags.SWORDS)) {
			return InteractionResult.PASS;
		}

		UUID id = player.getUUID();
		long now = serverLevel.getGameTime();
		if (now < READY_AT.getOrDefault(id, 0L)) {
			return InteractionResult.PASS; // still recovering
		}

		int total = cfg.parryWindowTicks + cfg.parryCooldownTicks;
		PARRY_UNTIL.put(id, now + cfg.parryWindowTicks);
		READY_AT.put(id, now + total);
		player.getCooldowns().addCooldown(stack, total); // shows the cooldown sweep on the hotbar slot

		ParryEffects.slash(serverLevel, serverPlayer);
		player.swing(hand, true);
		return InteractionResult.SUCCESS;
	}

	/** Catches projectiles in front of a parrying player before they land. */
	private static void onTick(MinecraftServer server) {
		DuelistConfig cfg = DuelistConfig.get();
		if (!cfg.parryEnabled || !cfg.parryProjectiles) {
			return;
		}
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!(player.level() instanceof ServerLevel level)) {
				continue;
			}
			long now = level.getGameTime();
			if (!isParrying(player.getUUID(), now) || !player.getMainHandItem().is(ItemTags.SWORDS)) {
				continue;
			}

			AABB box = player.getBoundingBox().inflate(cfg.projectileParryReach);
			List<Projectile> incoming = level.getEntitiesOfClass(Projectile.class, box,
					p -> p.getOwner() != player && p.getDeltaMovement().lengthSqr() > 0.04);
			for (Projectile projectile : incoming) {
				if (!inFront(player, projectile.position(), cfg.parryMinDot)) {
					continue;
				}
				// Knock it back the way the player is looking, and make it theirs.
				double speed = Math.max(projectile.getDeltaMovement().length(), 1.0) * cfg.projectileDeflectSpeedScale;
				projectile.setOwner(player);
				projectile.setDeltaMovement(player.getLookAngle().scale(speed));
				projectile.hurtMarked = true;
				succeed(player, level, projectile.position(), now);
				break;
			}
		}
	}

	private static boolean onDamage(LivingEntity entity, DamageSource source, float amount) {
		if (!(entity instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)) {
			return true;
		}

		long now = level.getGameTime();
		if (!isParrying(player.getUUID(), now) || !player.getMainHandItem().is(ItemTags.SWORDS)) {
			return true;
		}

		DuelistConfig cfg = DuelistConfig.get();
		Entity direct = source.getDirectEntity();
		Entity attacker = source.getEntity();

		// A projectile that got through the tick scan (very fast arrows, etc.).
		if (cfg.parryProjectiles && direct instanceof Projectile) {
			if (!inFront(player, direct.position(), cfg.parryMinDot)) {
				return true;
			}
			succeed(player, level, direct.position(), now);
			return false;
		}

		// Melee only: mob and player attacks, never explosions, fall damage, etc.
		boolean melee = source.is(DamageTypes.MOB_ATTACK)
				|| source.is(DamageTypes.MOB_ATTACK_NO_AGGRO)
				|| source.is(DamageTypes.PLAYER_ATTACK);
		if (!melee || !(attacker instanceof LivingEntity target) || direct != attacker) {
			return true;
		}
		if (!inFront(player, target.position(), cfg.parryMinDot)) {
			return true;
		}

		target.knockback(cfg.parryAttackerKnockback, player.getX() - target.getX(), player.getZ() - target.getZ());
		target.hurtMarked = true;
		if (cfg.parryResetsAttackerCooldown && target instanceof Player attackingPlayer) {
			attackingPlayer.resetAttackStrengthTicker();
		}

		Vec3 mid = new Vec3((player.getX() + target.getX()) / 2.0, player.getEyeY() - 0.2,
				(player.getZ() + target.getZ()) / 2.0);
		succeed(player, level, mid, now);
		return false; // cancel the hit: no damage, no knockback
	}

	private static void succeed(ServerPlayer player, ServerLevel level, Vec3 at, long now) {
		DuelistConfig cfg = DuelistConfig.get();
		UUID id = player.getUUID();
		PARRY_UNTIL.put(id, -1L);
		READY_AT.put(id, now + cfg.parrySuccessCooldownTicks);
		player.getCooldowns().addCooldown(player.getMainHandItem(), cfg.parrySuccessCooldownTicks);
		ParryEffects.impact(level, player, at);
		player.displayClientMessage(Component.literal("Parried!"), true);
	}
}
