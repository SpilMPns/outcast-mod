# OUTCAST 0.6.0

Minecraft 1.21.1 · Fabric · Java 21

OUTCAST turns the world into a hostile place for the player, with harassment, social rejection, theft, village retaliation, and escalating pursuit.

## Implemented systems

- Nearby mobs can start a harassment session; one mob approaches and performs 4–5 kick attempts.
- Ordinary harassment cannot reduce player health below 2 hearts.
- Sneaking near a threatening mob switches the player model into a defensive curled pose; the bully still completes the session.
- Other nearby mobs watch, hold a phone when possible, and comment.
- Attacking the bully starts escalation: nearby mobs pursue the player and new mobs can join the pursuit.
- Llamas, including trader llamas, use the vanilla spit projectile against nearby players.
- Ender Dragon, Wither, and Warden are prioritized during escalation and use a larger attack range.
- Villagers and wandering traders refuse interaction/trading.
- The dirty phone item opens a GUI. Messages arrive every five minutes and include insults, threats, and coercive in-game messages. Up to 100 received messages are stored locally; the history can be scrolled.
- One 10% inventory-theft roll occurs per harassment session. If successful, a mob takes one item and the player receives a temporary prone-style knockdown.
- Mobs can take one item from registered player-placed chests. Chest ownership is saved with the world; both halves of a newly placed double chest are registered.
- Player-planted wheat, carrots, potatoes, beetroot, pumpkin, melon, torchflower, and pitcher crops are tracked. Nearby mobs are assigned to different crops and sent to destroy them.
- Attempting to break or interact with unowned village crops can trigger village retaliation.
- Village detection uses Minecraft meeting-point POIs and nearby villagers. The resident search area was widened to include more of the village population.
- Breaking likely village structures or accessing an unowned village chest can trigger the message “ИЗГОЙ МНОГО СЕБЕ ПОЗВОЛЯЕТ” and a village-wide retaliation event.
- Hitting a villager in a recognized village starts the ordinary village retaliation. Hitting a villager again while the crowd is active escalates it: residents stop holding back and the punishment can become lethal.
- Mining blocks produces a random insult.

## Known limitations

- Curling and knockdown are render/pose approximations, not full physical ragdoll animations.
- Boss participation is integrated into escalation, but each boss's native movement and attack AI differs; this is not a custom boss fight.
- Village ownership is inferred from meeting-point POIs and nearby villagers; this is not an exact ownership map. Player-built structures inside the inferred area can still be treated as village property.
- The resident search radius is wider but still heuristic; unusually large villages or distant residents may fall outside it.
- Only chests placed through normal player block placement are registered as player-owned. Existing/generated/command-placed chests are not automatically claimed; double-chest handling still needs in-game verification.
- Chest thieves currently require an empty main hand and take one item per cooldown.
- Crop ownership is limited to supported vanilla crops and planting items.
- Phone history is stored locally on the client and is not synchronized between computers.
- CI confirms compilation and JAR structure, not that every mechanic has been verified in a live Minecraft session.

## Build

Requires Java 21. Run `gradle build`; the distributable JAR is created in `build/libs/`. GitHub Actions builds and verifies the JAR on each push.

## Downloads and file verification

Download the JAR from the **Assets** section of an OUTCAST GitHub Release:
https://github.com/SpilMPns/outcast-mod/releases

Each release includes a `.sha256` checksum generated from the exact JAR that was published. On Windows PowerShell, verify it with:

```powershell
Get-FileHash .\outcast-<version>.jar -Algorithm SHA256
```

Compare the displayed hash with the matching `.jar.sha256` asset. A matching hash confirms byte-for-byte identity; it does not certify how Chrome or antivirus software will classify the file.
