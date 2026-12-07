from argparse import ArgumentParser
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont


ROOT = Path(__file__).resolve().parents[2]
OUTPUT = ROOT / 'neoforge/src/main/resources/assets/townmarket910/textures/block'


def paint(font_path):
    image = Image.new('RGB', (192, 64), '#2b231c')
    draw = ImageDraw.Draw(image)
    draw.rectangle((2, 2, 189, 61), fill='#ac7540')
    draw.rectangle((4, 4, 187, 59), fill='#402a27')
    draw.rectangle((6, 6, 185, 57), fill='#dab26d')
    draw.rectangle((8, 8, 183, 55), fill='#102648')
    draw.rectangle((10, 10, 181, 53), outline='#2f5376')
    for y in range(12, 53):
        for x in range(12, 180):
            if (x * 13 + y * 17) % 71 < 6:
                draw.point((x, y), fill='#193457')
    for x in (16, 175):
        draw.polygon([(x, 25), (x + 5, 32), (x, 39), (x - 5, 32)], fill='#bf8953')
        draw.polygon([(x, 28), (x + 3, 32), (x, 36), (x - 3, 32)], fill='#f6d795')
    for x in (5, 186):
        for y in (5, 58):
            draw.rectangle((x - 1, y - 1, x, y), fill='#ffe1a1')
    font = ImageFont.truetype(str(font_path), 29)
    mask = Image.new('L', image.size)
    ink = ImageDraw.Draw(mask)
    title = '910 菜市场'
    left, top, right, bottom = ink.textbbox((0, 0), title, font=font)
    anchor = ((192 - (right - left)) // 2 - left, (64 - (bottom - top)) // 2 - top)
    ink.text(anchor, title, font=font, fill=255)
    mask = mask.point(lambda value: 255 if value >= 124 else 0)
    image.paste('#080f22', (1, 2), mask)
    image.paste('#ffe8b5', (0, 0), mask)
    return image


def main():
    parser = ArgumentParser(description='Render the three panels of the 910 town notice header.')
    parser.add_argument('--font', type=Path, default=Path('C:/Windows/Fonts/msyhbd.ttc'))
    args = parser.parse_args()
    header = paint(args.font)
    for index in range(3):
        header.crop((index * 64, 0, (index + 1) * 64, 64)).save(OUTPUT / f'town_notice_header_{index + 1}.png')


if __name__ == '__main__':
    main()
