package gg.resona.hud;

import org.bukkit.Location;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** A compass marker and where it points now. {@code entity} is the tracked entity, or null for a fixed place. */
public record MarkerView(String id, MarkerKind kind, Location location, @Nullable UUID entity) {
}
