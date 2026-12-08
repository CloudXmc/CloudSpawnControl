package com.cloudxmc.spawncontrol.injected.state;

public record CleanupOptions(boolean enabled, int checkInterval, int budget, int minimumAge,
                             boolean protectNamed, boolean protectTamed, boolean protectPersistent,
                             boolean protectBosses, boolean protectVehicles) {
    public static final CleanupOptions DISABLED =
            new CleanupOptions(false, 100, 32, 200, true, true, true, true, true);
}

