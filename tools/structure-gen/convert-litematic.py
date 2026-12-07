from __future__ import annotations

import gzip
import hashlib
import json
import sys
from pathlib import Path

import nbtlib


DATA_VERSION = 5023
LATEST_TEMPLATES = {
    "城门": "town_gate",
    "中式灯笼路灯": "chinese_street_lantern",
    "风车磨坊": "farm_windmill",
    "风车1": "farm_windmill_1",
    "风车2": "farm_windmill_2",
    "风车3": "farm_windmill_3",
    "渔夫小屋": "fisher_cottage",
    "生存小屋1": "farm_cottage_1",
    "生存小屋2": "farm_cottage_2",
    "公会大厅": "guild_hall",
    "盘龙哨塔": "dragon_watchtower",
    "哨塔_橡木": "oak_watchtower",
    "花船": "flower_ship",
    "牛舍": "cattle_barn",
    "樱花木小型住宅_农场版": "cherry_farmhouse",
    "草莓小筑": "strawberry_cottage",
    "村民交易所_一": "civic_exchange",
    "小灯塔": "harbor_lighthouse",
    "市政厅": "town_hall",
    "从林木小凉亭": "jungle_pavilion",
    "地球树雕像": "earth_tree_statue",
    "樱花树_小": "cherry_park_tree",
}
NAMES = {
    **LATEST_TEMPLATES,
    "飞艇驿站塔": "airship_station_tower",
    "中世纪小屋_四_面包店": "medieval_bakery",
    "班德尔酒馆": "bandel_tavern",
    "茶坊": "tea_house",
    "中世纪村庄房屋_居民区": "medieval_residential",
    "中世纪飞艇_短翼": "airship_short_wing",
    "哨塔小屋": "watchtower_cottage",
    "石砖钟楼": "stone_brick_clocktower",
    "幽匿神殿": "sculk_temple",
    "交易大厅": "trading_hall",
    "利维坦灯塔": "leviathan_lighthouse",
    "中世纪田野小屋": "medieval_field_cottage",
    "仓库熔炉工坊": "warehouse_forge",
    "苍樱别墅": "azure_cherry_manor",
    "中世纪木桥": "medieval_bridge",
    "大型中世纪酒馆": "grand_medieval_tavern",
    "中世纪大仓库": "medieval_grand_warehouse",
    "大型公会仓库": "grand_guild_warehouse",
    "碧蓝之家": "azure_house",
    "壁炉小屋": "hearth_cottage",
    "酒桶小木屋": "barrel_cabin",
    "池塘樱花树": "cherry_pond",
    "哭泣的爬行者神庙": "crying_creeper_temple",
    "樱花日式小屋": "sakura_cottage",
}
REPLACEMENTS = {
    "minecraft:grass": "minecraft:short_grass",
    "minecraft:chain": "minecraft:iron_chain",
    "diagonalfences:minecraft/cherry_fence": "minecraft:cherry_fence",
    "diagonalfences:minecraft/pale_oak_fence": "minecraft:pale_oak_fence",
}
BUILDING_MATERIAL_REPLACEMENTS = json.loads(
    Path(__file__).with_name("building-material-replacements.json").read_text(encoding="utf-8")
)


def unpack(states: list[int], bits: int, index: int) -> int:
    start = index * bits
    first = start >> 6
    shift = start & 63
    last = ((index + 1) * bits - 1) >> 6
    value = states[first] >> shift
    if first != last:
        value |= states[last] << (64 - shift)
    return value & ((1 << bits) - 1)


def palette_entry(entry):
    name = REPLACEMENTS.get(str(entry["Name"]), str(entry["Name"]))
    if not name.startswith("minecraft:"):
        raise ValueError(
            f"Only vanilla blocks are allowed, found {name}. "
            "Add an explicit replacement first."
        )
    properties = entry.get("Properties", {})
    replacement = BUILDING_MATERIAL_REPLACEMENTS.get(name)
    if replacement:
        name = replacement
        properties = {
            "facing": properties["facing"]
        } if replacement == "minecraft:grindstone" and "facing" in properties else {}
    result = {"Name": name}
    if properties:
        result["Properties"] = {
            str(key): str(value) for key, value in properties.items()
        }
    return result


