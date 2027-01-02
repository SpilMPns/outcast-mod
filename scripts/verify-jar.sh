#!/usr/bin/env bash
set -euo pipefail

VERSION="$(sed -n 's/^mod_version=//p' gradle.properties)"
ARCHIVE="$(sed -n 's/^archives_base_name=//p' gradle.properties)"
JAR="${1:-build/libs/${ARCHIVE}-${VERSION}.jar}"

test -f "$JAR"

# The rooftop trigger must validate the player's actual dimension, not reuse
# the school world with arbitrary coordinates from another dimension.
grep -Fq 'isPlayerPhysicallyOnRoof(player)' \
  src/main/java/com/spilmpns/outcast/RoofEventSystem.java &&
grep -Fq 'player.getServerWorld() == roofWorld' \
  src/main/java/com/spilmpns/outcast/RoofEventSystem.java &&
grep -Fq 'SchoolEventSystem.isOnRoof(roofWorld, player.getBlockPos())' \
  src/main/java/com/spilmpns/outcast/RoofEventSystem.java || {
    echo "Rooftop trigger is not checking the player's actual dimension" >&2
    exit 1
  }

# Keep rooftop participants from attacking NPCs or using items and blocks during the scene.
roof_lock_count=$(grep -F -c 'RoofEventSystem.isLockedOnRoof(roofPlayer)' \
  src/main/java/com/spilmpns/outcast/OutcastMod.java || true)
if [ "$roof_lock_count" -lt 5 ]; then
  echo "Rooftop interaction lock is missing from one or more player callbacks" >&2
  exit 1
fi
grep -Fq 'RoofEventSystem.isLockedOnRoof(player)' src/main/java/com/spilmpns/outcast/OutcastMod.java &&
grep -Fq 'SchoolEventSystem.isLocked(player)' src/main/java/com/spilmpns/outcast/OutcastMod.java &&
grep -Fq '|| RoofEventSystem.isLockedOnRoof(player)' src/main/java/com/spilmpns/outcast/MobBehaviorSystem.java &&
grep -Fq 'RoofEventSystem.isLockedOnRoof(owner)' src/main/java/com/spilmpns/outcast/TheftSystem.java || {
  echo "Parallel mob, harassment, or theft systems can interrupt the rooftop event" >&2
  exit 1
}

# Regression checks for event overlap and the rooftop's intentionally split controls:
# participants may move freely, but interaction callbacks must actually be locked.
grep -Fq '|| ShameEventSystem.hasPendingOrActiveEvent()) return;' \
  src/main/java/com/spilmpns/outcast/SchoolEventSystem.java || {
  echo "Automatic school lesson can overlap the plaza queue" >&2
  exit 1
}
grep -Fq 'WorldPhoneChoiceState.get(server.getOverworld()).getChoice() != null' \
  src/main/java/com/spilmpns/outcast/RoofEventSystem.java || {
  echo "Rooftop test scene can restart after the global phone outcome is committed" >&2
  exit 1
}
grep -Fq 'return player != null && PARTICIPANTS.contains(player.getUuid()) && isEventActive();' \
  src/main/java/com/spilmpns/outcast/RoofEventSystem.java || {
  echo "Rooftop participants are not protected from item/block/entity interactions" >&2
  exit 1
}

