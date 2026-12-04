package de.naturkatastrophen.katastrophe;

/** Alle 30 Katastrophen mit Befehl, Namen und Warnung. */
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
    BERGSTURZ("bergsturz", "Bergsturz", "BERGSTURZ", "Der Hang bricht ab! Aus dem Weg!"),
    VULKAN("vulkan", "Vulkanausbruch", "VULKANAUSBRUCH", "Aschewolke und Lavabomben! Fliehen!"),
    METEOR("meteor", "Meteoriteneinschlag", "METEORITENALARM", "Einschlag steht unmittelbar bevor!"),
    RIESENMETEOR("riesenmeteor", "Riesenmeteor", "RIESENMETEOR IM ANFLUG", "Unter die Erde! Die Druckwelle zerstört alles!"),
    SONNENEXPLOSION("sonnenexplosion", "Sonnenexplosion", "DIE SONNE EXPLODIERT", "Tief unter die Erde! Sofort!"),
    ALIENS("aliens", "Alien-Invasion", "ALIEN-INVASION", "Sie kommen vom Himmel! Verteidige dich!"),
    ZOMBIES("zombies", "Zombie-Invasion", "ZOMBIE-INVASION", "Sie bauen, graben und sprengen! Verbarrikadieren!"),
    SCHWARZES_LOCH("schwarzesloch", "Schwarzes Loch", "SCHWARZES LOCH", "Lauf! Die Schwerkraft zieht dich hinein!"),
    SONNENSTURM("sonnensturm", "Sonnensturm", "SONNENSTURM", "Geladene Teilchen! Weg von Metall!"),
    SAEUREREGEN("saeureregen", "Säureregen", "SÄUREREGEN", "Ätzender Regen! Unter ein Dach!"),
    EISSTURM("eissturm", "Eissturm", "EISSTURMWARNUNG", "Eisregen! Äste brechen, Eiszapfen fallen!"),
    HEUSCHRECKEN("heuschrecken", "Heuschreckenplage", "HEUSCHRECKENPLAGE", "Ein Schwarm frisst alles kahl!"),
    HITZEWELLE("hitzewelle", "Hitzewelle", "EXTREME HITZE", "Schatten und Wasser suchen!"),
    SPALTENERUPTION("spalteneruption", "Spalteneruption", "SPALTENERUPTION", "Die Erde reißt auf! Lava!"),
    KUGELBLITZE("kugelblitze", "Kugelblitze", "KUGELBLITZE", "Leuchtende Kugeln! Nicht berühren!"),
    SCHWERKRAFT("schwerkraft", "Schwerkraftanomalie", "SCHWERKRAFTANOMALIE", "Die Schwerkraft kehrt sich um!"),
    TORNADO_AUSBRUCH("tornadoausbruch", "Tornado-Ausbruch", "TORNADO-AUSBRUCH", "Mehrere Tornados! Sofort in den Keller!"),
    DERECHO("derecho", "Derecho", "DERECHO-WARNUNG", "Eine Böenwalze mit Orkanstärke rollt heran!");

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

    public static Typ von(int i) {
        Typ[] alle = values();
        return alle[Math.max(0, Math.min(alle.length - 1, i))];
    }
}
