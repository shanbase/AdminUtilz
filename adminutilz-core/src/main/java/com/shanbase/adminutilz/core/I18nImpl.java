package com.shanbase.adminutilz.core;

import com.shanbase.adminutilz.api.I18n;
import com.shanbase.adminutilz.api.command.AdminCommand;
import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.configuration.file.YamlConfiguration;

public class I18nImpl implements I18n {
    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();

    private final MiniMessage miniMessage = MiniMessage.miniMessage();
    private YamlConfiguration messages;

    public void load(File file) {
        messages = YamlConfiguration.loadConfiguration(file);
    }

    public void reload(File file) {
        load(file);
    }

    @Override
    public Component msg(String key, TagResolver... resolvers) {
        String template = raw(key);
        return miniMessage.deserialize(template, merge(resolvers));
    }

    @Override
    public String plain(String key, TagResolver... resolvers) {
        return PLAIN.serialize(msg(key, resolvers));
    }

    @Override
    public List<Component> msgList(String key, TagResolver... resolvers) {
        List<String> lines = messages == null ? List.of() : messages.getStringList(key);
        List<Component> out = new ArrayList<>(lines.size());
        for (String line : lines) {
            out.add(miniMessage.deserialize(line, merge(resolvers)));
        }
        return out;
    }

    @Override
    public boolean has(String key) {
        return messages != null && messages.contains(key);
    }

    private String raw(String key) {
        if (messages == null || !messages.contains(key)) {
            return "<gray>" + key;
        }
        return messages.getString(key, key);
    }

    private TagResolver merge(TagResolver... resolvers) {
        if (resolvers.length == 0) {
            return TagResolver.empty();
        }
        return TagResolver.resolver(resolvers);
    }

    public static TagResolver placeholder(String name, String value) {
        return Placeholder.unparsed(name, value == null ? "" : value);
    }

    public static TagResolver placeholders(Map<String, String> values) {
        List<TagResolver> resolvers = new ArrayList<>(values.size());
        values.forEach((k, v) -> resolvers.add(placeholder(k, v)));
        return TagResolver.resolver(resolvers);
    }

    public static String key(String prefix, String... parts) {
        StringBuilder sb = new StringBuilder(prefix);
        for (String part : parts) {
            sb.append('.').append(part);
        }
        return sb.toString();
    }

    public static String normalize(String input) {
        return input == null ? "" : input.toLowerCase(Locale.ROOT);
    }
}
