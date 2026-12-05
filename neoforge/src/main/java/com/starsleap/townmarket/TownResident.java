package com.starsleap.townmarket;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.Level;

public final class TownResident extends PathfinderMob {
    public static final String RESIDENT_TAG = ResidentDialogueMenu.RESIDENT_TAG;
    private static final EntityDataAccessor<Integer> VARIANT =
            SynchedEntityData.defineId(TownResident.class, EntityDataSerializers.INT);
    private static final String HOME_KEY = "townmarket910_resident_home";

    public TownResident(EntityType<? extends TownResident> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(VARIANT, 0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new FloatGoal(this));
        goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.48));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10.0F));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (!getPersistentData().contains(HOME_KEY)) {
            getPersistentData().putLong(HOME_KEY, blockPosition().asLong());
        }
        BlockPos home = BlockPos.of(getPersistentData().getLongOr(
                HOME_KEY,
                blockPosition().asLong()
        ));
        if (distanceToSqr(home.getX() + 0.5, home.getY(), home.getZ() + 0.5) > 1600.0) {
            getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 0.7);
        }
        Player player = level.getNearestPlayer(this, 8.0);
        if (player != null) {
            getLookControl().setLookAt(player, 25.0F, 25.0F);
            if (tickCount % 130 == 0) {
                swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
            }
        }
    }

    public int variant() {
        return entityData.get(VARIANT);
    }

    private void setVariant(int variant) {
        entityData.set(VARIANT, Math.floorMod(variant, 8));
    }

    public static TownResident spawn(
            ServerLevel level,
            BlockPos pos,
            int variant,
            String name
    ) {
        TownResident resident = ModEntities.TOWN_RESIDENT.get().spawn(
                level,
                pos,
                EntitySpawnReason.STRUCTURE
        );
        if (resident == null) {
            return null;
        }
        resident.setVariant(variant);
        resident.setPersistenceRequired();
        resident.setCustomName(Component.literal(name).withStyle(ChatFormatting.AQUA));
        resident.setCustomNameVisible(false);
        resident.addTag(RESIDENT_TAG);
        resident.getPersistentData().putLong(HOME_KEY, pos.asLong());
        if (resident.getAttribute(Attributes.MAX_HEALTH) != null) {
            resident.getAttribute(Attributes.MAX_HEALTH).setBaseValue(
                    variant == 3 || variant == 6 ? 16.0 : 20.0
            );
        }
        if (resident.getAttribute(Attributes.SCALE) != null) {
            double[] scales = {1.03, 0.98, 1.05, 0.94, 0.96, 0.92, 0.93, 0.84};
            resident.getAttribute(Attributes.SCALE).setBaseValue(scales[variant % 8]);
        }
        resident.setHealth(resident.getMaxHealth());
        return resident;
    }
}
