# Third-Party Notices

This project is licensed under the **GNU Lesser General Public License,
version 3 only** (`LGPL-3.0-only`).

- `LICENSE` — full text of the GNU Lesser General Public License v3.
- `LICENSE-GPL-3.0.txt` — full text of the GNU General Public License v3,
  whose terms the LGPLv3 incorporates by reference.

The complete corresponding source code of this project is published at
<https://github.com/THE-RED-K/Difficulty-Overhaul>.

---

## Farsighted Mobs

Part of the follow-range ("mob detection range") handling in this project is
adapted from **Farsighted Mobs**.

- Author: Sindarin27
- Source: <https://github.com/Sindarin27/farsighted-mobs>
- License: GNU Lesser General Public License v3.0 only (`LGPL-3.0-only`)
- Copyright: Copyright (c) 2020 Sindarin27
- Project page: <https://modrinth.com/mod/farsighted-mobs>

### Affected files

- `src/main/java/dev/difficultyoverhaul/FollowRangeHelper.java`
- `src/main/java/dev/difficultyoverhaul/mixin/NearestAttackableTargetGoalMixin.java`
- `src/main/java/dev/difficultyoverhaul/mixin/MobMixin.java`
  (the follow-range section of `finalizeSpawn` only)

### What was taken from Farsighted Mobs

The technique of raising a mob's `FOLLOW_RANGE` attribute after it spawns, and
then rebuilding the already-constructed targeting conditions of
`NearestAttackableTargetGoal` by reaching the goal's private `targetConditions`
field through a Mixin `@Accessor`, so that mobs actually use the new range.
This corresponds to the accessor plus goal-refresh helper found in the upstream
project (`FollowTargetGoalAccessor` / `GoalSelectorAccessor`, and the follow-range
refresh logic of the Forge 1.16.5 "1.1" release).

### What was changed

- Ported from Yarn (Fabric 1.16.5) names to Mojang mappings for Forge 1.20.1 and
  NeoForge 1.21.1.
- The follow range is no longer a static per-mob config value: it is taken from
  this mod's per-difficulty-mode configuration.
- The refresh iterates the live goal set instead of copying it into a new list.
- Only `Monster` mobs are affected, the attribute is only ever raised (never
  lowered), and the work happens at the end of `finalizeSpawn` instead of on an
  entity-join event.

These files remain under `LGPL-3.0-only`; all other code in this project is
Copyright (c) 2026 THE_RED_K and is distributed under the same license as part
of this project.
