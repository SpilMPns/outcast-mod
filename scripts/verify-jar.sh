#!/usr/bin/env bash
set -euo pipefail

VERSION="$(sed -n 's/^mod_version=//p' gradle.properties)"
ARCHIVE="$(sed -n 's/^archives_base_name=//p' gradle.properties)"
JAR="${1:-build/libs/${ARCHIVE}-${VERSION}.jar}"

test -f "$JAR"
jar tf "$JAR" > /tmp/outcast-jar-contents.txt

required_entries=(
  "com/spilmpns/outcast/HarassmentStatePayload.class"
  "com/spilmpns/outcast/client/mixin/KeyboardInputLockMixin.class"
  "com/spilmpns/outcast/client/mixin/ClientInteractionLockMixin.class"
  "fabric.mod.json"
  "outcast.client.mixins.json"
  "com/spilmpns/outcast/OutcastMod.class"
  "com/spilmpns/outcast/MobBehaviorSystem.class"
  "com/spilmpns/outcast/client/mixin/BipedCurlPoseMixin.class"
  "com/spilmpns/outcast/client/mixin/PlayerCurlPoseMixin.class"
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
    if "outcast.client.mixins.json" not in mixins:
        raise SystemExit("Client mixin config missing from fabric.mod.json")
    if "outcast.mixins.json" in mixins:
        raise SystemExit("Obsolete common mixin config is still registered")

    for name in ("BipedCurlPoseMixin", "PlayerCurlPoseMixin", "KeyboardInputLockMixin", "ClientInteractionLockMixin"):
        if name not in client.get("client", []):
            raise SystemExit(f"{name} missing from client mixin config")

    refmap = client.get("refmap")
    if refmap and refmap not in names:
        raise SystemExit(f"Client mixin config references missing refmap {refmap}")

print("Mod metadata and client mixin config: valid")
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