# Exactly one leader chooses for all participants. Each player's original
# ItemStack is snapshotted (preserving NBT/history) and restored on Samsung;
# the iPhone outcome is global and Bob receives the opposite phone.
grep -Fq 'private static UUID choiceLeaderId;' src/main/java/com/spilmpns/outcast/RoofEventSystem.java || {
  echo "A single rooftop decision-maker is not configured" >&2
  exit 1
}
grep -Fq 'beginPerformance(server, schoolWorld, roof, leader);' src/main/java/com/spilmpns/outcast/RoofEventSystem.java &&
grep -Fq 'if (pendingLeaderId == null) pendingLeaderId = player.getUuid();' src/main/java/com/spilmpns/outcast/RoofEventSystem.java || {
  echo "The first player reaching the roof is not assigned as the global decision-maker" >&2
  exit 1
}
grep -Fq '!choiceLeaderId.equals(chooserId)' src/main/java/com/spilmpns/outcast/RoofEventSystem.java || {
  echo "Non-leader players can still submit the rooftop choice" >&2
  exit 1
}
grep -Fq 'PERSONAL_PHONES.put(id, removePersonalPhone(player));' src/main/java/com/spilmpns/outcast/RoofEventSystem.java || {
  echo "Players' personal phone ItemStacks are not saved before removal" >&2
  exit 1
}
grep -Fq 'restorePersonalPhone(participant);' src/main/java/com/spilmpns/outcast/RoofEventSystem.java || {
  echo "Samsung choice does not restore each player's original phone" >&2
  exit 1
}
grep -Fq 'private static List<PhoneSlotSnapshot> removePersonalPhone' src/main/java/com/spilmpns/outcast/RoofEventSystem.java &&
grep -Fq 'new PhoneSlotSnapshot(slot, stack.copy())' src/main/java/com/spilmpns/outcast/RoofEventSystem.java &&
grep -Fq 'player.getInventory().setStack(slot, copy)' src/main/java/com/spilmpns/outcast/RoofEventSystem.java || {
  echo "Personal Samsung stacks are not restored to their original inventory slots" >&2
  exit 1
}
grep -Fq 'choiceLeaderId = candidate.getUuid();' src/main/java/com/spilmpns/outcast/RoofEventSystem.java || {
  echo "A leader disconnect can leave the global choice permanently blocked" >&2
  exit 1
}
grep -Fq 'enforceRoofPresence(server);' src/main/java/com/spilmpns/outcast/RoofEventSystem.java &&
grep -Fq 'movePhoneFighterToward(iphone, samsung);' src/main/java/com/spilmpns/outcast/RoofEventSystem.java &&
grep -Fq 'movePhoneFighterToward(samsung, iphone);' src/main/java/com/spilmpns/outcast/RoofEventSystem.java || {
  echo "Rooftop participants are not kept inside the arena or both phone fighters are not moved" >&2
  exit 1
}
grep -Fq 'giveIPhone(participant);' src/main/java/com/spilmpns/outcast/RoofEventSystem.java || {
  echo "iPhone choice does not give the iPhone to all participants" >&2
  exit 1
}
grep -Fq 'player.giveItemStack(new ItemStack(ModItems.BULLY_PHONE));' src/main/java/com/spilmpns/outcast/RoofEventSystem.java || {
  echo "Global iPhone assignment overwrites the player's held item instead of adding it to inventory" >&2
  exit 1
}
grep -Fq 'if (vanillaChoice && stack.isOf(ModItems.PHONE)) {' src/main/java/com/spilmpns/outcast/OutcastMod.java &&
grep -Fq 'boolean vanillaChoice = RoofEventSystem.isVanillaPlayer(player);' src/main/java/com/spilmpns/outcast/OutcastMod.java &&
grep -Fq 'stack.isOf(vanillaChoice ? ModItems.BULLY_PHONE : ModItems.PHONE)' src/main/java/com/spilmpns/outcast/OutcastMod.java || {
  echo "Players joining after the world choice can receive the wrong or duplicate phone" >&2
  exit 1
}
grep -Fq 'pos.getY() <= origin.getY() + 22' src/main/java/com/spilmpns/outcast/SchoolEventSystem.java || {
  echo "The top of the school roof is not protected" >&2
  exit 1
}
grep -Fq 'bobPhoneApplied = setBobPhone(player.getServer(), chooseIphone);' src/main/java/com/spilmpns/outcast/RoofEventSystem.java || {
  echo "Bob does not receive the phone opposite to the global choice" >&2
  exit 1
}
grep -Fq 'WorldPhoneChoiceState.get(player.getServer().getOverworld()).setChoice(chooseIphone);' src/main/java/com/spilmpns/outcast/RoofEventSystem.java &&
grep -Fq 'phoneChoiceState.getChoice()' src/main/java/com/spilmpns/outcast/RoofEventSystem.java || {
  echo "The global phone decision is not persisted for future players and server restarts" >&2
  exit 1
}
grep -Fq 'private static boolean setBobPhone(MinecraftServer server, boolean bobGetsSamsung)' src/main/java/com/spilmpns/outcast/RoofEventSystem.java || {
  echo "Bob's final phone assignment is missing" >&2
  exit 1
}
grep -Fq 'configurePhoneFighter(samsung,' src/main/java/com/spilmpns/outcast/RoofEventSystem.java || {
  echo "The shared Samsung fighter is not configured" >&2
  exit 1
}
grep -Fq 'spawnPhoneFighters(server, schoolWorld, roof)' \
  src/main/java/com/spilmpns/outcast/RoofEventSystem.java || {
    echo "Rooftop duel does not spawn phone fighter entities" >&2
    exit 1
  }
