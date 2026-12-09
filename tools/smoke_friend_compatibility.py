"""Smoke-test installable JARs with a clean, preinstalled NeoForge server."""
import argparse
import hashlib
import os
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
old = root / 'tools/friend-compat-fixtures/townmarket910-friend-0.0.6-special-friend.jar'
if hashlib.sha256(old.read_bytes()).hexdigest() != '655da15a704a19962af173b56d2480f01ef85109ddbc664d697a01ac68f3f151':
    raise SystemExit('Published Friend fixture was modified')


published_r1 = old.with_name('townmarket910-friend-0.0.6-special-friend-r1.jar')
if hashlib.sha256(published_r1.read_bytes()).hexdigest() != '8228f9ce30bb3d9e38ad006ed900d35caaacad75755032df55e301f49dfe0f39':
    raise SystemExit('Delivered Friend r1 fixture was modified')


def runtime_jar(module):
    jars = [p for p in (root / module / 'build/libs').glob('*.jar') if not p.name.endswith('-sources.jar')]
    if len(jars) != 1:
        raise SystemExit(f'Expected one {module} runtime JAR, got {jars}')
    return jars[0]


core, friend = runtime_jar('neoforge'), runtime_jar('friend')
cases = {'core': [core], 'published-friend': [core, old],
         'delivered-friend-r1': [core, published_r1], 'current-friend': [core, friend]}
if args.guide_me:
    cases['current-friend-ae2'] = [core, friend, *sorted((root / 'libs').glob('appliedenergistics2-*.jar')), args.guide_me]
args.output.mkdir(parents=True, exist_ok=False)
for name, mods in cases.items():
    run = args.output / name
    shutil.copytree(args.server / 'libraries', run / 'libraries')
    moddir = run / 'mods'
    moddir.mkdir()
    for mod in mods:
        shutil.copy2(mod, moddir)
    platform = 'win' if os.name == 'nt' else 'unix'
    launch = f'libraries/net/neoforged/neoforge/26.3.0.119/{platform}_args.txt'
    with socket.socket() as sock:
        sock.bind(('127.0.0.1', 0))
        port = sock.getsockname()[1]
    (run / 'eula.txt').write_text('eula=true\n', encoding='utf-8')
    (run / 'server.properties').write_text(
        'level-name=check-world\nserver-ip=127.0.0.1\nonline-mode=false\n'
        f'server-port={port}\nview-distance=4\nsimulation-distance=3\ngenerate-structures=true\n', encoding='utf-8')
    console = run / 'console.txt'
    with console.open('wb') as log:
        proc = subprocess.Popen([args.java, '-Dfile.encoding=UTF-8', '-XX:ActiveProcessorCount=4', '-Xmx2G', '@' + launch, 'nogui'],
                                cwd=run, stdin=subprocess.PIPE, stdout=log, stderr=subprocess.STDOUT)
        try:
            deadline = time.monotonic() + 180
            while time.monotonic() < deadline and proc.poll() is None:
                text = console.read_text(encoding='utf-8', errors='replace')
                if 'For help, type "help"' in text:
                    proc.stdin.write(b'save-all flush\nstop\n')
                    proc.stdin.flush()
                    if proc.wait(timeout=100) != 0:
                        raise RuntimeError(f'{name}: nonzero exit status')
                    break
                time.sleep(0.5)
            else:
                raise RuntimeError(f'{name}: server did not finish startup')
        except Exception:
            print(console.read_text(encoding='utf-8', errors='replace')[-12000:], flush=True)
            raise
        finally:
            if proc.poll() is None:
                proc.kill()
                proc.wait()
    text = console.read_text(encoding='utf-8', errors='replace')
    world = run / 'check-world/data/townmarket910'
    enabled = name != 'core'
    if any((world / 'config' / file).is_file() != enabled for file in ('special-friend.properties', 'night-market.properties')):
        raise RuntimeError(f'{name}: unexpected Friend content activation')
    if not enabled and (world / 'server-story.json').exists():
        raise RuntimeError('Core-only startup unexpectedly created the story ledger')
    if 'Saved the game' not in text or 'Server story is unavailable' in text:
        raise RuntimeError(f'{name}: save or story registration failed')
    if name.endswith('ae2') and 'ae2:spatial_storage' not in text:
        raise RuntimeError('AE2 dimension not loaded')
    print(f'{name}: started, saved and stopped; Friend enabled={enabled}', flush=True)
