package pl.molw.klany.command;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import net.kyori.adventure.text.event.ClickEvent;
import pl.molw.klany.MolwKlany;
import pl.molw.klany.clan.Clan;
import pl.molw.klany.clan.ClanManager;
import pl.molw.klany.clan.ClanPerm;
import pl.molw.klany.clan.ClanRole;
import pl.molw.klany.gui.PanelGui;
import pl.molw.klany.gui.RecruitGui;

public class KlanCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBS = List.of("stworz", "info", "zapros", "dolacz", "opusc",
            "wyrzuc", "lider", "zastepca", "pvp", "panel", "rekrutacja", "usun", "top", "pomoc", "reload");

    private final MolwKlany plugin;
    private final ClanManager cm;

    public KlanCommand(MolwKlany plugin) {
        this.plugin = plugin;
        this.cm = plugin.clans();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] a) {
        if (a.length == 0) {
            help(sender);
            return true;
        }
        String sub = a[0].toLowerCase();

        if (sub.equals("reload")) {
            if (!sender.hasPermission("molwklany.admin")) {
                plugin.msg(sender, "no-permission");
                return true;
            }
            plugin.reloadConfig();
            plugin.msg(sender, "reloaded");
            return true;
        }
        if (sub.equals("pomoc") || sub.equals("help")) {
            help(sender);
            return true;
        }
        if (!(sender instanceof Player p)) {
            plugin.msg(sender, "only-player");
            return true;
        }

        switch (sub) {
            case "stworz", "create" -> create(p, a);
            case "info" -> info(p, a);
            case "zapros", "invite" -> invite(p, a);
            case "dolacz", "join" -> join(p, a);
            case "opusc", "leave" -> leave(p);
            case "wyrzuc", "kick" -> kick(p, a);
            case "lider", "leader" -> leader(p, a);
            case "zastepca", "deputy" -> deputy(p, a);
            case "pvp" -> pvp(p);
            case "panel" -> panel(p);
            case "rekrutacja", "rekrutuj" -> recruitment(p, a);
            case "usun", "disband" -> disband(p, a);
            case "top" -> top(p);
            default -> help(p);
        }
        return true;
    }

    private void help(CommandSender s) {
        plugin.lines(s, "help");
        if (s.hasPermission("molwklany.admin")) plugin.lines(s, "help-admin");
    }

    private void create(Player p, String[] a) {
        if (a.length < 3) {
            plugin.msg(p, "usage-create");
            return;
        }
        String name = String.join(" ", Arrays.copyOfRange(a, 2, a.length));
        String err = cm.create(p, a[1], name);
        if (err != null) {
            plugin.msg(p, err);
            return;
        }
        Bukkit.broadcast(plugin.color(plugin.raw("clan-created-broadcast",
                "{tag}", a[1].toUpperCase(), "{name}", name, "{player}", p.getName())));
        plugin.msg(p, "clan-created", "{tag}", a[1].toUpperCase(), "{name}", name);
    }

    private void info(Player p, String[] a) {
        Clan c = a.length > 1 ? cm.getByTag(a[1]) : cm.getByPlayer(p.getUniqueId());
        if (c == null) {
            plugin.msg(p, a.length > 1 ? "clan-not-found" : "not-in-clan");
            return;
        }
        plugin.lines(p, "info",
                "{tag}", c.tag(),
                "{name}", c.name(),
                "{leader}", c.nameOf(c.leader()),
                "{deputies}", namesWithRole(c, ClanRole.DEPUTY),
                "{members}", namesWithRole(c, ClanRole.MEMBER),
                "{count}", String.valueOf(c.size()),
                "{max}", String.valueOf(cm.maxMembers()),
                "{ranking}", String.valueOf(cm.clanRanking(c)),
                "{pvp}", c.pvp() ? "&aWŁĄCZONE" : "&cWYŁĄCZONE",
                "{recruiting}", c.recruiting() ? "&aTAK" : "&cNIE");
    }

    private String namesWithRole(Clan c, ClanRole role) {
        List<String> out = new ArrayList<>();
        for (UUID id : c.members()) {
            if (c.role(id) != role) continue;
            out.add((Bukkit.getPlayer(id) != null ? "&a" : "&7") + c.nameOf(id));
        }
        return out.isEmpty() ? "&8brak" : String.join("&8, ", out);
    }

    private void invite(Player p, String[] a) {
        Clan c = cm.getByPlayer(p.getUniqueId());
        if (c == null) { plugin.msg(p, "not-in-clan"); return; }
        if (!c.can(p.getUniqueId(), ClanPerm.INVITE)) { plugin.msg(p, "no-permission-clan"); return; }
        if (a.length < 2) { plugin.msg(p, "usage-invite"); return; }
        Player t = Bukkit.getPlayerExact(a[1]);
        if (t == null) { plugin.msg(p, "player-offline"); return; }
        if (cm.getByPlayer(t.getUniqueId()) != null) { plugin.msg(p, "target-in-clan"); return; }
        if (c.size() >= cm.maxMembers()) { plugin.msg(p, "clan-full"); return; }

        cm.invite(c, t.getUniqueId());
        plugin.msg(p, "invite-sent", "{player}", t.getName());
        t.sendMessage(plugin.color(plugin.raw("invite-received",
                "{tag}", c.tag(), "{name}", c.name(), "{player}", p.getName()))
                .clickEvent(ClickEvent.runCommand("/klan dolacz " + c.tag())));
    }

    private void join(Player p, String[] a) {
        if (cm.getByPlayer(p.getUniqueId()) != null) { plugin.msg(p, "already-in-clan"); return; }
        if (a.length < 2) { plugin.msg(p, "usage-join"); return; }
        Clan c = cm.getByTag(a[1]);
        if (c == null) { plugin.msg(p, "clan-not-found"); return; }
        if (!cm.hasInvite(c, p.getUniqueId()) && !c.recruiting()) { plugin.msg(p, "no-invite"); return; }
        String err = cm.addMember(c, p);
        if (err != null) { plugin.msg(p, err); return; }
        plugin.msg(p, "joined", "{tag}", c.tag(), "{name}", c.name());
        cm.broadcast(c, "member-joined", "{player}", p.getName());
    }

    private void leave(Player p) {
        Clan c = cm.getByPlayer(p.getUniqueId());
        if (c == null) { plugin.msg(p, "not-in-clan"); return; }
        if (c.leader().equals(p.getUniqueId())) { plugin.msg(p, "leader-cannot-leave"); return; }
        cm.removeMember(c, p.getUniqueId());
        plugin.msg(p, "left", "{tag}", c.tag());
        cm.broadcast(c, "member-left", "{player}", p.getName());
    }

    private void kick(Player p, String[] a) {
        Clan c = cm.getByPlayer(p.getUniqueId());
        if (c == null) { plugin.msg(p, "not-in-clan"); return; }
        if (!c.can(p.getUniqueId(), ClanPerm.KICK)) { plugin.msg(p, "no-permission-clan"); return; }
        if (a.length < 2) { plugin.msg(p, "usage-kick"); return; }
        UUID t = c.findByName(a[1]);
        if (t == null) { plugin.msg(p, "member-not-found"); return; }
        if (t.equals(p.getUniqueId())) { plugin.msg(p, "cant-target-self"); return; }
        if (c.role(t) == ClanRole.LEADER) { plugin.msg(p, "cant-kick-leader"); return; }
        if (c.role(t) == ClanRole.DEPUTY && !c.leader().equals(p.getUniqueId())) {
            plugin.msg(p, "cant-kick-deputy");
            return;
        }
        String targetName = c.nameOf(t);
        cm.removeMember(c, t);
        cm.broadcast(c, "member-kicked", "{player}", targetName, "{by}", p.getName());
        Player tp = Bukkit.getPlayer(t);
        if (tp != null) plugin.msg(tp, "you-kicked", "{tag}", c.tag());
    }

    private void leader(Player p, String[] a) {
        Clan c = cm.getByPlayer(p.getUniqueId());
        if (c == null) { plugin.msg(p, "not-in-clan"); return; }
        if (!c.leader().equals(p.getUniqueId())) { plugin.msg(p, "leader-only"); return; }
        if (a.length < 2) { plugin.msg(p, "usage-leader"); return; }
        UUID t = c.findByName(a[1]);
        if (t == null) { plugin.msg(p, "member-not-found"); return; }
        if (t.equals(p.getUniqueId())) { plugin.msg(p, "cant-target-self"); return; }
        c.setLeader(t);
        cm.save();
        cm.broadcast(c, "leader-changed", "{player}", c.nameOf(t));
    }

    private void deputy(Player p, String[] a) {
        Clan c = cm.getByPlayer(p.getUniqueId());
        if (c == null) { plugin.msg(p, "not-in-clan"); return; }
        if (!c.leader().equals(p.getUniqueId())) { plugin.msg(p, "leader-only"); return; }
        if (a.length < 2) { plugin.msg(p, "usage-deputy"); return; }
        UUID t = c.findByName(a[1]);
        if (t == null) { plugin.msg(p, "member-not-found"); return; }
        if (t.equals(p.getUniqueId())) { plugin.msg(p, "cant-target-self"); return; }
        if (c.role(t) == ClanRole.DEPUTY) {
            c.setRole(t, ClanRole.MEMBER);
            cm.broadcast(c, "deputy-removed", "{player}", c.nameOf(t));
        } else {
            c.setRole(t, ClanRole.DEPUTY);
            cm.broadcast(c, "deputy-added", "{player}", c.nameOf(t));
        }
        cm.save();
    }

    private void pvp(Player p) {
        Clan c = cm.getByPlayer(p.getUniqueId());
        if (c == null) { plugin.msg(p, "not-in-clan"); return; }
        if (!c.can(p.getUniqueId(), ClanPerm.PVP)) { plugin.msg(p, "no-permission-clan"); return; }
        c.setPvp(!c.pvp());
        cm.save();
        cm.broadcast(c, c.pvp() ? "pvp-on" : "pvp-off", "{player}", p.getName());
    }

    private void panel(Player p) {
        Clan c = cm.getByPlayer(p.getUniqueId());
        if (c == null) { plugin.msg(p, "not-in-clan"); return; }
        if (!c.leader().equals(p.getUniqueId())) { plugin.msg(p, "leader-only"); return; }
        new PanelGui(plugin, c).open(p);
    }

    private void recruitment(Player p, String[] a) {
        if (a.length > 1 && a[1].equalsIgnoreCase("rekrutuj")) {
            Clan c = cm.getByPlayer(p.getUniqueId());
            if (c == null) { plugin.msg(p, "not-in-clan"); return; }
            if (!c.can(p.getUniqueId(), ClanPerm.RECRUIT)) { plugin.msg(p, "no-permission-clan"); return; }
            c.setRecruiting(!c.recruiting());
            cm.save();
            cm.broadcast(c, c.recruiting() ? "recruit-on" : "recruit-off", "{player}", p.getName());
            return;
        }
        new RecruitGui(plugin).open(p);
    }

    private void disband(Player p, String[] a) {
        Clan c = cm.getByPlayer(p.getUniqueId());
        if (c == null) { plugin.msg(p, "not-in-clan"); return; }
        if (!c.leader().equals(p.getUniqueId())) { plugin.msg(p, "leader-only"); return; }
        if (a.length < 2 || !a[1].equalsIgnoreCase("potwierdz")) {
            plugin.msg(p, "disband-confirm");
            return;
        }
        cm.broadcast(c, "clan-disbanded-members", "{tag}", c.tag());
        cm.disband(c);
        Bukkit.broadcast(plugin.color(plugin.raw("clan-disbanded", "{tag}", c.tag(), "{name}", c.name())));
    }

    private void top(Player p) {
        List<Clan> top = cm.top(10);
        if (top.isEmpty()) { plugin.msg(p, "top-empty"); return; }
        plugin.msg(p, "top-header");
        int i = 1;
        for (Clan c : top) {
            plugin.msg(p, "top-line", "{pos}", String.valueOf(i++), "{tag}", c.tag(), "{name}", c.name(),
                    "{ranking}", String.valueOf(cm.clanRanking(c)), "{count}", String.valueOf(c.size()));
        }
    }

    // ---------- tab complete ----------

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] a) {
        if (a.length == 1) {
            return SUBS.stream()
                    .filter(x -> !x.equals("reload") || s.hasPermission("molwklany.admin"))
                    .filter(x -> x.startsWith(a[0].toLowerCase()))
                    .collect(Collectors.toList());
        }
        if (a.length == 2) {
            String prefix = a[1].toLowerCase();
            List<String> out = new ArrayList<>();
            switch (a[0].toLowerCase()) {
                case "zapros" -> {
                    for (Player o : Bukkit.getOnlinePlayers()) {
                        if (cm.getByPlayer(o.getUniqueId()) == null) out.add(o.getName());
                    }
                }
                case "wyrzuc", "lider", "zastepca" -> {
                    if (s instanceof Player p) {
                        Clan c = cm.getByPlayer(p.getUniqueId());
                        if (c != null) for (UUID id : c.members()) out.add(c.nameOf(id));
                    }
                }
                case "dolacz", "info" -> {
                    for (Clan c : cm.all()) out.add(c.tag());
                }
                case "rekrutacja" -> out.add("rekrutuj");
                case "usun" -> out.add("potwierdz");
                default -> { }
            }
            return out.stream().filter(x -> x.toLowerCase().startsWith(prefix)).collect(Collectors.toList());
        }
        return List.of();
    }
}
