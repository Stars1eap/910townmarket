package com.starsleap.townmarket;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

public final class MarketGuard extends PathfinderMob implements RangedAttackMob {
    public static final String GUARD_TAG = "townmarket910_guard";
    private static final String ROLE_KEY = "townmarket910_role";
    private static final String HOME_KEY = "townmarket910_home";

    public MarketGuard(EntityType<? extends MarketGuard> entityType, Level level) {
        super(entityType, level);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.05, true) {
            @Override
            public boolean canUse() {
                return !isRangedRole() && super.canUse();
            }
        });
        goalSelector.addGoal(3, new RangedAttackGoal(this, 0.8, 35, 18.0F) {
            @Override
            public boolean canUse() {
                return isRangedRole() && super.canUse();
            }
        });
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 12.0F));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(
                1,
                new NearestAttackableTargetGoal<>(this, Monster.class, true)
        );
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        LivingEntity target = getTarget();
        if (target == null) {
            Player player = level.getNearestPlayer(this, 12.0);
            if (player != null) {
                getLookControl().setLookAt(player, 30.0F, 30.0F);
            }
        }
        String role = role();
        BlockPos home = home();
        if ("巡逻岗".equals(role)) {
            if (tickCount % 70 == 0 && target == null) {
                int dx = getRandom().nextIntBetweenInclusive(-30, 30);
                int dz = getRandom().nextIntBetweenInclusive(-30, 30);
                getNavigation().moveTo(
                        home.getX() + dx + 0.5,
                        home.getY(),
                        home.getZ() + dz + 0.5,
                        0.75
                );
            }
        } else if (!"哨塔".equals(role)
                && distanceToSqr(home.getX() + 0.5, home.getY(), home.getZ() + 0.5) > 100.0) {
            getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 0.8);
        }
    }

    @Override
    public void performRangedAttack(LivingEntity target, float velocity) {
        if (!(level() instanceof ServerLevel serverLevel)) {
            return;
        }
        Arrow arrow = new Arrow(
                serverLevel,
                this,
                new ItemStack(Items.ARROW),
                new ItemStack(Items.BOW)
        );
        double dx = target.getX() - getX();
        double dy = target.getEyeY() - arrow.getY();
        double dz = target.getZ() - getZ();
        arrow.shoot(dx, dy + Math.sqrt(dx * dx + dz * dz) * 0.06, dz, 1.55F, 2.0F);
        arrow.setBaseDamage(8.0);
        arrow.setCritArrow(true);
        serverLevel.addFreshEntity(arrow);
    }

    static void configure(MarketGuard guard, String role) {
        guard.setCustomName(Component.literal("910 守卫 · " + role)
                .withStyle(ChatFormatting.DARK_GREEN, ChatFormatting.BOLD));
        guard.setCustomNameVisible(true);
        guard.setPersistenceRequired();
        guard.setPermanentlyInvulnerable(true);
        guard.setNoAi(false);
        guard.setSilent(true);
        guard.addTag(GUARD_TAG);
        guard.getPersistentData().putString(ROLE_KEY, role);
        guard.getPersistentData().putLong(HOME_KEY, guard.blockPosition().asLong());
        if (guard.getAttribute(Attributes.ATTACK_DAMAGE) != null) {
            guard.getAttribute(Attributes.ATTACK_DAMAGE)
                    .setBaseValue("哨塔".equals(role) ? 4.0 : 10.0);
        }
        if (guard.getAttribute(Attributes.MOVEMENT_SPEED) != null) {
            guard.getAttribute(Attributes.MOVEMENT_SPEED)
                    .setBaseValue("巡逻岗".equals(role) ? 0.28 : 0.22);
        }
    }

    private boolean isRangedRole() {
        return "哨塔".equals(role());
    }

    private String role() {
        String stored = getPersistentData().getStringOr(ROLE_KEY, "");
        if (!stored.isBlank()) {
            return stored;
        }
        String name = getCustomName() == null ? "" : getCustomName().getString();
        int separator = name.lastIndexOf('·');
        return separator < 0 ? "入口岗" : name.substring(separator + 1).trim();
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

    public static MarketGuard spawn(
            ServerLevel level,
            BlockPos pos,
            float yRot,
            String role
    ) {
        var nearby = level.getEntitiesOfClass(
                MarketGuard.class,
                new net.minecraft.world.phys.AABB(pos).inflate(96.0)
        );
        if (nearby.size() >= 16) {
            for (int index = 16; index < nearby.size(); index++) {
                nearby.get(index).discard();
            }
            return nearby.getFirst();
        }
        MarketGuard existing = level.getEntitiesOfClass(
                MarketGuard.class,
                new net.minecraft.world.phys.AABB(pos).inflate(3.0)
        ).stream().findFirst().orElse(null);
        if (existing != null) {
            configure(existing, role);
            return existing;
        }
        MarketGuard guard = ModEntities.MARKET_GUARD.get().spawn(
                level,
                pos,
                EntitySpawnReason.STRUCTURE
        );
        if (guard != null) {
            configure(guard, role);
            guard.setYRot(yRot);
            guard.setYHeadRot(yRot);
            guard.setYBodyRot(yRot);
        }
        return guard;
    }
}
