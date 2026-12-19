package pl.molw.klany.listener;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import pl.molw.klany.MolwKlany;

/** Title "ZABOJSTWO" - po jednej literze co 0,5 s (kolejne litery i kolory w config.yml). */
public class KillTitle {

    private final MolwKlany plugin;
    private final Map<UUID, BukkitTask> tasks = new HashMap<>();

    public KillTitle(MolwKlany plugin) {
        this.plugin = plugin;
    }

    public void show(Player killer, String victim, int gain, int ranking) {
        UUID id = killer.getUniqueId();
        BukkitTask old = tasks.remove(id);
        if (old != null) old.cancel();

        final List<String> letters = plugin.getConfig().getStringList("kill-title.letters");
        if (letters.isEmpty()) return;
        long delay = Math.max(1L, plugin.getConfig().getLong("kill-title.letter-delay-ticks", 10L));

        String subRaw = plugin.getConfig().getString("kill-title.subtitle", "&f{victim} &a+{points} pkt &8| &eRanking: &f{ranking}")
                .replace("{victim}", victim)
                .replace("{points}", String.valueOf(gain))
                .replace("{ranking}", String.valueOf(ranking));
        final Component subtitle = plugin.color(subRaw);
        final int[] shown = {0};

        BukkitTask task = new BukkitRunnable() {
            @Override
            public void run() {
                if (!killer.isOnline()) {
                    cancel();
                    tasks.remove(id);
                    return;
                }
                shown[0]++;
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < shown[0]; i++) sb.append(letters.get(i));
                boolean last = shown[0] >= letters.size();

                killer.showTitle(Title.title(
                        plugin.color(sb.toString()),
                        subtitle,
                        Title.Times.times(Duration.ZERO, Duration.ofMillis(last ? 2500 : 900), Duration.ofMillis(500))));

                if (last) {
                    cancel();
                    tasks.remove(id);
                }
            }
        }.runTaskTimer(plugin, 0L, delay);
        tasks.put(id, task);
    }
}
