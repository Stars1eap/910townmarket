from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2] / 'neoforge/src/main/resources/assets/townmarket910/textures'
INK = '#19192a'
BRASS = '#b97e49'
GOLD = '#f0c27b'
LIGHT = '#ffe6a1'
TEAL = '#3dbab4'

def sprite(name, paint):
    image = Image.new('RGBA', (32, 32))
    paint(ImageDraw.Draw(image))
    image.save(ROOT / 'item' / (name + '.png'))

def book(draw, cover, emblem):
    draw.polygon([(5,6),(23,3),(27,6),(27,24),(22,28),(6,30),(3,26),(3,9)], fill=INK)
    draw.polygon([(6,8),(23,5),(25,7),(25,23),(22,26),(6,28)], fill='#c4956b')
    draw.polygon([(7,22),(24,19),(24,24),(21,26),(7,28)], fill='#f9ddb0')
    for y in (23,25,27): draw.line((8,y,20,y-2),fill='#ca9a6b')
    draw.polygon([(6,7),(22,4),(25,6),(25,21),(8,25),(5,22)], fill=cover, outline=GOLD)
    draw.line((8,8,8,22), fill=BRASS)
    draw.line((9,9,21,7), fill=GOLD)
    draw.polygon([(22,23),(22,29),(24,27),(25,28),(25,23)],fill='#a74c54')
    if emblem == 'leaf':
        draw.line([(11,18),(17,14),(20,10)], fill=LIGHT, width=2)
        draw.polygon([(13,16),(13,12),(16,13),(16,15)],fill=TEAL)
        draw.polygon([(17,12),(17,10),(21,9),(20,12)],fill='#81e0bb')
        draw.line((13,20,21,18),fill=BRASS)
    else:
        draw.polygon([(12,15),(17,10),(22,13),(22,16),(17,20),(12,19)],fill=BRASS)
        draw.polygon([(14,15),(17,12),(20,14),(20,16),(17,18),(14,17)],fill=GOLD)
        draw.point((17,15),fill='#9d474c')

def terminal(draw):
    draw.rounded_rectangle((2,3,29,28),radius=4,fill=INK)
    draw.rounded_rectangle((4,4,27,26),radius=3,fill='#234658',outline=BRASS)
    draw.line((8,5,23,5),fill=LIGHT)
    draw.rectangle((4,7,27,20),fill='#142c40',outline=GOLD)
    draw.line((6,19,25,19),fill='#29566a')
    # Draw whole 2x2 pixels so the display stays legible in a 16x16 item slot.
    digits = (
        (6, ('111', '101', '111', '001', '111')),
        (14, ('01', '11', '01', '01', '11')),
        (20, ('111', '101', '101', '101', '111')),
    )
    for left, bitmap in digits:
        for row, pattern in enumerate(bitmap):
            for column, pixel in enumerate(pattern):
                if pixel == '1':
                    x, y = left + 2 * column, 8 + 2 * row
                    draw.rectangle((x,y,x+1,y+1),fill='#b2f3db')
    draw.line((10,23,20,23),fill='#4b7889')
    for x, color in [(7,TEAL),(23,GOLD),(25,BRASS)]: draw.point((x,24),fill=color)

def core(draw):
    draw.polygon([(16,2),(28,10),(28,21),(16,29),(4,21),(4,10)],fill=INK)
    draw.polygon([(16,4),(26,11),(26,20),(16,27),(6,20),(6,11)],fill='#34485d',outline=BRASS)
    draw.polygon([(16,6),(24,13),(24,18),(16,25),(8,18),(8,13)],fill='#254063',outline=GOLD)
    draw.polygon([(16,9),(22,15),(16,22),(10,15)],fill='#1e9a98',outline=TEAL)
    draw.polygon([(16,10),(18,15),(15,19),(13,15)],fill='#a1f5d7')
    for x,y in [(7,15),(25,15),(16,6),(16,25)]: draw.point((x,y),fill=LIGHT)

def bundle(draw, gem):
    shades = ('#16564e','#258e63','#46c885','#b2f3ab') if gem else ('#3e5267','#7e9aa7','#afc8cc','#edf4e0')
    draw.polygon([(3,15),(5,10),(11,7),(15,8),(19,3),(24,4),(28,8),(29,22),(25,28),(8,29),(3,24)],fill=INK)
    draw.polygon([(4,17),(9,15),(27,18),(27,24),(23,27),(8,27),(5,24)],fill='#654a49',outline='#a37556')
    for x,y in [(8,13),(17,10),(12,18),(22,15)]:
        draw.polygon([(x-4,y+1),(x,y-5),(x+5,y-4),(x+7,y),(x+3,y+6),(x-2,y+5)],fill=shades[0],outline=INK)
        draw.polygon([(x-2,y),(x,y-4),(x+5,y-3),(x+6,y),(x+1,y+2)],fill=shades[2])
        draw.line((x,y-3,x+4,y-3),fill=shades[3])
        draw.polygon([(x+1,y+2),(x+6,y),(x+3,y+5),(x-2,y+4)],fill=shades[1])
    draw.line([(6,19),(13,24),(24,24),(28,20)],fill='#3b3044',width=3)
    draw.line([(6,18),(14,23),(24,23),(28,20)],fill=GOLD)
    draw.rectangle((13,22,16,25), fill=BRASS,outline=GOLD)

