"""Erzeugt Modelle, Blockzustaende, Partikel-Definitionen, Sounds-Liste, Sprachdateien,
Loot-Tabellen und Tags der Mod.

Aufruf (im Projektordner):  python3 tools/ressourcen.py
"""
import json
import os

NS = "naturkatastrophen"
RES = "src/main/resources"
A = os.path.join(RES, "assets", NS)
D = os.path.join(RES, "data")


def schreibe(pfad, daten):
    os.makedirs(os.path.dirname(pfad), exist_ok=True)
    with open(pfad, "w", encoding="utf-8") as f:
        json.dump(daten, f, indent=2, ensure_ascii=False)
        f.write("\n")


# Blockname -> Textur (cube_all)
VOLLE_BLOECKE = {
    "vulkangestein": "vulkangestein",
    "lavagestein": "lavagestein",
    "gluehendes_lavagestein": "gluehendes_lavagestein",
    "bimsstein": "bimsstein",
    "vulkanasche_block": "vulkanasche",
    "meteoritengestein": "meteoritengestein",
    "meteoreisen": "meteoreisen",
    "verbrannte_erde": "verbrannte_erde",
    "hageleis": "hageleis",
    "alienlegierung": "alienlegierung",
    "faulgeroell": "faulgeroell",
}

# Schichtbloecke (wie Schnee): Name -> (Textur, Modell fuer 8 Schichten)
SCHICHTEN = {
    "vulkanasche": ("vulkanasche", f"{NS}:block/vulkanasche_block"),
    "flugsand": ("flugsand", f"{NS}:block/flugsand_voll"),
}


def bloecke():
    for name, textur in VOLLE_BLOECKE.items():
        schreibe(f"{A}/blockstates/{name}.json", {"variants": {"": {"model": f"{NS}:block/{name}"}}})
        schreibe(f"{A}/models/block/{name}.json",
                 {"parent": "minecraft:block/cube_all", "textures": {"all": f"{NS}:block/{textur}"}})
        schreibe(f"{A}/models/item/{name}.json", {"parent": f"{NS}:block/{name}"})

    schreibe(f"{A}/models/block/flugsand_voll.json",
             {"parent": "minecraft:block/cube_all", "textures": {"all": f"{NS}:block/flugsand"}})

    for name, (textur, voll) in SCHICHTEN.items():
        varianten = {}
        for schichten in range(1, 9):
            h = schichten * 2
            if schichten == 8:
                modell = voll
            else:
                modell = f"{NS}:block/{name}_hoehe{h}"
                seite = {"uv": [0, 16 - h, 16, 16], "texture": "#all"}
                schreibe(f"{A}/models/block/{name}_hoehe{h}.json", {
                    "parent": "minecraft:block/block",
                    "textures": {"particle": f"{NS}:block/{textur}", "all": f"{NS}:block/{textur}"},
                    "elements": [{
                        "from": [0, 0, 0], "to": [16, h, 16],
                        "faces": {
                            "down": {"uv": [0, 0, 16, 16], "texture": "#all", "cullface": "down"},
                            "up": {"uv": [0, 0, 16, 16], "texture": "#all"},
                            "north": dict(seite, cullface="north"),
                            "south": dict(seite, cullface="south"),
                            "west": dict(seite, cullface="west"),
                            "east": dict(seite, cullface="east"),
                        },
                    }],
                })
            varianten[f"layers={schichten}"] = {"model": modell}
        schreibe(f"{A}/blockstates/{name}.json", {"variants": varianten})
        schreibe(f"{A}/models/item/{name}.json", {"parent": f"{NS}:block/{name}_hoehe2"})

    # Verkohlter Stamm (wie ein Holzstamm, drehbar)
    schreibe(f"{A}/models/block/verkohlter_stamm.json", {
        "parent": "minecraft:block/cube_column",
        "textures": {"end": f"{NS}:block/verkohlter_stamm_oben", "side": f"{NS}:block/verkohlter_stamm"}})
    schreibe(f"{A}/models/block/verkohlter_stamm_horizontal.json", {
        "parent": "minecraft:block/cube_column_horizontal",
        "textures": {"end": f"{NS}:block/verkohlter_stamm_oben", "side": f"{NS}:block/verkohlter_stamm"}})
    schreibe(f"{A}/blockstates/verkohlter_stamm.json", {"variants": {
        "axis=y": {"model": f"{NS}:block/verkohlter_stamm"},
        "axis=z": {"model": f"{NS}:block/verkohlter_stamm_horizontal", "x": 90},
        "axis=x": {"model": f"{NS}:block/verkohlter_stamm_horizontal", "x": 90, "y": 90}}})
    schreibe(f"{A}/models/item/verkohlter_stamm.json", {"parent": f"{NS}:block/verkohlter_stamm"})

    # Version 4: Glatteis (flach wie ein Teppich), Eiszapfen (Kreuzmodell), verdorrtes Gras und Laub
    einfach = {
        "glatteis": {"parent": "minecraft:block/carpet", "textures": {"wool": f"{NS}:block/glatteis", "particle": f"{NS}:block/glatteis"}},
        "eiszapfen": {"parent": "minecraft:block/cross", "textures": {"cross": f"{NS}:block/eiszapfen"}},
        "verdorrtes_gras": {"parent": "minecraft:block/cube_bottom_top", "textures": {
            "top": f"{NS}:block/verdorrtes_gras_oben", "side": f"{NS}:block/verdorrtes_gras_seite",
            "bottom": f"{NS}:block/verdorrte_erde"}},
        "verdorrtes_laub": {"parent": "minecraft:block/leaves", "textures": {"all": f"{NS}:block/verdorrtes_laub"}},
    }
    for name, modell in einfach.items():
        schreibe(f"{A}/models/block/{name}.json", modell)
        schreibe(f"{A}/blockstates/{name}.json", {"variants": {"": {"model": f"{NS}:block/{name}"}}})
        if name == "eiszapfen":
            schreibe(f"{A}/models/item/{name}.json", {"parent": "minecraft:item/generated",
                                                      "textures": {"layer0": f"{NS}:block/eiszapfen"}})
        else:
            schreibe(f"{A}/models/item/{name}.json", {"parent": f"{NS}:block/{name}"})
    for item in ("nutella", "nutellabrot"):
        schreibe(f"{A}/models/item/{item}.json", {"parent": "minecraft:item/generated",
                                                  "textures": {"layer0": f"{NS}:item/{item}"}})


