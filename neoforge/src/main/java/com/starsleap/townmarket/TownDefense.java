package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.neoforge.event.entity.EntityInvulnerabilityCheckEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;

final class TownDefense {
    private static final String HOSTILE_UNTIL = "townmarket910_hostile_until";
    private static final int HOSTILE_TICKS = 20 * 90;

    private TownDefense() {
    }

    static void checkSpawn(MobSpawnEvent.SpawnPlacementCheck event) {
        if (event.getEntityType().getCategory() == MobCategory.MONSTER
                && event.getSpawnType() != EntitySpawnReason.COMMAND
                && event.getSpawnType() != EntitySpawnReason.SPAWN_ITEM_USE
                && withinTown(event.getLevel().getLevel(), event.getPos())) {
            event.setResult(MobSpawnEvent.SpawnPlacementCheck.Result.FAIL);
        }
    }

    static void checkMobPosition(MobSpawnEvent.PositionCheck event) {
        if (event.getEntity().getType().getCategory() == MobCategory.MONSTER
                && event.getSpawnType() != EntitySpawnReason.COMMAND
                && event.getSpawnType() != EntitySpawnReason.SPAWN_ITEM_USE
                && withinTown(event.getLevel().getLevel(), event.getEntity().blockPosition())) {
            event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
        }
    }

    static void checkGuardArrow(ProjectileImpactEvent event) {
        if (!(event.getProjectile().getOwner() instanceof MarketGuard guard)
                || !(event.getProjectile().level() instanceof ServerLevel level)
                || !(event.getRayTraceResult() instanceof EntityHitResult hit)) return;
        Entity target = hit.getEntity();
        if (!(target instanceof Enemy) && !(target instanceof ServerPlayer player && isHostile(level, guard, player))) {
            event.setCanceled(true);
        }
    }

    static void protectResident(EntityInvulnerabilityCheckEvent event) {
        Entity npc = event.getEntity();
        if (!(npc.level() instanceof ServerLevel level) || !isTownNpc(npc)) return;
        event.setInvulnerable(true);
        if (event.getSource().getEntity() instanceof ServerPlayer attacker
                && !attacker.isCreative() && !attacker.isSpectator()
                && withinTown(level, npc.blockPosition())) {
            attacker.getPersistentData().putLong(HOSTILE_UNTIL, level.getGameTime() + HOSTILE_TICKS);
        }
    }

    static boolean isHostile(ServerLevel level, MarketGuard guard, ServerPlayer player) {
        if (player.isCreative() || player.isSpectator() || !player.isAlive() || !withinTown(level, player.blockPosition())) {
            return false;
        }
        if (player.getPersistentData().getLongOr(HOSTILE_UNTIL, 0) > level.getGameTime()) return true;
        return !guard.isRegistrar() && TownVisits.trespassing(level, player)
                && wallDistance(level, guard.home()) <= 8;
    }

    static boolean isTownNpc(Entity entity) {
        return entity instanceof MarketGuard || entity instanceof MarketVendor || entity instanceof TownResident
                || entity instanceof Villager && (TownCharacters.isWorkingVillager(entity)
                        || entity.entityTags().contains(VillageMarketStall.VENDOR_TAG)
                        || entity.entityTags().contains("townmarket910_stall_vendor")
                        || entity.entityTags().contains("townmarket910_farmer"));
    }

    static boolean withinTown(ServerLevel level, BlockPos pos) {
        return wallDistance(level, pos) <= 0;
    }

    static double wallDistance(ServerLevel level, BlockPos pos) {
        MarketTownHeightGrid terrain = MarketOutpostWorldgen.compactTerrain(level);
        if (terrain == null) return Double.POSITIVE_INFINITY;
        int x = pos.getX() - terrain.origin().getX();
        int z = pos.getZ() - terrain.origin().getZ();
        if (Math.abs(x) > terrain.extent() || Math.abs(z) > terrain.extent()) return Double.POSITIVE_INFINITY;
        return TownMarketTownBuilder.terrainWallDistance(terrain, x, z);
    }
}
