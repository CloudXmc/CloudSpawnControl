package com.cloudxmc.spawncontrol;

import com.cloudxmc.spawncontrol.injected.state.*;
import java.util.*;
import java.util.concurrent.*;

public final class PolicyTest {
    private static PolicySnapshot policy(long revision, int cap, int interval) {
        WorldPolicy defaults = new WorldPolicy(Map.of("MONSTER", new SpawnRule(cap, interval)),
                Map.of("*", new EntityRule(1, -1), "minecraft:zombie", new EntityRule(3, 100)));
        WorldPolicy nether = new WorldPolicy(Map.of("MONSTER", new SpawnRule(20, 4)),
                Map.of("*", new EntityRule(2, -2), "minecraft:zombie", new EntityRule(5, -1)));
        return new PolicySnapshot(true, defaults, Map.of("world_nether", nether), CleanupOptions.DISABLED, revision);
    }
    public static void main(String[] args) throws Exception {
        PolicySnapshot first = policy(1, 40, 2);
        require(new SpawnRule(40, 2).effectiveInterval(10) == 10, "retain slower core interval");
        require(new SpawnRule(40, 2).effectiveInterval(0) == 0, "retain core spawning disabled");
        require(new SpawnRule(40, 0).effectiveInterval(1) == 0, "plugin spawning disabled");
        require(new SpawnRule(40, 3).effectiveInterval(1) == 3, "plugin slower interval");
        require(first.spawning("world", "MONSTER").limit() == 40, "default regional cap");
        require(first.spawning("world_nether", "MONSTER").limit() == 20, "world regional cap");
        require(first.entity("world", "minecraft:zombie").equals(new EntityRule(3, 100)), "entity type policy");
        require(first.entity("world_nether", "minecraft:zombie").equals(new EntityRule(5, -1)), "explicit cleanup disable");
        require(first.entity("world_nether", "minecraft:cow").equals(new EntityRule(2, -1)), "world wildcard");
        require(first.entity("world", "minecraft:zombie") == first.entity("world", "minecraft:zombie"),
                "no per-tick policy allocation");
        WorldPolicy typedDefaults = new WorldPolicy(Map.of(), Map.of(
                "*", new EntityRule(1, -1, 20), "minecraft:zombie", new EntityRule(1, -1, 5),
                "minecraft:skeleton", new EntityRule(1, -1, -1)));
        WorldPolicy typedWorld = new WorldPolicy(Map.of(), Map.of(
                "minecraft:zombie", new EntityRule(3, -2, -2),
                "minecraft:skeleton", new EntityRule(-1, -2, 0)));
        PolicySnapshot typed = new PolicySnapshot(true, typedDefaults, Map.of("custom", typedWorld), CleanupOptions.DISABLED, 1);
        require(typed.entity("world", "minecraft:zombie").naturalLimit() == 5, "per species natural cap");
        require(typed.entity("world", "minecraft:skeleton").naturalLimit() == -1, "explicit unlimited defeats wildcard");
        require(typed.entity("custom", "minecraft:zombie").equals(new EntityRule(3, -1, 5)), "omitted cap inherits");
        require(typed.entity("custom", "minecraft:skeleton").naturalLimit() == 0, "world disables one species");
        require(typed.entity("world", "minecraft:cow").naturalLimit() == 20, "species wildcard fallback");
        try { first.worlds().clear(); throw new AssertionError("mutable snapshot"); }
        catch (UnsupportedOperationException expected) { }
        RuntimePolicy.publish(first);
        PolicySnapshot previous = RuntimePolicy.enter();
        try {
            RuntimePolicy.publish(policy(2, 0, 0));
            require(RuntimePolicy.current().revision() == 1, "stable interval within scope");
            PolicySnapshot nested = RuntimePolicy.enter();
            try { require(RuntimePolicy.current().revision() == 1, "nested scope"); }
            finally { RuntimePolicy.exit(nested); }
        } finally { RuntimePolicy.exit(previous); }
        require(RuntimePolicy.current().revision() == 2, "scope cleanup");
        ExecutorService executor = Executors.newFixedThreadPool(4);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int thread = 0; thread < 4; thread++) {
                final int number = thread;
                futures.add(executor.submit(() -> {
                    for (int i = 0; i < 20000; i++) {
                        if (number == 0) RuntimePolicy.publish(policy(i, i % 2, i % 2));
                        PolicySnapshot before = RuntimePolicy.enter();
                        try {
                            SpawnRule rule = RuntimePolicy.current().spawning("world", "MONSTER");
                            require(rule.limit() == rule.interval(), "torn configuration publication");
                        } finally { RuntimePolicy.exit(before); }
                    }
                }));
            }
            for (Future<?> future : futures) future.get(30, TimeUnit.SECONDS);
        } finally { executor.shutdownNow(); }
        RuntimePolicy.clear();
        require(!RuntimePolicy.latest().enabled(), "disable cleanup");
        require(RuntimePolicy.current() == RuntimePolicy.latest(), "no stale thread local");
        System.out.println("PolicyTest PASS: inheritance, immutable publication, scope cleanup, concurrent reload.");
    }
    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}

