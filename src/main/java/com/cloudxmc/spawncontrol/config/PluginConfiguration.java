package com.cloudxmc.spawncontrol.config;

import com.cloudxmc.spawncontrol.injected.state.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Collectors;

/** 文件读取、默认生成和保存统一封装；重载时只在异步任务中构造局部 YAML 对象。 */
public final class PluginConfiguration {
    private final Path directory;
    private final ClassLoader resources;
    private final Set<String> livingTypes;
    public PluginConfiguration(Path directory, ClassLoader resources) {
        this.directory = directory;
        this.resources = resources;
        livingTypes = Arrays.stream(EntityType.values()).filter(EntityType::isAlive)
                .filter(type -> type != EntityType.PLAYER)
                .map(type -> type.getKey().toString()).collect(Collectors.toUnmodifiableSet());
    }
    public void createDefaults() throws IOException {
        Files.createDirectories(directory);
        for (String name : List.of("config.yml", "messages.yml")) {
            Path target = directory.resolve(name);
            if (!Files.exists(target)) {
                try (InputStream input = resources.getResourceAsStream(name)) {
                    if (input == null) throw new IOException("缺少默认配置资源：" + name);
                    Files.copy(input, target);
                }
            }
        }
    }
    public Map<String, String> defaultMessages() throws Exception {
        try (InputStream input = resources.getResourceAsStream("messages.yml")) {
            if (input == null) throw new IOException("缺少 messages.yml");
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.load(new InputStreamReader(input, java.nio.charset.StandardCharsets.UTF_8));
            return textMap(yaml);
        }
    }
    public ConfigurationBundle reload(long revision) throws Exception {
        YamlConfiguration config = load("config.yml");
        Map<String, String> messages = new HashMap<>(defaultMessages());
        messages.putAll(textMap(load("messages.yml")));
        WorldPolicy defaults = readWorld(section(config, "defaults"), WorldPolicy.EMPTY);
        ConfigurationSection worldSection = section(config, "worlds");
        section(config, "cleanup");
        Map<String, WorldPolicy> worlds = new HashMap<>();
        if (worldSection != null) {
            if (worldSection.getKeys(false).size() > 256) throw new IllegalArgumentException("worlds 最多 256 项");
            for (String world : worldSection.getKeys(false)) {
                ConfigurationSection section = worldSection.getConfigurationSection(world);
                if (section == null) throw new IllegalArgumentException("worlds." + world + " 必须是配置节");
                worlds.put(world, readWorld(section, defaults));
            }
        }
        CleanupOptions cleanup = new CleanupOptions(bool(config, "cleanup.enabled", false),
                integer(config, "cleanup.check-interval-ticks", 100, 20, 72000),
                integer(config, "cleanup.max-removals-per-pass", 32, 1, 4096),
                integer(config, "cleanup.minimum-age-ticks", 200, 0, 72000),
                bool(config, "cleanup.protect-named", true), bool(config, "cleanup.protect-tamed", true),
                bool(config, "cleanup.protect-persistent", true), bool(config, "cleanup.protect-bosses", true),
                bool(config, "cleanup.protect-vehicles", true));
        return new ConfigurationBundle(new PolicySnapshot(bool(config, "enabled", true),
                defaults, worlds, cleanup, revision), messages);
    }
    public void save(String name, YamlConfiguration config) throws IOException {
        if (!Set.of("config.yml", "messages.yml").contains(name)) throw new IllegalArgumentException("不允许的配置文件");
        Path destination = directory.resolve(name);
        Path temporary = Files.createTempFile(directory, "config-", ".tmp");
        try {
            config.save(temporary.toFile());
            try { Files.move(temporary, destination, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally { Files.deleteIfExists(temporary); }
    }
    private YamlConfiguration load(String file) throws Exception {
        YamlConfiguration result = new YamlConfiguration();
        result.load(directory.resolve(file).toFile());
        return result;
    }
    private WorldPolicy readWorld(ConfigurationSection section, WorldPolicy inherited) {
        if (section == null) return WorldPolicy.EMPTY;
        Map<String, SpawnRule> spawning = new HashMap<>();
        ConfigurationSection spawnSection = section(section, "spawning");
        if (spawnSection != null) {
            for (String key : spawnSection.getKeys(false)) {
                String category = key.toUpperCase(Locale.ROOT);
                if (!PolicySnapshot.CATEGORIES.contains(category)) throw new IllegalArgumentException("未知自然生成分类：" + key);
                ConfigurationSection rule = spawnSection.getConfigurationSection(key);
                if (rule == null) throw new IllegalArgumentException("spawning." + key + " 必须是配置节");
                SpawnRule base = inherited.spawning().getOrDefault(category, SpawnRule.INHERIT);
                spawning.put(category, new SpawnRule(optionalNaturalValue(rule, "limit", base.limit(), 1000000),
                        optionalNaturalValue(rule, "interval", (int) base.interval(), 72000)));
            }
        }
        Map<String, EntityRule> entities = new HashMap<>();
        ConfigurationSection entitySection = section(section, "entities");
        if (entitySection != null) {
            if (entitySection.getKeys(false).size() > 512) throw new IllegalArgumentException("每节 entities 最多 512 项");
            for (String key : entitySection.getKeys(false)) {
                if (!key.equals("*") && !livingTypes.contains(key)) throw new IllegalArgumentException("未知或非生物类型：" + key);
                ConfigurationSection rule = entitySection.getConfigurationSection(key);
                if (rule == null) throw new IllegalArgumentException("entities." + key + " 必须是配置节");
                entities.put(key, new EntityRule(integer(rule, "ai-interval", -1, 1, 1200),
                        integer(rule, "remove", -2, -1, 1000000),
                        optionalNaturalValue(rule, "natural-limit", -2, 1000000)));
            }
        }
        return new WorldPolicy(spawning, entities);
    }
    /** 新格式以显式开关表达继承；没有开关的旧配置仍按原数值语义读取。 */
    private static int optionalNaturalValue(ConfigurationSection section, String key, int fallback, int max) {
        String switchKey = key + "-enabled";
        if (!section.contains(switchKey)) return integer(section, key, fallback, -1, max);
        boolean enabled = bool(section, switchKey, false);
        // 即使开关关闭，也校验写入的数值，避免以后启用时才发现配置错误。
        if (enabled && !section.contains(key)) {
            throw new IllegalArgumentException(section.getCurrentPath() + "." + key + " 开启限制时必须填写数值");
        }
        int value = integer(section, key, 0, 0, max);
        return enabled ? value : -1;
    }
    private static int integer(ConfigurationSection section, String key, int fallback, int min, int max) {
        if (!section.contains(key)) return fallback;
        Object value = section.get(key);
        if (!(value instanceof Number number) || number.doubleValue() != number.longValue()
                || number.longValue() < min || number.longValue() > max) {
            throw new IllegalArgumentException(section.getCurrentPath() + "." + key + " 需要 " + min + ".." + max + " 的整数");
        }
        return number.intValue();
    }
    private static ConfigurationSection section(ConfigurationSection parent, String key) {
        if (parent.contains(key) && !parent.isConfigurationSection(key)) {
            throw new IllegalArgumentException(parent.getCurrentPath() + "." + key + " 必须是配置节");
        }
        return parent.getConfigurationSection(key);
    }
    private static boolean bool(ConfigurationSection section, String key, boolean fallback) {
        if (!section.contains(key)) return fallback;
        if (!(section.get(key) instanceof Boolean value)) throw new IllegalArgumentException(key + " 必须是 true/false");
        return value;
    }
    private static Map<String, String> textMap(YamlConfiguration yaml) {
        Map<String, String> values = new HashMap<>();
        for (String key : yaml.getKeys(false)) {
            Object value = yaml.get(key);
            if (!(value instanceof String text)) throw new IllegalArgumentException("消息 " + key + " 必须是字符串");
            values.put(key, text);
        }
        return values;
    }
}

