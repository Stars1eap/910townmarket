package com.starsleap.townmarket;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

public final class MarketVendor extends PathfinderMob {
    private static final String HOME_KEY = "townmarket910_vendor_home";

    public MarketVendor(EntityType<? extends MarketVendor> entityType, Level level) {
        super(entityType, level);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        BlockPos home = home();
        if (distanceToSqr(home.getX() + 0.5, home.getY(), home.getZ() + 0.5) > 36.0
                && NpcAiThrottle.canRepath(this)) {
            getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 0.55);
        }
        var player = level.getNearestPlayer(this, 10.0);
        if (player != null) {
            getLookControl().setLookAt(player, 30.0F, 30.0F);
        }
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new FloatGoal(this) {
            @Override
            public boolean canUse() {
                return NpcAiThrottle.shouldThink(MarketVendor.this) && super.canUse();
            }
        });
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.42) {
            @Override
            public boolean canUse() {
                return NpcAiThrottle.shouldThink(MarketVendor.this) && super.canUse();
            }
        });
        goalSelector.addGoal(7, new RandomLookAroundGoal(this) {
            @Override
            public boolean canUse() {
                return NpcAiThrottle.shouldThink(MarketVendor.this) && super.canUse();
            }
        });
    }

    private BlockPos home() {
        if (!getPersistentData().contains(HOME_KEY)) {
            getPersistentData().putLong(HOME_KEY, blockPosition().asLong());
        }
        return BlockPos.of(getPersistentData().getLongOr(
                HOME_KEY,
                blockPosition().asLong()
        ));
    }
}
