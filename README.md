# OUTCAST 0.10.0

Minecraft 1.21.1 · Fabric · Java 21

OUTCAST makes the world treat the player as an outcast: mobs harass the player, bystanders mock and film the event, villages reject the player, and retaliation can escalate.

## 0.10.0 milestone: hard movement lock, animated curl and approach behavior

- The movement lock targets the concrete `KeyboardInput` implementation and clears server velocity at the start of each world tick. The player cannot slowly walk during the scene.
- Block breaking and block placement/interactions are blocked during a non-escalated bullying scene. Attacking the active bully remains available and triggers crowd retaliation.
- Nearby mobs and the bully are put into AI-disabled idle during the scene; their original AI-disabled state is restored when the scene ends or escalates.
- Each staged kick plays the player hurt animation and a hurt sound, but does not call the damage system or reduce health.
- Curling now blends smoothly into a compact protective pose: torso folds, head tucks, forearms shield it, knees draw inward, and breathing continues while held. The pose eases back out when Z is released.
- If the bully cannot make progress toward a player on a ledge or behind an obstacle for three seconds, it calls the player over; the player is guided by movement velocity, not teleported.
- Replaced the old phone icon with a custom 16×16 worn, cracked-screen pixel texture.

## 0.9.0 milestone: staged bullying and Z curl

- One nearby mob is selected as the bully. During the scene, the player is held in place and the bully's staged kicks do not deal damage.
- Without curling, the bully performs 20 staged kicks. Hold **Z** to curl up; the session then ends after 4–5 kicks. Releasing Z returns to the longer sequence.
- The active bully is kept out of vanilla target-based combat during the scene. Nearby bystanders stop, watch, hold a phone when possible, and periodically laugh/comment.
- Hitting the active bully is the explicit trigger for crowd retaliation. The nearby crowd then joins the escalation.
- Bully and bystander dialogue pools have been expanded to reduce repetition.
- Biped mob models receive a stronger raised-arm, leg-extension kick pose. Models with custom non-biped animation systems may not display this pose.

## Existing gameplay systems

- The staged bullying scene itself deals no health damage; kick feedback is visual/audio only. A 10% roll per harassment session can instead steal one inventory item and trigger a temporary knockdown.
- The ordinary bullying cooldown is 30 seconds after the scene ends.
- Attacking the active bully recruits nearby mobs and begins an uncapped pursuit that ends when the player is defeated.
- The dirty phone item opens a GUI. Messages arrive every five minutes and up to 100 notifications are stored locally and can be scrolled.
- Villagers and wandering traders refuse interaction/trading.
- Player-planted supported vanilla crops are tracked and mobs are sent to trample them. Village crops not planted by the player remain protected.
- Village offenses such as breaking likely village structures, accessing unowned village chests, or attempting to take village crops can trigger a mass resident retaliation.
- The first hit on a resident starts ordinary village punishment; hitting a resident again during that same crowd event escalates it.
- Player-placed chests are tracked as player property. Mobs can steal one item from an owned chest.
- Every block mined produces a short random insult.

## Known limitations

- Curling and knockdown are model-pose approximations, not full physical ragdoll physics.
- The biped kick animation applies only to mobs whose renderer uses the base `BipedEntityModel#setAngles`; species with their own model override may not show it.
- Species-specific dialogue is provided for major mob families; all other mob types use generic fallback lines.
- Bosses join the general escalation system, but their native movement and attack behavior remains their own.
- Village boundaries and resident membership are inferred from meeting-point POIs and nearby villagers, not from an exact structure-ownership map. Player-built blocks inside the inferred area may still be treated as village property.
- Only chests placed through normal player block placement are registered. Generated, command-placed, and pre-existing chests are not automatically claimed.
- Crop ownership is limited to supported vanilla crops and planting items.
- Phone history is stored locally on the client and is not synchronized between computers.
- GitHub Actions verifies compilation, JAR structure, client Mixin registration, and the llama ranged-attack call. It does not replace a live Minecraft launch and gameplay test.

## Build

Requires Java 21. Run `gradle clean build`. The distributable JAR is created in `build/libs/`.

## Downloads

GitHub Actions build artifacts are attached to each successful build:
https://github.com/SpilMPns/outcast-mod/actions

Published release assets are available when a version tag is published:
https://github.com/SpilMPns/outcast-mod/releases

Each published release includes a SHA-256 checksum. On Windows PowerShell, verify a downloaded JAR with:

```powershell
Get-FileHash .\outcast-<version>.jar -Algorithm SHA256
```
