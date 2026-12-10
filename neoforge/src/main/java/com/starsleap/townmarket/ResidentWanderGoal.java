package com.starsleap.townmarket;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;

final class ResidentWanderGoal extends Goal {
    private static final String NEXT_WANDER_KEY = "townmarket910_next_wander";
    private final TownResident resident;
    private BlockPos target;

    ResidentWanderGoal(TownResident resident) {
        this.resident = resident;
        setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (ResidentSchedule.hasHome(resident) || MarketVisitorSchedule.isVisitor(resident)
                || resident.entityTags().contains(TownResident.SPECIAL_TAG)
                || !NpcAiThrottle.shouldThink(resident)
                || resident.getNavigation().isInProgress()) {
            return false;
        }
        long now = resident.level().getGameTime();
        long next = resident.getPersistentData().getLongOr(NEXT_WANDER_KEY, 0L);
        if (now < next || !NpcAiThrottle.canRepath(resident)) {
            return false;
        }
        for (int attempt = 0; attempt < 12; attempt++) {
            BlockPos candidate = resident.blockPosition().offset(
                    resident.getRandom().nextIntBetweenInclusive(-7, 7),
                    resident.getRandom().nextIntBetweenInclusive(-2, 2),
                    resident.getRandom().nextIntBetweenInclusive(-7, 7)
            );
            if (isUsable(candidate)) {
                target = candidate.immutable();
                return true;
            }
        }
        resident.getPersistentData().putLong(
                NEXT_WANDER_KEY,
                now + 80L + resident.getRandom().nextInt(80)
        );
        return false;
    }

    @Override
    public void start() {
        if (target == null) {
            return;
        }
        resident.getNavigation().moveTo(
                target.getX() + 0.5,
                target.getY(),
                target.getZ() + 0.5,
                0.55
        );
        NpcAiThrottle.markRepath(resident);
    }

    @Override
    public boolean canContinueToUse() {
        return target != null
                && resident.getNavigation().isInProgress()
                && !resident.getNavigation().isStuck();
    }

    @Override
    public void stop() {
        if (resident.getNavigation().isStuck()) {
            resident.getNavigation().stop();
        }
        resident.getPersistentData().putLong(
                NEXT_WANDER_KEY,
                resident.level().getGameTime()
                        + 45L
                        + resident.getRandom().nextInt(70)
        );
        target = null;
    }

    private boolean isUsable(BlockPos feet) {
        BlockPos floor = feet.below();
        return resident.level().getBlockState(feet).getFluidState().isEmpty()
                && resident.level().getBlockState(feet.above()).getFluidState().isEmpty()
                && resident.level().getBlockState(feet).getCollisionShape(
                resident.level(),
                feet
        ).isEmpty()
                && resident.level().getBlockState(floor).isFaceSturdy(
                resident.level(),
                floor,
                net.minecraft.core.Direction.UP
        );
    }
}
