#!/usr/bin/env python3
"""Generate the RESONA world datapack (docs/WORLD.md §5.2–5.3).

    python3 tools/world/biomes.py            # writes plugin/src/main/resources/datapack/resona_world

One global, ordered feature list per generation step; each biome picks a subset, emitted in that order, so the
"Feature order cycle" check of the vanilla biome source can never fail. Custom placed / configured features live in
the resona namespace and only reuse vanilla configured features (no bees: bee nests would spawn entities).
The test BiomeDatapackTest re-checks the order and that every biome of BiomeKey exists.
"""
import json
import os
import shutil
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "..", "..", "plugin", "src", "main", "resources", "datapack", "resona_world")
PACK_FORMAT = 129

STEPS = ["raw_generation", "lakes", "local_modifications", "underground_structures", "surface_structures",
         "strongholds", "underground_ores", "underground_decoration", "fluid_springs", "vegetal_decoration",
         "top_layer_modification"]


# --------------------------------------------------------------------------- placement helpers

def surface(count=None, rarity=None, noise=None, water_depth=0, survive=None, heightmap="OCEAN_FLOOR"):
    p = []
    if noise:
        ratio, factor, offset = noise
        p.append({"type": "minecraft:noise_based_count", "noise_to_count_ratio": ratio, "noise_factor": factor,
                  "noise_offset": offset})
    if count is not None:
        p.append({"type": "minecraft:count", "count": count})
    if rarity:
        p.append({"type": "minecraft:rarity_filter", "chance": rarity})
    p.append({"type": "minecraft:in_square"})
    if water_depth is not None:
        p.append({"type": "minecraft:surface_water_depth_filter", "max_water_depth": water_depth})
    p.append({"type": "minecraft:heightmap", "heightmap": heightmap})
    if survive:
        p.append({"type": "minecraft:block_predicate_filter",
                  "predicate": {"type": "minecraft:would_survive", "state": survive}})
    p.append({"type": "minecraft:biome"})
    return p


def patch(tries, spread=7, rarity=None, count=None, heightmap="WORLD_SURFACE_WG"):
    p = []
    if count is not None:
        p.append({"type": "minecraft:count", "count": count})
    if rarity:
        p.append({"type": "minecraft:rarity_filter", "chance": rarity})
    p += [{"type": "minecraft:in_square"}, {"type": "minecraft:heightmap", "heightmap": heightmap},
          {"type": "minecraft:biome"}, {"type": "minecraft:count", "count": tries},
          {"type": "minecraft:offset",
           "x": {"type": "minecraft:trapezoid", "max": spread, "min": -spread, "plateau": 0},
           "y": {"type": "minecraft:trapezoid", "max": 3, "min": -3, "plateau": 0},
           "z": {"type": "minecraft:trapezoid", "max": spread, "min": -spread, "plateau": 0}},
          {"type": "minecraft:block_predicate_filter",
           "predicate": {"type": "minecraft:matching_block_tag", "tag": "minecraft:air"}}]
    return p


def wsel(*pairs):
    return {"type": "minecraft:weighted_random_selector",
            "features": [{"data": f, "weight": w} for f, w in pairs]}


# --------------------------------------------------------------------------- custom features

CONFIGURED = {
    # groves of the Whispering Fields: oak and birch with leaf litter, the odd fallen trunk (all bee-free)
    "field_trees": wsel(("minecraft:oak_leaf_litter", 50), ("minecraft:fancy_oak_leaf_litter", 18),
                        ("minecraft:birch_leaf_litter", 26), ("minecraft:fallen_oak_tree", 6)),
    "coast_trees": wsel(("minecraft:oak_leaf_litter", 60), ("minecraft:fancy_oak_leaf_litter", 30),
                        ("minecraft:fallen_oak_tree", 10)),
    "bank_trees": wsel(("minecraft:birch_leaf_litter", 60), ("minecraft:oak_leaf_litter", 30),
                       ("minecraft:fallen_birch_tree", 10)),
    # Rustwood: red / orange poplars, a few yellow, sparse spruce, fallen poplar trunks
    "rust_trees": wsel(("minecraft:red_poplar_leaf_litter", 200), ("minecraft:orange_poplar_leaf_litter", 260),
                       ("minecraft:yellow_poplar_leaf_litter", 50), ("minecraft:spruce_checked", 30),
                       ("minecraft:fallen_poplar_tree", 70)),
    "cog_trees": wsel(("minecraft:red_poplar_leaf_litter", 300), ("minecraft:orange_poplar_leaf_litter", 120),
                      ("minecraft:dark_oak_leaf_litter", 60), ("minecraft:fallen_poplar_tree", 60)),
    "crag_trees": wsel(("minecraft:spruce_checked", 60), ("minecraft:orange_poplar", 30), ("minecraft:red_poplar", 20)),
    # Toll Ridge (fields side of the Bell Ridge): wind-bent spruce and birch, no rust-coloured poplars in the green
    "ridge_trees": wsel(("minecraft:spruce_checked", 55), ("minecraft:birch_leaf_litter", 30), ("minecraft:oak_leaf_litter", 15)),
    "verge_trees": wsel(("minecraft:birch_leaf_litter", 120), ("minecraft:orange_poplar_leaf_litter", 90),
                        ("minecraft:oak_leaf_litter", 40), ("minecraft:fallen_birch_tree", 10)),
    # Hushed Tundra: spruce and pine on snow; the Rime Taiga adds pale oaks (no creaking hearts)
    "tundra_trees": wsel(("minecraft:spruce_on_snow", 70), ("minecraft:pine_on_snow", 30)),
    "rime_trees": wsel(("minecraft:pale_oak_checked", 55), ("minecraft:spruce_on_snow", 35), ("minecraft:pine_on_snow", 25)),
    "rime_rust_trees": wsel(("minecraft:spruce_on_snow", 60), ("minecraft:orange_poplar", 25), ("minecraft:pine_on_snow", 15)),
    # Ashen Mire: low mangroves, a few swamp-style trunks
    "mire_trees": wsel(("minecraft:mangrove_checked", 70), ("minecraft:tall_mangrove_checked", 25)),
    "peat_trees": wsel(("minecraft:spruce_checked", 50), ("minecraft:mangrove_checked", 30), ("minecraft:fallen_spruce_tree", 10)),
    "isle_trees": wsel(("minecraft:spruce_checked", 50), ("minecraft:oak_leaf_litter", 40), ("minecraft:fallen_spruce_tree", 8)),
    "sky_trees": wsel(("minecraft:birch_leaf_litter", 40), ("minecraft:oak_leaf_litter", 40), ("minecraft:fallen_birch_tree", 6)),
    "dry_trees": wsel(("minecraft:acacia_checked", 70), ("minecraft:oak_checked", 30)),
}

