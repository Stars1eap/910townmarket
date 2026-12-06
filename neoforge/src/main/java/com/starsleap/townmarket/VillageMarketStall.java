package com.starsleap.townmarket;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.List;

public final class VillageMarketStall {
    public static final String VENDOR_TAG = "townmarket910_vendor";
    private static final int[][] LEGACY_FLAG_POSITIONS = {
            {-6, -6}, {0, -6}, {6, -6},
            {-6, 0}, {6, 0},
            {-6, 6}, {0, 6}, {6, 6},
            {-4, -6}, {4, -6}, {-6, -4}, {6, -4},
            {-6, 4}, {6, 4}, {-4, 6}, {4, 6}
    };

    private VillageMarketStall() {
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

    static boolean ensureAtVillage(ServerLevel level, BlockPos villagePos) {
        level.getChunk(villagePos);
        BlockPos existing = findStallNear(level, villagePos, 24);
        if (existing != null) {
            remember(level, existing.below(2).offset(0, 0, -1));
            return true;
        }
        return placeStallNear(level, villagePos);
    }

    static void rememberPlacement(ServerLevel level, BlockPos floor) {
        remember(level, floor);
    }

    static boolean isRecorded(ServerLevel level, BlockPos floor) {
        return TownMarketMod.teamStore().marketStalls.contains(locationKey(level, floor));
    }

    static MarketVendor spawnConfiguredVendor(
            ServerLevel level,
            BlockPos pos,
            float yRot
    ) {
        List<MarketVendor> existingVendors = level.getEntitiesOfClass(
                MarketVendor.class,
                new net.minecraft.world.phys.AABB(pos).inflate(96.0)
        );
        MarketVendor existing = existingVendors.stream().findFirst().orElse(null);
        if (existing != null) {
            for (int index = 1; index < existingVendors.size(); index++) {
                existingVendors.get(index).discard();
            }
            configureVendor(existing);
            return existing;
        }
        MarketVendor vendor = ModEntities.MARKET_VENDOR.get().spawn(
                level,
                pos,
                EntitySpawnReason.STRUCTURE
        );
        if (vendor != null) {
            configureVendor(vendor);
            vendor.setYRot(yRot);
            vendor.setYHeadRot(yRot);
            vendor.setYBodyRot(yRot);
        }
        return vendor;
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
        ensureBanner(level, floor);

        for (int z = -1; z <= 1; z++) {
            level.setBlockAndUpdate(floor.offset(-3, 1, z), Blocks.DARK_OAK_FENCE.defaultBlockState());
            level.setBlockAndUpdate(floor.offset(3, 1, z), Blocks.DARK_OAK_FENCE.defaultBlockState());
        }

        MarketVendor vendor = ModEntities.MARKET_VENDOR.get().spawn(
                level,
                floor.offset(0, 1, 2),
                EntitySpawnReason.STRUCTURE
        );
        if (vendor == null) {
            return;
        }
        configureVendor(vendor);
        vendor.setYRot(180.0F);
        vendor.setYHeadRot(180.0F);
        vendor.setYBodyRot(180.0F);
    }

    static void configureVendor(MarketVendor vendor) {
        vendor.setCustomName(Component.literal("黑市掮客 · 阿玖")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        vendor.setCustomNameVisible(true);
        vendor.setPersistenceRequired();
        vendor.setPermanentlyInvulnerable(true);
        vendor.setNoAi(false);
        vendor.setSilent(true);
        vendor.addTag(VENDOR_TAG);
        vendor.getPersistentData().putLong(
                "townmarket910_vendor_home",
                vendor.blockPosition().asLong()
        );
    }

    private static void ensureBanner(ServerLevel level, BlockPos floor) {
        replaceLegacyBanners(level, floor);
        BlockPos bannerPos = floor.offset(0, 0, -3);
        if (!(level.getBlockState(bannerPos).getBlock() instanceof BannerBlock)) {
            level.setBlockAndUpdate(
                    bannerPos,
                    ModBlocks.MARKET_BANNER.get().defaultBlockState()
            );
        }
        MarketBanners.decorate(level, bannerPos);
        TownMarketTownBuilder.decorateBanners(level, floor);
    }

    private static void upgradeVendor(ServerLevel level, Villager legacy) {
        MarketVendor upgraded = ModEntities.MARKET_VENDOR.get().spawn(
                level,
                legacy.blockPosition(),
                EntitySpawnReason.STRUCTURE
        );
        if (upgraded == null) {
            return;
        }
        configureVendor(upgraded);
        upgraded.setYRot(legacy.getYRot());
        upgraded.setYHeadRot(legacy.getYHeadRot());
        upgraded.setYBodyRot(legacy.yBodyRot);
        legacy.discard();
    }

    private static void replaceLegacyBanners(ServerLevel level, BlockPos floor) {
        BlockPos legacyCenter = floor.offset(0, 2, -2);
        if (level.getBlockState(legacyCenter).getBlock() instanceof BannerBlock) {
            level.setBlockAndUpdate(legacyCenter, Blocks.AIR.defaultBlockState());
        }
        for (int[] position : LEGACY_FLAG_POSITIONS) {
            BlockPos legacy = floor.offset(position[0], 2, position[1]);
            if (!(level.getBlockState(legacy).getBlock() instanceof BannerBlock)) {
                continue;
            }
            level.setBlockAndUpdate(legacy, Blocks.AIR.defaultBlockState());
            BlockPos replacement = floor.offset(position[0], 0, position[1]);
            BlockPos support = replacement.below();
            if (level.getBlockState(replacement).isAir()
                    && level.getBlockState(support).isFaceSturdy(
                    level,
                    support,
                    Direction.UP
            )) {
                level.setBlockAndUpdate(
                        replacement,
                        ModBlocks.MARKET_BANNER.get().defaultBlockState()
                );
                MarketBanners.decorate(level, replacement);
            }
        }
    }

    private static void remember(ServerLevel level, BlockPos floor) {
        if (TownMarketMod.teamStore().marketStalls.add(locationKey(level, floor))) {
            TownMarketMod.saveTeamData();
        }
    }

    private static String locationKey(ServerLevel level, BlockPos floor) {
        return level.dimension().identifier()
                + "|" + floor.getX()
                + "|" + floor.getY()
                + "|" + floor.getZ();
    }
}