def convert(source: Path):
    root = nbtlib.load(source)
    metadata = root["Metadata"]
    # Copy block states and positions only. Litematica tile entities and entities can
    # carry inventories, loot tables, or display items from the source world.
    blocks = []
    # Existing town templates keep their released coordinates and door anchors.
    legacy_orientation = source.stem not in LATEST_TEMPLATES
    for region in root["Regions"].values():
        size = {key: int(value) for key, value in region["Size"].items()}
        position = {
            key: int(value) for key, value in region["Position"].items()
        }
        sx, sy, sz = abs(size["x"]), abs(size["y"]), abs(size["z"])
        minimum = {axis: position[axis] + min(0, size[axis] + 1) for axis in "xyz"}
        palette = [
            palette_entry(entry)
            for entry in region["BlockStatePalette"]
        ]
        bits = max(2, (len(palette) - 1).bit_length())
        states = [
            int(value) & ((1 << 64) - 1)
            for value in region["BlockStates"]
        ]
        for y in range(sy):
            for z in range(sz):
                for x in range(sx):
                    index = y * sx * sz + z * sx + x
                    block = palette[unpack(states, bits, index)]
                    if block["Name"] in {
                        "minecraft:air",
                        "minecraft:cave_air",
                        "minecraft:void_air",
                    }:
                        continue
                    template = NAMES[source.stem]
                    if template == "fisher_cottage" and block["Name"] == "minecraft:water":
                        continue
                    if template == "town_gate" and (y == 0 or not 24 <= z <= 50 or block["Name"] in {
                        "minecraft:dirt", "minecraft:grass_block", "minecraft:short_grass", "minecraft:sunflower",
                    }):
                        continue
                    if legacy_orientation:
                        x_world = position["x"] + (x if size["x"] > 0 else -x)
                        y_world = position["y"] + (y if size["y"] > 0 else -y)
                        z_world = position["z"] + (z if size["z"] > 0 else -z)
                    else:
                        x_world, y_world, z_world = minimum["x"] + x, minimum["y"] + y, minimum["z"] + z
                    blocks.append((x_world, y_world, z_world, block))
    if not blocks:
        raise ValueError(f"{source.name}: no non-air blocks")

    min_x = min(block[0] for block in blocks)
    min_y = min(block[1] for block in blocks)
    min_z = min(block[2] for block in blocks)
    max_x = max(block[0] for block in blocks)
    max_y = max(block[1] for block in blocks)
    max_z = max(block[2] for block in blocks)
    normalized = sorted(
        (
            (x - min_x, y - min_y, z - min_z, block)
            for x, y, z, block in blocks
        ),
        key=lambda item: (item[1], item[2], item[0]),
    )

    palette = []
    palette_ids = {}
    transformed = []
    for x, y, z, block in normalized:
        if source.stem == "花船" and (y == 0 and x == 0 or y == 35 and x == 51):
            continue  # Isolated selection markers outside the hull and roof.
        if source.stem == "樱花树_小" and block["Name"] in {"minecraft:grass_block", "minecraft:waxed_lightning_rod"}:
            continue  # Selection markers from the source world, outside the actual tree.
        key = json.dumps(block, sort_keys=True, ensure_ascii=False)
        state = palette_ids.get(key)
        if state is None:
            state = len(palette)
            palette_ids[key] = state
            palette.append(block)
        transformed.append((x, y, z, state))

    width, height, depth = (
        max_x - min_x + 1,
        max_y - min_y + 1,
        max_z - min_z + 1,
    )
    output = nbtlib.File(nbtlib.Compound({
        "DataVersion": nbtlib.Int(DATA_VERSION),
        "size": nbtlib.List[nbtlib.Int](
            (nbtlib.Int(value) for value in (width, height, depth))
        ),
        "palette": nbtlib.List[nbtlib.Compound](
            nbtlib.Compound({
                "id": nbtlib.String(entry["Name"]),
                **(
                    {
                        "properties": nbtlib.Compound({
                            key: nbtlib.String(value)
                            for key, value in entry["Properties"].items()
                        })
                    }
                    if "Properties" in entry
                    else {}
                ),
            })
            for entry in palette
        ),
        "blocks": nbtlib.List[nbtlib.Compound](
            nbtlib.Compound({
                "pos": nbtlib.List[nbtlib.Int](
                    (nbtlib.Int(value) for value in (x, y, z))
                ),
                "state": nbtlib.Int(state),
            })
            for x, y, z, state in transformed
        ),
        "entities": nbtlib.List[nbtlib.Compound](),
    }))
    manifest = {
        "source": source.name,
        "sourceSha256": hashlib.sha256(source.read_bytes()).hexdigest().upper(),
        "sourceDataVersion": int(root["MinecraftDataVersion"]),
        "sourceAuthor": str(metadata.get("Author", "")),
        "converted": f"{NAMES[source.stem]}.nbt",
        "convertedSize": {"x": width, "y": height, "z": depth},
        "nonAirBlocks": len(transformed),
    }
    return output, manifest


