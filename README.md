# Duelist

A server-side Fabric mod for **Minecraft 1.21.11** (Java 21) that adds sword parrying and softer sword knockback.

- **Parry:** right-click with a sword. You slash (white arc trail) and a short parry window opens (default 8 ticks, 0.4 s). During the window:
  - a melee hit from the front is cancelled and the attacker is shoved back;
  - arrows and other projectiles coming from the front are knocked back the way you're looking.

  A successful parry gives a white starburst, a ring of sparks and a few smoke puffs, and a quick cooldown reset. Whiff the timing and you wait out a longer cooldown.
- **Softer sword knockback:** melee hits made with a sword push targets back only 40% as far as vanilla.

Inspired by a combat-system demo by @SAMEHADADDEV on X. This is an independent implementation of the general mechanics (parry, deflect, reduced knockback) using vanilla particles and sounds. No code or assets from their project. Credit them if you share it.

It needs **Fabric API**. Everything runs on the server (no mixins, no client code), so a dedicated server needs the jar and clients don't.

Not included: the custom first-person sword pose from the video. That needs client-side rendering code.

## Build

```
gradle wrapper --gradle-version 9.2.1   # once, if there's no gradlew yet (or let IntelliJ import the project)
./gradlew build
```

The jar lands in `build/libs/duelist-1.1.0.jar`. Drop it in `mods/`. For a dev client: `./gradlew runClient`.

## Config (`config/duelist.json`, created on first launch, restart to apply)

| Option | Default | Meaning |
|---|---|---|
| `swordKnockbackMultiplier` | 0.4 | 1.0 is vanilla, 0.0 is none |
| `onlySwords` | true | Only reduce knockback when the attacker holds a sword |
| `parryEnabled` | true | Turn the parry off entirely |
| `parryWindowTicks` | 8 | How long the parry is active |
| `parryCooldownTicks` | 30 | Cooldown after a missed parry |
| `parrySuccessCooldownTicks` | 6 | Cooldown after a successful parry |
| `parryAttackerKnockback` | 0.6 | How hard a melee attacker is shoved back |
| `parryMinDot` | 0.0 | Facing cone: 1 dead ahead, 0 = 90 degrees, -1 anywhere |
| `parryResetsAttackerCooldown` | true | Reset a player attacker's swing meter |
| `parryProjectiles` | true | Parry arrows and other projectiles |
| `projectileParryReach` | 3.0 | Blocks around you where projectiles are caught |
| `projectileDeflectSpeedScale` | 1.0 | Deflected projectile speed vs. arrival speed |
