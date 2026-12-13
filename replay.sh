#!/usr/bin/env bash
# Rebuilds out/ from fixtures/, documents/ and the catalog. No API key, no network.
#
#   ./replay.sh                       uses the committed catalog
#   ./replay.sh path/to/catalog.json  replays the same recordings against another catalog:
#                                     every recorded value is re-checked against it, and a value that
#                                     no longer passes, or a field the recordings do not cover,
#                                     comes out unknown with a note that says why.
set -euo pipefail
cd "$(dirname "$0")"

CATALOG="${1:-catalog/field_catalog.json}"
JAR="backend/target/case-intake.jar"

(cd backend && ./mvnw -q -DskipTests package)

java -jar "$JAR" pipeline --mode=replay \
  --catalog="$CATALOG" \
  --docs=documents,documents/stretch \
  --fixtures=fixtures \
  --out=out
