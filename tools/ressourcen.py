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


def loot_und_tags():
    alle = list(VOLLE_BLOECKE) + list(SCHICHTEN) + ["verkohlter_stamm"]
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
                                         "meteoritengestein", "meteoreisen", "hageleis"]]
    schaufel = [f"{NS}:{n}" for n in ["vulkanasche", "vulkanasche_block", "flugsand", "verbrannte_erde"]]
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
    }
    for name, tex in defs.items():
        schreibe(f"{A}/particles/{name}.json", {"textures": tex})


SOUNDS = ["tornado", "erdbeben", "tsunami", "vulkan_ausbruch", "vulkan_grollen", "wind", "starkregen", "hagel",
          "schneesturm", "sandsturm", "feuer", "sirene", "donner", "meteor_flug", "meteor_einschlag", "lawine",
          "erdfall", "hurrikan"]
UNTERTITEL_DE = {
    "tornado": "Tornado tost", "erdbeben": "Erde grollt", "tsunami": "Flutwelle rauscht",
    "vulkan_ausbruch": "Vulkan explodiert", "vulkan_grollen": "Vulkan grollt", "wind": "Sturm heult",
    "starkregen": "Starkregen prasselt", "hagel": "Hagel prasselt", "schneesturm": "Blizzard heult",
    "sandsturm": "Sandsturm faucht", "feuer": "Feuer prasselt", "sirene": "Sirene heult", "donner": "Donner grollt",
    "meteor_flug": "Meteor rast heran", "meteor_einschlag": "Meteor schlägt ein", "lawine": "Lawine donnert",
    "erdfall": "Boden bricht ein", "hurrikan": "Orkan tobt",
}
UNTERTITEL_EN = {
    "tornado": "Tornado roars", "erdbeben": "Ground rumbles", "tsunami": "Tsunami rushes",
    "vulkan_ausbruch": "Volcano erupts", "vulkan_grollen": "Volcano rumbles", "wind": "Storm howls",
    "starkregen": "Heavy rain pours", "hagel": "Hail clatters", "schneesturm": "Blizzard howls",
    "sandsturm": "Sandstorm hisses", "feuer": "Fire crackles", "sirene": "Siren wails", "donner": "Thunder rolls",
    "meteor_flug": "Meteor roars", "meteor_einschlag": "Meteor impacts", "lawine": "Avalanche thunders",
    "erdfall": "Ground collapses", "hurrikan": "Hurricane rages",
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
    }
    bloecke_en = {
        "vulkangestein": "Volcanic Rock", "lavagestein": "Lava Rock", "gluehendes_lavagestein": "Glowing Lava Rock",
        "bimsstein": "Pumice", "vulkanasche": "Volcanic Ash", "vulkanasche_block": "Volcanic Ash Block",
        "meteoritengestein": "Meteorite Rock", "meteoreisen": "Meteoric Iron", "verkohlter_stamm": "Charred Log",
        "verbrannte_erde": "Scorched Earth", "flugsand": "Drift Sand", "hageleis": "Hail Ice",
    }
    entities_de = {"tornado": "Tornado", "lavabombe": "Lavabombe", "meteor": "Meteor", "hagelkorn": "Hagelkorn"}
    entities_en = {"tornado": "Tornado", "lavabombe": "Lava Bomb", "meteor": "Meteor", "hagelkorn": "Hailstone"}
    regeln_de = {"katastrophenAktiv": "Zufällige Naturkatastrophen", "katastrophenIntervall": "Katastrophen-Intervall (Minuten)",
                 "katastrophenZerstoerung": "Katastrophen verändern die Welt"}
    regeln_en = {"katastrophenAktiv": "Random natural disasters", "katastrophenIntervall": "Disaster interval (minutes)",
                 "katastrophenZerstoerung": "Disasters change the world"}

    def bauen(bl, en, ut, rg):
        d = {}
        d.update({f"block.{NS}.{k}": v for k, v in bl.items()})
        d.update({f"entity.{NS}.{k}": v for k, v in en.items()})
        d.update({f"subtitles.{NS}.{k}": v for k, v in ut.items()})
        d.update({f"gamerule.{k}": v for k, v in rg.items()})
        return d

    schreibe(f"{A}/lang/de_de.json", bauen(bloecke_de, entities_de, UNTERTITEL_DE, regeln_de))
    schreibe(f"{A}/lang/en_us.json", bauen(bloecke_en, entities_en, UNTERTITEL_EN, regeln_en))


if __name__ == "__main__":
    bloecke()
    loot_und_tags()
    partikel()
    sounds()
    sprache()
    print("Ressourcen erzeugt.")
