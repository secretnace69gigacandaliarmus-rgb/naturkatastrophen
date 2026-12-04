# Naturkatastrophen-Mod 4.0 (Fabric, Minecraft 1.20.1)

30 Katastrophen mit eigenem Wettersystem, echter Trümmerphysik, eigenen Texturen, Blöcken, Modellen,
Partikeln und Sounds. Alles ist selbst erzeugt, nichts stammt aus Minecraft-Assets.

**Wichtig:** Die Mod muss bei dir im Spiel (Client) installiert sein. Spielst du auf einem Server,
brauchen sie der Server und alle Mitspieler.

## Installieren

1. Fabric Loader für 1.20.1 installieren: https://fabricmc.net/use/installer/
2. **Fabric API** für 1.20.1 herunterladen (Modrinth oder CurseForge).
3. Fabric API und `naturkatastrophen-4.0.0.jar` in den Ordner `.minecraft/mods` legen.
4. Minecraft mit dem Fabric-Profil starten.

Die fertige Mod-Datei findest du immer unter **Releases** auf der GitHub-Seite dieses Projekts.

## Ablauf

- Die erste Katastrophe kommt nach etwa **1 Minute**, danach etwa **alle 4 Minuten** eine neue.
- Es läuft **immer nur eine Katastrophe gleichzeitig** – der Countdown pausiert, solange eine läuft.
- Die Sonnenexplosion ist absichtlich **sehr selten**.

## Die 30 Katastrophen

| Befehl | Katastrophe | Was passiert |
|---|---|---|
| `/katastrophe tornado [form]` | Tornado | Formen `seil`, `kegel`, `keil`, `mehrfach`, `wasserhose`, `staubteufel`. EF-Stufe, Wirbelphysik: Blöcke, Bäume und Tiere werden angesaugt, kreisen im Trichter und fliegen davon |
| `/katastrophe tornadoausbruch` | Tornado-Ausbruch | Eine Superzellen-Linie setzt 4–6 Tornados nacheinander ab |
| `/katastrophe feuerwirbel` | Feuerwirbel | Brennender Tornado mitten in einem Waldbrand |
| `/katastrophe hurrikan` | Hurrikan | Riesiger Wirbelsturm mit Spiralbändern, Augenwand und ruhigem Auge |
| `/katastrophe superzelle` | Superzellen-Gewitter | Rotierende Wolkenbasis, Blitze, Fallböen, Hagel, oft ein Tornado |
| `/katastrophe derecho` | Derecho | Gigantische Böenwalze, dahinter Orkan: ganze Wälder werden flachgelegt |
| `/katastrophe hagelsturm` | Hagelsturm | Hagelkörner bis Golfballgröße |
| `/katastrophe schneesturm` | Blizzard | Whiteout, Verwehungen, Kälte |
| `/katastrophe eissturm` | Eissturm | Eisregen, Glatteis, abbrechende Äste und herabstürzende Eiszapfen |
| `/katastrophe sandsturm` | Sandsturm (Haboob) | Hunderte Meter hohe Staubwand |
| `/katastrophe hitzewelle` | Hitzewelle | Flimmernde Hitze, Wasser verdunstet, Gras und Laub verdorren, Staubteufel, Selbstentzündung |
| `/katastrophe waldbrand` | Waldbrand | Feuerfront mit Funkenflug, verkohlte Bäume |
| `/katastrophe tsunami` | Tsunami | Realistische, brechende Riesenwelle mit Gischt; reißt Häuser und Bäume als Treibgut mit |
| `/katastrophe sturzflut` | Sturzflut | Flüsse und Seen treten über die Ufer |
| `/katastrophe saeureregen` | Säureregen | Gelbgrüner Regen: Laub stirbt, Gras verdorrt, Kupfer oxidiert, Rüstung zersetzt sich |
| `/katastrophe erdbeben` | Erdbeben | Vorbeben, Hauptstoß, Verwerfungen, Gebäude stürzen ein |
| `/katastrophe erdfall` | Erdfall | Ein bis zu 47 Blöcke tiefes Loch bricht ein |
| `/katastrophe bergsturz` | Bergsturz/Lawine | Ein ganzer Hang reißt ab: springende Felsbrocken, Staubwalze, Schuttkegel |
| `/katastrophe vulkan` | Vulkanausbruch | Vulkan wächst aus dem Boden, Aschesäule, Lavabomben, Lavaflüsse |
| `/katastrophe spalteneruption` | Spalteneruption | Die Erde reißt kilometerlang auf, Lavafontänen schießen aus der Spalte |
| `/katastrophe meteor [schauer]` | Meteor / Meteoritenschauer | Einzelner Meteor oder Schauer mit 20–35 Meteoriten |
| `/katastrophe riesenmeteor` | Riesenmeteor | Ein Brocken so groß wie ein Berg: Druckwelle 280 Blöcke weit, riesiger Krater, Impaktwinter |
| `/katastrophe sonnenexplosion` | Sonnenexplosion | Die Sonne bläht sich auf und explodiert: gleißender Blitz, alles brennt, danach Dunkelheit |
| `/katastrophe sonnensturm` | Sonnensturm | Polarlichter, Blitze in Metall, Elektronik spielt verrückt |
| `/katastrophe kugelblitze` | Kugelblitze | Schwebende Plasmakugeln, die einen jagen und explodieren |
| `/katastrophe schwarzesloch` | Schwarzes Loch | Saugt Blöcke, Tiere und Spieler ein, rotierende Akkretionsscheibe, Kollaps am Ende |
| `/katastrophe schwerkraft` | Schwerkraftanomalie | Erde, Bäume und Tiere schweben in die Luft – und krachen dann herab |
| `/katastrophe heuschrecken` | Heuschreckenplage | Ein riesiger Schwarm frisst Felder, Gras und Laub kahl |
| `/katastrophe aliens` | Alien-Invasion | Mutterschiff, UFOs mit Traktorstrahl, Aliens mit Laserwaffen, Todesstrahl |
| `/katastrophe zombies` | Zombie-Invasion | Blutmond, drei Wellen schlauer Zombies und Zombie-Hubschrauber |