PLACED = {
    # trees: clumped groves via noise_based_count (count = ceil((noise + offset) * ratio)), plus lone trees
    "field_groves": ("resona:field_trees", surface(noise=(5, 80.0, -0.12))),
    "field_lone_tree": ("resona:field_trees", surface(rarity=4)),
    "coast_trees": ("resona:coast_trees", surface(rarity=5)),
    "bank_trees": ("resona:bank_trees", surface(rarity=3)),
    "downs_lone_tree": ("resona:field_trees", surface(rarity=7)),
    "ridge_trees": ("resona:ridge_trees", surface(rarity=7)),
    "rust_trees": ("resona:rust_trees", surface(count=6, noise=(4, 60.0, 0.1))),
    "cog_trees": ("resona:cog_trees", surface(count=11)),
    "crag_trees": ("resona:crag_trees", surface(rarity=2)),
    "gorge_trees": ("resona:rust_trees", surface(rarity=2)),
    "verge_trees": ("resona:verge_trees", surface(count=2, noise=(3, 60.0, -0.1))),
    "tundra_trees": ("resona:tundra_trees", surface(noise=(3, 90.0, -0.45), water_depth=0)),
    "rime_trees": ("resona:rime_trees", surface(count=7, noise=(4, 70.0, 0.0))),
    "rime_rust_trees": ("resona:rime_rust_trees", surface(count=2)),
    "mire_trees": ("resona:mire_trees", surface(count=1, noise=(3, 50.0, -0.2), water_depth=3)),
    "peat_trees": ("resona:peat_trees", surface(rarity=2, water_depth=1)),
    "isle_trees": ("resona:isle_trees", surface(rarity=2)),
    "sky_trees": ("resona:sky_trees", surface(rarity=3)),
    "dry_trees": ("resona:dry_trees", surface(rarity=8)),
    # ground cover at chosen densities
    "meadow_grass": ("minecraft:grass", patch(24, count=3)),
    "meadow_grass_light": ("minecraft:grass", patch(16, count=1)),
    "tall_grass": ("minecraft:tall_grass", patch(32, rarity=4)),
    "downs_tall_grass": ("minecraft:tall_grass", patch(64, count=2)),
    "sunflowers": ("minecraft:sunflower", patch(48, rarity=5, heightmap="MOTION_BLOCKING")),
    "dry_grass_sparse": ("minecraft:dry_grass", patch(16, rarity=2)),
    "dead_bush_rare": ("minecraft:dead_bush", patch(4, rarity=6)),
    "cactus_rare": ("minecraft:cactus", patch(6, rarity=5, spread=5)),
    "rocks_rare": ("minecraft:forest_rock", surface(rarity=10, heightmap="MOTION_BLOCKING")),
    "ice_spike_rare": ("minecraft:ice_spike", surface(rarity=28, heightmap="MOTION_BLOCKING", water_depth=None)),
    "large_fern": ("minecraft:large_fern", patch(24, rarity=3)),
    "leaf_litter": ("minecraft:leaf_litter", patch(24, count=1)),
    # seagrass in drifting meadows with bare sand between (vanilla seagrass_normal carpets every shallow)
    "seagrass_patchy": ("minecraft:seagrass_short", surface(noise=(14, 70.0, -0.25), water_depth=None,
                                                             heightmap="OCEAN_FLOOR_WG")),
}

# --------------------------------------------------------------------------- global feature order (per step)

