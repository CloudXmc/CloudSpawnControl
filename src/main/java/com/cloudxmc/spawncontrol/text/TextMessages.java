package com.cloudxmc.spawncontrol.text;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.*;
import org.bukkit.command.CommandSender;
import java.util.*;

/** 文案来自配置；不把动态值直接拼入 MiniMessage 标记。 */
public final class TextMessages {
    private final MiniMessage parser = MiniMessage.miniMessage();
    private volatile Map<String, String> values;
    public TextMessages(Map<String, String> values) { this.values = Map.copyOf(values); }
    public void replace(Map<String, String> values) { this.values = Map.copyOf(values); }
    public String raw(String key) { return values.getOrDefault(key, key); }
    public Component component(String key, Map<String, ?> replacements) {
        Map<String, String> snapshot = values;
        TagResolver.Builder tags = TagResolver.builder();
        replacements.forEach((name, value) -> tags.resolver(Placeholder.unparsed(name, String.valueOf(value))));
        return parser.deserialize(snapshot.getOrDefault("prefix", "") + snapshot.getOrDefault(key, key), tags.build());
    }
    public void send(CommandSender sender, String key) { send(sender, key, Map.of()); }
    public void send(CommandSender sender, String key, Map<String, ?> replacements) {
        sender.sendMessage(component(key, replacements));
    }
    public Component gradient(String text, List<String> colors) {
        if (colors.size() < 2 || colors.stream().anyMatch(color -> !color.matches("#[0-9a-fA-F]{6}"))) {
            throw new IllegalArgumentException("渐变需要至少两个 #RRGGBB 色值");
        }
        return parser.deserialize("<gradient:" + String.join(":", colors) + "><value></gradient>",
                Placeholder.unparsed("value", text));
    }
    public Component cloudGradient(String text) { return gradient(text, List.of("#65d6ff", "#a78bfa")); }
}

