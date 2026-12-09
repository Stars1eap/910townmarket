"""Verify the user-installable core and Friend artifacts without launching Minecraft."""
from hashlib import sha256
from pathlib import Path
import tomllib
from zipfile import ZipFile


def jar_for(module):
    jars = [p for p in Path(module, 'build', 'libs').glob('*.jar') if not p.name.endswith('-sources.jar')]
    if len(jars) != 1:
        raise SystemExit(f'Expected one runtime JAR for {module}, found {jars}')
    return jars[0]


def require(condition, message):
    if not condition:
        raise SystemExit(message)


core, friend = jar_for('neoforge'), jar_for('friend')
with ZipFile(core) as c, ZipFile(friend) as f:
    core_meta, friend_meta = (tomllib.loads(z.read('META-INF/neoforge.mods.toml').decode()) for z in (c, f))
    require([m['modId'] for m in core_meta['mods']] == ['townmarket910'], 'Invalid core mod ID')
    require([m['modId'] for m in friend_meta['mods']] == ['townmarket910_friend'], 'Invalid Friend mod ID')
    deps = friend_meta['dependencies']['townmarket910_friend']
    require(any(d['modId'] == 'townmarket910' and d['type'] == 'required' and d['side'] == 'BOTH' for d in deps),
            'Friend must require the core on both sides')
    cn, fn = set(c.namelist()), set(f.namelist())
    require('com/starsleap/townmarket/api/FriendExtension.class' in cn, 'Missing core extension API')
    fc = {name for name in fn if name.endswith('.class')}
    require('com/starsleap/townmarket/friend/FriendMod.class' in fc, 'Missing Friend entry point')
    require(all(name.startswith('com/starsleap/townmarket/friend/') for name in fc) and not (fc & cn),
            'Friend JAR contains classes owned by the core')
    for name in ('townmarket910/server-story.json', 'townmarket910/special-friend.properties',
                 'data/townmarket910/recipe/inn_riverfish_meal.json'):
        require(name in fn and name not in cn, f'Friend content must ship exclusively in the add-on: {name}')

for jar in (core, friend):
    print(f'{sha256(jar.read_bytes()).hexdigest()}  {jar.name}')
