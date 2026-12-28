#!/usr/bin/env bash
set -euo pipefail

VERSION="$(sed -n 's/^mod_version=//p' gradle.properties)"
ARCHIVE="$(sed -n 's/^archives_base_name=//p' gradle.properties)"
JAR="${1:-build/libs/${ARCHIVE}-${VERSION}.jar}"

test -f "$JAR"
jar tf "$JAR" > /tmp/outcast-jar-contents.txt

required_entries=(
  "fabric.mod.json"
  "outcast.mixins.json"
  "outcast.client.mixins.json"
  "outcast-refmap.json"
  "outcast-client-refmap.json"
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
    def read_json(name):
        try:
            return json.loads(jar.read(name))
        except Exception as exc:
            raise SystemExit(f"Invalid or missing JSON in {name}: {exc}")

    metadata = read_json("fabric.mod.json")
    common = read_json("outcast.mixins.json")
    client = read_json("outcast.client.mixins.json")
    common_refmap = read_json("outcast-refmap.json")
    client_refmap = read_json("outcast-client-refmap.json")

    if metadata.get("id") != "outcast" or metadata.get("version") != version:
        raise SystemExit("fabric.mod.json id/version mismatch")
    if common.get("refmap") != "outcast-refmap.json":
        raise SystemExit("Common mixin config does not point to outcast-refmap.json")
    if client.get("refmap") != "outcast-client-refmap.json":
        raise SystemExit("Client mixin config does not point to outcast-client-refmap.json")
    if "LlamaSpitInvoker" not in common.get("mixins", []):
        raise SystemExit("LlamaSpitInvoker missing from common mixin config")
    client_mixins = client.get("client", [])
    for name in ("BipedCurlPoseMixin", "PlayerCurlPoseMixin"):
        if name not in client_mixins:
            raise SystemExit(f"{name} missing from client mixin config")

    if "method_6792" not in json.dumps(common_refmap):
        raise SystemExit("Common refmap lacks the LlamaEntity.spitAt intermediary mapping")
    if not isinstance(client_refmap, dict):
        raise SystemExit("Client refmap is not a JSON object")

print("Mixin configs and refmaps: valid")
PY

javap -v -classpath "$JAR" com.spilmpns.outcast.client.mixin.PlayerCurlPoseMixin > /tmp/outcast-player-mixin.txt
javap -v -classpath "$JAR" com.spilmpns.outcast.client.mixin.BipedCurlPoseMixin > /tmp/outcast-biped-mixin.txt
grep -Fq 'method_17087' /tmp/outcast-player-mixin.txt
grep -Fq 'method_17087' /tmp/outcast-biped-mixin.txt
unzip -t "$JAR" >/dev/null

echo "Verified distributable: $JAR"
sha256sum "$JAR"
