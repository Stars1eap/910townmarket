from io import BytesIO
from pathlib import Path
from subprocess import check_output

from PIL import Image, ImageColor, ImageDraw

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
    draw.rounded_rectangle((3,4,28,28),radius=4,fill=INK)
    draw.rounded_rectangle((5,5,26,26),radius=3,fill='#234658',outline=BRASS)
    draw.rectangle((7,8,24,19),fill='#142c40',outline=GOLD)
    draw.polygon([(8,9),(23,9),(23,13),(8,17)],fill='#29566a')
    draw.line([(9,16),(12,16),(15,12),(18,14),(22,11)],fill=TEAL,width=2)
    draw.line((10,22,20,22),fill='#4b7889')
    for x, color in [(8,TEAL),(21,GOLD),(23,BRASS)]: draw.point((x,24),fill=color)
    draw.line((8,6,21,6),fill=LIGHT)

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

def material_atlas(name, rows, palette):
    image = Image.new('RGBA', (32,32))
    pix = image.load()
    for y in range(32):
        for x in range(32):
            family = next((family for x0,y0,x1,y1,family in rows if x0<=x<x1 and y0<=y<y1), 'body')
            tones = palette[family]
            i = 0 if x % 7 == 0 else 3 if (x+2*y) % 11 < 2 else 2 if (x * 3 + y) % 7 < 4 else 1
            pix[x,y] = (*ImageColor.getrgb(tones[i]),255)
    image.save(ROOT / 'item' / (name + '.png'))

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

def banner():
    path = ROOT / 'block' / 'market_banner.png'
    image = Image.open(path).convert('RGBA')
    for y in range(image.height):
        for x in range(image.width):
            r,g,b,a = image.getpixel((x,y))
            if not a: continue
            if r > 125 and r > b + 24:
                base = (235,174,91) if (x+y)%9 else (255,223,146)
            elif b > r + 15:
                base = (32+(x%5)*2,66+(x%9)*2,113+(x%7)*3)
            else: continue
            image.putpixel((x,y),(*base,a))
    image.save(path)

def chest():
    path = ROOT / 'entity/chest/market_stock_chest.png'
    seed_path = path.relative_to(ROOT.parents[6]).as_posix()
    original = check_output(['git', 'show', f'v0.0.3:{seed_path}'], cwd=ROOT.parents[6])
    image = Image.open(BytesIO(original)).convert('RGBA')
    for y in range(image.height):
        for x in range(image.width):
            r,g,b,a = image.getpixel((x,y))
            if a and r >= 35:
                rgb = (min(255,r+18),min(255,g+5),max(0,b-8)) if r > 140 else (max(0,r-9),min(255,g+4),min(255,b+16))
                image.putpixel((x,y),(*rgb,a))
    image.save(path)

def main():
    sprite('guide_book', lambda d: book(d,'#6c333f','leaf'))
    sprite('town_journal', lambda d: book(d,'#1d5557','seal'))
    sprite('market_terminal', terminal)
    sprite('terminal_core', core)
    sprite('emerald_bundle',lambda d: bundle(d,True))
    sprite('iron_bundle',lambda d: bundle(d,False))
    metals = {'body': ('#2a2841','#464666','#67779a','#adbacf'), 'grip': ('#33273d','#5c394a','#7a4b59','#b97a71'),
              'trim': ('#614444','#a67352','#d19b62','#ffe5a3'), 'string': ('#827079','#ab9b94','#e6cfb3','#fff2d4')}
    material_atlas('guard_blade',[(8,19,20,21,'trim'),(12,21,15,31,'grip')],metals)
    material_atlas('guard_bow',[(0,22,32,32,'grip'),(0,0,9,32,'trim'),(22,0,32,32,'string')],metals)
    wood_block('market_crate',False)
    wood_block('town_notice_board',True)
    banner()
    chest()

if __name__ == '__main__':
    main()
