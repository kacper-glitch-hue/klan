package pl.molw.klany.listener;

import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;

import pl.molw.klany.MolwKlany;
import pl.molw.klany.clan.Clan;
import pl.molw.klany.ranking.RankingManager.KillResult;

public class PlayerListener implements Listener {

    private final MolwKlany plugin;

    public PlayerListener(MolwKlany plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        plugin.ranking().touch(p);
        Clan c = plugin.clans().getByPlayer(p.getUniqueId());
        if (c != null) c.updateName(p.getUniqueId(), p.getName());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent e) {
        Player victim = e.getEntity();
        Player killer = victim.getKiller();
        if (killer == null || killer.equals(victim)) return;

        // zabójstwo członka własnego klanu (gdy PvP w klanie włączone) nie daje punktów
        Clan ck = plugin.clans().getByPlayer(killer.getUniqueId());
        Clan cv = plugin.clans().getByPlayer(victim.getUniqueId());
        if (ck != null && ck == cv) return;

        KillResult r = plugin.ranking().processKill(killer, victim);
        plugin.killTitle().show(killer, victim.getName(), r.gain(), r.killerPoints());
        plugin.msg(victim, "you-died-points",
                "{killer}", killer.getName(),
                "{points}", String.valueOf(r.loss()),
                "{ranking}", String.valueOf(r.victimPoints()));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player victim)) return;

        Player attacker = null;
        if (e.getDamager() instanceof Player direct) {
            attacker = direct;
        } else if (e.getDamager() instanceof Projectile proj && proj.getShooter() instanceof Player shooter) {
            attacker = shooter;
        }
        if (attacker == null || attacker.equals(victim)) return;

        Clan ca = plugin.clans().getByPlayer(attacker.getUniqueId());
        Clan cv = plugin.clans().getByPlayer(victim.getUniqueId());
        if (ca == null || ca != cv || ca.pvp()) return;

        e.setCancelled(true);
        attacker.sendActionBar(plugin.color(plugin.raw("friendly-fire")));
    }
}
