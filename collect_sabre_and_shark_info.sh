#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="/home/quivee/IdeaProjects/Purpur-QitB"
OUT="$HOME/Desktop/qitb_sabre_shark_snapshot.txt"

if [[ ! -d "$PROJECT_DIR" ]]; then
  echo "ERROR: Project directory not found: $PROJECT_DIR"
  exit 1
fi

{
  echo "=========================================="
  echo "QitB Sabre & Shark Snapshot ($(date -Iseconds))"
  echo "=========================================="
  echo ""

  dump_file() {
    local label="$1"
    local file="$2"
    if [[ -n "$file" && -f "$file" ]]; then
      echo "=========================================="
      echo "FILE: $label ($file)"
      echo "=========================================="
      cat "$file"
      echo ""
    else
      echo "--- NOT FOUND: $label ---"
      echo ""
    fi
  }

  echo "--- MATCHING SABRE / SHARK / HADAL FILES ---"
  find "$PROJECT_DIR/src/main" -type f \( \
    -iname "*sabre*" -o -iname "*saber*" -o -iname "*rift_shark*" -o -iname "*RiftShark*" \
    -o -iname "*relay_crate*" -o -iname "*RelayCrate*" -o -iname "*hadal*" \
  \) | sort
  echo ""

  for f in $(find "$PROJECT_DIR/src/main" -type f \( \
    -iname "*sabre*.java" -o -iname "*saber*.java" -o -iname "*sabre*.json" -o -iname "*saber*.json" \
    -o -iname "RiftSharkEntity.java" -o -iname "RiftRelayCrateBlock.java" \
    -o -iname "HadalRiftArmorItem.java" -o -iname "ModArmorMaterials.java" \
  \) | sort); do
    dump_file "$(basename "$f")" "$f"
  done

  dump_file "ModItems.java" "$PROJECT_DIR/src/main/java/com/qitb/qitbcommand/ModItems.java"
  dump_file "ModCreativeTabs.java" "$PROJECT_DIR/src/main/java/com/qitb/qitbcommand/ModCreativeTabs.java"
  dump_file "rift_shark loot table" "$PROJECT_DIR/src/main/resources/data/qitbcommand/loot_table/entities/rift_shark.json"
  dump_file "rift_shark loot tables" "$PROJECT_DIR/src/main/resources/data/qitbcommand/loot_tables/entities/rift_shark.json"
} > "$OUT"

echo "Saved snapshot to: $OUT"
ls -lh "$OUT"