def seal_910(draw, left, top):
    for offset, glyph in [(0, ('111', '101', '111', '001', '111')),
                          (4, ('01', '11', '01', '01', '11')),
                          (7, ('111', '101', '101', '101', '111'))]:
        for y, row in enumerate(glyph):
            for x, pixel in enumerate(row):
                if pixel == '1':
                    draw.point((left + offset + x, top + y), fill=LIGHT)


def guard_blade(draw):
    draw.polygon([(3, 24), (8, 19), (11, 23), (6, 29), (2, 29)], fill='#241e29', outline=INK)
    draw.line([(5, 26), (9, 22)], fill='#8c6a62', width=2)
    draw.polygon([(8, 18), (23, 3), (30, 1), (28, 8), (13, 23)], fill='#252130', outline='#181622')
    draw.polygon([(10, 18), (24, 4), (29, 2), (26, 8), (13, 21)], fill='#5d5669')
    draw.line([(11, 19), (26, 4)], fill='#a59cb1', width=2)
    draw.line([(13, 20), (25, 8)], fill='#393246')
    draw.line([(14, 17), (22, 9)], fill='#ce985f')
    draw.polygon([(3, 15), (6, 14), (18, 25), (17, 28), (13, 27), (4, 19)], fill='#805644', outline=INK)
    draw.line([(5, 16), (15, 25), (17, 26)], fill=GOLD)
    draw.rounded_rectangle((5, 17, 17, 24), radius=2, fill='#2e2838', outline=BRASS)
    seal_910(draw, 7, 19)


def captain_blade(draw):
    guard_blade(draw)
    draw.polygon([(11, 17), (23, 4), (29, 2), (27, 7), (14, 20)], fill='#33494d')
    draw.line([(11, 17), (23, 5), (29, 2)], fill=LIGHT, width=2)
    draw.line([(14, 19), (25, 8)], fill='#52b9a7', width=2)
    draw.line([(5, 16), (8, 18)], fill=LIGHT)
    draw.line([(15, 25), (17, 26)], fill=LIGHT)
    draw.point((5, 27), fill='#ae454d')


def guard_bow(draw, draw_stage):
    bend = draw_stage
    upper = (27 - bend, 4 + bend)
    lower = (4 + bend, 27 - bend)
    rest = (15, 16)
    nock = (rest[0] - 3 * bend, rest[1] + 3 * bend)
    draw.line([upper, nock, lower], fill='#dbc9b4')
    limbs = [(29 - bend, 3 + bend), (24 - bend, 3 + bend), (25, 8), (23, 13),
             (18, 19), (12, 23), (7, 25), (3 + bend, 24 - bend), (3 + bend, 28 - bend)]
    draw.line(limbs, fill=INK, width=5)
    draw.line(limbs, fill='#51495b', width=3)
    draw.line(limbs[1:-1], fill='#a49aac')
    draw.line([(28 - bend, 3 + bend), upper], fill=GOLD, width=2)
    draw.line([(3 + bend, 27 - bend), lower], fill=GOLD, width=2)
    if bend:
        # The nock stays on the moving string; the arrow points out of the bow,
        # along the same bottom-left → top-right diagonal as vanilla's pulling sprites.
        tip = (30 - bend, 1 + bend)
        draw.line([nock, tip], fill='#c0b3a7')
        draw.polygon([(tip[0], tip[1]), (tip[0] - 4, tip[1] + 1), (tip[0] - 1, tip[1] + 4)], fill='#e6d8e8')
        draw.line([nock, (nock[0] + 1, nock[1] - 5)], fill='#bd774f')
        draw.line([nock, (nock[0] + 5, nock[1] - 1)], fill='#bd774f')
    draw.rounded_rectangle((13, 14, 25, 21), radius=2, fill='#2e2838', outline=BRASS)
    seal_910(draw, 15, 16)

