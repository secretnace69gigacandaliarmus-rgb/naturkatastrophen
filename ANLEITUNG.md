# Naturkatastrophen-Mod (Fabric, Minecraft 1.20.1)

Tornados, Tsunamis, Erdbeben und Vulkane. Die Mod läuft komplett auf dem Server:
Auf einem Server müssen Mitspieler sie **nicht** installieren.

## 1. Mod bauen (einmalig)

Du brauchst **Java 17** (oder neuer), z. B. von https://adoptium.net (Temurin 17 oder 21).

1. ZIP entpacken.
2. Im entpackten Ordner ein Terminal öffnen
   (Windows: im Explorer in die Adresszeile `cmd` tippen und Enter drücken).
3. Bauen:
   - Windows: `gradlew build`
   - Mac/Linux: `./gradlew build`
4. Der erste Durchlauf dauert einige Minuten, weil Minecraft und Fabric heruntergeladen werden.
5. Fertig. Die Mod liegt in `build/libs/naturkatastrophen-1.0.0.jar`
   (nicht die Datei mit `-sources` im Namen).

## 2. Installieren

1. Fabric Loader für 1.20.1 installieren: https://fabricmc.net/use/installer/
2. **Fabric API** für 1.20.1 herunterladen (Modrinth oder CurseForge).
3. Beide `.jar`-Dateien (Fabric API und naturkatastrophen) in den Ordner `.minecraft/mods` legen.
4. Minecraft mit dem Fabric-Profil starten.

## 3. Befehle (Cheats bzw. OP nötig)

| Befehl | Wirkung |
|---|---|
| `/katastrophe tornado` | Tornado ca. 28 Blöcke vor dir, zieht in deine Richtung |
| `/katastrophe tsunami` | Welle rollt vom Meer heran (ohne Meer in der Nähe: von vorne auf dich zu) |
| `/katastrophe erdbeben` | Erdbeben an deiner Position |
| `/katastrophe vulkan` | Vulkan wächst ca. 36 Blöcke vor dir aus dem Boden und bricht aus |
| `/katastrophe stopp` | Alle laufenden Katastrophen sofort beenden |
| `/katastrophe liste` | Zeigt laufende Katastrophen |

## 4. Einstellungen (Spielregeln)

| Regel | Standard | Bedeutung |
|---|---|---|
| `/gamerule katastrophenAktiv true/false` | true | Zufällige Katastrophen an/aus |
| `/gamerule katastrophenIntervall <Minuten>` | 20 | Durchschnittlicher Abstand zwischen zufälligen Katastrophen |
| `/gamerule katastrophenZerstoerung true/false` | true | Dürfen Blöcke zerstört/verändert werden? |

Bei `katastrophenZerstoerung false` gibt es nur Effekte, Wackeln, Wind und Schaden,
die Welt bleibt aber unverändert. Der Vulkan erscheint dann nur als Ausbruch aus dem Boden.

## Was passiert genau?

- **Tornado**: Wolkentrichter, saugt Spieler, Tiere und Gegenstände an, wirbelt sie hoch
  und reißt Gras, Erde, Laub, Glas usw. aus dem Boden. Dauer 45 bis 75 Sekunden.
- **Tsunami**: Eine 9 bis 13 Blöcke hohe Wasserwand rollt aufs Land, reißt alles mit und spült
  Pflanzen, Fackeln und Glas weg. Das Wasser verschwindet hinter der Welle wieder.
- **Erdbeben**: Boden wackelt, Übelkeits-Effekt, Risse öffnen sich (teils mit Magma am Grund),
  Glas zerspringt, Stein bekommt Risse, Blöcke springen hoch.
- **Vulkan**: Berg aus Basalt, Schwarzstein und Magma mit Lavakrater. Nach dem Grollen kommt
  der Ausbruch mit Rauchsäule, Asche, Lavabomben (Feuer!) und Lavaströmen. Der Vulkan bleibt stehen.

Zufällige Katastrophen gibt es nur in der Oberwelt. Tsunamis kommen zufällig nur,
wenn ein Ozean in der Nähe ist.

## Code anpassen

Die Werte (Größe, Dauer, Stärke) stehen oben in den Klassen unter
`src/main/java/de/naturkatastrophen/katastrophe/`. Danach einfach neu bauen.
