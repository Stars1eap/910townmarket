from __future__ import annotations

import hashlib
import json
import math
import sys
from pathlib import Path

import nbtlib


DATA_VERSION = 5023
NAMES = {
    "飞艇驿站塔": "airship_station_tower",
    "中世纪小屋_四_面包店": "medieval_bakery",
    "班德尔酒馆": "bandel_tavern",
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
    "diagonalfences:minecraft/cherry_fence": "minecraft:cherry_fence",
    "diagonalfences:minecraft/pale_oak_fence": "minecraft:pale_oak_fence",
}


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
    result = {"Name": name}
    properties = entry.get("Properties")
    if properties:
        result["Properties"] = {
            str(key): str(value) for key, value in properties.items()
        }
    return result


def convert(source: Path):
    root = nbtlib.load(source)
    metadata = root["Metadata"]
    blocks = []
    for region_name, region in root["Regions"].items():
        size = {key: int(value) for key, value in region["Size"].items()}
        position = {
            key: int(value) for key, value in region["Position"].items()
        }
        sx, sy, sz = abs(size["x"]), abs(size["y"]), abs(size["z"])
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
                    blocks.append((
                        position["x"] + (x if size["x"] > 0 else -x),
                        position["y"] + (y if size["y"] > 0 else -y),
                        position["z"] + (z if size["z"] > 0 else -z),
                        block,
                    ))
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
                "Name": nbtlib.String(entry["Name"]),
                **(
                    {
                        "Properties": nbtlib.Compound({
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
        structure.gzipped = True
        structure.save(target)
        manifest.append(details)
        print(
            f"{source.stem} -> {target.name}: "
            f"{details['convertedSize']['x']}x"
            f"{details['convertedSize']['y']}x"
            f"{details['convertedSize']['z']}, "
            f"{details['nonAirBlocks']} blocks"
        )
    (output_dir.parent / "imported-litematic-manifest.json").write_text(
        json.dumps(manifest, ensure_ascii=False, indent=2) + "\n",
        encoding="utf-8",
    )


if __name__ == "__main__":
    main()
