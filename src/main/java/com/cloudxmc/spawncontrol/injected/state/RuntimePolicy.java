package com.cloudxmc.spawncontrol.injected.state;

import java.util.concurrent.atomic.AtomicInteger;

/** Leavesclip 抽取到父加载器的纯数据桥；绝不持有 Plugin、World 或 Entity。 */
public final class RuntimePolicy {
    private static volatile PolicySnapshot snapshot = PolicySnapshot.DISABLED;
    private static final ThreadLocal<PolicySnapshot> SCOPE = new ThreadLocal<>();
    private static final AtomicInteger HOOKS = new AtomicInteger();
    private RuntimePolicy() {}

    public static PolicySnapshot latest() { return snapshot; }
    public static PolicySnapshot current() {
        PolicySnapshot local = SCOPE.get();
        return local == null ? snapshot : local;
    }
    public static PolicySnapshot enter() {
        PolicySnapshot previous = SCOPE.get();
        SCOPE.set(previous == null ? snapshot : previous);
        return previous;
    }
    public static void exit(PolicySnapshot previous) {
        if (previous == null) SCOPE.remove();
        else SCOPE.set(previous);
    }
    public static void publish(PolicySnapshot next) { snapshot = next; }
    public static void clear() { snapshot = PolicySnapshot.DISABLED; }
    public static void markHook(int mask) { HOOKS.getAndUpdate(old -> old | mask); }
    public static int hooks() { return HOOKS.get(); }
}

