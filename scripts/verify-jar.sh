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
  "com/spilmpns/outcast/OutcastMod.class"
  "com/spilmpns/outcast/MobBehaviorSystem.class"
  "com/spilmpns/outcast/mixin/LlamaSpitInvoker.class"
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

    def read_json(name):
        try:
            return json.loads(jar.read(name))
        except Exception as exc:
            raise SystemExit(f"Invalid or missing JSON in {name}: {exc}")

    metadata = read_json("fabric.mod.json")
    common = read_json("outcast.mixins.json")
    client = read_json("outcast.client.mixins.json")

    if metadata.get("id") != "outcast" or metadata.get("version") != version:
        raise SystemExit("fabric.mod.json id/version mismatch")
    if "LlamaSpitInvoker" not in common.get("mixins", []):
        raise SystemExit("LlamaSpitInvoker missing from common mixin config")
    for name in ("BipedCurlPoseMixin", "PlayerCurlPoseMixin"):
        if name not in client.get("client", []):
            raise SystemExit(f"{name} missing from client mixin config")

    # A config may use a refmap, but if it does the referenced file must be
    # present in this exact distributable. These mixins use intermediary
    # method selectors and direct remapped field references.
    for config_name, config in (
        ("outcast.mixins.json", common),
        ("outcast.client.mixins.json", client),
    ):
        refmap = config.get("refmap")
        if refmap and refmap not in names:
            raise SystemExit(f"{config_name} references missing refmap {refmap}")

print("Mod metadata and mixin configs: valid")
PY

javap -v -classpath "$JAR" com.spilmpns.outcast.mixin.LlamaSpitInvoker > /tmp/outcast-llama-invoker.txt
javap -v -classpath "$JAR" com.spilmpns.outcast.client.mixin.PlayerCurlPoseMixin > /tmp/outcast-player-mixin.txt
javap -v -classpath "$JAR" com.spilmpns.outcast.client.mixin.BipedCurlPoseMixin > /tmp/outcast-biped-mixin.txt
grep -Fq 'method_6792' /tmp/outcast-llama-invoker.txt
grep -Fq 'method_17087' /tmp/outcast-player-mixin.txt
grep -Fq 'method_17087' /tmp/outcast-biped-mixin.txt
unzip -t "$JAR" >/dev/null

echo "Verified distributable: $JAR"
sha256sum "$JAR"
