"""Draw the 910 town characters directly in their Minecraft model UVs."""

import argparse
import json
from pathlib import Path

from PIL import Image, ImageDraw, ImageEnhance


ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / 'neoforge/src/main/resources/assets/townmarket910'
TEXTURES = ASSETS / 'textures'
RESIDENTS = TEXTURES / 'entity/resident'

# Dark surface, shadow, midtone, reflected light, highlight.
LINEN = ('#44382c', '#7d6548', '#ac8c60', '#d3b47d', '#ecce91')
CREAM = ('#595048', '#887960', '#b7a481', '#dac8a2', '#f3e1b9')
BONE = ('#353c39', '#64685a', '#a29f8b', '#c8c3a6', '#e7e0bb')
LEATHER = ('#292825', '#46352d', '#654535', '#875b3c', '#ae7c4d')
CHARCOAL = ('#201e23', '#323038', '#49434a', '#625662', '#837078')
IRON = ('#222b2e', '#39464b', '#566a6d', '#82928a', '#afbcaa')
MAIL = ('#252e2d', '#3a4946', '#52635b', '#778479', '#97a497')
GREEN = ('#1e3030', '#294540', '#3a6152', '#537b61', '#74966e')
MOSS = ('#2d3226', '#454b32', '#627346', '#879557', '#acb36b')
PINE = ('#15292b', '#233938', '#345250', '#4e7165', '#77998a')
BLUE = ('#212d3b', '#314457', '#415e78', '#5a7c90', '#7e9eaa')
INK = ('#262938', '#353d55', '#4b5774', '#697c98', '#93a0b3')
PLUM = ('#32273a', '#48364f', '#634965', '#805b7c', '#9f7897')
WINE = ('#3b282d', '#5c373e', '#804b4e', '#a7655f', '#c78772')
OCHRE = ('#483128', '#764831', '#a76439', '#c98752', '#e6ad68')
BRASS = ('#503d2c', '#836038', '#b18a50', '#dbad62', '#f3ce88')

PEACH = ('#5f3b39', '#975f52', '#c18666', '#dfa47b', '#efba8f')
OLIVE = ('#4c3530', '#775140', '#a87452', '#c99062', '#dca575')
BROWN = ('#3c2b2a', '#604235', '#825a42', '#a17655', '#b98d69')
UMBER = ('#34262a', '#523630', '#754a39', '#95634a', '#ac7958')
PINK = ('#633d3c', '#a3675c', '#cc8d72', '#e0a186', '#f2b89a')
ASH = ('#513b3c', '#83605b', '#ae8270', '#c99d85', '#dbb297')


INDIGO = ('#191b31', '#252942', '#393e61', '#515b7e', '#7d88aa')
COPPER = ('#52352f', '#835334', '#b67949', '#dfa263', '#ffe1a0')
NUMERAL_910 = ('111.01.111', '101.11.101', '111.01.101', '001.01.101', '111.11.111')


def box(x, y, width, height, depth):
    return {
        'bottom': (x + depth, y, width, depth),
        'top': (x + depth + width, y, width, depth),
        'west': (x, y + depth, depth, height),
        'front': (x + depth, y + depth, width, height),
        'east': (x + depth + width, y + depth, depth, height),
        'back': (x + 2 * depth + width, y + depth, width, height),
    }


HEAD = box(0, 0, 8, 8, 8)
HAT = box(32, 0, 8, 8, 8)
BODY = box(16, 16, 8, 12, 4)
ARM = box(40, 16, 4, 12, 4)
LEG = box(0, 16, 4, 12, 4)
SKIRT = box(0, 36, 8, 5, 4)
CAP = box(64, 32, 8, 8, 8)
CAPE = box(64, 16, 10, 14, 1)
TOWN_BRIM = box(64, 4, 12, 2, 10)
TOWN_CROWN = box(64, 48, 8, 4, 8)
HAT_BADGE = box(96, 48, 12, 7, 1)
TOWN_CAPE = box(64, 64, 10, 15, 1)
WAIST_TOKEN = box(92, 64, 12, 10, 1)
QUIVER = box(98, 32, 3, 11, 2)

VILLAGER_HEAD = box(0, 0, 8, 10, 8)
VILLAGER_HAT = box(32, 0, 8, 10, 8)
VILLAGER_BRIM = box(30, 47, 16, 16, 1)
VILLAGER_NOSE = box(24, 0, 2, 4, 2)
VILLAGER_BODY = box(16, 20, 8, 12, 6)
VILLAGER_COAT = box(0, 38, 8, 20, 6)
VILLAGER_ARM = box(44, 22, 4, 8, 4)
VILLAGER_HANDS = box(40, 38, 8, 4, 4)
VILLAGER_LEG = box(0, 22, 4, 12, 4)
CLEAR = (0, 0, 0, 0)


def layer(size=(64, 64)):
    return Image.new('RGBA', size)


def rect(draw, x, y, width, height, color):
    if width > 0 and height > 0:
        draw.rectangle((x, y, x + width - 1, y + height - 1), fill=color)


def stamp(draw, x, y, rows, colors):
    for py, row in enumerate(rows):
        for px, mark in enumerate(row):
            if mark in colors:
                draw.point((x + px, y + py), fill=colors[mark])


def seal_number(draw, x, y, light, scale=1, shadow=None):
    for row, pattern in enumerate(NUMERAL_910):
        for column, pixel in enumerate(pattern):
            if pixel == '1':
                left, top = x + column * scale, y + row * scale
                if shadow:
                    rect(draw, left, top + scale, scale, scale, shadow)
                rect(draw, left, top, scale, scale, light)


def town_token():
    image = layer((32, 32))
    draw = ImageDraw.Draw(image)
    # Braid through the bronze bail, with a narrow tassel below the stamped tablet.
    draw.line([(14, 5), (14, 2), (17, 1), (19, 3), (18, 6)], fill='#4e2330', width=3)
    draw.line([(14, 4), (15, 2), (17, 2), (18, 3)], fill='#ea7772')
    draw.line([(16, 24), (15, 27), (13, 30)], fill='#451f2b', width=4)
    draw.line([(16, 25), (15, 27), (14, 30)], fill='#bf454e', width=2)
    draw.point((13, 29), fill='#ef7772')
    draw.polygon([(11, 4), (20, 4), (22, 7), (26, 9), (27, 20), (24, 24),
                  (19, 24), (17, 27), (14, 27), (12, 24), (7, 24), (4, 20), (5, 9), (9, 7)], fill=INDIGO[0])
    draw.polygon([(12, 5), (19, 5), (21, 8), (25, 9), (26, 20), (23, 23),
                  (18, 23), (16, 26), (13, 23), (8, 23), (5, 20), (6, 9), (10, 8)], fill=COPPER[2])
    draw.line([(5, 19), (6, 10), (11, 8), (13, 5), (19, 5)], fill=COPPER[4])
    draw.line([(25, 10), (26, 20), (23, 23), (18, 23), (16, 26)], fill=COPPER[0])
    draw.polygon([(9, 9), (22, 9), (25, 12), (25, 19), (22, 22), (9, 22), (6, 19), (6, 12)],
                 fill='#234b48', outline='#192e31')
    draw.line([(8, 12), (10, 10), (21, 10), (23, 12)], fill='#4e7971')
    draw.line([(8, 20), (10, 21), (21, 21), (23, 20)], fill='#142e31')
    seal_number(draw, 6, 11, COPPER[4], scale=2, shadow='#403030')
    draw.point((15, 6), fill=INDIGO[0])
    draw.point((16, 6), fill=INDIGO[0])
    draw.point((16, 24), fill=COPPER[4])
    return image


