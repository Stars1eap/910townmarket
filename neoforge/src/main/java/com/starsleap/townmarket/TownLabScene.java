package com.starsleap.townmarket;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/** Small, commissioned set, not a replacement town generator. Only install in a disposable lab world. */
record TownLabScene(int y) {
    static final String TAG = "910_lab_";

    enum Booth {
        MAYOR("mayor", "阿玖｜市政档案", -19, -2, ChatFormatting.LIGHT_PURPLE, VillagerProfession.LIBRARIAN),
        MILL("mill", "沈禾｜磨坊主", -7, -2, ChatFormatting.YELLOW, VillagerProfession.FARMER),
        BUYER("buyer", "石岑｜采购员", 7, -2, ChatFormatting.AQUA, VillagerProfession.MASON),
        WORKS("works", "程栩｜工程领班", 19, -2, ChatFormatting.GREEN, VillagerProfession.TOOLSMITH);

        final String id, title;
        final int x, z;
        final ChatFormatting tint;
        final ResourceKey<VillagerProfession> profession;

        Booth(String id, String title, int x, int z, ChatFormatting tint, ResourceKey<VillagerProfession> profession) {
            this.id = id;
            this.title = title;
            this.x = x;
            this.z = z;
            this.tint = tint;
            this.profession = profession;
        }
    }

    static TownLabScene atGround(ServerLevel level) {
        // ServerLevel#getHeight does not generate absent chunks and returns minY for them.
        level.getChunk(0, -2, ChunkStatus.FULL, true);
        int base = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, -17);
        if (base < level.getMinY() + 3 || base > level.getMaxY() - 8) {
            throw new IllegalStateException("The experiment requires a flat, solid building plane");
        }
        return new TownLabScene(base);
    }

    BlockPos post(Booth booth) { return new BlockPos(booth.x, y, booth.z); }
    BlockPos entrance() { return new BlockPos(0, y, 6); }

    void install(ServerLevel level) {
        for (int chunkX = -2; chunkX <= 1; chunkX++) for (int chunkZ = -1; chunkZ <= 1; chunkZ++) {
            level.getChunk(chunkX, chunkZ, ChunkStatus.FULL, true);
        }
        fill(level, -26, 25, -10, 24, -2, Blocks.STONE_BRICKS);
        fill(level, -26, 25, -10, 24, -1, Blocks.SMOOTH_SANDSTONE);
        fill(level, -23, 23, 2, 6, -1, Blocks.POLISHED_ANDESITE);
        fill(level, -2, 2, 7, 24, -1, Blocks.POLISHED_ANDESITE);
        for (int x : new int[]{-24, -13, 0, 13, 24}) {
            lamp(level, x, 3);
            if (x != 0) lamp(level, x, 8);
        }
        for (int x = -23; x <= 23; x += 2) {
            set(level, x, 0, -9, Blocks.AZALEA);
            if (x < -4 || x > 4) set(level, x, 0, 22, Blocks.FLOWERING_AZALEA);
        }
        booth(level, Booth.MAYOR, Blocks.CHERRY_PLANKS, Blocks.POLISHED_DEEPSLATE);
        booth(level, Booth.MILL, Blocks.OAK_PLANKS, Blocks.TERRACOTTA);
        booth(level, Booth.BUYER, Blocks.CUT_COPPER.waxed().unaffected(), Blocks.DARK_PRISMARINE);
        booth(level, Booth.WORKS, Blocks.STRIPPED_SPRUCE_WOOD, Blocks.MOSSY_STONE_BRICKS);
        // A contained rill: water is below ground level, lined underneath and bounded on all sides.
        fill(level, -21, 21, 12, 17, -3, Blocks.CLAY);
        fill(level, -21, 21, 12, 17, -2, Blocks.WATER);
        fill(level, -21, 21, 12, 17, -1, Blocks.AIR);
        for (int x : new int[]{-4, 4}) {
            set(level, x, 0, 10, Blocks.DYED_TERRACOTTA.red());
            lamp(level, x, 10);
        }
        for (int x = -1; x <= 1; x++) set(level, x, 0, 11, Blocks.OAK_FENCE);
    }

    private void booth(ServerLevel level, Booth booth, Block wall, Block trim) {
        int x = booth.x, z = booth.z;
        fill(level, x - 4, x + 4, z - 3, z + 2, -1, trim);
        for (int dy = 0; dy <= 3; dy++) {
            fill(level, x - 4, x + 4, z - 3, z - 3, dy, wall);
            for (int side : new int[]{-4, 4}) {
                set(level, x + side, dy, z + 2, wall);
                set(level, x + side, dy, z - 1, wall);
            }
        }
        fill(level, x - 4, x + 4, z - 3, z + 2, 4, trim);
        fill(level, x - 2, x + 2, z - 2, z + 1, 5, wall);
        set(level, x - 3, 0, z + 1, Blocks.BARREL);
        set(level, x + 3, 0, z + 1, Blocks.BARREL);
        set(level, x - 3, 1, z + 1, Blocks.LANTERN);
        set(level, x + 3, 1, z + 1, Blocks.LANTERN);
        BlockPos pos = post(booth);
        if (!level.getEntitiesOfClass(Villager.class, new AABB(pos).inflate(4), v -> v.entityTags().contains(TAG + booth.id)).isEmpty()) return;
        var resident = EntityTypes.VILLAGER.spawn(level, pos, EntitySpawnReason.COMMAND);
        if (resident == null) throw new IllegalStateException("Failed to place demo NPC " + booth.id);
        resident.setNoAi(true);
        resident.setPersistenceRequired();
        resident.setPermanentlyInvulnerable(true);
        resident.setVillagerData(resident.getVillagerData().withProfession(level.registryAccess(), booth.profession));
        resident.setCustomName(Component.literal(booth.title).withStyle(booth.tint));
        resident.setCustomNameVisible(true);
        resident.addTag(TAG + booth.id);
    }

    void repairBridge(ServerLevel level) {
        for (int x = -1; x <= 1; x++) set(level, x, 0, 11, Blocks.AIR);
        for (int x : new int[]{-2, 2}) for (int z : new int[]{12, 17}) {
            set(level, x, -2, z, Blocks.STONE_BRICKS);
        }
        fill(level, -2, 2, 12, 17, -1, Blocks.SPRUCE_PLANKS);
        for (int x : new int[]{-2, 2}) {
            fill(level, x, x, 12, 17, 0, Blocks.SPRUCE_FENCE);
            set(level, x, 1, 12, Blocks.LANTERN);
            set(level, x, 1, 17, Blocks.LANTERN);
        }
    }

    private void lamp(ServerLevel level, int x, int z) {
        set(level, x, 0, z, Blocks.CHISELED_STONE_BRICKS);
        set(level, x, 1, z, Blocks.STONE_BRICK_WALL);
        set(level, x, 2, z, Blocks.LANTERN);
    }

    private void fill(ServerLevel level, int left, int right, int front, int back, int dy, Block block) {
        var cursor = new BlockPos.MutableBlockPos();
        var state = block.defaultBlockState();
        for (int z = front; z <= back; z++) for (int x = left; x <= right; x++) {
            level.setBlock(cursor.set(x, y + dy, z), state, Block.UPDATE_CLIENTS);
        }
    }

    private void set(ServerLevel level, int x, int dy, int z, Block block) {
        level.setBlock(new BlockPos(x, y + dy, z), block.defaultBlockState(), Block.UPDATE_ALL);
    }
}
