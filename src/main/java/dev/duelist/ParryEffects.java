package dev.duelist;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** Server-sent vanilla particles and sounds for the parry: a slash arc, then a flash + ring on impact. */
final class ParryEffects {
	private ParryEffects() {
	}

	/** Player's view axes: right and up, both perpendicular to the look direction. */
	private static Vec3[] axes(Vec3 look) {
		Vec3 right = look.cross(new Vec3(0, 1, 0));
		if (right.lengthSqr() < 1.0E-6) {
			right = new Vec3(1, 0, 0);
		}
		right = right.normalize();
		Vec3 up = right.cross(look).normalize();
		return new Vec3[] {right, up};
	}

	/** White vertical slash arc just in front of the player, played when the parry starts. */
	static void slash(ServerLevel level, ServerPlayer player) {
		Vec3 look = player.getLookAngle();
		Vec3[] a = axes(look);
		Vec3 origin = player.getEyePosition();
		for (int i = 0; i < 14; i++) {
			double angle = Math.toRadians(-65 + i * 10);
			Vec3 p = origin
					.add(look.scale(1.8 * Math.cos(angle)))
					.add(a[1].scale(1.6 * Math.sin(angle)))
					.add(a[0].scale(0.45));
			level.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 1, 0.0, 0.0, 0.0, 0.0);
		}
		level.playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.8F, 1.5F);
	}

	/** White starburst, a ring of sparks facing the player, and a few dark smoke puffs. */
	static void impact(ServerLevel level, ServerPlayer player, Vec3 at) {
		Vec3[] a = axes(player.getLookAngle());

		// Starburst
		level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 24, 0.12, 0.12, 0.12, 0.2);
		level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 12, 0.2, 0.2, 0.2, 0.4);
		level.sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);

		// Ring
		int points = 20;
		double radius = 0.55;
		for (int i = 0; i < points; i++) {
			double t = (Math.PI * 2.0 * i) / points;
			Vec3 p = at.add(a[0].scale(radius * Math.cos(t))).add(a[1].scale(radius * Math.sin(t)));
			level.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 1, 0.0, 0.0, 0.0, 0.0);
		}

		// Smoke
		level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 5, 0.2, 0.2, 0.2, 0.02);

		level.playSound(null, at.x, at.y, at.z, SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.0F, 1.6F);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 0.7F, 1.2F);
	}
}