ORDER = {
    "lakes": [],
    "local_modifications": ["minecraft:iceberg_packed", "minecraft:iceberg_blue", "resona:rocks_rare"],
    "underground_ores": ["minecraft:underwater_magma", "minecraft:disk_sand", "minecraft:disk_clay", "minecraft:disk_gravel"],
    "underground_decoration": [],
    "vegetal_decoration": [
        "minecraft:glow_lichen",
        # trees first (big), then shrubs, then ground cover
        "resona:field_groves", "resona:field_lone_tree", "resona:coast_trees", "resona:bank_trees",
        "resona:downs_lone_tree", "resona:ridge_trees", "resona:rust_trees", "resona:cog_trees", "resona:crag_trees",
        "resona:gorge_trees", "resona:verge_trees", "resona:tundra_trees", "resona:rime_trees",
        "resona:rime_rust_trees", "resona:mire_trees", "resona:peat_trees", "resona:isle_trees", "resona:sky_trees",
        "resona:dry_trees",
        "resona:ice_spike_rare",
        "minecraft:patch_bush", "minecraft:patch_red_shrub", "minecraft:jungle_bush",
        "minecraft:flower_meadow", "minecraft:wildflowers_meadow", "minecraft:wildflowers_birch_forest",
        "minecraft:flower_default", "minecraft:forest_flowers", "minecraft:flower_swamp",
        "resona:meadow_grass", "resona:meadow_grass_light", "minecraft:patch_grass_meadow", "minecraft:patch_grass_forest",
        "minecraft:patch_grass_normal", "minecraft:patch_grass_taiga", "minecraft:patch_grass_savanna",
        "minecraft:patch_grass_jungle", "minecraft:patch_grass_badlands",
        "resona:tall_grass", "resona:downs_tall_grass", "resona:sunflowers", "resona:large_fern",
        "minecraft:patch_dry_grass_desert", "minecraft:patch_dry_grass_badlands", "resona:dry_grass_sparse",
        "minecraft:patch_dead_bush_2", "minecraft:patch_dead_bush_badlands", "resona:dead_bush_rare",
        "minecraft:patch_leaf_litter", "resona:leaf_litter",
        "minecraft:pale_moss_patch",
        "minecraft:brown_mushroom_dappled_forest", "minecraft:brown_mushroom_swamp", "minecraft:red_mushroom_swamp",
        "minecraft:brown_mushroom_taiga",
        "minecraft:patch_sugar_cane", "minecraft:patch_sugar_cane_desert", "minecraft:patch_sugar_cane_swamp",
        "minecraft:patch_cactus_desert", "resona:cactus_rare",
        "minecraft:patch_firefly_bush_near_water", "minecraft:patch_firefly_bush_swamp",
        "minecraft:patch_waterlily",
        "resona:seagrass_patchy", "minecraft:seagrass_normal", "minecraft:seagrass_warm", "minecraft:seagrass_cold", "minecraft:seagrass_deep",
        "minecraft:seagrass_deep_cold", "minecraft:seagrass_river", "minecraft:seagrass_swamp",
        "minecraft:kelp_warm", "minecraft:kelp_cold",
        "minecraft:vines",
    ],
    "top_layer_modification": ["minecraft:freeze_top_layer"],
}

# --------------------------------------------------------------------------- spawns, sounds, particles

def spawns(*creatures, water=()):
    by = {"monster": [], "creature": [{"type": "minecraft:" + t, "count": {"type": "minecraft:uniform", "min_inclusive": lo, "max_inclusive": hi}, "weight": w}
                                      for t, w, lo, hi in creatures]}
    if water:
        by["water_creature"] = [{"type": "minecraft:" + t, "count": {"type": "minecraft:uniform", "min_inclusive": lo, "max_inclusive": hi}, "weight": w}
                                for t, w, lo, hi in water]
        by["water_ambient"] = [{"type": "minecraft:cod", "count": {"type": "minecraft:uniform", "min_inclusive": 3, "max_inclusive": 6}, "weight": 10}]
    return {"argument": {"spawn_costs": {}, "spawns_by_category": by}, "modifier": "overlay"}


def music(sound, lo=12000, hi=24000):
    return {"default": {"sound": "minecraft:" + sound, "min_delay": lo, "max_delay": hi}}


def particles(*ps):
    out = []
    for p, prob in ps:
        out.append({"particle": p if isinstance(p, dict) else {"type": "minecraft:" + p}, "probability": prob})
    return {"argument": out, "modifier": "append"}


# --------------------------------------------------------------------------- biome table

FIELD_SPAWNS = spawns(("sheep", 12, 2, 4), ("rabbit", 6, 2, 3), ("cow", 6, 2, 3))
SEA_SPAWNS = spawns(water=(("squid", 4, 1, 3),))

