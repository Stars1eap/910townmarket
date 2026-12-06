from __future__ import annotations

import sys
from pathlib import Path

import nbtlib
from PIL import Image, ImageDraw


COLORS = {
    "stone": (125, 125, 125),
    "andesite": (135, 137, 138),
    "deepslate": (76, 76, 82),
    "spruce": (95, 67, 42),
    "dark_oak": (67, 43, 20),
    "brick": (145, 73, 58),
    "terracotta": (176, 111, 86),
    "glass": (190, 212, 214),
    "water": (63, 115, 190),
    "leaves": (62, 106, 54),
    "lantern": (247, 188, 76),
    "gold": (246, 196, 58),
    "air": None,
}


def color_for(name: str):
    key = name.removeprefix("minecraft:")
    if "door" in key or "planks" in key or "log" in key or "fence" in key or "barrel" in key:
        return COLORS["dark_oak" if "dark_oak" in key else "spruce"]
    if "deepslate" in key or "blackstone" in key:
        return COLORS["deepslate"]
    if "andesite" in key or "cobblestone" in key or "stone" in key:
        return COLORS["stone"]
    if "brick" in key:
        return COLORS["brick"]
    if "terracotta" in key or "sandstone" in key or "calcite" in key:
        return COLORS["terracotta"]
    if "glass" in key:
        return COLORS["glass"]
    if "water" in key:
        return COLORS["water"]
    if "leaves" in key or "vine" in key or "moss" in key:
        return COLORS["leaves"]
    if "lantern" in key or "campfire" in key:
        return COLORS["lantern"]
    if "gold" in key or "yellow" in key:
        return COLORS["gold"]
    if key in {"air", "cave_air", "void_air"}:
        return None
    return COLORS["stone"]


def shade(color, factor: float):
    return tuple(max(0, min(255, round(channel * factor))) for channel in color)


def parse_structure(path: Path):
    root = nbtlib.load(path)
    palette = [str(entry["Name"]) for entry in root["palette"]]
    blocks = {}
    for entry in root["blocks"]:
        x, y, z = (int(value) for value in entry["pos"])
        blocks[(x, y, z)] = palette[int(entry["state"])]
    return tuple(int(value) for value in root["size"]), blocks


def render(path: Path, output: Path):
    size, blocks = parse_structure(path)
    width, height, depth = size
    scale = max(2, min(7, int(1600 / max(width + depth, height * 2 + width + depth))))
    cube = scale * 2
    origin_x = depth * scale + 40
    origin_y = max(blocks, key=lambda pos: pos[1] + 1)[1] * scale + 50
    image = Image.new(
        "RGBA",
        (int((width + depth + 2) * scale + 80), int((width + depth) * scale + height * cube + 90)),
        (238, 241, 244, 255),
    )
    draw = ImageDraw.Draw(image)

    def project(x: float, y: float, z: float):
        return (
            origin_x + (x - z) * scale,
            origin_y + (x + z) * scale - y * cube,
        )

    visible = []
    for (x, y, z), name in blocks.items():
        color = color_for(name)
        if color is None:
            continue
        exposed = any((x + dx, y + dy, z + dz) not in blocks
                      for dx, dy, dz in ((1, 0, 0), (-1, 0, 0), (0, 1, 0),
                                        (0, -1, 0), (0, 0, 1), (0, 0, -1)))
        if exposed:
            visible.append((x + z + y * 0.01, x, y, z, color))

    for _, x, y, z, color in sorted(visible):
        top = [project(x, y + 1, z), project(x + 1, y + 1, z),
               project(x + 1, y + 1, z + 1), project(x, y + 1, z + 1)]
        left = [project(x, y, z + 1), project(x + 1, y, z + 1),
                project(x + 1, y + 1, z + 1), project(x, y + 1, z + 1)]
        right = [project(x + 1, y, z), project(x + 1, y, z + 1),
                 project(x + 1, y + 1, z + 1), project(x + 1, y + 1, z)]
        draw.polygon(left, fill=shade(color, 0.72))
        draw.polygon(right, fill=shade(color, 0.86))
        draw.polygon(top, fill=shade(color, 1.08))

    draw.rectangle((0, 0, image.width - 1, image.height - 1), outline=(47, 54, 61, 255), width=2)
    output.parent.mkdir(parents=True, exist_ok=True)
    image.save(output)
    return width, height, depth, len(blocks)


def main():
    if len(sys.argv) != 3:
        raise SystemExit("usage: render-template-previews.py STRUCTURE_ROOT OUTPUT_ROOT")
    source = Path(sys.argv[1])
    target = Path(sys.argv[2])
    for file in sorted(source.rglob("*.nbt")):
        relative = file.relative_to(source).with_suffix(".png")
        width, height, depth, count = render(file, target / relative)
        print(f"{relative}: {width}x{height}x{depth}, {count} blocks")


if __name__ == "__main__":
    main()
