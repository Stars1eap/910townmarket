import unittest
from pathlib import Path
import nbtlib


class FountainContainment(unittest.TestCase):
    def test_water_has_full_block_floor_and_side_walls(self):
        root = Path(__file__).resolve().parents[2]
        sheet = nbtlib.load(root / 'neoforge/src/main/resources/data/townmarket910/structure/market/fountain.nbt')
        palette = [str(p['id']) for p in sheet['palette']]
        states = {tuple(map(int, b['pos'])): palette[int(b['state'])] for b in sheet['blocks']}
        water = [pos for pos, state in states.items() if state == 'minecraft:water']
        self.assertGreater(len(water), 20, 'The fountain must still have a pool')
        for x, y, z in water:
            for dx, dy, dz in [(0,-1,0),(-1,0,0),(1,0,0),(0,0,-1),(0,0,1)]:
                at = (x + dx, y + dy, z + dz)
                self.assertIn(states.get(at), {'minecraft:water', 'minecraft:stone_bricks', 'minecraft:chiseled_stone_bricks'}, at)


if __name__ == '__main__':
    unittest.main()