BIOMES = {
    # ---- Lumen Harbor
    "lumen_coast": dict(temp=0.7, down=0.6, sky="#7fb0ff", fog="#cfe2f5", water="#3a8fd6", wfog="#2a5f8f",
                        grass="#86bf55", foliage="#6aa83a", music=music("music.overworld.meadow"),
                        spawns=spawns(("sheep", 6, 2, 3), ("chicken", 4, 2, 3)),
                        feat=["resona:coast_trees", "minecraft:patch_bush", "minecraft:flower_default", "resona:meadow_grass",
                              "minecraft:patch_sugar_cane", "resona:seagrass_patchy"]),
    "lumen_sea": dict(temp=0.6, down=0.5, sky="#7fb0ff", fog="#cfe2f5", water="#3276c8", wfog="#24548a",
                      grass="#86bf55", foliage="#6aa83a", music=music("music.overworld.meadow"), spawns=SEA_SPAWNS,
                      feat=["minecraft:disk_sand", "resona:seagrass_patchy"]),
    # ---- Whispering Fields
    "whispering_meadow": dict(temp=0.7, down=0.6, sky="#84b6ff", fog="#d9e8f4", water="#3e90dc", wfog="#2c5f92",
                              grass="#91c457", foliage="#6db242", music=music("music.overworld.meadow"), spawns=FIELD_SPAWNS,
                              feat=["resona:field_groves", "resona:field_lone_tree", "minecraft:patch_bush",
                                    "minecraft:flower_meadow", "minecraft:wildflowers_meadow", "resona:meadow_grass",
                                    "resona:tall_grass", "minecraft:patch_firefly_bush_near_water", "minecraft:patch_sugar_cane",
                                    "minecraft:seagrass_river"]),
    "golden_downs": dict(temp=0.8, down=0.4, sky="#84b6ff", fog="#e2e6e0", water="#3e90dc", wfog="#2c5f92",
                         grass="#b4be4c", foliage="#8fb03c", music=music("music.overworld.flower_forest"), spawns=FIELD_SPAWNS,
                         feat=["resona:downs_lone_tree", "minecraft:patch_bush", "minecraft:wildflowers_meadow",
                               "resona:meadow_grass", "resona:downs_tall_grass", "resona:sunflowers"]),
    "songwater_banks": dict(temp=0.7, down=0.8, sky="#84b6ff", fog="#d9e8f4", water="#3e90dc", wfog="#2c5f92",
                            grass="#7fbf55", foliage="#62ac3c", music=music("music.overworld.meadow"), spawns=FIELD_SPAWNS,
                            feat=["minecraft:disk_clay", "resona:bank_trees", "minecraft:flower_default",
                                  "resona:meadow_grass", "resona:tall_grass", "minecraft:patch_sugar_cane",
                                  "minecraft:patch_firefly_bush_near_water", "minecraft:patch_waterlily", "minecraft:seagrass_river"]),
    "toll_ridge": dict(temp=0.6, down=0.5, sky="#7eaef8", fog="#d5e3f0", water="#3e90dc", wfog="#2c5f92",
                       grass="#98ad5a", foliage="#78a046", music=music("music.overworld.stony_peaks"), spawns=spawns(("sheep", 8, 2, 3)),
                       feat=["resona:rocks_rare", "resona:ridge_trees", "minecraft:patch_bush", "resona:meadow_grass_light",
                             "minecraft:patch_grass_meadow"]),
    # ---- Rustwood
    "rustwood": dict(temp=0.6, down=0.6, sky="#9db0d8", fog="#d4b08a", water="#4f9a86", wfog="#22463e", wfog_dist=0.8,
                     grass="#a38a4d", foliage="#c4642c", dry="#8a3a12", music=music("music.overworld.forest"),
                     spawns=spawns(("fox", 6, 1, 2), ("rabbit", 4, 1, 3), ("chicken", 3, 2, 3)),
                     particles=particles(({"type": "minecraft:falling_dust", "block_state": "minecraft:raw_copper_block"}, 0.003)),
                     ambient={"additions": {"sound": "minecraft:block.chain.step", "tick_chance": 0.008}},
                     feat=["resona:rust_trees", "minecraft:patch_red_shrub", "minecraft:patch_grass_forest",
                           "minecraft:patch_leaf_litter", "minecraft:brown_mushroom_dappled_forest", "minecraft:seagrass_river"]),
    "cog_hollow": dict(temp=0.6, down=0.7, sky="#9aa8cc", fog="#b88a6a", water="#4a8f80", wfog="#22463e", wfog_dist=0.7,
                       grass="#957c45", foliage="#a8481e", dry="#7a3210", music=music("music.overworld.old_growth_taiga"),
                       spawns=spawns(("fox", 4, 1, 2)),
                       particles=particles(({"type": "minecraft:falling_dust", "block_state": "minecraft:raw_copper_block"}, 0.005)),
                       ambient={"mood": {"sound": "minecraft:ambient.crimson_forest.mood", "tick_delay": 6000, "block_search_extent": 8, "offset": 2.0},
                                "additions": {"sound": "minecraft:block.chain.step", "tick_chance": 0.008}},
                       feat=["resona:cog_trees", "minecraft:patch_red_shrub", "minecraft:patch_grass_forest",
                             "resona:leaf_litter", "minecraft:brown_mushroom_dappled_forest"]),
    "iron_crags": dict(temp=0.5, down=0.5, sky="#9db0d8", fog="#cbb39a", water="#4f9a86", wfog="#22463e",
                       grass="#9a8a5a", foliage="#b0703a", dry="#8a3a12", music=music("music.overworld.stony_peaks"),
                       spawns=spawns(("goat", 4, 1, 2)),
                       feat=["resona:crag_trees", "minecraft:patch_red_shrub", "resona:meadow_grass_light"]),
    "rustwater_gorge": dict(temp=0.6, down=0.8, sky="#9db0d8", fog="#c4a888", water="#4f9a86", wfog="#22463e", wfog_dist=0.8,
                            grass="#8f9a50", foliage="#a06a34", dry="#8a3a12", music=music("music.overworld.forest"),
                            spawns=spawns(("fox", 2, 1, 2)),
                            feat=["minecraft:disk_gravel", "minecraft:glow_lichen", "resona:gorge_trees", "minecraft:patch_grass_forest",
                                  "resona:large_fern", "minecraft:seagrass_river", "minecraft:vines"]),
    # ---- Glass Dunes
    "glass_dunes": dict(temp=2.0, down=0.0, rain=False, sky="#9ec4f0", fog="#f2dfb8", water="#3fc2c4", wfog="#1f6e72",
                        grass="#c9b46c", foliage="#b5a65a", music=music("music.overworld.desert"),
                        spawns=spawns(("rabbit", 4, 1, 2), ("camel", 1, 1, 1)),
                        particles=particles(("white_ash", 0.003)),
                        ambient={"additions": {"sound": "minecraft:block.amethyst_block.chime", "tick_chance": 0.004}},
                        feat=["minecraft:patch_dry_grass_desert", "minecraft:patch_dead_bush_2", "minecraft:patch_cactus_desert"]),
    "mirror_flats": dict(temp=2.0, down=0.0, rain=False, sky="#b8d4f6", fog="#f6ecd6", water="#a6d3ee", wfog="#1f6e72",
                         grass="#c9b46c", foliage="#b5a65a", music=music("music.overworld.desert"), spawns=spawns(),
                         particles=particles(("white_ash", 0.002)),
                         ambient={"additions": {"sound": "minecraft:block.amethyst_block.chime", "tick_chance": 0.008}},
                         feat=["resona:dead_bush_rare"]),
    "prism_mesa": dict(temp=2.0, down=0.0, rain=False, sky="#a2c2ec", fog="#f0d2ae", water="#3fc2c4", wfog="#1f6e72",
                       grass="#bfa060", foliage="#aa9450", music=music("music.overworld.badlands"), spawns=spawns(("rabbit", 2, 1, 2)),
                       particles=particles(("white_ash", 0.002)),
                       feat=["minecraft:patch_dry_grass_badlands", "minecraft:patch_dead_bush_badlands", "resona:cactus_rare"]),
    "oasis": dict(temp=1.6, down=0.5, rain=False, sky="#9ec4f0", fog="#eadfc0", water="#35c9c0", wfog="#1a6a66",
                  grass="#7fbf4a", foliage="#5fae38", music=music("music.overworld.desert"), spawns=spawns(("camel", 2, 1, 2)),
                  feat=["minecraft:disk_sand", "minecraft:jungle_bush", "minecraft:patch_grass_jungle", "minecraft:patch_sugar_cane_desert",
                        "minecraft:patch_firefly_bush_near_water", "minecraft:patch_waterlily", "minecraft:seagrass_warm"]),
    "glass_strand": dict(temp=1.8, down=0.2, rain=False, sky="#9ec4f0", fog="#f0e2c0", water="#3fc2c4", wfog="#1f6e72",
                         grass="#c9b46c", foliage="#b5a65a", music=music("music.overworld.desert"), spawns=spawns(),
                         feat=["minecraft:patch_sugar_cane_desert", "resona:dead_bush_rare", "minecraft:seagrass_warm"]),
    # ---- Hushed Tundra (music ×0.6: the silence is the sound)
    "hushed_tundra": dict(temp=-0.5, down=0.5, sky="#b7c9e8", fog="#e6eef6", water="#3a5fa8", wfog="#22396a",
                          grass="#8fa8a0", foliage="#6f8f88", music=music("music.overworld.frozen_peaks"), volume=0.6,
                          spawns=spawns(("fox", 4, 1, 2), ("rabbit", 4, 1, 2)), particles=particles(("snowflake", 0.006)),
                          feat=["resona:tundra_trees", "resona:ice_spike_rare", "minecraft:freeze_top_layer"]),
    "frozen_peaks": dict(temp=-0.7, down=0.6, sky="#c3d2ec", fog="#eef3f8", water="#3a5fa8", wfog="#22396a",
                         grass="#8fa8a0", foliage="#6f8f88", music=music("music.overworld.snowy_slopes"), volume=0.6,
                         spawns=spawns(("goat", 3, 1, 2)), particles=particles(("snowflake", 0.01)),
                         feat=["minecraft:freeze_top_layer"]),
    "rime_taiga": dict(temp=-0.5, down=0.6, sky="#b2c2df", fog="#dfe6ee", water="#3a5fa8", wfog="#22396a",
                       grass="#869e96", foliage="#7e9a8f", dry="#a0a69c", music=music("music.overworld.old_growth_taiga"), volume=0.6,
                       spawns=spawns(("fox", 5, 1, 2), ("rabbit", 3, 1, 2)), particles=particles(("snowflake", 0.004)),
                       feat=["resona:rime_trees", "minecraft:pale_moss_patch", "minecraft:freeze_top_layer"]),
    "soundless_lake": dict(temp=-0.5, down=0.4, sky="#bccde9", fog="#e8eff7", water="#3a5fa8", wfog="#22396a",
                           grass="#8fa8a0", foliage="#6f8f88", music={}, volume=0.0,
                           spawns=spawns(), particles=particles(("snowflake", 0.004)),
                           feat=["minecraft:freeze_top_layer"]),
    # ---- Ashen Mire
    "ashen_mire": dict(temp=0.8, down=0.9, sky="#8f938e", fog="#8c877a", water="#4e5c4c", wfog="#2a3328", wfog_dist=0.6,
                       grass="#6b7355", foliage="#59614a", dry="#5a4a3a", music=music("music.overworld.swamp"),
                       spawns=spawns(("frog", 8, 2, 4)), particles=particles(("white_ash", 0.025)),
                       ambient={"mood": {"sound": "minecraft:ambient.basalt_deltas.mood", "tick_delay": 6000, "block_search_extent": 8, "offset": 2.0},
                                "additions": {"sound": "minecraft:ambient.basalt_deltas.additions", "tick_chance": 0.006}},
                       feat=["resona:mire_trees", "minecraft:flower_swamp", "minecraft:patch_grass_normal",
                             "resona:dead_bush_rare", "minecraft:brown_mushroom_swamp", "minecraft:red_mushroom_swamp",
                             "minecraft:patch_sugar_cane_swamp", "minecraft:patch_firefly_bush_swamp", "minecraft:patch_waterlily",
                             "minecraft:seagrass_swamp"]),
    "ember_bog": dict(temp=0.9, down=0.9, sky="#948c86", fog="#9a7a62", water="#5a5a44", wfog="#2e2a20", wfog_dist=0.6,
                      grass="#737050", foliage="#5f5c45", dry="#5a4a3a", music=music("music.nether.basalt_deltas"),
                      spawns=spawns(("frog", 4, 2, 3)), particles=particles(("white_ash", 0.02), ("ash", 0.01)),
                      ambient={"mood": {"sound": "minecraft:ambient.basalt_deltas.mood", "tick_delay": 6000, "block_search_extent": 8, "offset": 2.0},
                               "additions": {"sound": "minecraft:ambient.basalt_deltas.additions", "tick_chance": 0.008}},
                      feat=["minecraft:underwater_magma", "resona:dead_bush_rare", "minecraft:patch_waterlily", "minecraft:seagrass_swamp"]),
    "ash_gorge": dict(temp=1.0, down=0.3, sky="#8f938e", fog="#7d776d", water="#4e5c4c", wfog="#2a3328",
                      grass="#7a7a62", foliage="#62624e", dry="#5a4a3a", music=music("music.nether.basalt_deltas"),
                      spawns=spawns(), particles=particles(("ash", 0.04), ("white_ash", 0.01)),
                      ambient={"loop": "minecraft:ambient.basalt_deltas.loop",
                               "additions": {"sound": "minecraft:ambient.basalt_deltas.additions", "tick_chance": 0.006}},
                      feat=["resona:dead_bush_rare", "minecraft:patch_grass_badlands"]),
    "charred_wood": dict(temp=0.8, down=0.6, sky="#8f938e", fog="#857f74", water="#4e5c4c", wfog="#2a3328", wfog_dist=0.7,
                         grass="#666a50", foliage="#585c46", dry="#4a3e30", music=music("music.overworld.swamp"),
                         spawns=spawns(), particles=particles(("white_ash", 0.03), ("ash", 0.008)),
                         ambient={"mood": {"sound": "minecraft:ambient.basalt_deltas.mood", "tick_delay": 6000, "block_search_extent": 8, "offset": 2.0}},
                         feat=["minecraft:patch_grass_normal", "resona:dead_bush_rare", "minecraft:brown_mushroom_swamp"]),
    # ---- Hollow Deep
    "hollow_wall": dict(temp=0.5, down=0.4, sky="#78a7ff", fog="#3a3446", water="#2a3d66", wfog="#141c33",
                        grass="#5a6a62", foliage="#4c5c54", music=music("music.overworld.dripstone_caves"),
                        spawns=spawns(), particles=particles(("ash", 0.006)),
                        ambient={"mood": {"sound": "minecraft:ambient.warped_forest.mood", "tick_delay": 6000, "block_search_extent": 8, "offset": 2.0}},
                        feat=["minecraft:glow_lichen", "minecraft:patch_grass_taiga", "minecraft:vines"]),
    "abyss_floor": dict(temp=0.5, down=0.4, sky="#5c6a9a", fog="#2a2433", water="#2a3d66", wfog="#141c33",
                        grass="#4a5a5a", foliage="#3e4e4e", music=music("music.overworld.deep_dark"),
                        spawns=spawns(), particles=particles(("ash", 0.01), ("warped_spore", 0.003)),
                        ambient={"loop": "minecraft:ambient.soul_sand_valley.loop",
                                 "mood": {"sound": "minecraft:ambient.warped_forest.mood", "tick_delay": 6000, "block_search_extent": 8, "offset": 2.0}},
                        feat=["minecraft:glow_lichen", "minecraft:patch_grass_taiga"]),
    "abyss_pool": dict(temp=0.5, down=0.4, sky="#5c6a9a", fog="#2a2433", water="#2a3d66", wfog="#141c33",
                       grass="#4a5a5a", foliage="#3e4e4e", music=music("music.overworld.deep_dark"),
                       spawns=spawns(), particles=particles(("warped_spore", 0.004)),
                       ambient={"loop": "minecraft:ambient.soul_sand_valley.loop"},
                       feat=["minecraft:glow_lichen", "minecraft:seagrass_deep_cold"]),
    # ---- Fallen Belfry
    "fallen_belfry": dict(temp=0.6, down=0.5, sky="#7a6fa8", fog="#e0a27a", water="#4a6ab0", wfog="#263866",
                          grass="#8a9a7a", foliage="#7a8a6a", music=music("music.overworld.jagged_peaks"),
                          spawns=spawns(), particles=particles(("white_ash", 0.006)),
                          ambient={"additions": {"sound": "minecraft:block.bell.resonate", "tick_chance": 0.002}},
                          feat=["resona:sky_trees", "resona:meadow_grass_light", "minecraft:patch_grass_meadow", "minecraft:flower_default"]),
    "belfry_isle": dict(temp=0.5, down=0.6, sky="#8a86b8", fog="#d8b494", water="#3a6ab8", wfog="#263866",
                        grass="#8a9a7a", foliage="#7a8a6a", music=music("music.overworld.jagged_peaks"),
                        spawns=spawns(("goat", 2, 1, 2)), particles=particles(("white_ash", 0.003)),
                        feat=["resona:rocks_rare", "resona:isle_trees", "resona:meadow_grass_light", "resona:large_fern"]),
    # ---- transitions
    "copperbirch_verge": dict(temp=0.65, down=0.6, sky="#90b2e8", fog="#d8caa8", water="#5f9a82", wfog="#3a3a2a",
                              grass="#9aa452", foliage="#a8803a", dry="#8a4a1a", music=music("music.overworld.forest"),
                              spawns=spawns(("rabbit", 4, 1, 2), ("fox", 2, 1, 2)),
                              feat=["resona:verge_trees", "minecraft:wildflowers_birch_forest", "minecraft:patch_grass_forest",
                                    "minecraft:patch_red_shrub", "minecraft:patch_leaf_litter"]),
    "rime_rust": dict(temp=-0.3, down=0.5, sky="#aabde0", fog="#ddd6cc", water="#6a6a7a", wfog="#2e2e3a",
                      grass="#98987a", foliage="#a07850", dry="#8a5a3a", music=music("music.overworld.old_growth_taiga"),
                      spawns=spawns(("fox", 3, 1, 2)), particles=particles(("snowflake", 0.003)),
                      feat=["resona:rime_rust_trees", "minecraft:patch_red_shrub", "minecraft:freeze_top_layer"]),
    "dry_downs": dict(temp=1.2, down=0.2, rain=False, sky="#90bcf6", fog="#eae0c4", water="#3fa8c8", wfog="#1f5a6e",
                      grass="#b8b060", foliage="#9aa048", music=music("music.overworld.meadow"),
                      spawns=spawns(("rabbit", 4, 1, 2), ("sheep", 2, 1, 2)),
                      feat=["resona:dry_trees", "minecraft:patch_grass_savanna", "resona:dry_grass_sparse", "resona:dead_bush_rare"]),
    "frostsand_steppe": dict(temp=0.2, down=0.2, rain=False, sky="#acc6ec", fog="#ece8dc", water="#3a78a8", wfog="#22396a",
                             grass="#a8a888", foliage="#8a9a80", music=music("music.overworld.snowy_slopes"), volume=0.8,
                             spawns=spawns(("rabbit", 3, 1, 2)), particles=particles(("snowflake", 0.002), ("white_ash", 0.001)),
                             feat=["resona:dry_grass_sparse", "resona:dead_bush_rare"]),
    "thaw_peatland": dict(temp=0.25, down=0.8, sky="#a0aabc", fog="#b8b8b0", water="#4a5c5c", wfog="#22302e", wfog_dist=0.7,
                          grass="#7a8a6a", foliage="#62725a", dry="#5a5040", music=music("music.overworld.swamp"), volume=0.8,
                          spawns=spawns(("frog", 4, 1, 3), ("fox", 2, 1, 1)),
                          feat=["minecraft:disk_clay", "resona:peat_trees", "minecraft:patch_grass_taiga", "resona:large_fern",
                                "minecraft:brown_mushroom_taiga", "minecraft:patch_waterlily", "minecraft:seagrass_swamp"]),
    # ---- sea
    "uncharted_sea": dict(temp=0.5, down=0.5, sky="#7aa6f0", fog="#c4d6ea", water="#2a5fb0", wfog="#163a6e",
                          grass="#86bf55", foliage="#6aa83a", music=music("music.game"), spawns=SEA_SPAWNS,
                          feat=["minecraft:seagrass_deep", "minecraft:kelp_warm"]),
    # cold-looking water that never freezes (temperature above the freeze line; WORLD.md §1.5 fjord coast)
    "hushed_fjord": dict(temp=0.3, down=0.5, sky="#b7c9e8", fog="#e2eaf3", water="#2f4f8f", wfog="#1a2c55",
                         grass="#8fa8a0", foliage="#6f8f88", music=music("music.overworld.frozen_peaks"), volume=0.6,
                         spawns=spawns(water=(("squid", 2, 1, 2),)), particles=particles(("snowflake", 0.004)),
                         feat=["minecraft:iceberg_packed", "minecraft:iceberg_blue", "minecraft:seagrass_cold", "minecraft:kelp_cold"]),
}


