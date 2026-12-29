#!/usr/bin/env bash
set -euo pipefail

CF_DIR="src/main/resources/data/qitbcommand/worldgen/configured_feature"
PF_DIR="src/main/resources/data/qitbcommand/worldgen/placed_feature"
BM_DIR="src/main/resources/data/qitbcommand/neoforge/biome_modifier"

mkdir -p "$CF_DIR" "$PF_DIR" "$BM_DIR"

echo "=== Existing worldgen files before update ==="
ls -1 "$CF_DIR" "$PF_DIR" "$BM_DIR" 2>/dev/null || true

python3 - <<'EOF'
import json
import os
import glob

CF_DIR = "src/main/resources/data/qitbcommand/worldgen/configured_feature"
PF_DIR = "src/main/resources/data/qitbcommand/worldgen/placed_feature"
BM_DIR = "src/main/resources/data/qitbcommand/neoforge/biome_modifier"

CANONICAL_BM = {
    "spawn_glow_anemone.json",
    "spawn_kelp_anemone.json",
    "spawn_rift_anemone.json",
    "spawn_crimson_anemone.json",
    "spawn_hydro_vent.json",
}
TARGET_FEATURES = {
    "qitbcommand:glow_anemone_placed",
    "qitbcommand:kelp_anemone_placed",
    "qitbcommand:rift_anemone_placed",
    "qitbcommand:crimson_anemone_placed",
    "qitbcommand:hydro_vent_placed",
}

# Remove any stale duplicate biome modifiers referencing our 5 placed features under another filename
for path in glob.glob(os.path.join(BM_DIR, "*.json")):
    fname = os.path.basename(path)
    if fname in CANONICAL_BM:
        continue
    try:
        with open(path, "r", encoding="utf-8") as f:
            data = json.load(f)
        feats = data.get("features", [])
        if isinstance(feats, str):
            feats = [feats]
        if any(ft in TARGET_FEATURES for ft in feats):
            os.remove(path)
            print(f"Removed duplicate biome modifier: {path}")
    except Exception:
        pass

def write_json(path: str, obj: dict) -> None:
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")
    print(f"Wrote {path}")

def simple_waterlogged_block_cf(block_id: str) -> dict:
    return {
        "type": "minecraft:simple_block",
        "config": {
            "to_place": {
                "type": "minecraft:simple_state_provider",
                "state": {
                    "Name": block_id,
                    "Properties": {
                        "waterlogged": "true"
                    }
                }
            }
        }
    }

def water_on_sturdy_predicates() -> list[dict]:
    return [
        {
            "type": "minecraft:matching_fluids",
            "offset": [0, 0, 0],
            "fluids": "minecraft:water"
        },
        {
            "type": "minecraft:has_sturdy_face",
            "offset": [0, -1, 0],
            "direction": "up"
        }
    ]

# 1. Bioluminescent Anemone (glow_anemone): barren seabed with little to no vegetation
VEG_BARREN = [
    "minecraft:kelp",
    "minecraft:kelp_plant",
    "minecraft:seagrass",
    "minecraft:tall_seagrass",
    "minecraft:sea_pickle",
]
BARREN_OFFSETS = [
    [1, 0, 0], [-1, 0, 0], [0, 0, 1], [0, 0, -1], [0, 1, 0]
]
write_json(os.path.join(CF_DIR, "glow_anemone_patch.json"), simple_waterlogged_block_cf("qitbcommand:glow_anemone"))
write_json(os.path.join(PF_DIR, "glow_anemone_placed.json"), {
    "feature": "qitbcommand:glow_anemone_patch",
    "placement": [
        {"type": "minecraft:count", "count": 4},
        {"type": "minecraft:in_square"},
        {"type": "minecraft:heightmap", "heightmap": "OCEAN_FLOOR_WG"},
        {
            "type": "minecraft:block_predicate_filter",
            "predicate": {
                "type": "minecraft:all_of",
                "predicates": water_on_sturdy_predicates() + [
                    {
                        "type": "minecraft:not",
                        "predicate": {
                            "type": "minecraft:any_of",
                            "predicates": [
                                {
                                    "type": "minecraft:matching_blocks",
                                    "offset": off,
                                    "blocks": VEG_BARREN
                                }
                                for off in BARREN_OFFSETS
                            ]
                        }
                    }
                ]
            }
        },
        {"type": "minecraft:biome"}
    ]
})
write_json(os.path.join(BM_DIR, "spawn_glow_anemone.json"), {
    "type": "neoforge:add_features",
    "biomes": [
        "minecraft:deep_ocean",
        "minecraft:deep_cold_ocean",
        "minecraft:ocean",
        "minecraft:cold_ocean"
    ],
    "features": "qitbcommand:glow_anemone_placed",
    "step": "vegetal_decoration"
})