grep -Fq 'PhoneDuelModels.createModel' \
  src/client/java/com/spilmpns/outcast/client/mixin/MobNpcRendererMixin.java || {
    echo "Phone fighter renderer is not connected to its custom model" >&2
    exit 1
  }

# Phone-fighter arms overlap the handset chassis and use matching geometry.
grep -Fq 'ModelTransform.pivot(-3.9F, 3.8F, 0.0F)' \
  src/client/java/com/spilmpns/outcast/client/PhoneDuelModels.java &&
grep -Fq 'ModelTransform.pivot(3.9F, 3.8F, 0.0F)' \
  src/client/java/com/spilmpns/outcast/client/PhoneDuelModels.java &&
grep -Fq 'root.addChild("body", handset, ModelTransform.NONE);' \
  src/client/java/com/spilmpns/outcast/client/PhoneDuelModels.java &&
grep -Fq 'root.addChild("head", ModelPartBuilder.create(), ModelTransform.NONE);' \
  src/client/java/com/spilmpns/outcast/client/PhoneDuelModels.java || {
    echo "Phone fighter chassis or arm attachment geometry is incorrect" >&2
    exit 1
  }
grep -Fq 'movePhoneFighterToward(iphone, samsung);' \
  src/main/java/com/spilmpns/outcast/RoofEventSystem.java &&
grep -Fq 'movePhoneFighterToward(samsung, iphone);' \
  src/main/java/com/spilmpns/outcast/RoofEventSystem.java &&
grep -Fq 'target.damage(world.getDamageSources().mobAttack(attacker), 1.0F)' \
  src/main/java/com/spilmpns/outcast/RoofEventSystem.java || {
    echo "Phone fighters do not approach and strike each other at melee range" >&2
    exit 1
  }
grep -Fq 'if (iphoneHealth > 0 && samsungHealth > 0) return;' \
  src/main/java/com/spilmpns/outcast/RoofEventSystem.java || {
    echo "Phone duel can stall when only one fighter is defeated" >&2
    exit 1
  }

# A failed phone-entity spawn must still advance to the draw/choice sequence.
sed -n '/private static void startPhoneBattle/,/private static void tickPhoneBattle/p' \
  src/main/java/com/spilmpns/outcast/RoofEventSystem.java | grep -F 'drawPhase = true;' >/dev/null || {
    echo "Failed phone fighter spawn can strand rooftop participants" >&2
    exit 1
  }
sed -n '/private static void tickChoicePhase/,/private static boolean hasPendingPlayers/p' \
  src/main/java/com/spilmpns/outcast/RoofEventSystem.java | grep -F 'holdPlayer(player);' >/dev/null || {
    echo "Late rooftop choice participants are not held on the roof" >&2
    exit 1
  }
