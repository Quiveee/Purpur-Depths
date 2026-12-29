#!/usr/bin/env bash
set -euo pipefail

JAVA_DIR="src/main/java/com/qitb/qitbcommand"

python3 - <<'EOF'
import os
import re
import glob

JAVA_DIR = "src/main/java/com/qitb/qitbcommand"
files = sorted(glob.glob(os.path.join(JAVA_DIR, "*.java")))
assert files, f"No .java files found in {JAVA_DIR}"

# 1. Inspect ModItems.java to ensure all 4 petals + 3 new anemone block items exist
mod_items_path = os.path.join(JAVA_DIR, "ModItems.java")
assert os.path.exists(mod_items_path), f"Missing {mod_items_path}"
with open(mod_items_path, "r", encoding="utf-8") as f:
    mi = f.read()

dr_i = re.search(r"DeferredRegister\.Items\s+(\w+)\s*=", mi)
if dr_i:
    reg = dr_i.group(1)
    to_add = []
    for const, reg_id in (
        ("ANEMONE_PETALS", "anemone_petals"),
        ("CRIMSON_PETALS", "crimson_petals"),
        ("VIOLET_PETALS", "violet_petals"),
        ("EMERALD_PETALS", "emerald_petals"),
    ):
        if not re.search(rf"\b{const}\b", mi) and f'"{reg_id}"' not in mi:
            to_add.append(
                f'    public static final DeferredItem<Item> {const} = {reg}.registerSimpleItem("{reg_id}", new Item.Properties());'
            )
    for const, reg_id, b_const in (
        ("CRIMSON_ANEMONE_ITEM", "crimson_anemone", "CRIMSON_ANEMONE"),
        ("RIFT_ANEMONE_ITEM", "rift_anemone", "RIFT_ANEMONE"),
        ("KELP_ANEMONE_ITEM", "kelp_anemone", "KELP_ANEMONE"),
    ):
        if not re.search(rf"\b{const}\b", mi) and f'"{reg_id}"' not in mi:
            to_add.append(
                f'    public static final DeferredItem<net.minecraft.world.item.BlockItem> {const} = '
                f'{reg}.registerSimpleBlockItem("{reg_id}", ModBlocks.{b_const});'
            )
    if to_add:
        last = list(re.finditer(r"DeferredItem<[^>]+>\s+\w+\s*=[^;]+;", mi))
        ins = last[-1].end() if last else mi.find(";", dr_i.start()) + 1
        mi = mi[:ins] + "\n" + "\n".join(to_add) + "\n" + mi[ins:]
        with open(mod_items_path, "w", encoding="utf-8") as f:
            f.write(mi)
        print(f"Updated {mod_items_path} with {len(to_add)} missing item(s).")
    else:
        print(f"Verified {mod_items_path}: all petal and anemone block items already present.")

desired_entries = []
for const in ("ANEMONE_PETALS", "CRIMSON_PETALS", "VIOLET_PETALS", "EMERALD_PETALS"):
    if re.search(rf"\b{const}\b", mi):
        desired_entries.append((const, f"ModItems.{const}.get()"))

for const, b_const in (
    ("GLOW_ANEMONE_ITEM", "GLOW_ANEMONE"),
    ("CRIMSON_ANEMONE_ITEM", "CRIMSON_ANEMONE"),
    ("RIFT_ANEMONE_ITEM", "RIFT_ANEMONE"),
    ("KELP_ANEMONE_ITEM", "KELP_ANEMONE"),
):
    if re.search(rf"\b{const}\b", mi):
        desired_entries.append((const, f"ModItems.{const}.get()"))
    else:
        desired_entries.append((b_const, f"ModBlocks.{b_const}.get()"))

# 2. Find whichever file registers the CreativeModeTab (.displayItems or BuildCreativeModeTabContentsEvent)
patched_any = False

for path in files:
    with open(path, "r", encoding="utf-8") as f:
        src = f.read()

    # Case A: .displayItems((params, output) -> { ... })
    tab_m = re.search(r"\.displayItems\(\s*\([^,)]*,\s*(\w+)\s*\)\s*->\s*\{", src)
    if tab_m:
        out_var = tab_m.group(1)
        insert_at = tab_m.end()
        adds = []
        for sym, expr in desired_entries:
            if not re.search(rf"\baccept\([^)]*\b{sym}\b", src):
                adds.append(f"                {out_var}.accept({expr});")
        if adds:
            src = src[:insert_at] + "\n" + "\n".join(adds) + src[insert_at:]
            with open(path, "w", encoding="utf-8") as f:
                f.write(src)
            print(f"Patched creative tab in {path} (added {len(adds)} entries using '{out_var}.accept(...)')")
        else:
            print(f"Creative tab in {path} already contains all petals and anemones.")
        patched_any = True
        continue

    # Case B: BuildCreativeModeTabContentsEvent handler
    evt_m = re.search(r"BuildCreativeModeTabContentsEvent\s+(\w+)\s*\)\s*\{", src)
    if evt_m:
        evt_var = evt_m.group(1)
        accept_m = re.search(rf"\b{re.escape(evt_var)}\.accept\(", src[evt_m.end():])
        if accept_m:
            insert_at = evt_m.end() + accept_m.start()
            adds = []
            for sym, expr in desired_entries:
                if not re.search(rf"\baccept\([^)]*\b{sym}\b", src):
                    adds.append(f"{evt_var}.accept({expr});\n        ")
            if adds:
                src = src[:insert_at] + "".join(adds) + src[insert_at:]
                with open(path, "w", encoding="utf-8") as f:
                    f.write(src)
                print(f"Patched BuildCreativeModeTabContentsEvent in {path} (added {len(adds)} entries)")
            else:
                print(f"Event handler in {path} already contains all petals and anemones.")
            patched_any = True

if not patched_any:
    print("WARNING: Could not find .displayItems(...) or BuildCreativeModeTabContentsEvent in:")
    for p in files:
        print(f"  - {p}")
    raise SystemExit(1)
EOF

echo "Creative tab updated. Now run ./gradlew build and check the creative tab in-game."
