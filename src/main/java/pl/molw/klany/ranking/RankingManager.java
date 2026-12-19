package pl.molw.klany.ranking;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import pl.molw.klany.MolwKlany;

public class RankingManager {

    public static class Stats {
        public String name;
        public int points;
        public int kills;
        public int deaths;
    }

    public record KillResult(int gain, int loss, int killerPoints, int victimPoints) {}

    private final MolwKlany plugin;
    private final File file;
    private final Map<UUID, Stats> stats = new HashMap<>();
    private final Map<String, Long> lastKill = new HashMap<>();

    public RankingManager(MolwKlany plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "ranking.yml");
    }

    private int startPoints() {
        return plugin.getConfig().getInt("ranking.start-points", 1000);
    }

    public Stats stats(UUID id) {
        return stats.computeIfAbsent(id, k -> {
            Stats s = new Stats();
            s.points = startPoints();
            return s;
        });
    }

    public void touch(Player p) {
        stats(p.getUniqueId()).name = p.getName();
    }

    public int points(UUID id) {
        Stats s = stats.get(id);
        return s == null ? startPoints() : s.points;
    }

    public int kills(UUID id) {
        Stats s = stats.get(id);
        return s == null ? 0 : s.kills;
    }

    public int deaths(UUID id) {
        Stats s = stats.get(id);
        return s == null ? 0 : s.deaths;
    }

    public UUID findByName(String name) {
        for (Map.Entry<UUID, Stats> e : stats.entrySet()) {
            if (e.getValue().name != null && e.getValue().name.equalsIgnoreCase(name)) return e.getKey();
        }
        return null;
    }

    public List<Map.Entry<UUID, Stats>> top(int n) {
        List<Map.Entry<UUID, Stats>> list = new ArrayList<>(stats.entrySet());
        list.sort((a, b) -> Integer.compare(b.getValue().points, a.getValue().points));
        return list.size() > n ? list.subList(0, n) : list;
    }

    public int position(UUID id) {
        int mine = points(id);
        int better = 0;
        for (Stats s : stats.values()) {
            if (s.points > mine) better++;
        }
        return better + 1;
    }

    /**
     * Punkty zależą od rankingu przeciwnika: base * (ranking ofiary / ranking zabójcy).
     * Zabicie silniejszego daje więcej, słabszego mniej. Wynik ograniczony do [min, max].
     */
    public KillResult processKill(Player killer, Player victim) {
        Stats k = stats(killer.getUniqueId());
        Stats v = stats(victim.getUniqueId());
        k.name = killer.getName();
        v.name = victim.getName();
        k.kills++;
        v.deaths++;

        int gain = 0;
        int loss = 0;
        String key = killer.getUniqueId() + ":" + victim.getUniqueId();
        long now = System.currentTimeMillis();
        long cooldown = plugin.getConfig().getLong("ranking.anti-farm-seconds", 300) * 1000L;
        Long last = lastKill.get(key);

        if (last == null || now - last >= cooldown) {
            double base = plugin.getConfig().getDouble("ranking.base-points", 10);
            int min = plugin.getConfig().getInt("ranking.min-points", 1);
            int max = Math.max(min, plugin.getConfig().getInt("ranking.max-points", 30));
            double lossRatio = plugin.getConfig().getDouble("ranking.loss-ratio", 1.0);

            double ratio = (double) Math.max(1, v.points) / Math.max(1, k.points);
            gain = (int) Math.round(base * ratio);
            gain = Math.max(min, Math.min(max, gain));
            loss = (int) Math.round(gain * lossRatio);
            loss = Math.min(loss, v.points);
            lastKill.put(key, now);
        }

        k.points += gain;
        v.points -= loss;
        return new KillResult(gain, loss, k.points, v.points);
    }

    public void load() {
        stats.clear();
        if (!file.exists()) return;
        YamlConfiguration yml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection sec = yml.getConfigurationSection("players");
        if (sec == null) return;
        for (String key : sec.getKeys(false)) {
            try {
                UUID id = UUID.fromString(key);
                ConfigurationSection s = sec.getConfigurationSection(key);
                if (s == null) continue;
                Stats st = new Stats();
                st.name = s.getString("name");
                st.points = s.getInt("points", startPoints());
                st.kills = s.getInt("kills");
                st.deaths = s.getInt("deaths");
                stats.put(id, st);
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    public void save() {
        YamlConfiguration yml = new YamlConfiguration();
        for (Map.Entry<UUID, Stats> e : stats.entrySet()) {
            String p = "players." + e.getKey();
            yml.set(p + ".name", e.getValue().name);
            yml.set(p + ".points", e.getValue().points);
            yml.set(p + ".kills", e.getValue().kills);
            yml.set(p + ".deaths", e.getValue().deaths);
        }
        try {
            plugin.getDataFolder().mkdirs();
            yml.save(file);
        } catch (IOException ex) {
            plugin.getLogger().severe("Nie udało się zapisać ranking.yml: " + ex.getMessage());
        }
    }
}
