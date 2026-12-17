package gg.resona.core.service;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Minimal type-keyed service registry shared by all modules. */
public final class Services {

    private final Map<Class<?>, Object> services = new ConcurrentHashMap<>();

    public <T> void register(Class<T> type, T instance) {
        Object prev = services.putIfAbsent(type, instance);
        if (prev != null && prev != instance) {
            throw new IllegalStateException("Service already registered: " + type.getName());
        }
    }

    /** Returns the service or throws if the owning module was not enabled. */
    public <T> T get(Class<T> type) {
        Object o = services.get(type);
        if (o == null) {
            throw new IllegalStateException("Service not available: " + type.getName());
        }
        return type.cast(o);
    }

    public <T> Optional<T> find(Class<T> type) {
        return Optional.ofNullable(services.get(type)).map(type::cast);
    }

    public void clear() {
        services.clear();
    }
}
