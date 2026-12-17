package gg.resona.profile;

import java.util.function.Supplier;

/**
 * Typed, module-owned slice of persistent player data, serialized as JSON with Gson.
 *
 * <p>Rules for data classes: plain mutable POJOs with a no-arg constructor, only JSON-friendly
 * field types (primitives, String, List/Map/Set of those or of other POJOs, enums). Never store
 * Bukkit objects. Add fields freely (missing fields keep their initializer value on load);
 * never change a field's type, add a new field instead.
 *
 * @param id    globally unique, prefixed by module id ({@code quest.progress})
 * @param scope ACCOUNT data is shared by all characters of an account
 */
public record DataKey<T>(String id, Class<T> type, Scope scope, Supplier<T> defaults) {

    public enum Scope { ACCOUNT, CHARACTER }

    public static <T> DataKey<T> character(String id, Class<T> type, Supplier<T> defaults) {
        return new DataKey<>(id, type, Scope.CHARACTER, defaults);
    }

    public static <T> DataKey<T> account(String id, Class<T> type, Supplier<T> defaults) {
        return new DataKey<>(id, type, Scope.ACCOUNT, defaults);
    }
}
