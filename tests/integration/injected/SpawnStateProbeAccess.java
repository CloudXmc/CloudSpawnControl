package com.cloudxmc.spawncontrol.probe.injected;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** 仅测试服使用的正式 Mixin Invoker；不通过反射调度或读取跨区域状态。 */
@Mixin(value = NaturalSpawner.SpawnState.class, remap = false)
public interface SpawnStateProbeAccess {
    @Invoker("canSpawn")
    boolean probeCanSpawn(EntityType<?> type, Level level, BlockPos pos, ChunkAccess chunk);
    @Invoker("afterSpawn")
    void probeAfterSpawn(Mob mob, ChunkAccess chunk);
}