def loot_und_tags():
    alle = list(VOLLE_BLOECKE) + list(SCHICHTEN) + ["verkohlter_stamm", "glatteis", "eiszapfen", "verdorrtes_gras",
                                                     "verdorrtes_laub"]
    for name in alle:
        schreibe(f"{D}/{NS}/loot_tables/blocks/{name}.json", {
            "type": "minecraft:block",
            "pools": [{
                "rolls": 1,
                "entries": [{"type": "minecraft:item", "name": f"{NS}:{name}"}],
                "conditions": [{"condition": "minecraft:survives_explosion"}],
            }],
        })
    spitzhacke = [f"{NS}:{n}" for n in ["vulkangestein", "lavagestein", "gluehendes_lavagestein", "bimsstein",
                                         "meteoritengestein", "meteoreisen", "hageleis", "alienlegierung",
                                         "faulgeroell", "glatteis", "eiszapfen"]]
    schaufel = [f"{NS}:{n}" for n in ["vulkanasche", "vulkanasche_block", "flugsand", "verbrannte_erde", "verdorrtes_gras"]]
    schreibe(f"{D}/minecraft/tags/blocks/mineable/hoe.json", {"replace": False, "values": [f"{NS}:verdorrtes_laub"]})
    schreibe(f"{D}/minecraft/tags/blocks/leaves.json", {"replace": False, "values": [f"{NS}:verdorrtes_laub"]})
    # Rezepte: Nutella aus Kakaobohnen, Zucker, Milch und einer Glasflasche - Nutellabrot aus Nutella und Brot
    schreibe(f"{D}/{NS}/recipes/nutella.json", {
        "type": "minecraft:crafting_shapeless", "category": "misc",
        "ingredients": [{"item": "minecraft:cocoa_beans"}, {"item": "minecraft:cocoa_beans"}, {"item": "minecraft:sugar"},
                        {"item": "minecraft:milk_bucket"}, {"item": "minecraft:glass_bottle"}],
        "result": {"item": f"{NS}:nutella", "count": 1}})
    schreibe(f"{D}/{NS}/recipes/nutellabrot.json", {
        "type": "minecraft:crafting_shapeless", "category": "misc",
        "ingredients": [{"item": f"{NS}:nutella"}, {"item": "minecraft:bread"}],
        "result": {"item": f"{NS}:nutellabrot", "count": 1}})
    axt = [f"{NS}:verkohlter_stamm"]
    schreibe(f"{D}/minecraft/tags/blocks/mineable/pickaxe.json", {"replace": False, "values": spitzhacke})
    schreibe(f"{D}/minecraft/tags/blocks/mineable/shovel.json", {"replace": False, "values": schaufel})
    schreibe(f"{D}/minecraft/tags/blocks/mineable/axe.json", {"replace": False, "values": axt})
    schreibe(f"{D}/minecraft/tags/blocks/needs_iron_tool.json", {"replace": False, "values": [f"{NS}:meteoreisen"]})