# The final rooftop choice must be made by picking up persistent ground items.
grep -Fq 'setNeverDespawn();' src/main/java/com/spilmpns/outcast/RoofEventSystem.java &&
grep -Fq 'beginPendingChoice();' src/main/java/com/spilmpns/outcast/RoofEventSystem.java &&
grep -Fq 'onGroundChoicePhonePickup(serverPlayer, item);' src/main/java/com/spilmpns/outcast/mixin/RoofChoicePhonePickupMixin.java &&
grep -Fq 'RoofChoicePhonePickupMixin' src/main/resources/outcast.mixins.json &&
grep -Fq 'private static void commitPhoneChoice' src/main/java/com/spilmpns/outcast/RoofEventSystem.java || {
  echo "Persistent physical phone pickup choice is missing" >&2
  exit 1
}
# The four previously missing rooftop/school features must ship together.
grep -Fq 'WorldPhoneSnapshotState.get(player.getServer().getOverworld()).save' \
  src/main/java/com/spilmpns/outcast/RoofEventSystem.java &&
grep -Fq 'WorldPhoneSnapshotState.get(player.getServer().getOverworld()).remove' \
  src/main/java/com/spilmpns/outcast/RoofEventSystem.java &&
grep -Fq 'WorldPhoneSnapshotState.class' <(jar tf "$JAR") || {
  echo "Durable per-player phone snapshots are missing" >&2
  exit 1
}
grep -Fq 'BobOutcastSystem.register();' src/main/java/com/spilmpns/outcast/OutcastMod.java &&
grep -Fq 'outcast_bob_is_outcast' src/main/java/com/spilmpns/outcast/BobOutcastSystem.java &&
grep -Fq 'SchoolNpcEntity bob = findBob(world);' src/main/java/com/spilmpns/outcast/BobOutcastSystem.java &&
grep -Fq 'getEntitiesByClass(SchoolNpcEntity.class' src/main/java/com/spilmpns/outcast/BobOutcastSystem.java &&
grep -Fq 'BobOutcastSystem.class' <(jar tf "$JAR") || {
  echo "Bob does not receive the persistent outcast role" >&2
  exit 1
}
grep -Fq 'SoundEvents.ENTITY_GENERIC_EAT' src/main/java/com/spilmpns/outcast/SchoolEventSystem.java &&
grep -Fq '!(mob instanceof SchoolNpcEntity)' src/main/java/com/spilmpns/outcast/ShameEventSystem.java || {
  echo "Uncle's sound or school NPC isolation from plaza staging is missing" >&2
  exit 1
}

grep -Fq 'SchoolLocationState.get(server).setLocation(schoolWorld, origin);' src/main/java/com/spilmpns/outcast/SchoolEventSystem.java &&
grep -Fq 'LESSON_NPC_AI_STATES' src/main/java/com/spilmpns/outcast/SchoolEventSystem.java &&
grep -Fq 'isNpcPositionSafe(npc, schoolWorld, npc.getPos())' src/main/java/com/spilmpns/outcast/SchoolEventSystem.java &&
grep -Fq 'ShameArenaLocationState.get(server).setLocation(arenaWorld, arenaCenter);' src/main/java/com/spilmpns/outcast/ShameEventSystem.java || {
  echo "Persistent school/plaza locations or collision-safe NPC restoration are missing" >&2
  exit 1
}
grep -Fq 'if (RoofEventSystem.isVanillaPlayer(player)) {' src/main/java/com/spilmpns/outcast/OutcastMod.java &&
grep -Fq 'SchoolEventSystem.isProtected(schoolWorld, pos)) return false;' src/main/java/com/spilmpns/outcast/OutcastMod.java &&
grep -Fq 'SchoolEventSystem.isProtected(schoolWorld, clickedPos.offset(hitResult.getSide()))' src/main/java/com/spilmpns/outcast/OutcastMod.java &&
grep -Fq 'SchoolEventSystem.teleportNpcSafely(bob, schoolWorld' src/main/java/com/spilmpns/outcast/RoofEventSystem.java &&
grep -Fq 'ROOF_POSITIONS.put(id, new ReturnPoint(roofWorld, player.getPos()' src/main/java/com/spilmpns/outcast/RoofEventSystem.java &&
grep -Fq 'spawnNpcSafely(world, npc' src/main/java/com/spilmpns/outcast/SchoolEventSystem.java &&
grep -Fq 'SchoolLocationState.get(server).setLessonCompleted();' src/main/java/com/spilmpns/outcast/SchoolEventSystem.java &&
grep -Fq 'RoofEventSystem.isVanillaPlayer(player)' src/main/java/com/spilmpns/outcast/mixin/PlayerSleepRestrictionMixin.java &&
grep -Fq 'RoofEventSystem.isVanillaPlayer(player)' src/main/java/com/spilmpns/outcast/mixin/PlayerComfortRestrictionMixin.java || {
  echo "Vanilla choice isolation, school protection, or safe Bob roaming is missing" >&2
  exit 1
}
for character in 'Анна Волкова' 'Максим Орлов' 'София Белова' 'Даниил Крылов' \
                 'Ева Миронова' 'Илья Соколов' 'Мария Лебедева' 'Артём Фомин' \
                 'Кирилл Егоров' 'Алиса Павлова' 'Никита Жуков' 'Вера Смирнова' \
                 'Задира Боб' 'Учительница Елена' 'Дядька'; do
  grep -Fq "case \"$character\"" src/client/java/com/spilmpns/outcast/client/NpcHumanoidAvatars.java || {
    echo "Missing individualized school model geometry for $character" >&2
    exit 1
  }
