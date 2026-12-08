package com.cloudxmc.spawncontrol.injected.state;

/** 自然生成分类的区域数量上限和尝试间隔；-1 保留核心设置。 */
public record SpawnRule(int limit, long interval) {
    public static final SpawnRule INHERIT = new SpawnRule(-1, -1);
    public long effectiveInterval(long coreInterval) {
        if (interval < 0) return coreInterval;
        if (coreInterval == 0 || interval == 0) return 0;
        return Math.max(coreInterval, interval);
    }
}