def partikel():
    wolke = [f"{NS}:wolke_{i}" for i in range(4)]
    gischt = [f"{NS}:gischt_{i}" for i in range(3)]
    flocke = [f"{NS}:flocke_{i}" for i in range(3)]
    defs = {
        "staub": wolke, "aschewolke": wolke, "dampf": wolke, "wassernebel": wolke, "rauch": wolke,
        "tornadowolke": wolke, "schneestaub": wolke, "rauchsaeule": wolke, "flamme": wolke,
        "gischt": gischt, "spritzer": gischt,
        "glut": [f"{NS}:glut"],
        "ascheflocke": flocke, "truemmer": flocke,
        "blatt": [f"{NS}:blatt_{i}" for i in range(4)],
        "vogel": [f"{NS}:vogel_0", f"{NS}:vogel_1"],
        "eissplitter": [f"{NS}:eissplitter_0", f"{NS}:eissplitter_1"],
        "heuschrecke": [f"{NS}:heuschrecke_0", f"{NS}:heuschrecke_1"],
        "lavatropfen": [f"{NS}:glut"],
        "funke": [f"{NS}:funke"],
        "strahl": [f"{NS}:punkt"],
        "anomalie": [f"{NS}:punkt", f"{NS}:funke"],
        "feuerball": wolke,
    }
    for name, tex in defs.items():
        schreibe(f"{A}/particles/{name}.json", {"textures": tex})


SOUNDS = ["tornado", "erdbeben", "tsunami", "vulkan_ausbruch", "vulkan_grollen", "wind", "starkregen", "hagel",
          "schneesturm", "sandsturm", "feuer", "sirene", "donner", "meteor_flug", "meteor_einschlag", "lawine",
          "erdfall", "hurrikan", "ufo", "laser", "mutterschiff", "hubschrauber", "schwarzes_loch", "kugelblitz",
          "heuschrecken", "sonnenexplosion", "druckwelle", "eisregen", "polarlicht", "horde", "hitze"]
UNTERTITEL_DE = {
    "tornado": "Tornado tost", "erdbeben": "Erde grollt", "tsunami": "Flutwelle rauscht",
    "vulkan_ausbruch": "Vulkan explodiert", "vulkan_grollen": "Vulkan grollt", "wind": "Sturm heult",
    "starkregen": "Starkregen prasselt", "hagel": "Hagel prasselt", "schneesturm": "Blizzard heult",
    "sandsturm": "Sandsturm faucht", "feuer": "Feuer prasselt", "sirene": "Sirene heult", "donner": "Donner grollt",
    "meteor_flug": "Meteor rast heran", "meteor_einschlag": "Meteor schlägt ein", "lawine": "Lawine donnert",
    "erdfall": "Boden bricht ein", "hurrikan": "Orkan tobt",
    "ufo": "UFO surrt", "laser": "Laser feuert", "mutterschiff": "Mutterschiff dröhnt", "hubschrauber": "Hubschrauber knattert",
    "schwarzes_loch": "Schwarzes Loch saugt", "kugelblitz": "Kugelblitz knistert", "heuschrecken": "Schwarm surrt",
    "sonnenexplosion": "Sonne explodiert", "druckwelle": "Druckwelle donnert", "eisregen": "Eisregen prasselt",
    "polarlicht": "Polarlicht singt", "horde": "Zombiehorde stöhnt", "hitze": "Hitze flirrt",
}
UNTERTITEL_EN = {
    "tornado": "Tornado roars", "erdbeben": "Ground rumbles", "tsunami": "Tsunami rushes",
    "vulkan_ausbruch": "Volcano erupts", "vulkan_grollen": "Volcano rumbles", "wind": "Storm howls",
    "starkregen": "Heavy rain pours", "hagel": "Hail clatters", "schneesturm": "Blizzard howls",
    "sandsturm": "Sandstorm hisses", "feuer": "Fire crackles", "sirene": "Siren wails", "donner": "Thunder rolls",
    "meteor_flug": "Meteor roars", "meteor_einschlag": "Meteor impacts", "lawine": "Avalanche thunders",
    "erdfall": "Ground collapses", "hurrikan": "Hurricane rages",
    "ufo": "UFO hums", "laser": "Laser fires", "mutterschiff": "Mothership drones", "hubschrauber": "Helicopter clatters",
    "schwarzes_loch": "Black hole pulls", "kugelblitz": "Ball lightning crackles", "heuschrecken": "Swarm buzzes",
    "sonnenexplosion": "Sun explodes", "druckwelle": "Shockwave booms", "eisregen": "Freezing rain patters",
    "polarlicht": "Aurora sings", "horde": "Zombie horde groans", "hitze": "Heat shimmers",
}


def sounds():
    schreibe(f"{A}/sounds.json", {
        n: {"subtitle": f"subtitles.{NS}.{n}", "sounds": [{"name": f"{NS}:{n}", "stream": True}]}
        for n in SOUNDS
    })


