# Naturkatastrophen-Mod 3.0 (Fabric, Minecraft 1.20.1)

15 Naturkatastrophen mit eigenem Wettersystem, eigenen Texturen, Blöcken, Partikeln, Modellen und Sounds.
Alles ist selbst erzeugt, nichts stammt aus Minecraft-Assets.

**Wichtig:** Die Mod muss bei dir im Spiel (Client) installiert sein. Spielst du auf einem Server,
brauchen sie der Server und alle Mitspieler.

## Installieren

1. Fabric Loader für 1.20.1 installieren: https://fabricmc.net/use/installer/
2. **Fabric API** für 1.20.1 herunterladen (Modrinth oder CurseForge).
3. Fabric API und `naturkatastrophen-3.0.0.jar` in den Ordner `.minecraft/mods` legen.
4. Minecraft mit dem Fabric-Profil starten.

Die fertige Mod-Datei findest du immer unter **Releases** auf der GitHub-Seite dieses Projekts.

## Die 15 Katastrophen

| Befehl | Katastrophe | Was passiert |
|---|---|---|
| `/katastrophe tornado [form]` | Tornado | 5 Formen: `seil`, `kegel`, `keil` (riesig), `mehrfach` (mit kreisenden Saugwirbeln), `wasserhose` (über Wasser) |
| `/katastrophe feuerwirbel` | Feuerwirbel | Brennender Tornado mitten in einem Waldbrand |
| `/katastrophe hurrikan` | Hurrikan | Riesiger Wirbelsturm vom Meer mit Spiralbändern, Augenwand und ruhigem Auge |
| `/katastrophe superzelle` | Superzellen-Gewitter | Rotierende Wolkenbasis, Blitzeinschläge, Fallböen, Hagel, oft ein Tornado |
| `/katastrophe hagelsturm` | Hagelsturm | Hagelkörner bis Golfballgröße, zerschlagen Glas, Laub und Ernte |
| `/katastrophe schneesturm` | Blizzard | Whiteout, Schneeverwehungen, Wasser friert, Kälte (Feuer wärmt) |
| `/katastrophe sandsturm` | Sandsturm (Haboob) | Eine hunderte Meter hohe Staubwand rollt heran, Flugsand-Dünen |
| `/katastrophe waldbrand` | Waldbrand | Feuerfront mit Funkenflug, Rauchsäulen, verkohlte Bäume und Asche |
| `/katastrophe tsunami` | Tsunami | Bis zu 26 Blöcke hohe Wasserwand, spült Holz, Pflanzen, Glas weg |
| `/katastrophe sturzflut` | Sturzflut | Starkregen, Flüsse und Seen treten über die Ufer, Schlamm bleibt zurück |
| `/katastrophe erdbeben` | Erdbeben | Vorbeben, Hauptstoß, zwei Verwerfungen, Gebäude stürzen ein |
| `/katastrophe erdfall` | Erdfall | Risse im Boden, dann bricht ein bis zu 47 Blöcke tiefes Loch ein |
| `/katastrophe bergsturz` | Bergsturz/Lawine | Ein Hang bricht ab und rast ins Tal (im Schnee als Lawine) |
| `/katastrophe vulkan` | Vulkanausbruch | Vulkan wächst aus dem Boden, Aschesäule, Lavabomben, Glutlawinen, Lavaflüsse |
| `/katastrophe meteor [schauer]` | Meteoriteneinschlag | Glühender Meteor, Druckwelle, Atompilz-Wolke, Krater mit Meteoreisen |

Weitere Befehle: `/katastrophe zufall` (passend zur Gegend), `/katastrophe stopp`, `/katastrophe liste`.

## Eigenes Wetter

Jede Katastrophe bringt ihr eigenes Wetter mit, das schon vor dem Ereignis aufzieht:
dunkle, ziehende Sturmwolkendecken (beim Hurrikan als Spirale mit Auge), Himmels- und Nebelfarben,
Starkregen, Hagel, Schneetreiben, Sand und Asche schräg im Wind, Blitze mit verzögertem Donner,
Wind- und Regengeräusche, wirbelnde Blätter. Vögel fliegen davon, Tiere flüchten, und vor jeder
Katastrophe kommt eine Warnung mit Sirene.

## Einstellungen (Spielregeln)

| Regel | Standard | Bedeutung |
|---|---|---|
| `/gamerule katastrophenAktiv true/false` | true | Zufällige Katastrophen an/aus |
| `/gamerule katastrophenIntervall <Minuten>` | 8 | Durchschnittlicher Abstand zwischen zufälligen Katastrophen (die erste kommt nach 2 bis 4 Minuten) |
| `/gamerule katastrophenZerstoerung true/false` | true | Dürfen Blöcke zerstört oder verändert werden? |

Zufällige Katastrophen passen zur Gegend: Blizzards in Schneebiomen, Sandstürme in der Wüste,
Waldbrände im Wald, Bergstürze im Gebirge, Hurrikans und Tsunamis an der Küste.

## Neue Blöcke (Kreativ-Inventar → Natur)

Vulkangestein, Lavagestein, Glühendes Lavagestein, Bimsstein, Vulkanasche (Schichten) und
Vulkanasche-Block, Meteoritengestein, Meteoreisen, Verkohlter Stamm, Verbrannte Erde,
Flugsand (Schichten) und Hageleis.

## Selbst bauen / anpassen

- Bauen: `gradlew build` (Java 17), Ergebnis in `build/libs/`
- Texturen neu erzeugen: `python3 tools/texturen.py` und `python3 tools/texturen_v3.py`
- Sounds neu erzeugen: `python3 tools/sounds.py` und `python3 tools/sounds_v3.py` (braucht ffmpeg)
- Modelle, Sprachdateien usw.: `python3 tools/ressourcen.py`
- Größe, Dauer und Stärke stehen oben in den Klassen unter `src/main/java/de/naturkatastrophen/katastrophe/`.