Weitere Befehle: `/katastrophe zufall`, `/katastrophe stopp`, `/katastrophe liste`.

### Die Zombie-Invasion

Die Zombies sind schlau: **Gräber** (mit Grubenhelm) bauen Blöcke ab, **Baumeister** (Warnweste)
bauen Türme und Brücken zu dir hoch, **Sprengmeister** (schwarz, mit Dynamit) sprengen sich den
Weg frei, **Springer** werfen sich auf dich. Zombies klettern übereinander zu Pyramiden, und
Zombie-Hubschrauber setzen neue Zombies ab und werfen TNT.

## Nutella und Nutellabrot

- **Nutella:** 2 Kakaobohnen + Zucker + Milcheimer + Glasflasche (formlos)
- **Nutellabrot:** Nutella + Brot (formlos)

Wer ein Nutellabrot isst, bekommt eine **Vision** und 6 Minuten lang den Effekt **Vorahnung**:
oben links steht dann, welche Katastrophe als Nächstes kommt und in wie vielen Minuten.

## Einstellungen (Spielregeln)

| Regel | Standard | Bedeutung |
|---|---|---|
| `/gamerule katastrophenAktiv true/false` | true | Zufällige Katastrophen an/aus |
| `/gamerule katastrophenAbstand <Minuten>` | 4 | Abstand zwischen zwei Katastrophen |
| `/gamerule katastrophenZerstoerung true/false` | true | Dürfen Blöcke zerstört oder verändert werden? |

## Neue Blöcke (Kreativ-Inventar → Natur)

Vulkangestein, Lavagestein, Glühendes Lavagestein, Bimsstein, Vulkanasche, Meteoritengestein,
Meteoreisen, Verkohlter Stamm, Verbrannte Erde, Flugsand, Hageleis, Alien-Legierung, Faulgeröll,
Glatteis, Eiszapfen, Verdorrtes Gras und Verdorrtes Laub.

## Selbst bauen / anpassen

- Bauen: `gradlew build` (Java 17), Ergebnis in `build/libs/`
- Texturen: `python3 tools/texturen.py`, `tools/texturen_v3.py`, `tools/texturen_v4.py`
- Sounds: `python3 tools/sounds.py`, `tools/sounds_v3.py`, `tools/sounds_v4.py` (braucht ffmpeg)
- Modelle, Rezepte, Sprachdateien usw.: `python3 tools/ressourcen.py`
