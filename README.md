# OUTCAST 0.4.0

Minecraft 1.21.1 · Fabric · Java 21

OUTCAST turns the world into a hostile place for the player. The mod is built around harassment, social rejection, theft, and escalating retaliation.

## Implemented systems

- Nearby mobs can start a harassment session; one mob approaches and performs 4–5 kick attempts.
- Ordinary harassment cannot reduce player health below 2 hearts.
- Sneaking near a threatening mob switches the player model into a defensive curled pose; the bully still completes the session.
- Other nearby mobs watch, hold a phone when possible, and comment.
- Attacking the bully starts escalation: nearby mobs pursue the player and attack without the ordinary health floor.
- Llamas, including trader llamas, use the vanilla spit projectile against nearby players.
- Ender Dragon, Wither, and Warden are prioritized during escalation and use a larger attack range.
- Villagers and wandering traders refuse interaction/trading.
- The dirty phone item opens a GUI. Server messages arrive every five minutes and up to 100 received messages are stored locally in the client config.
- One 10% inventory-theft roll occurs per harassment session. If successful, a mob takes one item and the player receives a temporary prone-style knockdown.
- Mobs can take one item from registered player-placed chests. Chest ownership is saved with the world.
- Player-planted wheat, carrots, potatoes, beetroot, pumpkin, melon, torchflower, and pitcher crops are tracked. Nearby mobs are sent to destroy tracked crops.
- Breaking likely village structures/crops or accessing an unowned chest near villagers can trigger village retaliation. The player is moved to an open spot near the residents and the village-wide punishment begins.
- Mining blocks produces a random insult.

## Known limitations

- Curling and knockdown are render/pose approximations, not full physical ragdoll animations.
- Boss participation is integrated into escalation, but each boss's native movement and attack AI differs; this is not a custom boss fight.
- Village-property detection relies on nearby villagers and block-type heuristics. It can misclassify a player-built structure close to villagers.
- Only chests placed through normal player block placement are registered as player-owned. Existing/generated/command-placed chests are not automatically claimed; double-chest edge cases need in-game testing.
- Chest thieves currently require an empty main hand and take one item per cooldown. Their behavior needs in-game balance testing.
- Crop ownership is limited to the supported farmland crops above; it does not yet cover every plantable block in Minecraft.
- Phone history is stored locally on the client and is not synchronized between computers. The interface currently shows the latest visible messages without a full scrollable history view.
- CI confirms compilation and artifact creation, not that every mechanic has been verified in a live Minecraft session.

## Build

Requires Java 21. Run `gradle build`; the JAR is created in `build/libs/`. GitHub Actions also builds the mod on each push.
