package de.naturkatastrophen.katastrophe;

public enum Typ {
    TORNADO("tornado", "Tornado", "Ein Tornado zieht auf!"),
    TSUNAMI("tsunami", "Tsunami", "Ein Tsunami rollt auf die Küste zu!"),
    ERDBEBEN("erdbeben", "Erdbeben", "Die Erde bebt!"),
    VULKAN("vulkan", "Vulkan", "Ein Vulkan bricht aus!");

    public final String befehl;
    public final String anzeigename;
    public final String warnung;

    Typ(String befehl, String anzeigename, String warnung) {
        this.befehl = befehl;
        this.anzeigename = anzeigename;
        this.warnung = warnung;
    }
}