def wood_block(name, board):
    img = Image.new('RGBA',(16,16))
    draw = ImageDraw.Draw(img)
    for y in range(16):
        for x in range(16):
            wood = ('#3b2d38','#5d3f40','#785346','#986b4d')
            draw.point((x,y),fill=wood[0 if y % 5 == 4 else 1+(x*3+y*19)%3])
    draw.rectangle((0,0,15,15),outline='#262735')
    draw.rectangle((1,1,14,14),outline=BRASS)
    if board:
        draw.rectangle((3,3,12,11),fill='#f5d49d',outline='#57404a')
        draw.line((5,5,10,5),fill='#875343')
        draw.line((5,7,10,7),fill='#ab7958')
        draw.line((5,9,8,9),fill='#ab7958')
        draw.point((10,10),fill='#9a544f')
    else:
        draw.rectangle((4,4,11,11),fill='#183847',outline=GOLD)
        draw.polygon([(7,5),(10,7),(8,10),(5,8)],fill='#328d86')
        draw.point((7,6),fill=LIGHT)
    for x,y in [(1,1),(14,1),(1,14),(14,14)]: draw.point((x,y),fill=LIGHT)
    img.save(ROOT / 'block' / (name+'.png'))

def crest(draw, left, top, color):
    for index, bitmap in enumerate((('111','101','111','001','111'),
                                    ('010','110','010','010','111'),
                                    ('111','101','101','101','111'))):
        for row, line in enumerate(bitmap):
            for column, cell in enumerate(line):
                if cell == '1':
                    draw.point((left + 4 * index + column, top + row), fill=color)


