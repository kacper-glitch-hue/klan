package pl.molw.klany.gui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import net.kyori.adventure.text.Component;
import pl.molw.klany.MolwKlany;
import pl.molw.klany.clan.Clan;

/** GUI rekrutacji: niebiesko-biała ramka ze szkła, w środku główki klanów (28 na stronę). */
public class RecruitGui implements InventoryHolder {

    public static final int CLOSE = 45;
    public static final int PREV = 48;
    public static final int INFO = 49;
    public static final int NEXT = 50;
    private static final int PER_PAGE = 28;

    private final MolwKlany plugin;
    private final Map<Integer, String> slotTags = new HashMap<>();
    private Inventory inv;
    private int page = 0;

    public RecruitGui(MolwKlany plugin) {
        this.plugin = plugin;
    }

    @Override
    public Inventory getInventory() {
        return inv;
    }

    public void open(Player p) {
        inv = Bukkit.createInventory(this, 54, plugin.color("&9&lREKRUTACJA &8» &fKlany"));
        render();
        p.openInventory(inv);
    }

    private void render() {
        inv.clear();
        slotTags.clear();

        for (int slot = 0; slot < 54; slot++) {
            int row = slot / 9;
            int col = slot % 9;
            if (row == 0 || row == 5 || col == 0 || col == 8) {
                inv.setItem(slot, pane((row + col) % 2 == 0 ? Material.BLUE_STAINED_GLASS_PANE : Material.WHITE_STAINED_GLASS_PANE));
            }
        }

        List<Clan> list = plugin.clans().recruiting();
        int pages = Math.max(1, (int) Math.ceil(list.size() / (double) PER_PAGE));
        page = Math.max(0, Math.min(page, pages - 1));

        List<Integer> inner = new ArrayList<>();
        for (int r = 1; r <= 4; r++) for (int c = 1; c <= 7; c++) inner.add(r * 9 + c);

        for (int i = 0; i < PER_PAGE; i++) {
            int idx = page * PER_PAGE + i;
            if (idx >= list.size()) break;
            Clan c = list.get(idx);
            int slot = inner.get(i);
            inv.setItem(slot, head(c));
            slotTags.put(slot, c.tag());
        }

        if (list.isEmpty()) {
            inv.setItem(22, item(Material.PAPER, "&cBrak klanów prowadzących rekrutację", "&7Lider może ją włączyć:", "&f/klan rekrutacja rekrutuj"));
        }

        inv.setItem(CLOSE, item(Material.BARRIER, "&cZamknij"));
        inv.setItem(INFO, item(Material.BOOK, "&9Strona &f" + (page + 1) + "&7/&f" + pages, "&7Klany z rekrutacją: &f" + list.size()));
        if (page > 0) inv.setItem(PREV, item(Material.ARROW, "&e« Poprzednia strona"));
        if (page < pages - 1) inv.setItem(NEXT, item(Material.ARROW, "&eNastępna strona »"));
    }

    private ItemStack head(Clan c) {
        ItemStack it = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta m = (SkullMeta) it.getItemMeta();
        m.setOwningPlayer(Bukkit.getOfflinePlayer(c.leader()));
        m.displayName(plugin.name("&9&l[" + c.tag() + "] &f" + c.name()));
        List<Component> lore = new ArrayList<>();
        lore.add(plugin.name("&7Lider: &f" + c.nameOf(c.leader())));
        lore.add(plugin.name("&7Członkowie: &f" + c.size() + "&7/&f" + plugin.clans().maxMembers()));
        lore.add(plugin.name("&7Ranking klanu: &e" + plugin.clans().clanRanking(c)));
        lore.add(plugin.name("&7PvP w klanie: " + (c.pvp() ? "&aTak" : "&cNie")));
        lore.add(Component.empty());
        lore.add(plugin.name("&aKliknij, aby dołączyć!"));
        m.lore(lore);
        it.setItemMeta(m);
        return it;
    }

    static ItemStack pane(Material mat) {
        ItemStack it = new ItemStack(mat);
        ItemMeta m = it.getItemMeta();
        m.displayName(Component.text(" "));
        it.setItemMeta(m);
        return it;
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
        switch (slot) {
            case CLOSE -> p.closeInventory();
            case PREV -> { page--; render(); }
            case NEXT -> { page++; render(); }
            default -> {
                String tag = slotTags.get(slot);
                if (tag == null) return;
                Clan c = plugin.clans().getByTag(tag);
                if (c == null || !c.recruiting()) {
                    plugin.msg(p, "recruit-closed");
                    render();
                    return;
                }
                String err = plugin.clans().addMember(c, p);
                if (err != null) {
                    plugin.msg(p, err);
                    return;
                }
                p.closeInventory();
                plugin.msg(p, "joined", "{tag}", c.tag(), "{name}", c.name());
                plugin.clans().broadcast(c, "member-joined", "{player}", p.getName());
            }
        }
    }
}
