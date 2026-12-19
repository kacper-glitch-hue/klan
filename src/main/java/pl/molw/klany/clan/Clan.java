package pl.molw.klany.clan;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class Clan {

    private final String tag;
    private String name;
    private UUID leader;
    private final long created;
    private boolean recruiting;
    private boolean pvp;
    private final Map<UUID, ClanRole> roles = new LinkedHashMap<>();
    private final Map<UUID, String> names = new HashMap<>();
    private final Set<ClanPerm> deputyPerms = EnumSet.noneOf(ClanPerm.class);

    public Clan(String tag, String name, UUID leader, String leaderName, long created) {
        this.tag = tag;
        this.name = name;
        this.leader = leader;
        this.created = created;
        roles.put(leader, ClanRole.LEADER);
        names.put(leader, leaderName);
    }

    public String tag() { return tag; }
    public String name() { return name; }
    public void setName(String name) { this.name = name; }
    public UUID leader() { return leader; }
    public long created() { return created; }
    public boolean recruiting() { return recruiting; }
    public void setRecruiting(boolean recruiting) { this.recruiting = recruiting; }
    public boolean pvp() { return pvp; }
    public void setPvp(boolean pvp) { this.pvp = pvp; }
    public Set<ClanPerm> deputyPerms() { return deputyPerms; }
    public Set<UUID> members() { return roles.keySet(); }
    public int size() { return roles.size(); }

    public boolean isMember(UUID id) { return roles.containsKey(id); }

    public ClanRole role(UUID id) { return roles.get(id); }

    public void setRole(UUID id, ClanRole role) {
        if (roles.containsKey(id)) roles.put(id, role);
    }

    public void addMember(UUID id, String playerName, ClanRole role) {
        roles.put(id, role);
        names.put(id, playerName);
    }

    public void removeMember(UUID id) {
        roles.remove(id);
        names.remove(id);
    }

    public String nameOf(UUID id) {
        return names.getOrDefault(id, "?");
    }

    public void updateName(UUID id, String playerName) {
        if (names.containsKey(id)) names.put(id, playerName);
    }

    public UUID findByName(String playerName) {
        for (Map.Entry<UUID, String> e : names.entrySet()) {
            if (e.getValue().equalsIgnoreCase(playerName)) return e.getKey();
        }
        return null;
    }

    /** Przekazuje przywództwo; dotychczasowy lider zostaje zastępcą. */
    public void setLeader(UUID newLeader) {
        roles.put(leader, ClanRole.DEPUTY);
        leader = newLeader;
        roles.put(newLeader, ClanRole.LEADER);
    }

    public boolean can(UUID id, ClanPerm perm) {
        ClanRole r = roles.get(id);
        if (r == ClanRole.LEADER) return true;
        return r == ClanRole.DEPUTY && deputyPerms.contains(perm);
    }
}
