"""Verify the only user-installable JAR contains the opt-in Friend content."""
from hashlib import sha256
from json import loads
from pathlib import Path
import tomllib
from zipfile import ZipFile


def require(condition, message):
    if not condition:
        raise SystemExit(message)


root = Path(__file__).resolve().parents[1]
jars = [p for p in (root / 'neoforge/build/libs').glob('*.jar') if not p.name.endswith('-sources.jar')]
require(len(jars) == 1, f'Expected one runtime JAR, found {jars}')
core = jars[0]
with ZipFile(core) as jar:
    meta = tomllib.loads(jar.read('META-INF/neoforge.mods.toml').decode())
    require([m['modId'] for m in meta['mods']] == ['townmarket910'], 'Invalid mod IDs')
    deps = meta.get('dependencies', {}).get('townmarket910', [])
    require(all(d['modId'] != 'townmarket910_friend' for d in deps), 'Old Friend must not be a dependency')
    names = set(jar.namelist())
    required = {'townmarket910/server-story.json', 'townmarket910/special-friend.properties',
                'data/townmarket910/tags/item/story_fruit.json',
                'data/townmarket910/tags/item/special_friend_cooked_fish.json'}
    require(required <= names, f'Missing bundled Friend resources: {required - names}')
    require('enabled=false' in jar.read('townmarket910/special-friend.properties').decode().splitlines(),
            'New worlds must default to Friend disabled')
    for recipe in ('ae_warehouse_link', 'inn_riverfish_meal', 'inn_riverfish_meal_cnk',
                   'inn_riverfish_meal_pantry', 'night_market_pastry', 'orchard_preserves'):
        path = f'data/townmarket910/recipe/{recipe}.json'
        require(path in names and loads(jar.read(path))['type'] == 'townmarket910:friend_shapeless',
                f'Friend recipe is missing or not gated: {recipe}')
    require(not any(name.endswith('/friend/FriendMod.class') for name in names), 'Bundled legacy add-on entry point')
print(f'{sha256(core.read_bytes()).hexdigest()}  {core.name}')