done

jar tf "$JAR" > /tmp/outcast-jar-contents.txt

required_entries=(
  "com/spilmpns/outcast/HarassmentStatePayload.class"
  "com/spilmpns/outcast/client/mixin/KeyboardInputLockMixin.class"
  "fabric.mod.json"
  "outcast.client.mixins.json"
  "com/spilmpns/outcast/OutcastMod.class"
  "com/spilmpns/outcast/mixin/DamageTrackerDeathMessageMixin.class"
  "com/spilmpns/outcast/MobBehaviorSystem.class"
  "com/spilmpns/outcast/RoofEventSystem.class"
  "com/spilmpns/outcast/BobInvitePayload.class"
  "com/spilmpns/outcast/PhoneChoicePayload.class"
  "com/spilmpns/outcast/PhoneDuelPayload.class"
  "com/spilmpns/outcast/WorldPhoneChoiceState.class"
  "com/spilmpns/outcast/WorldPhoneSnapshotState.class"
  "com/spilmpns/outcast/SchoolLocationState.class"
  "com/spilmpns/outcast/ShameArenaLocationState.class"
  "com/spilmpns/outcast/BobOutcastSystem.class"
  "com/spilmpns/outcast/client/PhoneDuelModels.class"
  "assets/outcast/textures/entity/phone_iphone.png"
  "assets/outcast/textures/entity/phone_samsung.png"
  "assets/outcast/duel_models.json.gz"
  "assets/outcast/models/item/phone.json"
  "assets/outcast/models/item/bully_phone.json"
  "assets/outcast/textures/item/phone.png"
  "assets/outcast/textures/item/bully_phone.png"
  "com/spilmpns/outcast/client/mixin/BipedCurlPoseMixin.class"
  "com/spilmpns/outcast/client/mixin/PlayerCurlPoseMixin.class"
  "com/spilmpns/outcast/mixin/PlayerCurlDimensionsMixin.class"
  "com/spilmpns/outcast/mixin/RoofChoicePhonePickupMixin.class"
  "com/spilmpns/outcast/client/mixin/PlayerCurlDimensionsClientMixin.class"
)
for entry in "${required_entries[@]}"; do
  grep -Fxq "$entry" /tmp/outcast-jar-contents.txt || {
    echo "Missing required JAR entry: $entry" >&2
    exit 1
  }
done

python3 - "$JAR" "$VERSION" <<'PY'
import json
import sys
import zipfile

