package pl.molw.klany.clan;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import pl.molw.klany.MolwKlany;
import pl.molw.klany.ranking.RankingManager;

public class ClanManager {

    private static final Pattern NAME_PATTERN = Pattern.compile("[\\p{L}0-9 _-]{3,20}");

    private final MolwKlany plugin;
    private final RankingManager ranking;
    private final File file;
    private final Map<String, Clan> clans = new LinkedHashMap<>();
    private final Map<UUID, Clan> byPlayer = new HashMap<>();
    private final Map<UUID, Map<String, Long>> invites = new HashMap<>();

    public ClanManager(MolwKlany plugin, RankingManager ranking) {
        this.plugin = plugin;
        this.ranking = ranking;
        this.file = new File(plugin.getDataFolder(), "clans.yml");
    }

    public int maxMembers() {
        return plugin.getConfig().getInt("clans.max-members", 10);
    }

    public Clan getByTag(String tag) {
        return tag == null ? null : clans.get(tag.toLowerCase());
    }

    public Clan getByPlayer(UUID id) {
        return byPlayer.get(id);
    }

    public Collection<Clan> all() {
        return clans.values();
    }

    /** Zwraca klucz błędu z config.yml (messages.*) albo null gdy się udało. */
    public String create(Player p, String tag, String name) {
        if (byPlayer.containsKey(p.getUniqueId())) return "already-in-clan";
        int min = plugin.getConfig().getInt("clans.min-tag-length", 2);
        int max = plugin.getConfig().getInt("clans.max-tag-length", 5);
        if (!tag.matches("[A-Za-z0-9]{" + min + "," + max + "}")) return "invalid-tag";
        if (!NAME_PATTERN.matcher(name).matches()) return "invalid-name";
        if (clans.containsKey(tag.toLowerCase())) return "tag-taken";

        Clan clan = new Clan(tag.toUpperCase(), name, p.getUniqueId(), p.getName(), System.currentTimeMillis());
        clans.put(tag.toLowerCase(), clan);
        byPlayer.put(p.getUniqueId(), clan);
        save();
        return null;
    }

    public String addMember(Clan clan, Player p) {
        if (byPlayer.containsKey(p.getUniqueId())) return "already-in-clan";
        if (clan.size() >= maxMembers()) return "clan-full";
        clan.addMember(p.getUniqueId(), p.getName(), ClanRole.MEMBER);
        byPlayer.put(p.getUniqueId(), clan);
        invites.remove(p.getUniqueId());
        save();
        return null;
    }

    public void removeMember(Clan clan, UUID id) {
        clan.removeMember(id);
        byPlayer.remove(id);
        save();
    }

    public void disband(Clan clan) {
        for (UUID id : new ArrayList<>(clan.members())) byPlayer.remove(id);
        clans.remove(clan.tag().toLowerCase());
        save();
    }

    public void invite(Clan clan, UUID target) {
        long ttl = plugin.getConfig().getLong("clans.invite-expire-seconds", 60) * 1000L;
        invites.computeIfAbsent(target, k -> new HashMap<>()).put(clan.tag().toLowerCase(), System.currentTimeMillis() + ttl);
    }

    public boolean hasInvite(Clan clan, UUID target) {
        Map<String, Long> m = invites.get(target);
        if (m == null) return false;
        Long exp = m.get(clan.tag().toLowerCase());
        return exp != null && exp > System.currentTimeMillis();
    }

    /** Ranking klanu = średni ranking jego członków. */
    public int clanRanking(Clan clan) {
        if (clan.size() == 0) return 0;
        long sum = 0;
        for (UUID id : clan.members()) sum += ranking.points(id);
        return (int) (sum / clan.size());
    }

    public List<Clan> top(int n) {
        List<Clan> list = new ArrayList<>(clans.values());
        list.sort((a, b) -> Integer.compare(clanRanking(b), clanRanking(a)));
        return list.size() > n ? list.subList(0, n) : list;
    }

    public List<Clan> recruiting() {
        List<Clan> list = new ArrayList<>();
        for (Clan c : clans.values()) if (c.recruiting()) list.add(c);
        list.sort((a, b) -> Integer.compare(clanRanking(b), clanRanking(a)));
        return list;
    }

    public void broadcast(Clan clan, String key, String... repl) {
        for (UUID id : clan.members()) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) plugin.msg(p, key, repl);
        }
    }

    public void load() {
        clans.clear();
        byPlayer.clear();
        if (!file.exists()) return;
        YamlConfiguration yml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection sec = yml.getConfigurationSection("clans");
        if (sec == null) return;
        for (String tag : sec.getKeys(false)) {
            ConfigurationSection s = sec.getConfigurationSection(tag);
            if (s == null) continue;
            try {
                UUID leader = UUID.fromString(s.getString("leader", ""));
                ConfigurationSection ms = s.getConfigurationSection("members");
                String leaderName = ms != null ? ms.getString(leader + ".name", "?") : "?";
                Clan clan = new Clan(tag.toUpperCase(), s.getString("name", tag), leader, leaderName, s.getLong("created"));
                clan.setPvp(s.getBoolean("pvp"));
                clan.setRecruiting(s.getBoolean("recruiting"));
                for (String perm : s.getStringList("deputy-perms")) {
                    try {
                        clan.deputyPerms().add(ClanPerm.valueOf(perm));
                    } catch (IllegalArgumentException ignored) {
                    }
                }
                if (ms != null) {
                    for (String key : ms.getKeys(false)) {
                        UUID id = UUID.fromString(key);
                        if (id.equals(leader)) continue;
                        ClanRole role;
                        try {
                            role = ClanRole.valueOf(ms.getString(key + ".role", "MEMBER"));
                        } catch (IllegalArgumentException ex) {
                            role = ClanRole.MEMBER;
                        }
                        if (role == ClanRole.LEADER) role = ClanRole.MEMBER;
                        clan.addMember(id, ms.getString(key + ".name", "?"), role);
                    }
                }
                clans.put(tag.toLowerCase(), clan);
                for (UUID id : clan.members()) byPlayer.put(id, clan);
            } catch (IllegalArgumentException ex) {
                plugin.getLogger().warning("Pominięto uszkodzony klan: " + tag);
            }
        }
    }

    public void save() {
        YamlConfiguration yml = new YamlConfiguration();
        for (Clan c : clans.values()) {
            String p = "clans." + c.tag();
            yml.set(p + ".name", c.name());
            yml.set(p + ".leader", c.leader().toString());
            yml.set(p + ".created", c.created());
            yml.set(p + ".pvp", c.pvp());
            yml.set(p + ".recruiting", c.recruiting());
            List<String> perms = new ArrayList<>();
            for (ClanPerm perm : c.deputyPerms()) perms.add(perm.name());
            yml.set(p + ".deputy-perms", perms);
            for (UUID id : c.members()) {
                yml.set(p + ".members." + id + ".name", c.nameOf(id));
                yml.set(p + ".members." + id + ".role", c.role(id).name());
            }
        }
        try {
            plugin.getDataFolder().mkdirs();
            yml.save(file);
        } catch (IOException ex) {
            plugin.getLogger().severe("Nie udało się zapisać clans.yml: " + ex.getMessage());
        }
    }
}
