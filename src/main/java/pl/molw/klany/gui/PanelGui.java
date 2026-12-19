package pl.molw.klany.gui;

import java.util.ArrayList;
import java.util.List;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import net.kyori.adventure.text.Component;
import pl.molw.klany.MolwKlany;
import pl.molw.klany.clan.Clan;
import pl.molw.klany.clan.ClanPerm;

/** /klan panel - lider ustawia, co mogą robić zastępcy. */
public class PanelGui implements InventoryHolder {

    private static final int[] PERM_SLOTS = {10, 12, 14, 16};
    private static final int CLOSE = 31;

    private final MolwKlany plugin;
    private final Clan clan;
    private Inventory inv;

    public PanelGui(MolwKlany plugin, Clan clan) {
        this.plugin = plugin;
        this.clan = clan;
    }

    @Override
    public Inventory getInventory() {
        return inv;
    }

    public void open(Player p) {
        inv = Bukkit.createInventory(this, 36, plugin.color("&9&lPANEL KLANU &8» &f" + clan.tag()));
        render();
        p.openInventory(inv);
    }

    private void render() {
        inv.clear();
        for (int slot = 0; slot < 36; slot++) {
            int row = slot / 9;
            int col = slot % 9;
            if (row == 0 || row == 3 || col == 0 || col == 8) {
                inv.setItem(slot, RecruitGui.pane((row + col) % 2 == 0 ? Material.BLUE_STAINED_GLASS_PANE : Material.WHITE_STAINED_GLASS_PANE));
            }
        }

        inv.setItem(4, item(Material.BOOK, "&9&l[" + clan.tag() + "] &f" + clan.name(),
                "&7Uprawnienia dla &fwszystkich zastępców&7.",
                "&7Lider ma zawsze wszystkie uprawnienia."));

        ClanPerm[] perms = ClanPerm.values();
        for (int i = 0; i < perms.length && i < PERM_SLOTS.length; i++) {
            boolean on = clan.deputyPerms().contains(perms[i]);
            inv.setItem(PERM_SLOTS[i], item(perms[i].icon(), "&e" + perms[i].label(),
                    "&7Zastępcy: " + (on ? "&aMOGĄ" : "&cNIE MOGĄ"), "", "&8Kliknij, aby przełączyć"));
            inv.setItem(PERM_SLOTS[i] + 9, item(on ? Material.LIME_STAINED_GLASS_PANE : Material.RED_STAINED_GLASS_PANE,
                    on ? "&aWŁĄCZONE" : "&cWYŁĄCZONE"));
        }
        inv.setItem(CLOSE, item(Material.BARRIER, "&cZamknij"));
    }

    private ItemStack item(Material mat, String name, String... lore) {
        ItemStack it = new ItemStack(mat);
        ItemMeta m = it.getItemMeta();
        m.displayName(plugin.name(name));
        if (lore.length > 0) {
            List<Component> l = new ArrayList<>();
            for (String s : lore) l.add(plugin.name(s));
            m.lore(l);
        }
        it.setItemMeta(m);
        return it;
    }

    public void click(Player p, int slot) {
        if (slot == CLOSE) {
            p.closeInventory();
            return;
        }
        if (!clan.leader().equals(p.getUniqueId())) return;
        ClanPerm[] perms = ClanPerm.values();
        for (int i = 0; i < perms.length && i < PERM_SLOTS.length; i++) {
            if (slot == PERM_SLOTS[i] || slot == PERM_SLOTS[i] + 9) {
                if (!clan.deputyPerms().remove(perms[i])) clan.deputyPerms().add(perms[i]);
                plugin.clans().save();
                render();
                return;
            }
        }
    }
}
