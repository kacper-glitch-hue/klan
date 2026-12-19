package pl.molw.klany.command;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import pl.molw.klany.MolwKlany;
import pl.molw.klany.ranking.RankingManager;
import pl.molw.klany.ranking.RankingManager.Stats;

public class RankingCommand implements CommandExecutor, TabCompleter {

    private final MolwKlany plugin;

    public RankingCommand(MolwKlany plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        RankingManager rm = plugin.ranking();

        if (a.length > 0 && a[0].equalsIgnoreCase("top")) {
            plugin.msg(s, "ranking-top-header");
            int i = 1;
            for (Map.Entry<UUID, Stats> e : rm.top(10)) {
                plugin.msg(s, "ranking-top-line", "{pos}", String.valueOf(i++),
                        "{name}", e.getValue().name == null ? "?" : e.getValue().name,
                        "{points}", String.valueOf(e.getValue().points));
            }
            return true;
        }

        UUID id;
        String name;
        boolean self = a.length == 0;
        if (self) {
            if (!(s instanceof Player p)) {
                plugin.msg(s, "only-player");
                return true;
            }
            id = p.getUniqueId();
            name = p.getName();
        } else {
            id = rm.findByName(a[0]);
            if (id == null) {
                plugin.msg(s, "player-not-found");
                return true;
            }
            name = rm.stats(id).name;
        }
        plugin.msg(s, self ? "ranking-self" : "ranking-other",
                "{player}", name,
                "{points}", String.valueOf(rm.points(id)),
                "{pos}", String.valueOf(rm.position(id)),
                "{kills}", String.valueOf(rm.kills(id)),
                "{deaths}", String.valueOf(rm.deaths(id)));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] a) {
        if (a.length != 1) return List.of();
        List<String> out = new ArrayList<>();
        out.add("top");
        for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName());
        return out.stream().filter(x -> x.toLowerCase().startsWith(a[0].toLowerCase())).collect(Collectors.toList());
    }
}
