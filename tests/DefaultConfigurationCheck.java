import com.cloudxmc.spawncontrol.config.PluginConfiguration;
import com.cloudxmc.spawncontrol.injected.state.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;
import java.nio.file.*;

/** 独立执行的默认文件核验，不启动服务端、不调度任务。 */
public final class DefaultConfigurationCheck {
    public static void main(String[] args) throws Exception {
        Path directory = Path.of(args[0]);
        PluginConfiguration configuration = new PluginConfiguration(directory, DefaultConfigurationCheck.class.getClassLoader());
        configuration.createDefaults();
        PolicySnapshot policy = configuration.reload(1).policy();
        var yaml = new YamlConfiguration();
        yaml.load(directory.resolve("config.yml").toFile());
        int count = 0;
        for (EntityType type : EntityType.values()) {
            if (!type.isAlive() || type == EntityType.PLAYER) continue;
            String key = type.getKey().toString();
            if (!policy.defaults().entities().containsKey(key)) throw new AssertionError("missing " + key);
            if (!policy.entity("world", key).equals(EntityRule.DEFAULT)) throw new AssertionError("non-vanilla " + key);
            if (yaml.getInt("defaults.entities." + key + ".natural-limit") < 0) throw new AssertionError("negative visible limit " + key);
            if (yaml.getBoolean("defaults.entities." + key + ".natural-limit-enabled")) throw new AssertionError("limit enabled by default " + key);
            count++;
        }
        if (policy.cleanup().enabled()) throw new AssertionError("cleanup enabled by default");
        for (String category : PolicySnapshot.CATEGORIES) {
            if (!policy.spawning("world", category).equals(SpawnRule.INHERIT)) throw new AssertionError("category changed");
        }
        // 检验文件读取、世界覆盖，以及旧配置缺少 natural-limit 的兼容行为。
        yaml.set("defaults.entities.minecraft:zombie.natural-limit-enabled", true);
        yaml.set("defaults.entities.minecraft:zombie.natural-limit", 7);
        yaml.set("worlds.custom.entities.minecraft:zombie.ai-interval", 3);
        yaml.set("worlds.custom.entities.minecraft:skeleton.natural-limit", 0);
        configuration.save("config.yml", yaml);
        policy = configuration.reload(2).policy();
        if (policy.entity("custom", "minecraft:zombie").naturalLimit() != 7) throw new AssertionError("inherit cap");
        if (policy.entity("custom", "minecraft:skeleton").naturalLimit() != 0) throw new AssertionError("world cap");
        yaml.set("worlds.custom.entities.minecraft:zombie.natural-limit-enabled", false);
        yaml.set("worlds.custom.entities.minecraft:zombie.natural-limit", 40);
        yaml.set("defaults.spawning.creature.limit-enabled", true);
        yaml.set("defaults.spawning.creature.limit", 10);
        yaml.set("defaults.spawning.creature.interval-enabled", true);
        yaml.set("defaults.spawning.creature.interval", 400);
        configuration.save("config.yml", yaml);
        policy = configuration.reload(3).policy();
        if (policy.entity("custom", "minecraft:zombie").naturalLimit() != -1) throw new AssertionError("world switch disables base cap");
        if (!policy.spawning("world", "CREATURE").equals(new SpawnRule(10, 400))) throw new AssertionError("category switches");
        yaml.set("defaults.entities.minecraft:zombie.natural-limit-enabled", null);
        yaml.set("worlds.custom.entities.minecraft:zombie.natural-limit-enabled", null);
        yaml.set("worlds.custom.entities.minecraft:zombie.natural-limit", null);
        yaml.set("defaults.entities.minecraft:zombie.natural-limit", null);
        configuration.save("config.yml", yaml);
        if (configuration.reload(3).policy().entity("custom", "minecraft:zombie").naturalLimit() != -1)
            throw new AssertionError("old config default");
        yaml.set("defaults.entities.minecraft:zombie.natural-limit", "invalid");
        configuration.save("config.yml", yaml);
        try { configuration.reload(4); throw new AssertionError("invalid cap accepted"); }
        catch (IllegalArgumentException expected) { }
        yaml.set("defaults.entities.minecraft:zombie.natural-limit", 7);
        yaml.set("defaults.entities.minecraft:zombie.natural-limit-enabled", "invalid");
        configuration.save("config.yml", yaml);
        try { configuration.reload(5); throw new AssertionError("invalid switch accepted"); }
        catch (IllegalArgumentException expected) { }
        yaml.set("defaults.entities.minecraft:zombie.natural-limit-enabled", true);
        yaml.set("defaults.entities.minecraft:zombie.natural-limit", null);
        configuration.save("config.yml", yaml);
        try { configuration.reload(6); throw new AssertionError("enabled without numeric value"); }
        catch (IllegalArgumentException expected) { }
        yaml.set("defaults.entities.minecraft:zombie.natural-limit-enabled", false);
        yaml.set("defaults.entities.minecraft:zombie.natural-limit", -1);
        configuration.save("config.yml", yaml);
        try { configuration.reload(7); throw new AssertionError("new format accepted negative number"); }
        catch (IllegalArgumentException expected) { }
        // 旧数值格式继续接受；remove 语义及 AI 间隔不受新开关影响。
        yaml.set("defaults.entities.minecraft:zombie.natural-limit-enabled", null);
        yaml.set("defaults.entities.minecraft:zombie.remove", 23);
        configuration.save("config.yml", yaml);
        policy = configuration.reload(8).policy();
        if (policy.entity("world", "minecraft:zombie").naturalLimit() != -1
                || policy.entity("world", "minecraft:zombie").removal() != 23) throw new AssertionError("legacy/remove changed");
        System.out.println("DefaultConfigurationCheck PASS: " + count + " living types, numeric defaults, explicit switches, core behavior, inheritance, legacy/remove compatibility, validation.");
    }
}
