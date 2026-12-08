"""Build the README's pixel previews from the shipped logo, items and NPC atlases.

Requires Pillow. Actual in-game screenshots are recorded separately; this script
never edits gameplay textures or creates synthetic screenshots.
"""
import json
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "neoforge/src/main/resources/assets/townmarket910"
TEXTURES = ASSETS / "textures"
MEDIA = ROOT / "docs/media"
PIXEL = Image.Resampling.NEAREST

ITEMS = ("market_terminal", "town_journal", "town_token", "north_gate_lantern")
RESIDENTS = {
    # Story roles and builder fallback variants, matching TownMarketTownBuilder.
    "a-jiu": ("a_jiu", 9),
    "mara": ("innkeeper", 5),
    "lia": ("baker", 6),
    "hermann": ("blacksmith", 2),
    "fang-li": ("bridgekeeper", 10),
    "roland": ("captain", 1),
    "afra": ("gardener", 10),
    "wen-xing": ("lamplighter", 13),
}


def open_rgba(path):
    with Image.open(path) as image:
        return image.convert("RGBA")


def scaled(image, factor):
    return image.resize((image.width * factor, image.height * factor), PIXEL)


def card(size, stripe):
    image = Image.new("RGBA", size)
    draw = ImageDraw.Draw(image)
    w, h = size
    draw.rounded_rectangle((0, 0, w - 1, h - 1), 11, fill="#14243b", outline="#394d69", width=2)
    draw.polygon(((w // 2, 9), (w - 15, h // 2), (w // 2, h - 9), (14, h // 2)), fill="#1b3049")
    draw.line((10, h - 8, w - 11, h - 8), fill=stripe, width=2)
    return image


def center(image, layer, top=None):
    image.alpha_composite(layer, ((image.width - layer.width) // 2, (image.height - layer.height) // 2 if top is None else top))


def profile_for(data, role, variant):
    for section in ("role_profiles", "special_profiles"):
        for profile in data[section]:
            if profile["role"] == role:
                return profile
    return next(profile for profile in data["profiles"] if profile["id"] == variant)


def portrait(profile, is_mayor):
    atlas = Image.new("RGBA", (128, 128))
    for folder, key in (("base", "skin_type"), ("outfit", "outfit_type"), ("hair", "hair_style"), ("accessory", "accessory"), ("regalia", "regalia")):
        if value := profile.get(key):
            atlas.alpha_composite(open_rgba(TEXTURES / "entity/resident" / folder / f"{value}.png"))
    # Front faces of the standard humanoid head, torso and arm UV cuboids.
    # This is an icon, not a recreation of animation, lighting or the 3D pose.
    sprite = Image.new("RGBA", (20, 25))
    arm = atlas.crop((44, 20, 48, 31))
    sprite.alpha_composite(arm, (2, 14))
    sprite.alpha_composite(arm.transpose(Image.Transpose.FLIP_LEFT_RIGHT), (14, 14))
    sprite.alpha_composite(atlas.crop((20, 20, 28, 31)), (6, 14))
    sprite.alpha_composite(atlas.crop((8, 8, 16, 16)), (6, 6))
    if is_mayor:
        # The town regalia model is a separate brim and crown above the head.
        sprite.alpha_composite(atlas.crop((72, 56, 80, 60)), (6, 1))
        sprite.alpha_composite(atlas.crop((74, 14, 86, 16)), (4, 5))
    return sprite


def main():
    for folder in ("brand", "items", "residents"):
        (MEDIA / folder).mkdir(parents=True, exist_ok=True)
    crest = open_rgba(TEXTURES / "block/town_emblem_seal.png")
    scaled(crest, 3).save(MEDIA / "brand/townmarket910-seal.png", optimize=True)
    for key in ITEMS:
        item = open_rgba(TEXTURES / "item" / f"{key}.png")
        image = card((144, 132), "#b78b52")
        center(image, scaled(item, 3))
        image.save(MEDIA / "items" / f"{key}.png", optimize=True)
    skins = json.loads((ASSETS / "npc_skins/profiles.json").read_text(encoding="utf-8"))
    for name, (role, variant) in RESIDENTS.items():
        sprite = portrait(profile_for(skins, role, variant), role == "a_jiu")
        image = card((144, 152), "#bb9456" if role == "a_jiu" else "#619391")
        center(image, scaled(sprite, 5), 10)
        image.save(MEDIA / "residents" / f"{name}.png", optimize=True)


if __name__ == "__main__":
    main()
