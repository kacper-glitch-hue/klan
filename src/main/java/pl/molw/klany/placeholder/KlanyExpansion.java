package pl.molw.klany.placeholder;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import pl.molw.klany.MolwKlany;
import pl.molw.klany.clan.Clan;
import pl.molw.klany.ranking.RankingManager;
import pl.molw.klany.ranking.RankingManager.Stats;

public class KlanyExpansion extends PlaceholderExpansion {

    private final MolwKlany plugin;

    public KlanyExpansion(MolwKlany plugin) {
        this.plugin = plugin;
    }

    @Override public @NotNull String getIdentifier() { return "molwklany"; }
    @Override public @NotNull String getAuthor() { return "MOLW"; }
    @Override public @NotNull String getVersion() { return plugin.getDescription().getVersion(); }
    @Override public boolean persist() { return true; }

    @Override
    public String onRequest(OfflinePlayer player, @NotNull String params) {
        RankingManager rm = plugin.ranking();
        String p = params.toLowerCase(Locale.ROOT);

        // %molwklany_top_1_name% / %molwklany_top_1_points%
        if (p.startsWith("top_")) {
            String[] s = p.split("_");
            if (s.length != 3) return null;
            int pos;
            try {
                pos = Integer.parseInt(s[1]);
            } catch (NumberFormatException ex) {
                return null;
            }
            if (pos < 1) return null;
            List<Map.Entry<UUID, Stats>> top = rm.top(pos);
            boolean exists = top.size() >= pos;
            Stats st = exists ? top.get(pos - 1).getValue() : null;
            return switch (s[2]) {
                case "name" -> st == null || st.name == null ? "-" : st.name;
                case "points" -> st == null ? "0" : String.valueOf(st.points);
                default -> null;
            };
        }

        if (player == null) return "";
        UUID id = player.getUniqueId();
        Clan c = plugin.clans().getByPlayer(id);
        String none = plugin.getConfig().getString("placeholders.no-clan", "-");

        return switch (p) {
            case "ranking", "points" -> String.valueOf(rm.points(id));
            case "position" -> String.valueOf(rm.position(id));
            case "kills" -> String.valueOf(rm.kills(id));
            case "deaths" -> String.valueOf(rm.deaths(id));
            case "kdr" -> {
                int k = rm.kills(id);
                int d = rm.deaths(id);
                yield String.format(Locale.US, "%.2f", d == 0 ? (double) k : (double) k / d);
            }
            case "tag" -> c == null ? none : c.tag();
            case "name" -> c == null ? none : c.name();
            case "role" -> c == null ? none : c.role(id).display();
            case "members" -> c == null ? "0" : String.valueOf(c.size());
            case "max_members" -> String.valueOf(plugin.clans().maxMembers());
            case "clan_ranking" -> c == null ? "0" : String.valueOf(plugin.clans().clanRanking(c));
            case "clan_leader" -> c == null ? none : c.nameOf(c.leader());
            default -> null;
        };
    }
}
