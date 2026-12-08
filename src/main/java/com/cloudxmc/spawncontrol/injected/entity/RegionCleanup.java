package com.cloudxmc.spawncontrol.injected.entity;

import com.cloudxmc.spawncontrol.injected.state.*;
import io.papermc.paper.threadedregions.RegionizedWorldData;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** 所有集合仅限这一次 owner 区域调用，不共享、不存入静态表。 */
public final class RegionCleanup {
    private RegionCleanup() {}
    public static void run(RegionizedWorldData data, PolicySnapshot policy) {
        String world = data.world.getWorld().getName();
        CleanupOptions options = policy.cleanup();
        Map<EntityType<?>, Integer> counts = new IdentityHashMap<>();
        // 第一遍完整统计，受保护实体也占数量，但不会被删除。
        for (Entity entity : data.getLocalEntities()) {
            if (entity instanceof LivingEntity && !(entity instanceof Player) && !entity.isRemoved()) {
                counts.merge(entity.getType(), 1, Integer::sum);
            }
        }
        List<Entity> selected = new ArrayList<>(options.budget());
        for (Entity entity : data.getLocalEntities()) {
            if (selected.size() >= options.budget()) break;
            if (!EntityPolicies.removable(entity, options)) continue;
            int cap = policy.entity(world, EntityPolicies.typeKey(entity)).removal();
            int count = counts.getOrDefault(entity.getType(), 0);
            if (cap >= 0 && count > cap) {
                selected.add(entity);
                counts.put(entity.getType(), count - 1);
            }
        }
        // 退出集合遍历后再移除，防止删除引起底层 ReferenceList 交换元素而漏处理。
        // 每个实体删除前重验 owner 和保护，兼容删除事件中其他插件的同步操作。
        for (Entity entity : selected) {
            if (!RuntimePolicy.latest().enabled()) break;
            if (entity.level() == data.world && data.hasEntity(entity)
                    && org.bukkit.Bukkit.isOwnedByCurrentRegion(entity.getBukkitEntity())
                    && EntityPolicies.removable(entity, options)) {
                entity.discard(org.bukkit.event.entity.EntityRemoveEvent.Cause.PLUGIN);
            }
        }
        selected.clear();
    }
}