def paint_face(atlas, uv, face, fill, details):
    x, y, width, height = uv[face]
    patch = Image.new('RGBA', (width, height), fill)
    details(ImageDraw.Draw(patch), width, height)
    atlas.alpha_composite(patch, (x, y))


def surface(atlas, uv, ramp, decoration=None, seed=0):
    colors = {'top': 3, 'bottom': 0, 'front': 2, 'east': 1, 'back': 2, 'west': 2}
    for face, shade in colors.items():
        def details(draw, width, height):
            if face != 'bottom':
                draw.line((0, 0, 0, height - 1), fill=ramp[1])
                draw.line((width - 1, 1, width - 1, height - 1), fill=ramp[1])
                draw.line((1, 0, width - 2, 0), fill=ramp[4 if face == 'top' else 3])
                for y in range(1, height - 1):
                    for x in range(1, width - 1):
                        grain = (x * 11 + y * 7 + seed * 3 + x * y * 2) % 31
                        if grain in {0, 1, 29, 30}:
                            draw.point((x, y), fill=ramp[3 if grain < 2 else 1])
            if decoration:
                decoration(draw, width, height, face)
        paint_face(atlas, uv, face, ramp[shade], details)


SKINS = {
    'male_light': (PEACH, '#386780', 'smile'),
    'male_tan': (OLIVE, '#293d37', 'stubble'),
    'male_dark': (UMBER, '#352a2a', 'beard'),
    'elder_male': (ASH, '#435454', 'elder'),
    'female_light': (PINK, '#557b51', 'smile'),
    'female_tan': (OLIVE, '#6a4632', 'freckles'),
    'female_dark': (BROWN, '#437e71', 'serious'),
    'elder_female': (ASH, '#4c3b4a', 'elder_woman'),
    'child_male': (OLIVE, '#2d4940', 'child'),
    'child_female': (PEACH, '#3a454c', 'child'),
}


def skin(atlas, uv, colors, eyes, features, villager=False):
    shadow, dusk, mid, light, sun = colors
    ivory = '#e9d6ae'
    def details(draw, width, height, face):
        if face == 'front':
            offset = 1 if villager else 0
            draw.line((0, 1, 0, height - 2), fill=dusk)
            draw.line((7, 1, 7, height - 2), fill=dusk)
            draw.line((1, height - 1, 6, height - 1), fill=dusk)
            rect(draw, 1, 2 + offset, 6, 4, light)
            stamp(draw, 0, 2 + offset, ['.ss..s..', '.ie..ei.', '...hn...', 's.lnn..s', '.d.mm.d.'],
                  {'s': dusk, 'i': ivory, 'e': eyes, 'h': sun, 'n': mid, 'l': light, 'd': mid, 'm': shadow})
            draw.point((3, 5 + offset), fill=sun)
            if features == 'smile':
                draw.line((2, 6 + offset, 5, 6 + offset), fill=shadow)
                draw.point((2, 5 + offset), fill=dusk)
                draw.point((5, 5 + offset), fill=dusk)
            elif features == 'freckles':
                for x, y in ((1, 4), (2, 5), (5, 5), (6, 4)):
                    draw.point((x, y + offset), fill=dusk)
            elif features == 'serious':
                draw.line((1, 2 + offset, 2, 2 + offset), fill=shadow)
                draw.line((5, 2 + offset, 6, 2 + offset), fill=shadow)
            if features in {'elder', 'elder_woman'}:
                draw.point((1, 5 + offset), fill=dusk)
                draw.point((6, 5 + offset), fill=dusk)
            if features in {'beard', 'elder', 'stubble'}:
                beard = '#776b61' if features == 'elder' else shadow
                draw.line((2, height - 1, 5, height - 1), fill=beard)
                draw.point((1, height - 2), fill=beard)
                draw.point((6, height - 2), fill=beard)
            if features == 'child':
                draw.point((2, 5 + offset), fill='#cb846e')
                draw.point((5, 5 + offset), fill='#cb846e')
                draw.point((4, 6 + offset), fill=light)
        elif face in {'east', 'west'}:
            edge = 0 if face == 'east' else width - 1
            draw.line((edge, 1, edge, height - 2), fill=light)
            rect(draw, 3, height - 5, 2, 3, dusk)
            draw.point((4, height - 4), fill=light)
            draw.line((1, height - 1, width - 2, height - 1), fill=dusk)
        elif face == 'back':
            rect(draw, 2, height - 2, 4, 2, dusk)
    surface(atlas, uv, colors, details, seed=4)


def base_skin(name, size=(64, 64)):
    colors, eyes, features = SKINS[name]
    atlas = layer(size)
    skin(atlas, HEAD, colors, eyes, features)
    for uv in (BODY, ARM, LEG):
        surface(atlas, uv, colors)
    return atlas


HAIR = {
    'short_dark': (CHARCOAL, ['kkkkkkkk', 'kmmmkssk', 'kmm...sk', 'k......k'], 4, None),
    'short_brown': (LEATHER, ['kkkkkkkk', 'kmmmmsmk', 'kss.sm.k', 'k.......'], 4, None),
    'silver_short': (BONE, ['kkkkkkkk', 'kmmmmmsk', 'k..sm.sk', '.......k'], 4, None),
    'black_bun': (CHARCOAL, ['kkkkkkkk', 'kmmmmsmk', 'kss..msk', 'ks....sk', 'k......k'], 5, 'bun'),
    'grey_bun': (BONE, ['kkkkkkkk', 'ksmmmmsk', 'ks.s..sk', 'k......k'], 5, 'bun'),
    'child_mop': (OCHRE, ['kkkkkkkk', 'kmsmmmsk', 'km.sm.sk', 'k..s....'], 5, None),
    'auburn_wave': (OCHRE, ['kkkkkkkk', 'kmmssmsk', 'ksm..msk', 'ks....sk', 'ks.....k', 'k......k'], 8, 'long'),
    'long_black': (CHARCOAL, ['kkkkkkkk', 'ksmmmmsk', 'ks....sk', 'km....mk', 'km....mk', 'ks....sk'], 8, 'long'),
    'hazel_crop': (LEATHER, ['kkkkkkkk', 'ksmmmsmk', 'k.s..m.k', 'k......k'], 5, None),
    'smoke_braid': (INK, ['kkkkkkkk', 'kmmmssmk', 'ksm...sk', 'k.s...mk', 'k.....mk'], 7, 'long'),
}


