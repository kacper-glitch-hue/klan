package pl.molw.klany.clan;

import org.bukkit.Material;

/** Uprawnienia, które lider może nadać wszystkim zastępcom (/klan panel). */
public enum ClanPerm {
    KICK("Wyrzucanie graczy", Material.IRON_DOOR),
    INVITE("Zapraszanie graczy", Material.WRITABLE_BOOK),
    RECRUIT("Włączanie rekrutacji", Material.PLAYER_HEAD),
    PVP("Przełączanie PvP w klanie", Material.DIAMOND_SWORD);

    private final String label;
    private final Material icon;

    ClanPerm(String label, Material icon) {
        this.label = label;
        this.icon = icon;
    }

    public String label() {
        return label;
    }

    public Material icon() {
        return icon;
    }
}
