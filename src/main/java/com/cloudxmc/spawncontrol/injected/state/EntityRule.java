package com.cloudxmc.spawncontrol.injected.state;

/** 生物类型的 AI 间隔、区域移除阈值和自然生成上限；负数继承由快照合并处理。 */
public record EntityRule(int aiInterval, int removal, int naturalLimit) {
    public static final EntityRule DEFAULT = new EntityRule(1, -1, -1);
    /** 保留旧调用的默认行为：未配置时不额外限制自然生成。 */
    public EntityRule(int aiInterval, int removal) { this(aiInterval, removal, -1); }
}

