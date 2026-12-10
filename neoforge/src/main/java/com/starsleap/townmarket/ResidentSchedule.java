package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Entity-local schedule; no bed search, chunk tickets, or changes to crop and animal inventory. */
final class ResidentSchedule {
    private static final String BED = "TownHomeBed", STAND = "TownHomeStand", PORCH = "TownHomePorch";
    private static final String POST = "TownWorkPost", JOB = "TownDayJob";
    private static final String AT_PORCH = "TownReachedHomePorch";

    private ResidentSchedule() {}

    static void assign(TownResident resident, String role, List<BlockPos> route) {
        var data = resident.getPersistentData();
        data.putLong(BED, route.getFirst().asLong());
        data.putLong(STAND, resident.blockPosition().asLong());
        data.putLong(PORCH, route.get(1).asLong());
        data.putString(JOB, role);
        if (route.size() > 2) data.putLong(POST, route.get(2).asLong());
    }

    static boolean hasHome(TownResident resident) { return resident.getPersistentData().contains(BED); }

    static boolean tick(TownResident resident, ServerLevel level) {
        if (!hasHome(resident)) return false;
        if (Math.floorMod(resident.tickCount + resident.getId(), 10) != 0) return true;
        var data = resident.getPersistentData();
        BlockPos bed = BlockPos.of(data.getLongOr(BED, 0));
        BlockPos stand = BlockPos.of(data.getLongOr(STAND, 0));
        BlockPos porch = BlockPos.of(data.getLongOr(PORCH, 0));
        int time = Math.floorMod(level.getOverworldClockTime(), 24000);
        if (time >= 13000 && time < 23000) {
            dress(resident, null);
            if (resident.isSleeping()) return true;
            if (resident.distanceToSqr(Vec3.atBottomCenterOf(stand)) > 2.25 && !data.getBooleanOr(AT_PORCH, false)) {
                if (move(resident, level, porch, 0.72, true)) data.putBoolean(AT_PORCH, true);
                return true;
            }
            if (move(resident, level, stand, 0.72) && resident.distanceToSqr(Vec3.atCenterOf(bed)) < 9
                    && level.hasChunkAt(bed)) {
                var state = level.getBlockState(bed);
                if (state.getBlock() instanceof BedBlock && state.getValue(BedBlock.PART) == BedPart.HEAD
                        && !state.getValue(BedBlock.OCCUPIED)) resident.startSleeping(bed);
            }
            return true;
        }
        data.remove(AT_PORCH);
        if (resident.isSleeping()) resident.stopSleeping();
        for (var player : level.players()) {
            if (player.distanceToSqr(resident) <= 64 && player.containerMenu instanceof ResidentDialogueMenu menu
                    && menu.talkingTo(resident)) {
                resident.getNavigation().stop();
                resident.getLookControl().setLookAt(player, 25, 25);
                return true;
            }
        }
        boolean works = data.contains(POST) && time >= 1000 && time < 10500;
        BlockPos post = works ? BlockPos.of(data.getLongOr(POST, 0)) : porch;
        Item tool = works ? switch (data.getStringOr(JOB, "")) {
            case "crop_worker" -> Items.STONE_HOE;
            case "herder" -> Items.WHEAT;
            case "beekeeper" -> Items.HONEY_BOTTLE;
            default -> null;
        } : null;
        boolean arrived = move(resident, level, post, TownResident.isElderVariant(resident.skinVariant()) ? 0.56 : 0.72);
        dress(resident, arrived ? tool : null);
        if (arrived && tool != null && Math.floorMod(resident.tickCount + resident.getId(), 40) < 10) {
            work(resident, level, post, data.getStringOr(JOB, ""));
            resident.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
        }
        return true;
    }

    // Work actions are visual: they do not consume player crops, collect honey, or spawn animals.
    private static void work(TownResident resident, ServerLevel level, BlockPos post, String job) {
        for (var direction : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            BlockPos focus = post.relative(direction);
            if (!level.hasChunkAt(focus)) continue;
            var block = level.getBlockState(focus);
            if (job.equals("crop_worker") && (block.getBlock() instanceof net.minecraft.world.level.block.CropBlock
                            || level.getBlockState(focus.below()).is(net.minecraft.world.level.block.Blocks.FARMLAND))
                    || job.equals("beekeeper") && block.getBlock() instanceof net.minecraft.world.level.block.BeehiveBlock) {
                resident.getLookControl().setLookAt(Vec3.atCenterOf(focus));
                return;
            }
        }
        if (job.equals("herder")) {
            var livestock = level.getEntitiesOfClass(net.minecraft.world.entity.animal.Animal.class,
                    resident.getBoundingBox().inflate(6), animal -> animal.isAlive());
            if (!livestock.isEmpty()) resident.getLookControl().setLookAt(livestock.getFirst(), 25, 25);
        }
    }

    static boolean move(TownResident resident, ServerLevel level, BlockPos to, double speed) {
        return move(resident, level, to, speed, false);
    }

    private static boolean move(TownResident resident, ServerLevel level, BlockPos to, double speed, boolean approach) {
        var navigation = resident.getNavigation();
        if (resident.distanceToSqr(Vec3.atBottomCenterOf(to)) < 1.25) {
            if (navigation.isInProgress()) navigation.stop();
            return true;
        }
        if (!level.hasChunkAt(to) || !TownMarketTownBuilder.hasSpawnRoom(level, to)) return false;
        // Do not finish an obsolete work trip after dusk (or an obsolete home trip after dawn).
        if (navigation.isInProgress() && !to.equals(navigation.getTargetPos())) navigation.stop();
        if (NpcAiThrottle.canRepath(resident)) {
            var path = navigation.createPath(to, 0, approach ? 80 : 40);
            if (path != null && (path.canReach() || approach && path.getEndNode() != null
                    && to.distSqr(path.getEndNode().asBlockPos()) + 16 < to.distSqr(resident.blockPosition()))) {
                navigation.moveTo(path, speed);
            }
        }
        return false;
    }

    private static void dress(TownResident resident, Item tool) {
        if (tool == null ? resident.getMainHandItem().isEmpty() : resident.getMainHandItem().is(tool)) return;
        resident.setItemSlot(EquipmentSlot.MAINHAND, tool == null ? ItemStack.EMPTY : new ItemStack(tool));
        resident.setDropChance(EquipmentSlot.MAINHAND, 0);
    }
}
