package com.starsleap.townmarket;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class VillageMarketStall {
    public static final String VENDOR_TAG = "townmarket910_vendor";
    private static final Map<Long, Long> LAST_ATTEMPT = new HashMap<>();

    private VillageMarketStall() {
    }

    static void tick(MinecraftServer server) {
        ServerLevel level = server.overworld();
        long gameTime = level.getGameTime();
        if (LAST_ATTEMPT.size() > 256) {
            LAST_ATTEMPT.clear();
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.level() != level || !level.isCloseToVillage(player.blockPosition(), 3)) {
                continue;
            }
            List<Villager> villagers = level.getEntitiesOfClass(
                    Villager.class,
                    player.getBoundingBox().inflate(48.0),
                    villager -> !villager.entityTags().contains(VENDOR_TAG)
            );
            if (villagers.isEmpty()) {
                continue;
            }
            BlockPos villagePos = villagers.getFirst().blockPosition();
            long key = new BlockPos(
                    villagePos.getX() >> 4,
                    0,
                    villagePos.getZ() >> 4
            ).asLong();
            long previous = LAST_ATTEMPT.getOrDefault(key, Long.MIN_VALUE);
            if (previous != Long.MIN_VALUE && gameTime - previous < 1200L) {
                continue;
            }
            LAST_ATTEMPT.put(key, gameTime);
            BlockPos existing = findStallNear(level, villagePos, 20);
            if (existing != null) {
                remember(level, existing.below(2).offset(0, 0, -1));
                continue;
            }
            placeStallNear(level, villagePos);
        }
    }

    private static BlockPos findStallNear(ServerLevel level, BlockPos center, int radius) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                for (int y = -8; y <= 8; y++) {
                    cursor.set(
                            center.getX() + x,
                            center.getY() + y,
                            center.getZ() + z
                    );
                    if (level.getBlockState(cursor).is(ModBlocks.MARKET_CRATE.get())) {
                        return cursor.immutable();
                    }
                }
            }
        }
        return null;
    }

    private static boolean placeStallNear(ServerLevel level, BlockPos villagePos) {
        for (int radius = 7; radius <= 15; radius++) {
            for (int step = 0; step < 16; step++) {
                double angle = Math.PI * 2.0 * step / 16.0;
                int x = villagePos.getX() + (int) Math.round(Math.cos(angle) * radius);
                int z = villagePos.getZ() + (int) Math.round(Math.sin(angle) * radius);
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                BlockPos floor = new BlockPos(x, y, z);
                if (canPlace(level, floor)) {
                    buildStall(level, floor);
                    remember(level, floor);
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean canPlace(ServerLevel level, BlockPos floor) {
        int minY = floor.getY() - 1;
        int maxY = floor.getY() + 1;
        for (int x = -3; x <= 3; x++) {
            for (int z = -2; z <= 2; z++) {
                BlockPos ground = floor.offset(x, -1, z);
                BlockState state = level.getBlockState(ground);
                if (state.isAir()
                        || !state.getFluidState().isEmpty()
                        || !state.isFaceSturdy(level, ground, Direction.UP)) {
                    return false;
                }
                int height = level.getHeight(
                        Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        floor.getX() + x,
                        floor.getZ() + z
                );
                if (height < minY || height > maxY) {
                    return false;
                }
                for (int y = 1; y <= 4; y++) {
                    if (!level.getBlockState(floor.offset(x, y, z)).isAir()) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private static void buildStall(ServerLevel level, BlockPos floor) {
        for (int x = -3; x <= 3; x++) {
            for (int z = -2; z <= 2; z++) {
                level.setBlockAndUpdate(floor.offset(x, 0, z), Blocks.SPRUCE_PLANKS.defaultBlockState());
            }
        }

        for (int x : new int[]{-3, 3}) {
            for (int z : new int[]{-2, 2}) {
                for (int y = 1; y <= 3; y++) {
                    level.setBlockAndUpdate(floor.offset(x, y, z), Blocks.DARK_OAK_LOG.defaultBlockState());
                }
            }
        }

        for (int x = -2; x <= 2; x++) {
            level.setBlockAndUpdate(floor.offset(x, 1, 1), Blocks.DARK_OAK_PLANKS.defaultBlockState());
            Block roof = Math.floorMod(x, 2) == 0
                    ? Blocks.WOOL.red()
                    : Blocks.WOOL.white();
            level.setBlockAndUpdate(floor.offset(x, 4, -1), roof.defaultBlockState());
            level.setBlockAndUpdate(floor.offset(x, 4, 0), roof.defaultBlockState());
            level.setBlockAndUpdate(floor.offset(x, 4, 1), roof.defaultBlockState());
            level.setBlockAndUpdate(floor.offset(x, 4, 2), roof.defaultBlockState());
        }

        level.setBlockAndUpdate(floor.offset(-2, 2, 1), ModBlocks.MARKET_CRATE.get().defaultBlockState());
        level.setBlockAndUpdate(floor.offset(2, 2, 1), ModBlocks.MARKET_CRATE.get().defaultBlockState());
        level.setBlockAndUpdate(floor.offset(0, 2, 1), Blocks.LANTERN.defaultBlockState());

        for (int z = -1; z <= 1; z++) {
            level.setBlockAndUpdate(floor.offset(-3, 1, z), Blocks.DARK_OAK_FENCE.defaultBlockState());
            level.setBlockAndUpdate(floor.offset(3, 1, z), Blocks.DARK_OAK_FENCE.defaultBlockState());
        }

        Villager vendor = EntityTypes.VILLAGER.spawn(
                level,
                floor.offset(0, 1, 2),
                EntitySpawnReason.STRUCTURE
        );
        if (vendor == null) {
            return;
        }
        vendor.setCustomName(Component.literal("黑市掮客 · 阿玖")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        vendor.setCustomNameVisible(true);
        vendor.setPersistenceRequired();
        vendor.setPermanentlyInvulnerable(true);
        vendor.setNoAi(true);
        vendor.setSilent(true);
        vendor.addTag(VENDOR_TAG);
        vendor.setYRot(180.0F);
        vendor.setYHeadRot(180.0F);
        vendor.setYBodyRot(180.0F);
    }

    private static void remember(ServerLevel level, BlockPos floor) {
        String value = level.dimension().identifier()
                + "|" + floor.getX()
                + "|" + floor.getY()
                + "|" + floor.getZ();
        if (TownMarketMod.teamStore().marketStalls.add(value)) {
            TownMarketMod.saveTeamData();
        }
    }
}