# --------------------------------------------------------------------------- the air of each region
# What a region looks like from far off (docs/WORLD.md §2.9): sky and haze colours, where the haze starts and where it
# closes (blocks), the tint of daylight and of the clouds. These are vanilla biome attributes, so every client sees
# them with or without the RESONA mod, and the game blends them across a border by itself. The haze never closes
# nearer than 150 blocks, so the great landmarks (kit/Giants) stay readable as shapes.

def air(sky, fog, start, end, light="#ffffff", cloud="#e6ffffff"):
    return dict(sky=sky, fog=fog, haze=(start, end), light=light, cloud=cloud)


# The mire is always raining and the client takes 256 off the end and 160 off the start in rain: its numbers allow for it.
AIR = {
    "lumen_coast": air("#5fb2ff", "#cdeaf6", 80, 460, "#fffaf0"),
    "lumen_sea": air("#5fb2ff", "#bfe2f4", 60, 400, "#fffaf0"),
    "whispering_meadow": air("#63b4ff", "#d3ecf0", 60, 400, "#fffbef"),
    "golden_downs": air("#72b6f8", "#f3e8c2", 50, 360, "#fff4dc"),
    "songwater_banks": air("#63b4ff", "#c8eaf0", 40, 340, "#fbffff"),
    "toll_ridge": air("#58a8fa", "#cfe0f4", 60, 420),
    "rustwood": air("#9db4cf", "#e8d3b4", 30, 300, "#fff0de", "#d9fbe6cc"),
    "cog_hollow": air("#a5abb8", "#d8bd9c", 20, 250, "#ffead4", "#d9f2d8ba"),
    "iron_crags": air("#9fb2cc", "#e2cfb8", 40, 330, "#fff0e0", "#d9f8e2cc"),
    "rustwater_gorge": air("#a2b0c4", "#dcc4a6", 20, 260, "#ffeedc", "#d9f6dcc0"),
    "copperbirch_verge": air("#a5b4cc", "#ecd3a4", 40, 320, "#fff2de", "#d9fff0d8"),
    "glass_dunes": air("#6cbcf0", "#f7dca4", 30, 310, "#fff1d6", "#b3fff2d6"),
    "mirror_flats": air("#a2d8f8", "#fcead0", 20, 280, "#fff8ea", "#b3ffffff"),
    "prism_mesa": air("#b6a2e6", "#f4bd98", 30, 300, "#ffe8d8", "#ccffd8dc"),
    "oasis": air("#5cc0ee", "#e6f0d2", 40, 330, "#fffaea"),
    "glass_strand": air("#64bef4", "#f4e8c8", 50, 380, "#fff8ea"),
    "dry_downs": air("#78baf4", "#f3e4b8", 40, 340, "#fff4dc"),
    "hushed_tundra": air("#93bdec", "#dbe9f9", 20, 250, "#eef4ff"),
    "frozen_peaks": air("#86b2ea", "#e6f0fc", 10, 210, "#f0f6ff"),
    "rime_taiga": air("#9ab4d6", "#c6d6ea", 10, 200, "#e8f0ff"),
    "soundless_lake": air("#8fc0f0", "#cfe4fb", 20, 230, "#eaf3ff"),
    "hushed_fjord": air("#8cb6e6", "#d0e2f4", 20, 260, "#eef4ff"),
    "frostsand_steppe": air("#92bcea", "#efe7d6", 30, 290, "#fbf8f2"),
    "rime_rust": air("#b8a8b4", "#e0cfc6", 20, 250, "#fbeee6"),
    "ashen_mire": air("#a9b59a", "#b4bd9c", 90, 500, "#f2f5e0", "#d9ccd0b8"),
    "ember_bog": air("#b8937a", "#d0986c", 90, 500, "#ffe6cc", "#d9d8b49c"),
    "ash_gorge": air("#a09a98", "#a69c96", 90, 500, "#f4ece6", "#d9beb6b0"),
    "charred_wood": air("#aca092", "#b8a68e", 90, 500, "#f8ecdc", "#d9cabca8"),
    "thaw_peatland": air("#a4b8c4", "#c0cec0", 90, 500, "#f2f8ee", "#d9dce4e0"),
    "hollow_wall": air("#4b4a92", "#3a2f5c", 10, 230, "#d6d0ff", "#998a80c0"),
    "abyss_floor": air("#38367c", "#2c2250", 5, 180, "#c8c2ff", "#806a60a8"),
    "abyss_pool": air("#2f4a86", "#20305c", 5, 170, "#bcd0ff", "#806a60a8"),
    "fallen_belfry": air("#8d74c8", "#f2ab84", 40, 420, "#ffe8d8", "#e6ffd0b4"),
    "belfry_isle": air("#9080c0", "#ecb898", 40, 380, "#ffeadc", "#e6ffd8c4"),
    "uncharted_sea": air("#6aa6e6", "#b4d0e8", 20, 240),
}