def sprache():
    bloecke_de = {
        "vulkangestein": "Vulkangestein", "lavagestein": "Lavagestein", "gluehendes_lavagestein": "Glühendes Lavagestein",
        "bimsstein": "Bimsstein", "vulkanasche": "Vulkanasche", "vulkanasche_block": "Vulkanasche-Block",
        "meteoritengestein": "Meteoritengestein", "meteoreisen": "Meteoreisen", "verkohlter_stamm": "Verkohlter Stamm",
        "verbrannte_erde": "Verbrannte Erde", "flugsand": "Flugsand", "hageleis": "Hageleis",
        "alienlegierung": "Alien-Legierung", "faulgeroell": "Faulgeröll", "glatteis": "Glatteis", "eiszapfen": "Eiszapfen",
        "verdorrtes_gras": "Verdorrtes Gras", "verdorrtes_laub": "Verdorrtes Laub",
    }
    bloecke_en = {
        "vulkangestein": "Volcanic Rock", "lavagestein": "Lava Rock", "gluehendes_lavagestein": "Glowing Lava Rock",
        "bimsstein": "Pumice", "vulkanasche": "Volcanic Ash", "vulkanasche_block": "Volcanic Ash Block",
        "meteoritengestein": "Meteorite Rock", "meteoreisen": "Meteoric Iron", "verkohlter_stamm": "Charred Log",
        "verbrannte_erde": "Scorched Earth", "flugsand": "Drift Sand", "hageleis": "Hail Ice",
        "alienlegierung": "Alien Alloy", "faulgeroell": "Rot Rubble", "glatteis": "Black Ice", "eiszapfen": "Icicle",
        "verdorrtes_gras": "Withered Grass", "verdorrtes_laub": "Withered Leaves",
    }
    entities_de = {"tornado": "Tornado", "lavabombe": "Lavabombe", "meteor": "Meteor", "hagelkorn": "Hagelkorn",
                   "truemmer": "Trümmer", "tsunami": "Tsunami", "schwarzes_loch": "Schwarzes Loch", "kugelblitz": "Kugelblitz",
                   "mutterschiff": "Mutterschiff", "ufo": "UFO", "alien": "Alien", "laser": "Laserschuss",
                   "invasions_zombie": "Invasionszombie", "zombie_hubschrauber": "Zombie-Hubschrauber"}
    entities_en = {"tornado": "Tornado", "lavabombe": "Lava Bomb", "meteor": "Meteor", "hagelkorn": "Hailstone",
                   "truemmer": "Debris", "tsunami": "Tsunami", "schwarzes_loch": "Black Hole", "kugelblitz": "Ball Lightning",
                   "mutterschiff": "Mothership", "ufo": "UFO", "alien": "Alien", "laser": "Laser Shot",
                   "invasions_zombie": "Invasion Zombie", "zombie_hubschrauber": "Zombie Helicopter"}
    regeln_de = {"katastrophenAktiv": "Zufällige Naturkatastrophen", "katastrophenAbstand": "Abstand zwischen Katastrophen (Minuten)",
                 "katastrophenZerstoerung": "Katastrophen verändern die Welt"}
    regeln_en = {"katastrophenAktiv": "Random natural disasters", "katastrophenAbstand": "Time between disasters (minutes)",
                 "katastrophenZerstoerung": "Disasters change the world"}
    sonstiges_de = {f"item.{NS}.nutella": "Nutella", f"item.{NS}.nutellabrot": "Nutellabrot",
                    f"effect.{NS}.vorahnung": "Vorahnung"}
    sonstiges_en = {f"item.{NS}.nutella": "Nutella", f"item.{NS}.nutellabrot": "Nutella Bread",
                    f"effect.{NS}.vorahnung": "Premonition"}

    def bauen(bl, en, ut, rg):
        d = {}
        d.update({f"block.{NS}.{k}": v for k, v in bl.items()})
        d.update({f"entity.{NS}.{k}": v for k, v in en.items()})
        d.update({f"subtitles.{NS}.{k}": v for k, v in ut.items()})
        d.update({f"gamerule.{k}": v for k, v in rg.items()})
        return d

    de = bauen(bloecke_de, entities_de, UNTERTITEL_DE, regeln_de)
    de.update(sonstiges_de)
    en = bauen(bloecke_en, entities_en, UNTERTITEL_EN, regeln_en)
    en.update(sonstiges_en)
    schreibe(f"{A}/lang/de_de.json", de)
    schreibe(f"{A}/lang/en_us.json", en)


if __name__ == "__main__":
    bloecke()
    loot_und_tags()
    partikel()
    sounds()
    sprache()
    print("Ressourcen erzeugt.")
