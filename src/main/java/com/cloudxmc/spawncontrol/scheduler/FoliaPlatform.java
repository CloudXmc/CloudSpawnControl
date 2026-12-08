package com.cloudxmc.spawncontrol.scheduler;

public final class FoliaPlatform {
    private static Boolean folia;
    private FoliaPlatform() {}
    /** 仅在 onEnable 早期调用一次；调度过程只读缓存。 */
    public static void detectOnce() {
        if (folia != null) return;
        try {
            Class.forName("io.papermc.paper.threadedregions.RegionizedServer", false,
                    FoliaPlatform.class.getClassLoader());
            folia = true;
        } catch (ClassNotFoundException ignored) { folia = false; }
    }
    public static boolean isFolia() { return Boolean.TRUE.equals(folia); }
}