# 2. Kelp Anemone (kelp_anemone): nestled right next to kelp and seabed vegetation
VEG_NEAR = [
    "minecraft:kelp",
    "minecraft:kelp_plant",
    "minecraft:seagrass",
    "minecraft:tall_seagrass",
]
VEG_OFFSETS = [
    [1, 0, 0], [-1, 0, 0], [0, 0, 1], [0, 0, -1],
    [2, 0, 0], [-2, 0, 0], [0, 0, 2], [0, 0, -2],
]
write_json(os.path.join(CF_DIR, "kelp_anemone_patch.json"), simple_waterlogged_block_cf("qitbcommand:kelp_anemone"))
write_json(os.path.join(PF_DIR, "kelp_anemone_placed.json"), {
    "feature": "qitbcommand:kelp_anemone_patch",
    "placement": [
        {"type": "minecraft:count", "count": 6},
        {"type": "minecraft:in_square"},
        {"type": "minecraft:heightmap", "heightmap": "OCEAN_FLOOR_WG"},
        {
            "type": "minecraft:block_predicate_filter",
            "predicate": {
                "type": "minecraft:all_of",
                "predicates": water_on_sturdy_predicates() + [
                    {
                        "type": "minecraft:any_of",
                        "predicates": [
                            {
                                "type": "minecraft:matching_blocks",
                                "offset": off,
                                "blocks": VEG_NEAR
                            }
                            for off in VEG_OFFSETS
                        ]
                    }
                ]
            }
        },
        {"type": "minecraft:biome"}
    ]
})
write_json(os.path.join(BM_DIR, "spawn_kelp_anemone.json"), {
    "type": "neoforge:add_features",
    "biomes": [
        "minecraft:ocean",
        "minecraft:cold_ocean",
        "minecraft:lukewarm_ocean",
        "minecraft:deep_ocean",
        "minecraft:deep_cold_ocean"
    ],
    "features": "qitbcommand:kelp_anemone_placed",
    "step": "vegetal_decoration"
})

# 3. Rift Anemone (rift_anemone): abyssal depths from y = 10 down to bedrock (above_bottom: 1)
write_json(os.path.join(CF_DIR, "rift_anemone_patch.json"), simple_waterlogged_block_cf("qitbcommand:rift_anemone"))
write_json(os.path.join(PF_DIR, "rift_anemone_placed.json"), {
    "feature": "qitbcommand:rift_anemone_patch",
    "placement": [
        {"type": "minecraft:count", "count": 10},
        {"type": "minecraft:in_square"},
        {
            "type": "minecraft:height_range",
            "height": {
                "type": "minecraft:uniform",
                "min_inclusive": {"above_bottom": 1},
                "max_inclusive": {"absolute": 10}
            }
        },
        {
            "type": "minecraft:environment_scan",
            "direction_of_search": "down",
            "max_steps": 12,
            "target_condition": {
                "type": "minecraft:all_of",
                "predicates": water_on_sturdy_predicates()
            },
            "allowed_search_condition": {
                "type": "minecraft:matching_fluids",
                "offset": [0, 0, 0],
                "fluids": "minecraft:water"
            }
        },
        {
            "type": "minecraft:block_predicate_filter",
            "predicate": {
                "type": "minecraft:all_of",
                "predicates": water_on_sturdy_predicates()
            }
        },
        {"type": "minecraft:biome"}
    ]
})
write_json(os.path.join(BM_DIR, "spawn_rift_anemone.json"), {
    "type": "neoforge:add_features",
    "biomes": "#minecraft:is_ocean",
    "features": "qitbcommand:rift_anemone_placed",
    "step": "vegetal_decoration"
})

# 4. Heat proximity offsets for HydroVent & Crimson Anemone
HEAT_OFFSETS = [
    [0, -1, 0],
    [1, -1, 0], [-1, -1, 0], [0, -1, 1], [0, -1, -1],
    [1, 0, 0],  [-1, 0, 0],  [0, 0, 1],  [0, 0, -1],
    [2, -1, 0], [-2, -1, 0], [0, -1, 2], [0, -1, -2],
]

