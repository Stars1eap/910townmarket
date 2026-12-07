package com.starsleap.townmarket;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;

public final class MarketVendor extends PathfinderMob {
    static final String TOWN_POST_TAG = "townmarket910_population_vendor";
    private static final EntityDataAccessor<Boolean> TOWN_PRINCIPAL =
            SynchedEntityData.defineId(MarketVendor.class, EntityDataSerializers.BOOLEAN);
    private static final String PRINCIPAL_NAME = "910 菜市场镇长 · 阿玖";
    private static final String OLD_PRINCIPAL_NAME = "910 主事 · 阿玖";
    private static final String STALL_NAME = "910 行商";
    private static final String HOME_KEY = "townmarket910_vendor_home";

    public MarketVendor(EntityType<? extends MarketVendor> entityType, Level level) {
        super(entityType, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(TOWN_PRINCIPAL, false);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        if (entityTags().contains(TOWN_POST_TAG)) {
            markTownPrincipal();
        } else if (getCustomName() != null && isPrincipalName(getCustomName().getString())) {
            setCustomName(stallName());
        }
    }

    public boolean isTownPrincipal() {
        return entityData.get(TOWN_PRINCIPAL);
    }

    void markTownPrincipal() {
        addTag(TOWN_POST_TAG);
        entityData.set(TOWN_PRINCIPAL, true);
        if (getCustomName() == null || STALL_NAME.equals(getCustomName().getString())
                || OLD_PRINCIPAL_NAME.equals(getCustomName().getString())) {
            setCustomName(Component.literal(PRINCIPAL_NAME).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        }
        if (getMainHandItem().isEmpty()) {
            setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.TOWN_TOKEN.get()));
        }
        setDropChance(EquipmentSlot.MAINHAND, 0.0F);
    }

    private static boolean isPrincipalName(String name) {
        return PRINCIPAL_NAME.equals(name) || OLD_PRINCIPAL_NAME.equals(name);
    }

    static Component stallName() {
        return Component.literal(STALL_NAME).withStyle(ChatFormatting.GOLD);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        BlockPos home = home();
        if (isTownPrincipal() && TownRoutines.tick(this, level, "vendor", home)) return;
        double allowedDistance = isTownPrincipal() ? 1.0 : 36.0;
        if (distanceToSqr(home.getX() + 0.5, home.getY(), home.getZ() + 0.5) > allowedDistance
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
                return !isTownPrincipal()
                        && NpcAiThrottle.shouldThink(MarketVendor.this) && super.canUse();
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
