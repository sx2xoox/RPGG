package gg.resona.social.party;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * A party (runtime only; parties do not survive a restart). Members are kept in join order; offline members keep
 * their slot until the grace period ends. Main-thread only. The mutators are public for {@link gg.resona.social.PartyService}
 * alone: other code reads a party and changes it through the service, which keeps the indexes and listeners in step.
 */
public final class Party {

    private final long id;
    private UUID leader;
    private final LinkedHashSet<UUID> members = new LinkedHashSet<>();
    private final Map<UUID, String> names = new HashMap<>();
    private final Map<UUID, Long> offlineSince = new HashMap<>();
    private final long createdAt;
    private String goal;
    private long listedAt;

    public Party(long id, UUID leader, String leaderName, long now) {
        this.id = id;
        this.leader = leader;
        this.createdAt = now;
        add(leader, leaderName);
    }

    public long id() {
        return id;
    }

    public UUID leader() {
        return leader;
    }

    public void leader(UUID u) {
        if (members.contains(u)) leader = u;
    }

    public boolean isLeader(UUID u) {
        return leader.equals(u);
    }

    public List<UUID> members() {
        return List.copyOf(members);
    }

    public boolean contains(UUID u) {
        return members.contains(u);
    }

    public int size() {
        return members.size();
    }

    public String name(UUID u) {
        return names.getOrDefault(u, "?");
    }

    public void add(UUID u, String name) {
        members.add(u);
        names.put(u, name);
        offlineSince.remove(u);
    }

    public void remove(UUID u) {
        members.remove(u);
        names.remove(u);
        offlineSince.remove(u);
    }

    public void rename(UUID u, String name) {
        if (members.contains(u)) names.put(u, name);
    }

    public boolean online(UUID u) {
        return members.contains(u) && !offlineSince.containsKey(u);
    }

    public long offlineSince(UUID u) {
        return offlineSince.getOrDefault(u, 0L);
    }

    public void offline(UUID u, long now) {
        if (members.contains(u)) offlineSince.putIfAbsent(u, now);
    }

    public void online(UUID u, String name) {
        offlineSince.remove(u);
        rename(u, name);
    }

    /** Members whose grace period ran out. */
    public List<UUID> expired(long now, long graceMs) {
        List<UUID> out = new ArrayList<>();
        for (Map.Entry<UUID, Long> e : offlineSince.entrySet()) if (now - e.getValue() >= graceMs) out.add(e.getKey());
        return out;
    }

    /** First online member other than {@code except} in join order, or null. */
    public UUID firstOnlineExcept(UUID except) {
        for (UUID u : members) if (!u.equals(except) && !offlineSince.containsKey(u)) return u;
        return null;
    }

    public Set<UUID> onlineMembers() {
        Set<UUID> s = new LinkedHashSet<>();
        for (UUID u : members) if (!offlineSince.containsKey(u)) s.add(u);
        return s;
    }

    public long createdAt() {
        return createdAt;
    }

    /** Party finder goal id, or null when the party is not listed. */
    public String goal() {
        return goal;
    }

    public boolean listed() {
        return goal != null;
    }

    public long listedAt() {
        return listedAt;
    }

    public void list(String goal, long now) {
        this.goal = goal;
        this.listedAt = goal == null ? 0 : now;
    }
}