def hair(atlas, style, uv=HEAD, outer=HAT):
    ramp, fringe, side_depth, extension = HAIR[style]
    shadow, low, mid, hi, sun = ramp
    def front(draw, width, height):
        stamp(draw, 0, 0, fringe, {'k': low, 'm': hi, 's': mid})
        draw.line((2, 0, 3, 0), fill=hi)
    paint_face(atlas, uv, 'front', None, front)
    def top(draw, width, height):
        draw.line((0, 6, 7, 6), fill=low)
        draw.line((1, 2, 5, 2), fill=hi)
        draw.line((2, 3, 5, 3), fill=hi)
        draw.line((2, 1, 4, 1), fill=sun)
        draw.line((6, 3, 6, 6), fill=low)
    paint_face(atlas, uv, 'top', mid, top)
    for face in ('west', 'east', 'back'):
        def edges(draw, width, height):
            if face == 'back':
                rect(draw, 0, 0, width, min(height, side_depth + 2), low)
                rect(draw, 1, 0, width - 2, side_depth, mid)
                draw.line((2, 1, 5, 1), fill=hi)
                draw.line((2, 2, 2, side_depth - 1), fill=hi)
            else:
                edge = 0 if face == 'west' else 7
                for x in range(8):
                    depth = max(1, side_depth - (abs(x - edge) // 2))
                    rect(draw, x, 0, 1, depth, low)
                    if depth > 2 and x % 3:
                        rect(draw, x, 1, 1, depth - 2, mid)
                draw.line((3, 1, 4, 1), fill=hi)
        paint_face(atlas, uv, face, None, edges)
    if extension == 'bun':
        def bun(draw, width, height):
            stamp(draw, 0, 0, ['...kk...', '..kmmk..', '.kmmmsk.', '.kmsssk.', '..kssk..', '...bb...'],
                  {'k': shadow, 's': low, 'm': mid, 'b': BRASS[2]})
        paint_face(atlas, outer, 'back', None, bun)
    if extension == 'long':
        def locks(draw, width, height):
            stamp(draw, 0, 4, ['k......k', 'km....sk', 'ks....mk', 'k......k'], {'k': low, 's': mid, 'm': hi})
        paint_face(atlas, outer, 'front', None, locks)


# Material, contrasting textile, trim, trousers, boots, and garment cut.
OUTFITS = {
    'commoner': (GREEN, CREAM, BRASS, LEATHER, LEATHER, 'tunic'),
    'street_vest': (OCHRE, BLUE, BRASS, INK, LEATHER, 'vest'),
    'linen_dress': (PINE, LINEN, BRASS, GREEN, LEATHER, 'overdress'),
    'farmer': (MOSS, LINEN, BRASS, LEATHER, LEATHER, 'overalls'),
    'smith': (CHARCOAL, OCHRE, IRON, CHARCOAL, LEATHER, 'forge'),
    'master_smith': (IRON, LEATHER, COPPER, CHARCOAL, LEATHER, 'forge'),
    'a_jiu': (INDIGO, WINE, COPPER, INDIGO, CHARCOAL, 'a_jiu'),
    'guildmaster': (BLUE, INK, BRASS, INK, CHARCOAL, 'guildmaster'),
    'fisher': (PINE, LEATHER, COPPER, CHARCOAL, LEATHER, 'fisher'),
    'elder': (PLUM, WINE, BRASS, CHARCOAL, LEATHER, 'shawl'),
    'baker': (OCHRE, CREAM, BRASS, LEATHER, LEATHER, 'baker'),
    'scholar': (BLUE, BONE, BRASS, INK, CHARCOAL, 'folio'),
    'merchant': (WINE, GREEN, BRASS, LEATHER, LEATHER, 'merchant'),
    'weaver': (PLUM, INK, BRASS, CHARCOAL, LEATHER, 'weave'),
    'guard_officer': (IRON, PINE, BRASS, GREEN, LEATHER, 'officer'),
    'aviator': (LEATHER, CREAM, BRASS, BLUE, LEATHER, 'aviator'),
    'miner': (IRON, OCHRE, BRASS, CHARCOAL, LEATHER, 'forge'),
    'youth': (BLUE, LINEN, BRASS, BLUE, LEATHER, 'tunic'),
    'child': (WINE, LINEN, BRASS, CHARCOAL, LEATHER, 'overalls'),
    'seamstress': (PLUM, LINEN, BRASS, PLUM, CHARCOAL, 'weave'),
    'innkeeper': (WINE, CREAM, BRASS, CHARCOAL, LEATHER, 'innkeeper'),
    'quartermaster': (OCHRE, PINE, BRASS, CHARCOAL, LEATHER, 'merchant'),
    'priest': (PLUM, CREAM, BRASS, PLUM, CHARCOAL, 'priest'),
    'steward': (BLUE, PINE, BRASS, INK, CHARCOAL, 'merchant'),
    'gardener': (GREEN, OCHRE, BRASS, MOSS, LEATHER, 'garden'),
    'gatekeeper': (PINE, WINE, BRASS, LEATHER, LEATHER, 'officer'),
    'clerk': (INK, BONE, BRASS, INK, CHARCOAL, 'folio'),
    'guard': (IRON, PINE, BRASS, GREEN, LEATHER, 'guard'),
    'archer': (GREEN, MAIL, BRASS, LEATHER, LEATHER, 'archer'),
}


def dress_torso(draw, width, height, face, design):
    fabric, accent, trim, _, _, cut = design
    if face in {'top', 'bottom'}:
        return
    draw.line((0, height - 1, width - 1, height - 1), fill=fabric[0])
    if face != 'front':
        y = 10 if cut in {'priest', 'folio', 'weave'} else 8
        draw.line((0, y, width - 1, y), fill=trim[2] if y == 10 else LEATHER[1])
        if face == 'back' and cut in {'merchant', 'aviator', 'guard', 'archer', 'officer'}:
            draw.line((1, 1, 6, 6), fill=LEATHER[2] if cut == 'archer' else accent[1], width=2)
            draw.point((3, 4), fill=trim[3])
        if face == 'back' and cut in {'baker', 'innkeeper', 'forge', 'overalls', 'garden', 'fisher'}:
            draw.line((1, 2, 6, 7), fill=accent[1])
            draw.line((6, 2, 1, 7), fill=accent[1])
            draw.line((3, 9, 5, 9), fill=accent[3])
        return
    stamp(draw, 0, 0, ['..slls..', '..skks..', '...sl...', '...ss...'],
          {'k': accent[1], 'l': accent[4], 's': trim[3]})
    if cut in {'tunic', 'shawl', 'weave', 'garden', 'merchant', 'officer', 'guard', 'archer', 'aviator'}:
        draw.line((0, 8, 7, 8), fill=LEATHER[0])
        draw.line((0, 9, 7, 9), fill=LEATHER[2])
        draw.line((3, 8, 4, 8), fill=trim[4])
    if cut == 'tunic':
        draw.line((3, 3, 3, 7), fill=accent[1])
        draw.point((4, 5), fill=trim[3])
        draw.line((1, 10, 5, 10), fill=fabric[3])
    elif cut in {'a_jiu', 'guildmaster', 'vest'}:
        stamp(draw, 0, 1, ['ha....ah', 'sag..gas', 'saoggaas', '.a.ggaa.', '.a.goa..', '.a.gga..', 'aa.goa.a'],
              {'a': fabric[3], 'o': trim[4], 'g': trim[2], 's': accent[1], 'h': accent[3]})
        draw.line((0, 8, 7, 8), fill=LEATHER[0])
        draw.line((1, 9, 6, 9), fill=trim[2])
        if cut == 'guildmaster':
            stamp(draw, 3, 9, ['.kgk', 'gllk', 'glll'], {'g': LINEN[4], 'l': LINEN[2], 'k': fabric[0]})
        elif cut == 'a_jiu':
            stamp(draw, 1, 10, ['cs..sc', '.cssc.'], {'c': trim[3], 's': accent[3]})
        else:
            draw.line((0, 3, 0, 6), fill=accent[3])
    elif cut == 'overdress':
        stamp(draw, 0, 2, ['.a....a.', '.la..al.', '..lall..', '...all..', '..lhas..', '.alsass.'],
              {'a': accent[2], 'l': accent[3], 'h': accent[4], 's': accent[1]})
        draw.line((1, 9, 6, 9), fill=WINE[2])
        draw.point((2, 10), fill=WINE[3])
    elif cut == 'fisher':
        stamp(draw, 0, 1, ['.g...g..', '.l..g.h.', '.ggg.l..', '.hhhll..', '.hhllh..', '.hlhhhs.', '.lhhhhs.',
                           '.glllls.', '..sggs..', '..slls..'],
              {'g': accent[2], 'h': PINE[2], 's': LEATHER[1], 'l': PINE[3]})
        draw.line((0, 9, 2, 9), fill=accent[3])
        draw.point((1, 10), fill=accent[2])
    elif cut == 'shawl':
        stamp(draw, 0, 1, ['ss.....s', 'hl....sh', 'chl..slc', 'cchlshcc', 'kcccocck'],
              {'s': accent[1], 'h': trim[3], 'l': accent[3], 'c': accent[2], 'k': accent[0], 'o': trim[4]})
        draw.line((1, 10, 6, 10), fill=trim[2])
    elif cut in {'weave', 'garden'}:
        stamp(draw, 0, 2, ['s......l', 'ss....lc', '.ss..lcc', '..sslc..', '...oc...'],
              {'s': accent[1], 'l': accent[3], 'c': accent[2], 'o': trim[4]})
        stamp(draw, 1, 10, ['skkssk'], {'s': accent[3], 'k': trim[2]})
    elif cut == 'merchant':
        stamp(draw, 0, 1, ['ao....ga', 'aog..goa', 'sag..gas', '.agooga.', '.ag..ga.', '.ag..ga.', 'ag....ga'],
              {'a': accent[2], 'o': trim[4], 'g': trim[2], 's': accent[0]})
    elif cut in {'overalls', 'baker', 'forge', 'innkeeper'}:
        apron = LEATHER if cut in {'overalls', 'forge'} else accent
        stamp(draw, 0, 1, ['.s....s.', '.h....h.', '.slllls.', '.slllls.', '.slllls.', '.slmlls.', '.sllmls.',
                           '.hllllh.', '.slllls.', '.slllls.', '.ssllss.'],
              {'s': apron[1], 'h': trim[3], 'l': apron[2], 'm': apron[3]})
        if cut == 'forge':
            draw.point((2, 6), fill='#bc7951')
            draw.point((5, 9), fill='#8b6651')
        elif cut in {'baker', 'innkeeper'}:
            draw.line((2, 8, 5, 8), fill=accent[4])
            if cut == 'innkeeper':
                stamp(draw, 1, 2, ['h....h', '.h..h.', '..hh..', '.h..h.'], {'h': accent[4]})
                draw.line((2, 9, 5, 9), fill=accent[3])
    elif cut in {'priest', 'folio'}:
        stamp(draw, 0, 1, ['.hs..sh.', '..hs.h..', '..hssh..', '..hssh..', '..hoph..', '..hssh..', '..hssh..',
                           '..hssh..', '..h..h..', 's.h..h.s'],
              {'s': accent[1], 'h': trim[3], 'o': trim[4], 'p': accent[4]})
        if cut == 'folio':
            draw.rectangle((4, 8, 6, 10), fill=BLUE[0])
            draw.line((4, 8, 4, 10), fill=trim[2])
            draw.point((5, 10), fill=accent[3])
    elif cut in {'officer', 'guard', 'archer', 'aviator'}:
        detail = accent if cut in {'officer', 'guard'} else LEATHER
        stamp(draw, 0, 1, ['ss....sk', 'ls...skh', 'lss.skhl', 'lmskhll.', 'llkhls..', '.khlss..', 'khlsss..'],
              {'s': detail[1], 'k': detail[0], 'h': detail[3], 'l': fabric[3], 'm': trim[3]})
        if cut in {'officer', 'guard'}:
            draw.line((1, 10, 6, 10), fill=accent[2])
        elif cut == 'archer':
            draw.point((5, 5), fill=MAIL[3])
            draw.point((6, 6), fill=MAIL[2])


SERVICE_BADGES = {
    'smith': ('.gggg', '..g..', '..g..', '.g...', 'g....'),
    'quartermaster': ('.ggg.', 'g...g', 'ggggg', 'g...g', 'ggggg'),
    'baker': ('..g..', '.ggg.', 'ggggg', 'g...g', '.ggg.'),
    'gardener': ('....g', '..ggg', '.ggg.', '..g..', '.g...'),
    'guard_officer': ('g.g.g', 'ggggg', 'g...g', '.g.g.', '..g..'),
    'gatekeeper': ('g.g.g', 'ggggg', 'g...g', 'g...g', 'g...g'),
    'priest': ('..g..', '.g.g.', 'g...g', '.g.g.', '..g..'),
    'steward': ('.ggg.', '.g.g.', '.ggg.', '...g.', '..gg.'),
    'clerk': ('.ggg.', '.ggg.', '.g.g.', '.ggg.', '.gg..'),
    'airship': ('..g..', '.g.g.', 'ggggg', '.ggg.', '..g..'),
}


def outfit(atlas, name):
    design = OUTFITS[name]
    main, accent, trim, pants, boots, cut = design
    surface(atlas, BODY, main, lambda d, w, h, f: dress_torso(d, w, h, f, design), seed=5)
    def sleeve(draw, width, height, face):
        if face in {'top', 'bottom'}:
            return
        if cut in {'guard', 'officer', 'archer', 'aviator'}:
            rect(draw, 0, 1, width, 3, accent[1])
            draw.line((0, 1, width - 2, 1), fill=accent[3])
            draw.line((0, 3, width - 1, 3), fill=trim[2])
            rect(draw, 0, 7, width, 3, accent[0] if cut != 'archer' else LEATHER[1])
            draw.point((1, 8), fill=trim[3])
        elif cut in {'a_jiu', 'guildmaster', 'innkeeper', 'overdress', 'fisher'} or name == 'master_smith':
            if cut in {'innkeeper', 'overdress'}:
                rect(draw, 0, 0, width, 4, accent[2])
                draw.line((0, 0, width - 1, 0), fill=accent[4])
                draw.line((0, 4, width - 1, 4), fill=main[1])
            cuff = LEATHER if cut in {'fisher', 'forge'} else accent
            rect(draw, 0, 7, width, 3, cuff[1])
            draw.line((0, 7, width - 1, 7), fill=trim[3])
            draw.line((1, 8, width - 1, 8), fill=cuff[3])
            draw.point((1, 9), fill=trim[2])
        else:
            draw.line((0, 6, width - 1, 6), fill=main[1])
            draw.line((0, 7, width - 1, 7), fill=accent[1])
            draw.line((1, 8, width - 1, 8), fill=accent[3])
            draw.point((1, 9), fill=trim[2])
        rect(draw, 0, 10, width, 2, CLEAR)
    badge = SERVICE_BADGES.get(name)
    if badge is not None:
        x, y, _, _ = BODY['front']
        draw = ImageDraw.Draw(atlas)
        draw.rounded_rectangle((x + 2, y + 1, x + 7, y + 7), radius=1, fill=INK[0], outline=BRASS[1])
        stamp(draw, x + 3, y + 2, badge, {'g': BRASS[4]})
    surface(atlas, ARM, main, sleeve, seed=3)
    def trousers(draw, width, height, face):
        if face == 'bottom':
            rect(draw, 0, 0, width, height, boots[0])
        if face in {'front', 'east', 'west', 'back'}:
            cuff = 4 if cut == 'fisher' else 6
            rect(draw, 0, cuff, width, 11 - cuff, boots[2])
            draw.line((0, cuff, width - 1, cuff), fill=boots[0])
            draw.line((0, cuff + 1, width - 2, cuff + 1), fill=boots[3])
            draw.line((0, 11, width - 1, 11), fill=boots[0])
            draw.line((width - 1, 7, width - 1, 10), fill=boots[1])
            if face == 'front':
                draw.point((1, 8), fill=trim[3])
                draw.point((1, 9), fill=boots[1])
    surface(atlas, LEG, pants, trousers, seed=8)
    def skirt(draw, width, height, face):
        if face not in {'front', 'east', 'west', 'back'}:
            return
        draw.line((0, 0, width - 1, 0), fill=main[1])
        draw.line((0, height - 1, width - 1, height - 1), fill=main[0])
        if cut in {'baker', 'innkeeper', 'forge'} and face == 'front':
            apron = LEATHER if cut == 'forge' else accent
            rect(draw, 1, 0, width - 2, height - 1, apron[2])
            draw.line((2, height - 2, width - 3, height - 2), fill=apron[4])
        else:
            draw.line((0, 3, width - 1, 3), fill=trim[2])
            draw.point((width // 2, 2), fill=main[3])
    surface(atlas, SKIRT, main, skirt, seed=9)


def headwear(atlas, uv, fabric, trim, depth, nose=False):
    def decoration(draw, width, height, face):
        if face == 'top':
            draw.line((1, 1, width - 2, 1), fill=fabric[4])
            draw.line((width - 2, 2, width - 2, height - 2), fill=fabric[2])
            return
        if face == 'bottom':
            rect(draw, 0, 0, width, height, CLEAR)
            return
        rect(draw, 0, depth, width, height - depth, CLEAR)
        draw.line((0, depth - 1, width - 1, depth - 1), fill=trim[1])
        draw.line((1, depth - 2, width - 2, depth - 2), fill=trim[3])
        if face == 'front':
            draw.point((width // 2 - 1, depth - 1), fill=trim[4])
            if nose:
                rect(draw, width // 2 - 1, depth, 2, 3, fabric[1])
                draw.point((width // 2 - 1, depth), fill=fabric[4])
                draw.point((width // 2 - 1, depth + 1), fill=fabric[3])
        if face in {'east', 'west', 'back'}:
            flank = depth + (3 if face == 'back' else 2)
            rect(draw, 0, depth, width, flank - depth, fabric[1])
            draw.line((1, flank - 1, width - 2, flank - 1), fill=fabric[2])
    surface(atlas, uv, fabric, decoration, seed=9)


CAPS = {
    'hat_blue': (BLUE, BRASS, 3, False),
    'hat_yellow': (LINEN, LEATHER, 2, False),
    'headwrap': (WINE, OCHRE, 3, False),
    'guard_coif': (IRON, BRASS, 3, True),
    'baker_cap': (CREAM, LINEN, 3, False),
    'forge_wrap': (LEATHER, IRON, 2, False),
    'green_cap': (MOSS, BRASS, 3, False),
}
SCARVES = {'scarf': GREEN, 'scarf_wine': WINE, 'special_halo': CREAM}
ACCESSORIES = ('none', 'apron', 'glasses', 'goggles', *CAPS, *SCARVES)


def accessory(atlas, name):
    if name == 'none':
        return
    if name in CAPS:
        headwear(atlas, HAT, *CAPS[name])
        return
    if name in {'glasses', 'goggles'}:
        def lenses(draw, width, height):
            if name == 'glasses':
                stamp(draw, 0, 2, ['.kk..kk.', 'k..kk..k', '.kk..kk.'], {'k': BRASS[2]})
            else:
                stamp(draw, 0, 0, ['kkkkkkkk', 'klokkllk', 'klllklok', '.kk..kk.'],
                      {'k': LEATHER[1], 'o': IRON[4], 'l': IRON[2]})
        paint_face(atlas, HEAD, 'front', None, lenses)
        return
    if name == 'apron':
        def apron(draw, width, height):
            draw.point((2, 3), fill=BRASS[3])
            draw.point((5, 3), fill=BRASS[3])
            rect(draw, 2, 8, 2, 2, LEATHER[1])
            draw.point((2, 8), fill=LEATHER[3])
        paint_face(atlas, BODY, 'front', None, apron)
        return
    color = SCARVES[name]
    def scarf(draw, width, height):
        stamp(draw, 0, 0, ['..lllls.', '.sllhh..', '..scss..', '...ohs..', '...sl...'],
              {'s': color[1], 'c': color[2], 'l': color[3], 'h': color[4], 'o': BRASS[3]})
    paint_face(atlas, BODY, 'front', None, scarf)



# Headwear, cape, and metal finishes for each visibly distinct profession.
REGALIA = {
    'a_jiu': (INDIGO, INDIGO, COPPER),
    'blacksmith': (CHARCOAL, WINE, COPPER),
    'innkeeper': (CREAM, WINE, BRASS),
    'guildmaster': (BLUE, BLUE, BRASS),
    'fisher': (LEATHER, PINE, COPPER),
    'town': (PINE, PINE, BRASS),
}


def cape(atlas, uv, cloth, metal, prominent=False):
    def weave(draw, width, height, face):
        if face not in {'front', 'back'}:
            return
        draw.line((0, 0, 0, height - 1), fill=metal[2])
        draw.line((width - 1, 0, width - 1, height - 1), fill=metal[1])
        draw.line((1, 1, width - 2, 1), fill=cloth[3])
        draw.line((1, height - 2, width - 2, height - 2), fill=metal[3])
        draw.line((1, height - 1, width - 2, height - 1), fill=metal[1])
        draw.line((2, 2, 2, height - 3), fill=cloth[3])
        draw.line((width - 3, 2, width - 3, height - 3), fill=cloth[1])
        if face == 'back':
            # An uninterrupted dark panel and a full-width five-row number survive the blocky silhouette.
            rect(draw, 0, 4, width, 7, cloth[0])
            draw.line((0, 4, width - 1, 4), fill=metal[3 if prominent else 1])
            seal_number(draw, 0, 5, metal[4], shadow=metal[1])
            draw.line((1, 11, width - 2, 11), fill=metal[3 if prominent else 2])
            if prominent:
                draw.point((1, 2), fill=metal[4])
                draw.point((width - 2, 2), fill=metal[4])
                draw.line((2, height - 3, width - 3, height - 3), fill=metal[2])
    surface(atlas, uv, cloth, weave, seed=3)


def town_regalia(name):
    atlas = layer((128, 128))
    hat, cloth, metal = REGALIA[name]

    def hatband(draw, width, height, face):
        if face in {'front', 'back', 'west', 'east'}:
            draw.line((0, height - 2, width - 1, height - 2), fill=metal[2])
            draw.line((0, height - 1, width - 1, height - 1), fill=metal[1])
            if name in {'innkeeper', 'fisher'}:
                for x in range(1, width - 1, 2):
                    draw.point((x, 0), fill=hat[4])
        elif face == 'top':
            if name in {'innkeeper', 'fisher'}:
                for y in range(2, height - 1, 2):
                    draw.line((1, y, width - 3, y), fill=hat[4 if (y % 4) else 2])
            else:
                draw.line((1, 1, width - 2, 1), fill=metal[3])
                draw.line((1, 2, 1, height - 2), fill=metal[2])
    surface(atlas, TOWN_CROWN, hat, hatband, seed=9)
    surface(atlas, TOWN_BRIM, hat, hatband, seed=11)

    def badge(draw, width, height):
        rect(draw, 0, 0, width, height, metal[3])
        rect(draw, 1, 1, width - 2, height - 2, INDIGO[0])
        draw.point((0, 0), fill=CLEAR)
        draw.point((width - 1, 0), fill=CLEAR)
        draw.point((0, height - 1), fill=CLEAR)
        draw.point((width - 1, height - 1), fill=CLEAR)
        seal_number(draw, 1, 1, metal[4])
    paint_face(atlas, HAT_BADGE, 'front', None, badge)
    for face in ('top', 'bottom', 'west', 'east'):
        paint_face(atlas, HAT_BADGE, face, metal[1], lambda *_: None)

    def pendant(draw, width, height, face):
        draw.polygon([(5, 0), (6, 0), (6, 2), (9, 2), (11, 4), (11, 7), (9, 9), (2, 9), (0, 7),
                      (0, 4), (2, 2), (5, 2)], fill=metal[2])
        draw.polygon([(2, 3), (9, 3), (10, 4), (10, 7), (9, 8), (2, 8), (1, 7), (1, 4)], fill=INDIGO[0])
        if face == 'front':
            seal_number(draw, 1, 3, metal[4])
    for face in ('front', 'back'):
        paint_face(atlas, WAIST_TOKEN, face, None, lambda d, w, h: pendant(d, w, h, face))
    for face in ('west', 'east'):
        paint_face(atlas, WAIST_TOKEN, face, None, lambda d, w, h: rect(d, 0, 4, w, 4, metal[1]))
    cape(atlas, TOWN_CAPE, cloth, metal, prominent=name == 'a_jiu')
    return atlas


def market_guard(name, skin_name, hair_name, eyewear='none'):
    atlas = base_skin(skin_name, (128, 128))
    outfit(atlas, name)
    hair(atlas, hair_name)
    accessory(atlas, eyewear)
    cap = {
        'guard': (IRON, BRASS, 3, True),
        'archer': (PINE, GREEN, 3, False),
    }[name]
    headwear(atlas, CAP, *cap)
    if name == 'archer':
        def quiver(draw, width, height, face):
            if face in {'top', 'bottom'}:
                return
            rect(draw, 0, 0, width, 3, LEATHER[0])
            draw.line((0, 3, width - 1, 3), fill=BRASS[3])
            draw.line((0, height - 2, width - 1, height - 2), fill=BRASS[2])
            draw.line((0, 0, 0, 1), fill=CREAM[3])
            if width == 3:
                draw.line((2, 1, 2, 2), fill=CREAM[4])
        surface(atlas, QUIVER, LEATHER, quiver)
    else:
        cape(atlas, CAPE, PINE, BRASS)
    return atlas


VILLAGER_WEAR = {
    'market_farmer': (MOSS, LINEN, OCHRE, OLIVE, 'short_brown', ('.h..', 'hlh.', '.h..', 's...')),
    'stallholder_produce': (OCHRE, OCHRE, LINEN, OLIVE, 'short_brown', ('.h..', '.l..', 'sss.', '.s..')),
    'stallholder_fish': (BLUE, PINE, LINEN, OLIVE, 'short_dark', ('.s..', 'hshs', 'ssss', '.s..')),
    'stallholder_cloth': (PLUM, PLUM, BRASS, OLIVE, 'hazel_crop', ('hhh.', 'hsh.', 'hsh.', 'hhh.')),
    'stallholder_tools': (IRON, LEATHER, BRASS, OLIVE, 'short_dark', ('hhl.', '.h..', '.h..', 'ss..')),
}


def town_villager(name):
    cloth, hat, trim, complexion, hairstyle, emblem = VILLAGER_WEAR[name]
    atlas = layer()
    skin(atlas, VILLAGER_HEAD, complexion, '#293e38', 'stubble', villager=True)
    hair(atlas, hairstyle, VILLAGER_HEAD, VILLAGER_HAT)
    surface(atlas, VILLAGER_NOSE, complexion, seed=8)
    headwear(atlas, VILLAGER_HAT, hat, trim, 3)
    def straw(draw, width, height):
        for row in range(2, height - 2):
            draw.line((2, row, width - 3, row), fill=hat[3 if row % 3 else 4])
        draw.line((2, 2, 13, 2), fill=hat[4])
        draw.line((2, 13, 13, 13), fill=hat[1])
        draw.line((2, 2, 2, 13), fill=hat[2])
        draw.line((13, 2, 13, 13), fill=hat[2])
        draw.rectangle((0, 0, width - 1, height - 1), outline=hat[1])
    for face in ('front', 'back'):
        paint_face(atlas, VILLAGER_BRIM, face, hat[2], straw)
    for face in ('top', 'bottom', 'east', 'west'):
        x, y, width, height = VILLAGER_BRIM[face]
        rect(ImageDraw.Draw(atlas), x, y, width, height, hat[1])
    surface(atlas, VILLAGER_BODY, cloth, seed=6)
    def smock(draw, width, height, face):
        if face not in {'top', 'bottom'}:
            draw.line((0, 6, width - 1, 6), fill=LEATHER[0])
            draw.line((0, 7, width - 1, 7), fill=LEATHER[2])
            draw.line((0, 17, width - 1, 17), fill=LINEN[2])
            draw.line((0, 19, width - 1, 19), fill=cloth[0])
        if face == 'front':
            rect(draw, 1, 1, 6, 15, LEATHER[1])
            rect(draw, 2, 2, 4, 13, LEATHER[2])
            draw.point((2, 2), fill=BRASS[4])
            draw.point((5, 2), fill=BRASS[4])
            draw.line((2, 6, 5, 6), fill=LEATHER[3])
            stamp(draw, 3, 9, emblem, {'s': trim[2], 'h': LINEN[4], 'l': BRASS[3]})
    surface(atlas, VILLAGER_COAT, cloth, smock, seed=3)
    surface(atlas, VILLAGER_ARM, cloth, seed=7)
    def crossed(draw, width, height, face):
        if face in {'front', 'back'}:
            rect(draw, 0, 0, width, height, LEATHER[1])
            rect(draw, 1, 1, 6, 2, complexion[2])
            draw.line((3, 1, 5, 1), fill=complexion[4])
        elif face == 'top':
            draw.line((1, 1, width - 2, 1), fill=complexion[3])
    surface(atlas, VILLAGER_HANDS, cloth, crossed)
    surface(atlas, VILLAGER_LEG, LEATHER, seed=9)
    return atlas


def box_face(atlas, uv, face):
    x, y, width, height = uv[face]
    return atlas.crop((x, y, x + width, y + height))


def scaled(part, width, height):
    return part.resize((width, height), Image.Resampling.NEAREST)


def paste_face(page, atlas, uv, face, xy, size=None, brightness=1.0):
    image = box_face(atlas, uv, face)
    if brightness != 1.0:
        image = ImageEnhance.Brightness(image).enhance(brightness)
    if size:
        image = scaled(image, *size)
    page.alpha_composite(image, xy)


def portrait(atlas, outfit_name, cap=None, regalia=None):
    width, height = 48, 84
    result = Image.new('RGBA', (width, height), '#172828')
    draw = ImageDraw.Draw(result)
    accent = OUTFITS[outfit_name][0]
    background = (accent[0], '#263d38', '#304c41', '#3a5747')
    for y in range(1, height - 1):
        draw.line((1, y, 46, y), fill=background[y // 28])
    draw.polygon([(5, 82), (5, 24), (9, 16), (16, 10), (24, 8), (32, 10), (39, 16), (43, 24), (43, 82)],
                 fill=background[1], outline='#627452')
    draw.polygon([(8, 82), (8, 25), (12, 19), (18, 15), (24, 13), (31, 15), (37, 19), (40, 25), (40, 82)],
                 fill=background[2])
    draw.polygon([(13, 55), (13, 29), (17, 23), (24, 20), (31, 23), (35, 29), (35, 56)], fill=background[3])
    for x, y in ((8, 42), (42, 55), (15, 16), (35, 17), (6, 56), (38, 37), (11, 34), (34, 24)):
        draw.point((x, y), fill='#81916a')
    draw.ellipse((5, 74, 44, 85), fill='#182c2c')
    if regalia:
        _, cloth, metal = REGALIA[regalia]
        draw.polygon([(12, 43), (32, 43), (40, 49), (44, 79), (5, 79), (7, 52)], fill=cloth[1], outline=metal[2])
    # The enlarged bust follows the same clothes, skin, and accessories as the entity.
    for uv, xy, size, face, light in (
        (ARM, (4, 46), (10, 34), 'front', .85), (BODY, (33, 45), (8, 36), 'east', .76),
        (BODY, (12, 45), (24, 36), 'front', 1.0), (ARM, (35, 47), (9, 33), 'front', .93),
        (HEAD, (31, 22), (7, 25), 'east', .84), (HEAD, (10, 22), (24, 25), 'front', 1.07),
        (HEAD, (11, 19), (24, 4), 'top', .93), (HAT, (32, 20), (7, 27), 'east', .89),
        (HAT, (9, 20), (26, 27), 'front', 1.06), (HAT, (10, 18), (26, 4), 'top', .93),
    ):
        paste_face(result, atlas, uv, face, xy, size, light)
    if cap:
        paste_face(result, atlas, CAP, 'east', (33, 20), (7, 28), .83)
        paste_face(result, atlas, CAP, 'front', (8, 20), (27, 28), 1.05)
        paste_face(result, atlas, CAP, 'top', (9, 16), (27, 5), .96)
        if cap == 'archer':
            draw = ImageDraw.Draw(result)
            draw.line((39, 46, 42, 36), fill=LEATHER[1], width=2)
            draw.line((42, 38, 44, 35), fill=CREAM[3])
    if regalia:
        brim, crown, hem = REGALIA_PREVIEW[regalia]
        cap_y = 23 - crown
        paste_face(result, atlas, TOWN_CROWN, 'east', (34, cap_y), (6, crown), .82)
        paste_face(result, atlas, TOWN_CROWN, 'front', (10, cap_y), (24, crown), 1.02)
        paste_face(result, atlas, TOWN_CROWN, 'top', (11, cap_y - 3), (25, 3), 1.04)
        paste_face(result, atlas, TOWN_BRIM, 'east', (22 + brim // 2, 23), (4, 5), .78)
        paste_face(result, atlas, TOWN_BRIM, 'front', (22 - brim // 2, 23), (brim, 5))
        paste_face(result, atlas, HAT_BADGE, 'front', (16, cap_y + int(crown > 7)))
        paste_face(result, atlas, WAIST_TOKEN, 'front', (13, 69), (10, 11) if hem == 18 else (8, 9))
    draw = ImageDraw.Draw(result)
    draw.rectangle((0, 0, 47, 83), outline='#172522')
    draw.rectangle((2, 2, 45, 81), outline='#89724d')
    for x, y, dx, dy in ((2, 2, 1, 1), (45, 2, -1, 1), (2, 81, 1, -1), (45, 81, -1, -1)):
        draw.line((x, y, x + dx * 5, y), fill='#d3ac67')
        draw.line((x, y, x, y + dy * 4), fill='#d3ac67')
        draw.point((x + dx * 2, y + dy * 2), fill='#d3ac67')
    return result


# Projected widths, crown heights, and cape lengths for the portrait and contact sheet.
REGALIA_PREVIEW = {
    'a_jiu': (36, 13, 18),
    'blacksmith': (30, 7, 15),
    'innkeeper': (29, 9, 15),
    'guildmaster': (33, 9, 15),
    'fisher': (41, 7, 15),
    'town': (31, 9, 15),
}

STANDALONE = (
    'male_street', 'male_farmer', 'male_craftsman', 'male_elder', 'female_gardener', 'female_baker',
    'female_elder', 'female_youth', 'male_miner', 'male_merchant', 'male_scholar', 'male_child',
    'female_weaver', 'female_innkeeper', 'female_elder_blue', 'female_child',
)


def compose(profile, layers):
    base = layers['base'][profile['skin_type']]
    regalia = profile.get('regalia')
    result = layer((128, 128) if regalia else base.size)
    result.alpha_composite(base)
    for folder, key in (('outfit', 'outfit_type'), ('hair', 'hair_style'), ('accessory', 'accessory')):
        result.alpha_composite(layers[folder][profile[key]])
    if regalia:
        result.alpha_composite(layers['regalia'][regalia])
    return result


def images():
    yield TEXTURES / 'item/town_token.png', town_token()
    layers = {
        'base': {name: base_skin(name) for name in SKINS},
        'hair': {}, 'outfit': {}, 'accessory': {},
        'regalia': {name: town_regalia(name) for name in REGALIA},
    }
    for name in HAIR:
        image = layer()
        hair(image, name)
        layers['hair'][name] = image
    for name in OUTFITS.keys() - {'guard', 'archer'}:
        image = layer()
        outfit(image, name)
        layers['outfit'][name] = image
    for name in ACCESSORIES:
        image = layer()
        accessory(image, name)
        layers['accessory'][name] = image
    config = json.loads((ASSETS / 'npc_skins/profiles.json').read_text(encoding='utf-8'))
    portraits = {}
    for folder, contents in layers.items():
        for name, atlas in sorted(contents.items()):
            yield RESIDENTS / folder / f'{name}.png', atlas
    for profile, alias in zip(config['profiles'], STANDALONE, strict=True):
        variant = profile['id']
        image = compose(profile, layers)
        yield RESIDENTS / f'{alias}.png', image
        portraits[f'resident_{variant}'] = portrait(image, profile['outfit_type'])
    for profile in config['special_profiles'] + config['role_profiles']:
        role = profile['role']
        atlas = compose(profile, layers)
        portraits[role] = portrait(atlas, profile['outfit_type'], regalia=profile.get('regalia'))
        if role == 'a_jiu':
            yield TEXTURES / 'entity/market_vendor.png', atlas
    guard_variants = {
        'guard': [('male_tan', 'short_dark'), ('female_dark', 'smoke_braid'),
                  ('elder_male', 'silver_short', 'glasses'), ('female_light', 'auburn_wave')],
        'archer': [('female_tan', 'smoke_braid'), ('male_light', 'hazel_crop'),
                   ('elder_female', 'grey_bun', 'glasses'), ('male_dark', 'short_dark')],
    }
    for role, profiles in guard_variants.items():
        for variant, profile in enumerate(profiles):
            atlas = market_guard(role, *profile)
            suffix = f'_{variant}' if variant else ''
            yield TEXTURES / 'entity' / f'market_{role}{suffix}.png', atlas
            portraits[f'{role}{suffix}'] = portrait(atlas, role, cap=role)
    for name in VILLAGER_WEAR:
        yield TEXTURES / 'entity' / f'{name}.png', town_villager(name)
    portraits['resident'] = portraits['resident_0']
    portraits['vendor'] = portraits['a_jiu']
    for name, image in portraits.items():
        yield TEXTURES / 'gui/portraits' / f'{name}.png', image


def model_preview(atlas, name, regalia=None, skirt=False):
    figure = Image.new('RGBA', (34, 38), '#2b4440')
    if name in VILLAGER_WEAR:
        for uv, xy in ((VILLAGER_LEG, (12, 22)), (VILLAGER_LEG, (16, 22)), (VILLAGER_COAT, (12, 10)),
                       (VILLAGER_ARM, (8, 12)), (VILLAGER_ARM, (20, 12)), (VILLAGER_HANDS, (12, 16)),
                       (VILLAGER_HEAD, (12, 4)), (VILLAGER_NOSE, (15, 9)), (VILLAGER_HAT, (12, 4))):
            paste_face(figure, atlas, uv, 'front', xy)
        ImageDraw.Draw(figure).line((9, 7, 22, 7), fill=LINEN[3])
        return figure
    offset_y = 3 if regalia else 0
    for side, x in (('front', 0), ('back', 17)):
        for uv, xy in ((LEG, (12, 22)), (LEG, (16, 22)), (BODY, (12, 10)), (ARM, (8, 10)),
                       (ARM, (20, 10)), (HEAD, (12, 2)), (HAT, (12, 2))):
            paste_face(figure, atlas, uv, side, (xy[0] + x - 8, xy[1] + offset_y))
        if name.startswith('female_') or skirt:
            paste_face(figure, atlas, SKIRT, side, (4 + x, 18 + offset_y))
        if name.startswith(('market_guard', 'market_archer')):
            paste_face(figure, atlas, CAP, side, (4 + x, 2))
            if side == 'back':
                if name.startswith('market_archer'):
                    paste_face(figure, atlas, QUIVER, 'back', (10 + x, 9))
                else:
                    paste_face(figure, atlas, CAPE, 'back', (3 + x, 10))
    if regalia:
        figure = scaled(figure, figure.width * 3, figure.height * 3)
        brim, crown, hem = REGALIA_PREVIEW[regalia]
        for side, center in (('front', 24), ('back', 75)):
            paste_face(figure, atlas, TOWN_CROWN, side, (center - 13, 17 - crown), (26, crown))
            paste_face(figure, atlas, TOWN_BRIM, side, (center - brim // 2, 17), (brim, 3))
        paste_face(figure, atlas, HAT_BADGE, 'front', (18, 17 - (crown + 7) // 2))
        paste_face(figure, atlas, WAIST_TOKEN, 'front', (14, 64), (10, 8))
        cape_width = 33 if regalia == 'a_jiu' else 30
        paste_face(figure, atlas, TOWN_CAPE, 'back', (75 - cape_width // 2, 39), (cape_width, hem * 3))
    return figure


def contact_sheet(assets, preview_path):
    asset_map = dict(assets)
    config = json.loads((ASSETS / 'npc_skins/profiles.json').read_text(encoding='utf-8'))
    layers = {folder: {path.stem: image for path, image in assets if path.parent == RESIDENTS / folder}
              for folder in ('base', 'outfit', 'hair', 'accessory', 'regalia')}
    featured = []
    priority = {name: index for index, name in enumerate(('a_jiu', 'innkeeper', 'blacksmith', 'guildmaster', 'fisher'))}
    roles = config['special_profiles'] + config['role_profiles']
    for profile in sorted(roles, key=lambda entry: priority.get(entry['role'], len(priority))):
        role = profile['role']
        if regalia := profile.get('regalia'):
            skin = profile['skin_type']
            skirt = skin.startswith('female_') or skin.endswith('_female')
            featured.append((role, model_preview(compose(profile, layers), role, regalia, skirt), 1))
    small_skins = [(path.stem, model_preview(atlas, path.stem), 3) for path, atlas in assets
                   if path.parent in {RESIDENTS, TEXTURES / 'entity'} and path.stem != 'market_vendor']
    big_portraits = [(path.stem, art, 2) for path, art in assets
                     if path.parent == TEXTURES / 'gui/portraits' and path.stem not in {'resident', 'vendor'}]
    token = Image.new('RGBA', (34, 38), '#2b4440')
    token.alpha_composite(asset_map[TEXTURES / 'item/town_token.png'], (1, 3))
    items = featured[:5] + [('town_token', token, 3)] + featured[5:] + small_skins + big_portraits
    columns, cell_width, cell_height = 8, 112, 191
    rows = (len(items) + columns - 1) // columns
    sheet = Image.new('RGB', (columns * cell_width, rows * cell_height), '#202c2c')
    draw = ImageDraw.Draw(sheet)
    for index, (name, art, zoom) in enumerate(items):
        x = index % columns * cell_width
        y = index // columns * cell_height
        enlarged = scaled(art, art.width * zoom, art.height * zoom)
        sheet.paste(enlarged, (x + (cell_width - enlarged.width) // 2, y + 4))
        draw.text((x + 5, y + cell_height - 17), name, fill='#e7d3ab')
    preview_path.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(preview_path)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--check', action='store_true', help='Check the shipped PNGs against this source.')
    parser.add_argument('--preview', type=Path, help='Write a contact sheet for visual inspection.')
    args = parser.parse_args()
    assets = list(images())
    mismatches = []
    for path, image in assets:
        if args.check:
            if not path.is_file():
                mismatches.append(path)
                continue
            with Image.open(path) as actual:
                if actual.mode != image.mode or actual.size != image.size or actual.tobytes() != image.tobytes():
                    mismatches.append(path)
        else:
            path.parent.mkdir(parents=True, exist_ok=True)
            image.save(path, optimize=True)
    if mismatches:
        raise SystemExit('NPC assets differ from source:\n' + '\n'.join(str(path.relative_to(ROOT)) for path in mismatches))
    if args.preview:
        contact_sheet(assets, args.preview)
    print(f'{"Verified" if args.check else "Wrote"} {len(assets)} NPC assets')


if __name__ == '__main__':
    main()