def biome_json(b):
    attrs = {
        "minecraft:visual/sky_color": b["sky"],
        "minecraft:visual/fog_color": b["fog"],
        "minecraft:visual/water_fog_color": b["wfog"],
        "minecraft:audio/background_music": b["music"],
        "minecraft:gameplay/natural_mob_spawns": b["spawns"],
    }
    if "wfog_dist" in b:
        attrs["minecraft:visual/water_fog_end_distance"] = {"argument": b["wfog_dist"], "modifier": "multiply"}
    if "haze" in b:
        attrs["minecraft:visual/fog_start_distance"], attrs["minecraft:visual/fog_end_distance"] = map(float, b["haze"])
        attrs["minecraft:visual/sky_light_color"] = b["light"]
        attrs["minecraft:visual/cloud_color"] = b["cloud"]
    if "volume" in b:
        attrs["minecraft:audio/music_volume"] = b["volume"]
    if "particles" in b:
        attrs["minecraft:visual/ambient_particles"] = b["particles"]
    if "ambient" in b:
        attrs["minecraft:audio/ambient_sounds"] = b["ambient"]
    effects = {"water_color": b["water"], "grass_color": b["grass"], "foliage_color": b["foliage"]}
    if "dry" in b:
        effects["dry_foliage_color"] = b["dry"]
    feats = set(b["feat"])
    steps = []
    for s in STEPS:
        steps.append([f for f in ORDER.get(s, []) if f in feats])
    placed = {f for s in steps for f in s}
    missing = feats - placed
    if missing:
        raise SystemExit("features not in ORDER: %s" % sorted(missing))
    return {"temperature": b["temp"], "downfall": b["down"], "has_precipitation": b.get("rain", True),
            "attributes": attrs, "effects": effects, "carvers": [], "features": steps}