def match_watchtower_to_gate(source):
    matched = nbtlib.File(source)
    replacements = {
        "sandstone": "stone_bricks", "packed_mud": "smooth_stone", "mud_bricks": "stone_bricks",
        "granite": "polished_andesite", "brown_concrete": "calcite", "brown_wool": "calcite",
        "oak_planks": "spruce_planks", "stripped_oak_log": "stripped_spruce_log", "oak_wood": "spruce_wood",
    }
    palette = matched["palette"]
    for index, state in enumerate(list(palette)):
        name = str(state["id"]).removeprefix("minecraft:")
        if name in replacements:
            replacement = nbtlib.Compound(state)
            replacement["id"] = nbtlib.String("minecraft:" + replacements[name])
            palette[index] = replacement
    for block in matched["blocks"]:
        state = palette[int(block["state"])]
        name = str(state["id"])
        y = int(block["pos"][1])
        if y >= 23 and name in {"minecraft:spruce_stairs", "minecraft:spruce_slab"}:
            cap = nbtlib.Compound(state)
            cap["id"] = nbtlib.String(name.replace("spruce", "deepslate_tile"))
            if cap not in palette:
                palette.append(cap)
            block["state"] = nbtlib.Int(palette.index(cap))
    return matched


def wall_watchtower(source):
    result = nbtlib.File(source)
    cutoff = 9
    result["size"] = nbtlib.List[nbtlib.Int](
        nbtlib.Int(value) for value in (int(source["size"][0]), int(source["size"][1]) - cutoff,
                                        int(source["size"][2]))
    )
    blocks = []
    for block in source["blocks"]:
        x, y, z = map(int, block["pos"])
        if y >= cutoff:
            blocks.append(nbtlib.Compound({"pos": nbtlib.List[nbtlib.Int](
                nbtlib.Int(value) for value in (x, y - cutoff, z)
            ), "state": block["state"]}))
    result["blocks"] = nbtlib.List[nbtlib.Compound](blocks)
    return result


def save_structure(structure, target):
    with target.open("wb") as raw:
        with gzip.GzipFile(fileobj=raw, filename="", mode="wb", mtime=0) as compressed:
            structure.write(compressed)


def main():
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8")
    if len(sys.argv) != 3:
        raise SystemExit("usage: convert-litematic.py INPUT_DIR OUTPUT_DIR")
    input_dir = Path(sys.argv[1])
    output_dir = Path(sys.argv[2])
    output_dir.mkdir(parents=True, exist_ok=True)
    manifest = []
    for source in sorted(input_dir.glob("*.litematic"), key=lambda path: path.name):
        name = NAMES.get(source.stem)
        if name is None:
            continue
        structure, details = convert(source)
        target = output_dir / f"{name}.nbt"
        save_structure(structure, target)
        if name == "watchtower_cottage":
            save_structure(match_watchtower_to_gate(structure), output_dir / "matched_watchtower.nbt")
        if name == "oak_watchtower":
            save_structure(wall_watchtower(structure), output_dir / "oak_wall_watchtower.nbt")
        manifest.append(details)
        print(
            f"{source.stem} -> {target.name}: "
            f"{details['convertedSize']['x']}x"
            f"{details['convertedSize']['y']}x"
            f"{details['convertedSize']['z']}, "
            f"{details['nonAirBlocks']} blocks"
        )
    manifest_path = output_dir.parent / "imported-litematic-manifest.json"
    if manifest_path.is_file():
        previous = {entry["converted"]: entry for entry in json.loads(manifest_path.read_text(encoding="utf-8"))}
        previous.update({entry["converted"]: entry for entry in manifest})
        manifest = sorted(previous.values(), key=lambda entry: entry["source"])
    manifest_path.write_text(
        json.dumps(manifest, ensure_ascii=False, indent=2) + "\n",
        encoding="utf-8",
    )


if __name__ == "__main__":
    main()