jar_path, version = sys.argv[1], sys.argv[2]
with zipfile.ZipFile(jar_path) as jar:
    names = set(jar.namelist())
    metadata = json.loads(jar.read("fabric.mod.json"))
    client = json.loads(jar.read("outcast.client.mixins.json"))

    if metadata.get("id") != "outcast" or metadata.get("version") != version:
        raise SystemExit("fabric.mod.json id/version mismatch")
    mixins = metadata.get("mixins", [])
    if "outcast.mixins.json" not in mixins:
        raise SystemExit("Common mixin config missing from fabric.mod.json")
    if "outcast.client.mixins.json" not in mixins:
        raise SystemExit("Client mixin config missing from fabric.mod.json")

    common = json.loads(jar.read("outcast.mixins.json"))
    if "DamageTrackerDeathMessageMixin" not in common.get("mixins", []):
        raise SystemExit("DamageTrackerDeathMessageMixin missing from common mixin config")
    if "PlayerCurlDimensionsMixin" not in common.get("mixins", []):
        raise SystemExit("Server curl collision dimensions mixin missing from common config")
    if "RoofChoicePhonePickupMixin" not in common.get("mixins", []):
        raise SystemExit("Ground phone pickup choice mixin missing from common config")

    for name in ("BipedCurlPoseMixin", "PlayerCurlPoseMixin",
                 "PlayerCurlDimensionsClientMixin", "KeyboardInputLockMixin"):
        if name not in client.get("client", []):
            raise SystemExit(f"{name} missing from client mixin config")

    refmap = client.get("refmap")
    if refmap and refmap not in names:
        raise SystemExit(f"Client mixin config references missing refmap {refmap}")

    # Verify all 15 named school skins and reject empty humanoid body parts.
    import re
    skin_source = open(
        "src/client/java/com/spilmpns/outcast/client/NpcSkinTextures.java",
        encoding="utf-8"
    ).read()
    model_source = open(
        "src/client/java/com/spilmpns/outcast/client/NpcHumanoidAvatars.java",
        encoding="utf-8"
    ).read()
    school_entries = re.findall(
        r'Map\.entry\("([^"]+)", "([^"]+)"\)', skin_source
    )
    if len(school_entries) != 15:
        raise SystemExit(f"Expected 15 named school NPC skins, found {len(school_entries)}")
    for character, texture_name in school_entries:
        texture = f"assets/outcast/textures/entity/npc/{texture_name}.png"
        if texture not in names:
            raise SystemExit(f"Missing packaged skin for {character}: {texture}")
        if jar.read(texture)[:8] != b"\x89PNG\r\n\x1a\n":
            raise SystemExit(f"Invalid school NPC PNG: {texture}")

    for part in ("cube(body,", "cube(rightArm,", "cube(leftArm,",
                 "cube(rightLeg,", "cube(leftLeg,"):
        if part not in model_source:
            raise SystemExit(f"School humanoid model is missing geometry for {part}")
    if "uncle_cloak_body" not in model_source:
        raise SystemExit("Uncle's cloak body geometry is missing")

    import struct
    for texture in (
        "assets/outcast/textures/entity/phone_iphone.png",
        "assets/outcast/textures/entity/phone_samsung.png",
    ):
        data = jar.read(texture)
        if data[:8] != b"\x89PNG\r\n\x1a\n":
            raise SystemExit(f"Invalid PNG signature: {texture}")
        dimensions = struct.unpack(">II", data[16:24])
        if dimensions != (64, 64):
            raise SystemExit(f"Unexpected phone fighter texture dimensions for {texture}: {dimensions}")

print("Mod metadata, mixins, and phone fighter textures: valid")
PY

javap -v -classpath "$JAR" com.spilmpns.outcast.MobBehaviorSystem > /tmp/outcast-mob-system.txt
javap -v -classpath "$JAR" com.spilmpns.outcast.client.mixin.PlayerCurlPoseMixin > /tmp/outcast-player-mixin.txt
javap -v -classpath "$JAR" com.spilmpns.outcast.client.mixin.BipedCurlPoseMixin > /tmp/outcast-biped-mixin.txt
# remapJar outputs intermediary names, so shootAt becomes method_7105.
grep -Fq 'method_7105' /tmp/outcast-mob-system.txt
grep -Fq 'method_17087' /tmp/outcast-player-mixin.txt
grep -Fq 'method_17087' /tmp/outcast-biped-mixin.txt
unzip -t "$JAR" >/dev/null

echo "Verified distributable: $JAR"
sha256sum "$JAR"
