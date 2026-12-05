package com.starsleap.townmarket;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, TownMarketMod.MOD_ID);
    public static final DeferredHolder<EntityType<?>, EntityType<MarketVendor>> MARKET_VENDOR =
            ENTITY_TYPES.register("market_vendor", () -> EntityType.Builder
                    .of(MarketVendor::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(10)
                    .build(ResourceKey.create(
                            Registries.ENTITY_TYPE,
                            Identifier.fromNamespaceAndPath(
                                    TownMarketMod.MOD_ID,
                                    "market_vendor"
                            )
                    )));
    public static final DeferredHolder<EntityType<?>, EntityType<MarketGuard>> MARKET_GUARD =
            ENTITY_TYPES.register("market_guard", () -> EntityType.Builder
                    .of(MarketGuard::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(10)
                    .build(ResourceKey.create(
                            Registries.ENTITY_TYPE,
                            Identifier.fromNamespaceAndPath(
                                    TownMarketMod.MOD_ID,
                                    "market_guard"
                            )
                    )));
    public static final DeferredHolder<EntityType<?>, EntityType<TownResident>> TOWN_RESIDENT =
            ENTITY_TYPES.register("town_resident", () -> EntityType.Builder
                    .of(TownResident::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(12)
                    .build(ResourceKey.create(
                            Registries.ENTITY_TYPE,
                            Identifier.fromNamespaceAndPath(
                                    TownMarketMod.MOD_ID,
                                    "town_resident"
                            )
                    )));

    private ModEntities() {
    }

    public static void register(IEventBus modBus) {
        ENTITY_TYPES.register(modBus);
        modBus.addListener(ModEntities::registerAttributes);
    }

    private static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(MARKET_VENDOR.get(), npcAttributes().build());
        event.put(MARKET_GUARD.get(), npcAttributes()
                .add(Attributes.ATTACK_DAMAGE, 10.0)
                .add(Attributes.ATTACK_KNOCKBACK, 0.5)
                .build());
        event.put(TOWN_RESIDENT.get(), Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.FOLLOW_RANGE, 24.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.4)
                .build());
    }

    private static net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder
            npcAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.0)
                .add(Attributes.FOLLOW_RANGE, 16.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }
}
