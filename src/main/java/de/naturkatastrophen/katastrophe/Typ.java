package de.naturkatastrophen.katastrophe;

public enum Typ {
    TORNADO("tornado", "Tornado", "TORNADOWARNUNG", "Sofort in einen Keller oder fliehen!"),
    FEUERWIRBEL("feuerwirbel", "Feuerwirbel", "FEUERWIRBEL", "Abstand halten, Wasser suchen!"),
    HURRIKAN("hurrikan", "Hurrikan", "HURRIKANWARNUNG", "Orkanböen! In stabilen Gebäuden bleiben!"),
    SUPERZELLE("superzelle", "Superzellen-Gewitter", "UNWETTERWARNUNG", "Blitzschlag und Fallböen! Schutz suchen!"),
    HAGELSTURM("hagelsturm", "Hagelsturm", "HAGELWARNUNG", "Große Hagelkörner! Unter ein Dach!"),
    SCHNEESTURM("schneesturm", "Blizzard", "BLIZZARDWARNUNG", "Whiteout und Erfrierungsgefahr! Feuer suchen!"),
    SANDSTURM("sandsturm", "Sandsturm", "SANDSTURMWARNUNG", "Eine riesige Staubwand rollt heran!"),
    WALDBRAND("waldbrand", "Waldbrand", "WALDBRANDWARNUNG", "Das Feuer breitet sich mit dem Wind aus!"),
    TSUNAMI("tsunami", "Tsunami", "TSUNAMIWARNUNG", "Sofort weg von der Küste, auf höheres Gelände!"),
    STURZFLUT("sturzflut", "Sturzflut", "HOCHWASSERWARNUNG", "Der Fluss tritt über die Ufer!"),
    ERDBEBEN("erdbeben", "Erdbeben", "ERDBEBEN", "Weg von Gebäuden und Hängen!"),
    ERDFALL("erdfall", "Erdfall", "ERDFALL", "Der Boden gibt nach!"),
    BERGSTURZ("bergsturz", "Bergsturz", "BERGSTURZ", "Der Hang rutscht ab! Aus dem Weg!"),
    VULKAN("vulkan", "Vulkanausbruch", "VULKANAUSBRUCH", "Aschewolke und Lavabomben! Fliehen!"),
    METEOR("meteor", "Meteoriteneinschlag", "METEORITENALARM", "Einschlag steht unmittelbar bevor!");

    public final String befehl;
    public final String anzeigename;
    public final String warnung;
    public final String rat;

    Typ(String befehl, String anzeigename, String warnung, String rat) {
        this.befehl = befehl;
        this.anzeigename = anzeigename;
        this.warnung = warnung;
        this.rat = rat;
    }
}
