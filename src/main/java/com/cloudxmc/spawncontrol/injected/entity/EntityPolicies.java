package com.cloudxmc.spawncontrol.injected.entity;

import com.cloudxmc.spawncontrol.injected.state.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.player.Player;
import java.util.Map;
import java.util.HashMap;

/** 只在调用者已经拥有的实体/区域线程中调用。 */
public final class EntityPolicies {
    // 注册表类型是服务端常量，不是 live Entity；不可变且键空间有界，避免 AI 高频字符串分配。
    private static final Map<EntityType<?>, String> TYPE_KEYS = createTypeKeys();
    private EntityPolicies() {}
    private static Map<EntityType<?>, String> createTypeKeys() {
        Map<EntityType<?>, String> keys = new HashMap<>();
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            keys.put(type, BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
        }
        return Map.copyOf(keys);
    }
    public static String typeKey(Entity entity) {
        return typeKey(entity.getType());
    }
    public static String typeKey(EntityType<?> type) {
        return TYPE_KEYS.getOrDefault(type, "minecraft:unknown");
    }
    public static boolean skipAi(Mob mob) {
        PolicySnapshot policy = RuntimePolicy.latest();
        if (!policy.enabled()) return false;
        int interval = policy.entity(mob.level().getWorld().getName(), typeKey(mob)).aiInterval();
        return interval > 1 && Math.floorMod((long) mob.tickCount + mob.getId(), interval) != 0;
    }
    public static boolean removable(Entity entity, CleanupOptions options) {
        if (!(entity instanceof LivingEntity) || entity instanceof Player || entity.isRemoved()
                || !entity.isAlive() || entity.tickCount < options.minimumAge()) return false;
        if (options.protectNamed() && entity.hasCustomName()) return false;
        if (options.protectVehicles() && (entity.isPassenger() || entity.isVehicle())) return false;
        if (entity instanceof Mob mob) {
            if (mob.isLeashed()) return false;
            if (options.protectPersistent()
                    && (mob.isPersistenceRequired() || mob.requiresCustomPersistence())) return false;
        }
        if (options.protectTamed()
                && (entity instanceof TamableAnimal tame && tame.isTame()
                || entity instanceof AbstractHorse horse && horse.isTamed())) return false;
        return !options.protectBosses() || !(entity instanceof EnderDragon || entity instanceof WitherBoss);
    }
}

