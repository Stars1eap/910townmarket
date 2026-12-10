"""Smoke-test installable JARs with a clean, preinstalled NeoForge server."""
import argparse
import json
import os
import re
from pathlib import Path
import shutil
import socket
import subprocess
import time

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('server', type=Path, help='NeoForge 26.3.0.119 server installation, without mods')
parser.add_argument('output', type=Path, help='new directory for independent worlds and logs')
parser.add_argument('--java', default='java')
parser.add_argument('--guide-me', type=Path, help='matching GuideME JAR for optional AE2 smoke test')
args = parser.parse_args()
root = Path(__file__).resolve().parents[1]
jars = [p for p in (root / 'neoforge/build/libs').glob('*.jar') if not p.name.endswith('-sources.jar')]
if len(jars) != 1:
    raise SystemExit(f'Expected one main runtime JAR, got {jars}')
core = jars[0]
args.output.mkdir(parents=True, exist_ok=False)


def prepare(name, mods):
    run = args.output / name
    shutil.copytree(args.server / 'libraries', run / 'libraries')
    moddir = run / 'mods'
    moddir.mkdir()
    for mod in mods:
        shutil.copy2(mod, moddir)
    return run


def set_enabled(run, enabled):
    config = run / 'check-world/data/townmarket910/config/special-friend.properties'
    config.parent.mkdir(parents=True, exist_ok=True)
    config.write_text(f'# Existing save configuration\nenabled={str(enabled).lower()}\n', encoding='utf-8')
    return config.read_bytes()


TOWN_SEED = 8985331266693284140  # r3 could not find a site for this seed.
RESOLVED = re.compile(r'Resolved 910 worldgen town (BlockPos\{[^}]+\})')


def check(run, name, enabled, *, immediate_stop=False, expect_town=False, seed=-5321598886943897313):
    platform = 'win' if os.name == 'nt' else 'unix'
    launch = f'libraries/net/neoforged/neoforge/26.3.0.119/{platform}_args.txt'
    with socket.socket() as sock:
        sock.bind(('127.0.0.1', 0))
        port = sock.getsockname()[1]
    (run / 'eula.txt').write_text('eula=true\n', encoding='utf-8')
    (run / 'server.properties').write_text(
        'level-name=check-world\nserver-ip=127.0.0.1\nonline-mode=false\n'
        f'server-port={port}\nview-distance=4\nsimulation-distance=3\ngenerate-structures=true\n'
        f'level-seed={seed}\n', encoding='utf-8')
    console = run / f'{name}-console.txt'
    with console.open('wb') as log:
        proc = subprocess.Popen([args.java, '-Dfile.encoding=UTF-8', '-XX:ActiveProcessorCount=4', '-Xmx2G', '@' + launch, 'nogui'],
                                cwd=run, stdin=subprocess.PIPE, stdout=log, stderr=subprocess.STDOUT)
        try:
            deadline = time.monotonic() + (480 if expect_town else 300)
            while time.monotonic() < deadline and proc.poll() is None:
                text = console.read_text(encoding='utf-8', errors='replace')
                if 'For help, type "help"' in text and (not expect_town or RESOLVED.search(text)):
                    proc.stdin.write(b'stop\n' if immediate_stop else b'save-all flush\nstop\n')
                    proc.stdin.flush()
                    if proc.wait(timeout=100) != 0:
                        raise RuntimeError(f'{name}: nonzero exit status')
                    break
                time.sleep(0.5)
            else:
                raise RuntimeError(f'{name}: server did not finish startup or resolve its expected town; see {console}')
        except Exception:
            print(console.read_text(encoding='utf-8', errors='replace')[-12000:], flush=True)
            raise
        finally:
            if proc.poll() is None:
                proc.kill()
                proc.wait()
    text = console.read_text(encoding='utf-8', errors='replace')
    world = run / 'check-world/data/townmarket910'
    config = world / 'config/special-friend.properties'
    if f'enabled={str(enabled).lower()}' not in config.read_text(encoding='utf-8').splitlines():
        raise RuntimeError(f'{name}: the per-save opt-in is missing or wrong')
    if not (world / 'config/night-market.properties').is_file() and enabled:
        raise RuntimeError(f'{name}: Friend did not load its bundled story')
    errors = ('Server story is unavailable', 'Special Friend data unavailable',
              'Parsing error loading recipe townmarket910:', 'Failed to recover the 910 worldgen town')
    saved = 'Saving chunks for level' if immediate_stop else 'Saved the game'
    if saved not in text or any(error in text for error in errors):
        raise RuntimeError(f'{name}: world save, recipe, story or town recovery failed; see {console}')
    if name.endswith('ae2') and 'ae2:spatial_storage' not in text:
        raise RuntimeError('AE2 dimension not loaded')
    print(f'{name}: started, saved and stopped; Friend enabled={enabled}', flush=True)
    return world


def check_fresh_disabled(world):
    for path in ('config/night-market.properties', 'server-story.json', 'special-friend.json'):
        if (world / path).exists():
            raise RuntimeError(f'Disabled fresh world unexpectedly created {path}')


run = prepare('core', [core])
check_fresh_disabled(check(run, 'fresh-disabled', False, expect_town=True, seed=TOWN_SEED))
first_site = RESOLVED.search((run / 'fresh-disabled-console.txt').read_text(encoding='utf-8', errors='replace')).group(1)
expected = set_enabled(run, True)
world = check(run, 'opt-in', True, expect_town=True, seed=TOWN_SEED)
restart_log = (run / 'opt-in-console.txt').read_text(encoding='utf-8', errors='replace')
if RESOLVED.search(restart_log).group(1) != first_site or 'Selected the 910 landscape town site' in restart_log:
    raise RuntimeError('The restarted world moved or reselected its town')
print(f'town generated and recovered at {first_site}', flush=True)
if (world / 'config/special-friend.properties').read_bytes() != expected:
    raise RuntimeError('Existing opt-in config was rewritten')
# Simulate an existing 0.0.6 save with non-empty progress, using the unchanged ledger schemas.
player = '00000000-0000-0000-0000-000000000001'
fixtures = {
    'server-story.json': {'schema': 1, 'progress': {'team:smoke': 7}, 'pending': {}, 'receipts': {},
                          'trials': {}, 'stalls': {}, 'personal': {player: ['met/cen_ting']}},
    'special-friend.json': {'schema': 2, 'people': {player: 1}, 'receipts': {}, 'journalPages': {}},
}
preserved = {world / 'config/night-market.properties': (world / 'config/night-market.properties').read_bytes()}
for name, state in fixtures.items():
    path = world / name
    preserved[path] = json.dumps(state, indent=2).encode()
    path.write_bytes(preserved[path])
check(run, 'opt-in-restart', True)
set_enabled(run, False)
check(run, 'opt-out', False)
for path, original in preserved.items():
    if path.read_bytes() != original:
        raise RuntimeError(f'Friend data was changed during restart or opt-out: {path}')
check_fresh_disabled(check(prepare('independent', [core]), 'independent-disabled', False))
if args.guide_me:
    ae2 = list((root / 'libs').glob('appliedenergistics2-*.jar'))
    if len(ae2) != 1:
        raise SystemExit(f'Expected one AE2 JAR, got {ae2}')
    run = prepare('ae2', [core, ae2[0], args.guide_me])
    set_enabled(run, True)
    check(run, 'opt-in-ae2', True, immediate_stop=True)
    check(run, 'restart-ae2', True)
