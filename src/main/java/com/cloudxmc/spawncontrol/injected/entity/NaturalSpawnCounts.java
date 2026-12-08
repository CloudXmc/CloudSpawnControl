package com.cloudxmc.spawncontrol.injected.entity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import java.util.IdentityHashMap;
import java.util.Map;

/** 每个 SpawnState 首次需要类型上限时统计一次；仅在原刷怪区域上下文使用。 */
public final class NaturalSpawnCounts {
    private NaturalSpawnCounts() {}

    @SuppressWarnings("removal") // 目标核心 createState 仍明确使用 CHUNK_GEN 计数；升级后重新核验。
    public static Map<EntityType<?>, Integer> collect(ServerLevel level) {
        Map<EntityType<?>, Integer> counts = new IdentityHashMap<>();
        boolean countAll = level.paperConfig().entities.spawning.countAllMobsForSpawning;
        for (Entity entity : level.getCurrentWorldData().getLoadedEntities()) {
            // 对齐目标核心 createState 的持久化、分类和生成原因规则。
            if (entity instanceof Mob mob && (mob.isPersistenceRequired() || mob.requiresCustomPersistence())) continue;
            if (entity.getType().getCategory() == MobCategory.MISC) continue;
            if (!countAll && entity.spawnReason != SpawnReason.NATURAL && entity.spawnReason != SpawnReason.CHUNK_GEN) continue;
            var position = entity.chunkPosition();
            // 只读取已加载区块，绝不为统计加载区块或等待其他区域。
            if (level.getChunkSource().getChunkAtIfLoadedImmediately(position.x(), position.z()) == null) continue;
            counts.merge(entity.getType(), 1, Integer::sum);
        }
        return counts;
    }
}
