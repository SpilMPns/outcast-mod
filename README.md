# OUTCAST 0.7.0

Minecraft 1.21.1 · Fabric · Java 21

OUTCAST makes the world treat the player as an outcast: mobs harass the player, bystanders mock and film the event, villages reject the player, and retaliation can escalate.

## 0.7.0 milestone: mob personalities and player reactions

- Every nearby `MobEntity` can be selected as the active bully; there is one active bully per player.
- The active bully approaches, performs 4–5 kick attempts, and receives a species-family-specific taunt in chat. Unlisted and future mob types use a generic profile.
- Nearby mobs watch the event, temporarily hold a phone when possible, and add their own species-family-specific crowd comments.
- Llamas, including trader llamas, spit at nearby players through Minecraft's built-in `RangedAttackMob.shootAt` method.
- Ender Dragon, Wither, and Warden are prioritized during escalation.
- The player's defensive curled pose targets `PlayerEntityModel` directly, rather than relying on the base biped model's overridden method.
- Biped mobs that use the base biped angle method get a best-effort kick-leg animation.
- The unnecessary common Mixin was removed: llama behavior uses the public vanilla ranged-attack API, leaving only the client-side pose Mixins.
- A theft knockdown has an explicit timer, restores the prior swimming state more carefully, and is cleared if the player dies.
- If the bully already has an item in its main hand, it tries its offhand before dropping the stolen item.
- The second villager hit escalates punishment only when the target belongs to the currently active village crowd.

## Existing gameplay systems

- Ordinary harassment damage is capped so it cannot reduce the player below 2 hearts. A 10% roll per harassment session can instead steal one inventory item and trigger a temporary knockdown.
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
