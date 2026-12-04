# Naturkatastrophen-Mod (Fabric, Minecraft 1.20.1)

Realistische Tornados, Tsunamis, Erdbeben und Vulkane, mit eigenen Texturen, Blöcken, Partikeln,
Modellen und Sounds.

**Wichtig:** Die Mod muss bei dir im Spiel (Client) installiert sein. Spielst du auf einem Server,
brauchen ihn der Server und alle Mitspieler.

## Installieren

1. Fabric Loader für 1.20.1 installieren: https://fabricmc.net/use/installer/
2. **Fabric API** für 1.20.1 herunterladen (Modrinth oder CurseForge).
3. Fabric API und `naturkatastrophen-….jar` in den Ordner `.minecraft/mods` legen.
4. Minecraft mit dem Fabric-Profil starten.

Die fertige Mod-Datei findest du immer unter **Releases** auf der GitHub-Seite dieses Projekts.

## Befehle (Cheats bzw. OP nötig)

| Befehl | Wirkung |
|---|---|
| `/katastrophe tornado` | Tornado bildet sich ca. 45 Blöcke vor dir und zieht auf dich zu |
| `/katastrophe tsunami` | Welle rollt vom Meer heran (ohne Meer in der Nähe: von vorne auf dich zu) |
| `/katastrophe erdbeben` | Erdbeben mit Epizentrum an deiner Position |
| `/katastrophe vulkan` | Vulkan wächst ca. 95 Blöcke vor dir aus dem Boden und bricht aus |
| `/katastrophe stopp` | Alle laufenden Katastrophen sofort beenden |
| `/katastrophe liste` | Zeigt laufende Katastrophen |

## Einstellungen (Spielregeln)

| Regel | Standard | Bedeutung |
|---|---|---|
| `/gamerule katastrophenAktiv true/false` | true | Zufällige Katastrophen an/aus |
| `/gamerule katastrophenIntervall <Minuten>` | 20 | Durchschnittlicher Abstand zwischen zufälligen Katastrophen |
| `/gamerule katastrophenZerstoerung true/false` | true | Dürfen Blöcke zerstört oder verändert werden? |

## Was passiert genau?

**Tornado.** Unwetter mit Regen und Blitzen. Ein 3D-Wolkentrichter senkt sich aus der Wolkenbasis,
dreht sich, schwankt und trägt unten eine Staubwalze. Der Wind folgt einem echten Wirbelmodell:
innen schnell, außen langsamer, am Boden nach innen, im Trichter nach oben. Er zerfetzt Laub
und Pflanzen, reißt Blöcke heraus und hinterlässt eine Schneise aus aufgerissenem Boden.

**Tsunami.** Auf offener See flach, vor der Küste baut sich eine steile Wasserwand mit
brechendem Schaumkamm und Gischt auf. Sie reißt alles mit und spült Pflanzen, Fackeln und Glas
weg. Danach fließt das Wasser vollständig wieder ab.

**Erdbeben.** Erst Vorbeben, dann der Hauptstoß, danach Nachbeben. Die Kamera wackelt, dazu ein
tiefes Grollen. Entlang einer Verwerfung reißt der Boden auf, und eine Seite wird angehoben.
Glas zerspringt, Mauerwerk bekommt Risse, und lose Blöcke und Höhlendecken stürzen ein.

**Vulkan.** Ein breiter Schichtvulkan mit Erosionsrinnen, alten Lavaströmen und Lavasee
schiebt sich aus dem Boden. Nach dem Grollen bricht er explosiv aus:
- Aschesäule, die sich oben schirmförmig ausbreitet
- vulkanische Blitze und eine Lavafontäne
- glühende Lavabomben, die Feuer legen
- Glutlawinen, die den Hang hinunterrasen
- Ascheregen, der die Umgebung grau bedeckt
- Lavaflüsse, die die Flanken hinunterlaufen

Danach erstarrt die Lava zu glühendem Lavagestein, das langsam abkühlt. Der Berg bleibt stehen.

## Neue Blöcke (Kreativ-Inventar → Natur)

Vulkangestein, Lavagestein, Glühendes Lavagestein (leuchtet, ist heiß, kühlt ab), Bimsstein,
Vulkanasche (Schichten wie Schnee) und Vulkanasche-Block.

## Selbst bauen / anpassen

- Bauen: `gradlew build` (Java 17), Ergebnis in `build/libs/`
- Texturen neu erzeugen: `python3 tools/texturen.py`
- Sounds neu erzeugen: `python3 tools/sounds.py` (braucht ffmpeg)
- Modelle, Sprachdateien usw.: `python3 tools/ressourcen.py`
- Größe, Dauer und Stärke stehen oben in den Klassen unter `src/main/java/de/naturkatastrophen/katastrophe/`.
