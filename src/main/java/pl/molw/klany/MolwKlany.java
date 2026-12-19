package pl.molw.klany;

import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import pl.molw.klany.clan.ClanManager;
import pl.molw.klany.command.KlanCommand;
import pl.molw.klany.command.RankingCommand;
import pl.molw.klany.gui.GuiListener;
import pl.molw.klany.listener.KillTitle;
import pl.molw.klany.listener.PlayerListener;
import pl.molw.klany.placeholder.KlanyExpansion;
import pl.molw.klany.ranking.RankingManager;

public class MolwKlany extends JavaPlugin {

    // & + hex w formacie &#rrggbb (tak jak w gradiencie z config.yml)
    private static final LegacyComponentSerializer LEGACY =
            LegacyComponentSerializer.builder().character('&').hexColors().build();

    private RankingManager ranking;
    private ClanManager clans;
    private KillTitle killTitle;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        ranking = new RankingManager(this);
        clans = new ClanManager(this, ranking);
        ranking.load();
        clans.load();
        killTitle = new KillTitle(this);

        KlanCommand klan = new KlanCommand(this);
        getCommand("klan").setExecutor(klan);
        getCommand("klan").setTabCompleter(klan);
        RankingCommand rank = new RankingCommand(this);
        getCommand("ranking").setExecutor(rank);
        getCommand("ranking").setTabCompleter(rank);

        getServer().getPluginManager().registerEvents(new PlayerListener(this), this);
        getServer().getPluginManager().registerEvents(new GuiListener(), this);

        if (getServer().getPluginManager().getPlugin("PlaceholderAPI") != null) {
            new KlanyExpansion(this).register();
            getLogger().info("Zarejestrowano placeholdery PlaceholderAPI (%molwklany_...%).");
        }

        // autozapis co 5 minut
        getServer().getScheduler().runTaskTimer(this, () -> {
            ranking.save();
            clans.save();
        }, 6000L, 6000L);
    }

    @Override
    public void onDisable() {
        if (clans != null) clans.save();
        if (ranking != null) ranking.save();
    }

    public RankingManager ranking() { return ranking; }
    public ClanManager clans() { return clans; }
    public KillTitle killTitle() { return killTitle; }

    // ---------- helpery wiadomości ----------

    public Component color(String s) {
        return LEGACY.deserialize(s);
    }

    /** Komponent bez domyślnej kursywy (nazwy/opisy itemów). */
    public Component name(String s) {
        return color(s).decoration(TextDecoration.ITALIC, false);
    }

    public String prefix() {
        return getConfig().getString("messages.prefix", "&9&lKLANY &8» ");
    }

    private String apply(String m, String... r) {
        m = m.replace("{prefix}", prefix());
        for (int i = 0; i + 1 < r.length; i += 2) m = m.replace(r[i], r[i + 1]);
        return m;
    }

    public String raw(String key, String... r) {
        String m = getConfig().getString("messages." + key);
        if (m == null) m = "&cBrak wiadomości w config.yml: " + key;
        return apply(m, r);
    }

    public void msg(CommandSender to, String key, String... r) {
        to.sendMessage(color(raw(key, r)));
    }

    /** Wysyła listę linii (np. help, info) jedna pod drugą. */
    public void lines(CommandSender to, String key, String... r) {
        for (String l : getConfig().getStringList("messages." + key)) {
            to.sendMessage(color(apply(l, r)));
        }
    }
}
