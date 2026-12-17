package gg.resona.core.content;

import org.bukkit.configuration.ConfigurationSection;

/** Parses one top-level entry of a content YAML file. */
@FunctionalInterface
public interface ContentParser<T> {
    /**
     * @param id      the entry key (already validated as lower_snake_case / dotted id)
     * @param section the entry body
     * @param ctx     helpers for typed reads that record issues instead of throwing
     */
    T parse(String id, ConfigurationSection section, ContentContext ctx) throws Exception;
}
