package com.cloudxmc.spawncontrol.api;

/**
 * Vault / PlaceholderAPI 适配扩展模板：通过独立实现隔离可选依赖。
 * 仅传递 UUID、字符串和数字快照；实现者负责 unregister/close，
 * 不允许将 live World/Entity 存入全局占位符或经济异步回调。
 */
public interface IntegrationHook extends AutoCloseable {
    String dependencyName();
    boolean available();
    @Override void close();
}

