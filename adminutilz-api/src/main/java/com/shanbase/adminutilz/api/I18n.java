package com.shanbase.adminutilz.api;

import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

public interface I18n {
    Component msg(String key, TagResolver... resolvers);

    String plain(String key, TagResolver... resolvers);

    List<Component> msgList(String key, TagResolver... resolvers);

    boolean has(String key);
}