# 4a. Hydrothermal Vent (hydro_vent): underground_decoration so it places before vegetal_decoration
VENT_HEAT_BLOCKS = ["minecraft:magma_block", "minecraft:lava"]
write_json(os.path.join(CF_DIR, "hydro_vent_patch.json"), simple_waterlogged_block_cf("qitbcommand:hydro_vent"))
write_json(os.path.join(PF_DIR, "hydro_vent_placed.json"), {
    "feature": "qitbcommand:hydro_vent_patch",
    "placement": [
        {"type": "minecraft:rarity_filter", "chance": 2},
        {"type": "minecraft:count", "count": 10},
        {"type": "minecraft:in_square"},
        {
            "type": "minecraft:height_range",
            "height": {
                "type": "minecraft:uniform",
                "min_inclusive": {"above_bottom": 1},
                "max_inclusive": {"absolute": 48}
            }
        },
        {
            "type": "minecraft:environment_scan",
            "direction_of_search": "down",
            "max_steps": 12,
            "target_condition": {
                "type": "minecraft:all_of",
                "predicates": water_on_sturdy_predicates()
            },
            "allowed_search_condition": {
                "type": "minecraft:matching_fluids",
                "offset": [0, 0, 0],
                "fluids": "minecraft:water"
            }
        },
        {
            "type": "minecraft:block_predicate_filter",
            "predicate": {
                "type": "minecraft:all_of",
                "predicates": water_on_sturdy_predicates() + [
                    {
                        "type": "minecraft:any_of",
                        "predicates": [
                            {
                                "type": "minecraft:matching_blocks",
                                "offset": off,
                                "blocks": VENT_HEAT_BLOCKS
                            }
                            for off in HEAT_OFFSETS
                        ]
                    }
                ]
            }
        },
        {"type": "minecraft:biome"}
    ]
})
write_json(os.path.join(BM_DIR, "spawn_hydro_vent.json"), {
    "type": "neoforge:add_features",
    "biomes": "#minecraft:is_ocean",
    "features": "qitbcommand:hydro_vent_placed",
    "step": "underground_decoration"
})

# 4b. Crimson Anemone (crimson_anemone): near magma, lava, or hydro_vent (vegetal_decoration)
CRIMSON_HEAT_BLOCKS = ["minecraft:magma_block", "minecraft:lava", "qitbcommand:hydro_vent"]
write_json(os.path.join(CF_DIR, "crimson_anemone_patch.json"), simple_waterlogged_block_cf("qitbcommand:crimson_anemone"))
write_json(os.path.join(PF_DIR, "crimson_anemone_placed.json"), {
    "feature": "qitbcommand:crimson_anemone_patch",
    "placement": [
        {"type": "minecraft:count", "count": 12},
        {"type": "minecraft:in_square"},
        {
            "type": "minecraft:height_range",
            "height": {
                "type": "minecraft:uniform",
                "min_inclusive": {"above_bottom": 1},
                "max_inclusive": {"absolute": 48}
            }
        },
        {
            "type": "minecraft:environment_scan",
            "direction_of_search": "down",
            "max_steps": 12,
            "target_condition": {
                "type": "minecraft:all_of",
                "predicates": water_on_sturdy_predicates()
            },
            "allowed_search_condition": {
                "type": "minecraft:matching_fluids",
                "offset": [0, 0, 0],
                "fluids": "minecraft:water"
            }
        },
        {
            "type": "minecraft:block_predicate_filter",
            "predicate": {
                "type": "minecraft:all_of",
                "predicates": water_on_sturdy_predicates() + [
                    {
                        "type": "minecraft:any_of",
                        "predicates": [
                            {
                                "type": "minecraft:matching_blocks",
                                "offset": off,
                                "blocks": CRIMSON_HEAT_BLOCKS
                            }
                            for off in HEAT_OFFSETS
                        ]
                    }
                ]
            }
        },
        {"type": "minecraft:biome"}
    ]
})
write_json(os.path.join(BM_DIR, "spawn_crimson_anemone.json"), {
    "type": "neoforge:add_features",
    "biomes": "#minecraft:is_ocean",
    "features": "qitbcommand:crimson_anemone_placed",
    "step": "vegetal_decoration"
})
EOF

# Validate every created/modified JSON file
for name in glow_anemone kelp_anemone rift_anemone crimson_anemone hydro_vent; do
  for f in \
    "$CF_DIR/${name}_patch.json" \
    "$PF_DIR/${name}_placed.json" \
    "$BM_DIR/spawn_${name}.json"; do
    python3 -m json.tool "$f" > /dev/null
    echo "OK JSON: $f"
  done
done

echo "Ecological niche worldgen updated and validated."
