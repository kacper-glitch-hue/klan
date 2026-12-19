package pl.molw.klany.clan;

public enum ClanRole {
    LEADER("Lider"),
    DEPUTY("Zastępca"),
    MEMBER("Członek");

    private final String display;

    ClanRole(String display) {
        this.display = display;
    }

    public String display() {
        return display;
    }
}