def banner():
    cloth = Image.new('RGBA', (20, 40), '#14243c')
    draw = ImageDraw.Draw(cloth)
    for x in range(20):
        blue = 54 + ((x * 7) % 10) + (7 if 5 <= x <= 9 else 0)
        draw.line((x, 0, x, 39), fill=(blue // 3 + 6, blue * 2 // 3 + 6, blue))
    draw.polygon([(2,4),(17,4),(17,27),(15,32),(10,37),(4,32),(2,27)],
                 fill='#172f50', outline=BRASS)
    draw.line([(2,4),(17,4)],fill=LIGHT)
    draw.line([(4,28),(7,31),(10,34),(13,31),(15,28)],fill=GOLD)
    draw.polygon([(5,12),(5,8),(7,8),(7,10),(9,10),(9,8),(10,8),
                  (10,10),(12,10),(12,8),(14,8),(14,12),(12,14),(7,14)],fill=GOLD)
    draw.line((7,13,12,13),fill=BRASS)
    crest(draw, 4, 17, LIGHT)
    draw.polygon([(10,24),(12,26),(10,28),(8,26)],fill='#74b0a8')
    draw.line((0,1,19,1),fill=BRASS)

    pattern = Image.new('RGBA', (64, 64))
    pattern.paste(cloth, (1, 1))
    pattern.paste(cloth, (22, 1))
    pattern.save(ROOT / 'entity/banner/market_910.png')

    item = Image.new('RGBA', (64, 64))
    flag = cloth.resize((30, 56), Image.Resampling.NEAREST)
    mask = Image.new('L', flag.size)
    ImageDraw.Draw(mask).polygon([(0,0),(29,0),(29,38),(27,46),(15,55),
                                  (2,46),(0,38)],fill=255)
    item.paste(flag, (17,4), mask)
    draw = ImageDraw.Draw(item)
    draw.rectangle((12,2,51,6),fill=BRASS,outline=INK)
    draw.line((14,3,49,3),fill=LIGHT)
    draw.rectangle((11,1,14,7),fill=GOLD,outline=INK)
    draw.rectangle((49,1,52,7),fill=GOLD,outline=INK)
    item.save(ROOT / 'block/market_banner.png')

def town_ui():
    directory = ROOT / 'gui/town'
    directory.mkdir(parents=True, exist_ok=True)
    seal = Image.new('RGBA', (32, 32))
    draw = ImageDraw.Draw(seal)
    shape = [(7, 2), (24, 2), (29, 7), (29, 23), (24, 28), (7, 28), (2, 23), (2, 7)]
    draw.polygon([(x + 1, y + 2) for x, y in shape], fill='#101326')
    draw.polygon(shape, fill='#293455', outline=GOLD, width=2)
    draw.line([(7, 4), (24, 4), (27, 7)], fill=LIGHT)
    draw.polygon([(9, 9), (12, 9), (12, 12), (14, 12), (14, 9), (17, 9), (17, 12),
                  (19, 12), (19, 9), (22, 9), (22, 14), (20, 16), (11, 16), (9, 14)], fill=GOLD)
    draw.line((12, 15, 19, 15), fill=BRASS)
    crest(draw, 10, 19, LIGHT)
    seal.save(directory / 'seal.png')

    roofs = Image.new('RGBA', (240, 48))
    draw = ImageDraw.Draw(roofs)
    draw.ellipse((151, 2, 183, 33), fill='#A57C5966', outline='#E6BA8C63')
    for left, bottom, width, height, tone in [
        (16, 48, 38, 16, '#1119327A'), (48, 48, 38, 23, '#1119328C'),
        (77, 48, 53, 17, '#141B3299'), (111, 48, 62, 25, '#12182FAD'),
        (159, 48, 33, 16, '#12182FC2'), (187, 48, 68, 34, '#13182DCC'),
    ]:
        peak = left + width // 2
        roof = [(left, bottom - 5), (left + 7, bottom - 10), (peak, bottom - height),
                (left + width - 7, bottom - 10), (left + width, bottom - 5)]
        draw.polygon(roof + [(left + width - 3, bottom), (left + 3, bottom)], fill=tone)
        draw.line(roof, fill='#C499695A', width=1)
        draw.line((peak, bottom - height - 2, peak, bottom - height + 1), fill='#E4B8868A')
    roofs.save(directory / 'roofs.png')


def chest():
    directory = ROOT / 'entity/chest'
    for suffix, width in (('', 14), ('_left', 15), ('_right', 15)):
        image = Image.new('RGBA', (128, 128))
        draw = ImageDraw.Draw(image)

        def panel(left, top, width, height, grain, badge=False, cover=False):
            x, y, w, h = left * 2, top * 2, width * 2, height * 2
            for dy in range(h):
                for dx in range(w):
                    texture = (dx * 7 + dy * 13 + dx * dy * 3) % 17
                    shade = texture // 5 + (0 if (dy + 1) % 7 else -6)
                    wood = (35, 58, 65) if grain else (52, 38, 34)
                    draw.point((x + dx, y + dy), fill=tuple(channel + shade for channel in wood))
            draw.rectangle((x, y, x + w - 1, y + h - 1), outline='#151e27')
            draw.rectangle((x + 1, y + 1, x + w - 2, y + h - 2), outline='#805938')
            draw.line((x + 2, y + h - 3, x + w - 3, y + h - 3), fill='#cf9b59')
            for dx in (3, w - 4):
                for dy in (3, h - 4):
                    draw.point((x + dx, y + dy), fill=LIGHT)
            if badge or cover:
                sign_x = x + w // 2 - 5
                sign_y = y + h // 2 - 2
                draw.polygon([(sign_x - 2, sign_y - 2), (sign_x + 12, sign_y - 2),
                              (sign_x + 14, sign_y + 2), (sign_x + 12, sign_y + 6),
                              (sign_x - 2, sign_y + 6), (sign_x - 4, sign_y + 2)],
                             fill='#173039', outline='#d4a35d')
                mark = Image.new('RGBA', (11, 5))
                crest(ImageDraw.Draw(mark), 0, 0, LIGHT)
                if not cover:
                    mark = mark.transpose(Image.Transpose.ROTATE_180)
                image.paste(mark, (sign_x, sign_y), mark)

        for offset, height in ((0, 5), (19, 10)):
            panel(14, offset, width, 14, offset == 19)
            panel(14 + width, offset, width, 14, offset == 0, cover=offset == 0)
            for face, (left, span) in enumerate(((0, 14), (14, width), (14 + width, 14), (28 + width, width))):
                panel(left, offset + 14, span, height, True, badge=offset == 19 and face in (1, 3))
        lock_width = 2 if not suffix else 1
        draw.rectangle((0, 0, (2 + lock_width * 2) * 2 - 1, 9), fill='#d6a263')
        draw.line((0, 2, (2 + lock_width * 2) * 2 - 1, 2), fill='#ffe9b1')
        draw.line((0, 8, (2 + lock_width * 2) * 2 - 1, 8), fill='#735133')
        image.save(directory / f'market_stock_chest{suffix}.png')


def guard_weapons():
    sprite('guard_blade', guard_blade)
    sprite('captain_blade', captain_blade)
    for stage, name in enumerate(('guard_bow', 'guard_bow_pulling_0', 'guard_bow_pulling_1', 'guard_bow_pulling_2')):
        texture = Image.new('RGBA', (32, 32))
        guard_bow(ImageDraw.Draw(texture), stage)
        # Match the curved limb and arrow direction of the vanilla bow's hand transforms.
        texture.transpose(Image.Transpose.TRANSVERSE).save(ROOT / 'item' / f'{name}.png')


def main():
    sprite('guide_book', lambda d: book(d,'#6c333f','leaf'))
    sprite('town_journal', lambda d: book(d,'#1d5557','seal'))
    sprite('market_terminal', terminal)
    sprite('terminal_core', core)
    sprite('emerald_bundle',lambda d: bundle(d,True))
    sprite('iron_bundle',lambda d: bundle(d,False))
    guard_weapons()
    wood_block('market_crate',False)
    wood_block('town_notice_board',True)
    banner()
    town_ui()
    chest()

if __name__ == '__main__':
    main()