def write(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, indent=2, sort_keys=True)
        f.write("\n")


def main():
    out = os.path.abspath(sys.argv[1] if len(sys.argv) > 1 else OUT)
    if os.path.isdir(out):
        shutil.rmtree(out)
    write(os.path.join(out, "pack.mcmeta"),
          {"pack": {"description": "RESONA world biomes (generated by tools/world/biomes.py)",
                    "min_format": PACK_FORMAT, "max_format": PACK_FORMAT}})
    data = os.path.join(out, "data", "resona", "worldgen")
    for k, v in CONFIGURED.items():
        write(os.path.join(data, "feature", k + ".json"), v)
    for k, (feat, placement) in PLACED.items():
        write(os.path.join(data, "placed_feature", k + ".json"), {"feature": feat, "placement": placement})
    for k, b in BIOMES.items():
        write(os.path.join(data, "biome", k + ".json"), biome_json({**b, **AIR[k]}))
    # the order list itself, for the Java test
    write(os.path.join(out, "feature_order.json"), {"steps": [{"step": s, "features": ORDER.get(s, [])} for s in STEPS]})
    print("wrote %d biomes, %d placed, %d configured features to %s" % (len(BIOMES), len(PLACED), len(CONFIGURED), out))


if __name__ == "__main__":
    main()
