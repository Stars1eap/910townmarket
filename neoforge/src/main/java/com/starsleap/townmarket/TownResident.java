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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.Level;

public final class TownResident extends PathfinderMob {
    public static final int VARIANT_COUNT = 16;
    public static final String RESIDENT_TAG = ResidentDialogueMenu.RESIDENT_TAG;
    public static final String SPECIAL_TAG = "townmarket910_special_npc";
    private static final EntityDataAccessor<Integer> VARIANT =
            SynchedEntityData.defineId(TownResident.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> NPC_TYPE =
            SynchedEntityData.defineId(TownResident.class, EntityDataSerializers.STRING);
    private static final String HOME_KEY = "townmarket910_resident_home";

    public TownResident(EntityType<? extends TownResident> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(VARIANT, 0);
        builder.define(NPC_TYPE, "resident");
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new FloatGoal(this) {
            @Override
            public boolean canUse() {
                return NpcAiThrottle.shouldThink(TownResident.this) && super.canUse();
            }
        });
        goalSelector.addGoal(4, new ResidentWanderGoal(this));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10.0F) {
            @Override
            public boolean canUse() {
                return NpcAiThrottle.shouldThink(TownResident.this) && super.canUse();
            }
        });
        goalSelector.addGoal(8, new RandomLookAroundGoal(this) {
            @Override
            public boolean canUse() {
                return NpcAiThrottle.shouldThink(TownResident.this) && super.canUse();
            }
        });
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
        if (entityTags().contains(SPECIAL_TAG)) {
            getNavigation().stop();
            Player nearby = level.getNearestPlayer(this, 10.0);
            if (nearby != null) {
                getLookControl().setLookAt(nearby, 30.0F, 30.0F);
            }
            return;
        }
        double homeDistance = distanceToSqr(
                home.getX() + 0.5,
                home.getY(),
                home.getZ() + 0.5
        );
        boolean seekShelter = level.getSkyDarken() > 4 || level.isRainingAt(home);
        if ((homeDistance > 100.0 || (seekShelter && homeDistance > 16.0))
                && NpcAiThrottle.canRepath(this)) {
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

    public String npcType() {
        return entityData.get(NPC_TYPE);
    }

    private void setNpcType(String value) {
        entityData.set(NPC_TYPE, value == null || value.isBlank() ? "resident" : value);
    }

    private void setVariant(int variant) {
        entityData.set(VARIANT, Math.floorMod(variant, VARIANT_COUNT));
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
        resident.setPermanentlyInvulnerable(true);
        resident.getNavigation().setCanOpenDoors(true);
        resident.getNavigation().setCanFloat(false);
        resident.getNavigation().setMaxVisitedNodesMultiplier(0.8F);
        resident.setCustomName(Component.literal(name).withStyle(ChatFormatting.AQUA));
        resident.setCustomNameVisible(false);
        resident.addTag(RESIDENT_TAG);
        resident.setNpcType("resident");
        resident.getPersistentData().putLong(HOME_KEY, pos.asLong());
        if (resident.getAttribute(Attributes.MAX_HEALTH) != null) {
            resident.getAttribute(Attributes.MAX_HEALTH).setBaseValue(
                    variant == 3 || variant == 6 ? 16.0 : 20.0
            );
        }
        if (resident.getAttribute(Attributes.SCALE) != null) {
            double[] scales = {
                    1.03, 0.98, 1.05, 0.94, 0.96, 0.92, 0.93, 0.84,
                    1.04, 1.00, 0.99, 0.82, 0.95, 0.97, 0.92, 0.83
            };
            resident.getAttribute(Attributes.SCALE).setBaseValue(
                    scales[Math.floorMod(variant, VARIANT_COUNT)]
            );
        }
        resident.setHealth(resident.getMaxHealth());
        return resident;
    }

    public static boolean isFemaleVariant(int variant) {
        int value = Math.floorMod(variant, VARIANT_COUNT);
        return (value >= 4 && value <= 7) || value >= 12;
    }

    public static boolean isChildVariant(int variant) {
        int value = Math.floorMod(variant, VARIANT_COUNT);
        return value == 7 || value == 11 || value == 15;
    }

    public static boolean isElderVariant(int variant) {
        int value = Math.floorMod(variant, VARIANT_COUNT);
        return value == 3 || value == 6 || value == 14;
    }

    public static TownResident spawnSpecial(
            ServerLevel level,
            BlockPos pos,
            int variant,
            String name
    ) {
        TownResident resident = spawn(level, pos, variant, name);
        if (resident != null) {
            resident.setCustomName(Component.literal(name)
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            resident.setCustomNameVisible(true);
            resident.addTag(SPECIAL_TAG);
            resident.setNpcType("special_quest_giver");
            resident.setYRot(180.0F);
            resident.setYHeadRot(180.0F);
            resident.setYBodyRot(180.0F);
            resident.getNavigation().setCanOpenDoors(false);
            if (resident.getAttribute(Attributes.SCALE) != null) {
                resident.getAttribute(Attributes.SCALE).setBaseValue(1.02);
            }
        }
        return resident;
    }
}
