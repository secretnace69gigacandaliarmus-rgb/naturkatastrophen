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


VOLLE_BLOECKE = {
    "vulkangestein": "vulkangestein",
    "lavagestein": "lavagestein",
    "gluehendes_lavagestein": "gluehendes_lavagestein",
    "bimsstein": "bimsstein",
    "vulkanasche_block": "vulkanasche",
}


def bloecke():
    for name, textur in VOLLE_BLOECKE.items():
        schreibe(f"{A}/blockstates/{name}.json", {"variants": {"": {"model": f"{NS}:block/{name}"}}})
        schreibe(f"{A}/models/block/{name}.json",
                 {"parent": "minecraft:block/cube_all", "textures": {"all": f"{NS}:block/{textur}"}})
        schreibe(f"{A}/models/item/{name}.json", {"parent": f"{NS}:block/{name}"})

    # Ascheschicht (1 bis 8 Schichten, eigene Modelle)
    varianten = {}
    for schichten in range(1, 9):
        h = schichten * 2
        if schichten == 8:
            modell = f"{NS}:block/vulkanasche_block"
        else:
            modell = f"{NS}:block/vulkanasche_hoehe{h}"
            seite = {"uv": [0, 16 - h, 16, 16], "texture": "#all"}
            schreibe(f"{A}/models/block/vulkanasche_hoehe{h}.json", {
                "parent": "minecraft:block/block",
                "textures": {"particle": f"{NS}:block/vulkanasche", "all": f"{NS}:block/vulkanasche"},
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
    schreibe(f"{A}/blockstates/vulkanasche.json", {"variants": varianten})
    schreibe(f"{A}/models/item/vulkanasche.json", {"parent": f"{NS}:block/vulkanasche_hoehe2"})


def loot_und_tags():
    alle = list(VOLLE_BLOECKE) + ["vulkanasche"]
    for name in alle:
        schreibe(f"{D}/{NS}/loot_tables/blocks/{name}.json", {
            "type": "minecraft:block",
            "pools": [{
                "rolls": 1,
                "entries": [{"type": "minecraft:item", "name": f"{NS}:{name}"}],
                "conditions": [{"condition": "minecraft:survives_explosion"}],
            }],
        })
    spitzhacke = [f"{NS}:{n}" for n in ["vulkangestein", "lavagestein", "gluehendes_lavagestein", "bimsstein"]]
    schaufel = [f"{NS}:vulkanasche", f"{NS}:vulkanasche_block"]
    schreibe(f"{D}/minecraft/tags/blocks/mineable/pickaxe.json", {"replace": False, "values": spitzhacke})
    schreibe(f"{D}/minecraft/tags/blocks/mineable/shovel.json", {"replace": False, "values": schaufel})


def partikel():
    wolke = [f"{NS}:wolke_{i}" for i in range(4)]
    defs = {
        "staub": wolke, "aschewolke": wolke, "dampf": wolke, "wassernebel": wolke,
        "rauch": wolke, "tornadowolke": wolke,
        "gischt": [f"{NS}:gischt_{i}" for i in range(3)],
        "glut": [f"{NS}:glut"],
        "ascheflocke": [f"{NS}:flocke_{i}" for i in range(3)],
        "truemmer": [f"{NS}:flocke_{i}" for i in range(3)],
    }
    for name, tex in defs.items():
        schreibe(f"{A}/particles/{name}.json", {"textures": tex})


def sounds():
    namen = ["tornado", "erdbeben", "tsunami", "vulkan_ausbruch", "vulkan_grollen"]
    schreibe(f"{A}/sounds.json", {
        n: {"subtitle": f"subtitles.{NS}.{n}", "sounds": [{"name": f"{NS}:{n}", "stream": True}]}
        for n in namen
    })


def sprache():
    de = {
        "block.naturkatastrophen.vulkangestein": "Vulkangestein",
        "block.naturkatastrophen.lavagestein": "Lavagestein",
        "block.naturkatastrophen.gluehendes_lavagestein": "Glühendes Lavagestein",
        "block.naturkatastrophen.bimsstein": "Bimsstein",
        "block.naturkatastrophen.vulkanasche": "Vulkanasche",
        "block.naturkatastrophen.vulkanasche_block": "Vulkanasche-Block",
        "entity.naturkatastrophen.tornado": "Tornado",
        "entity.naturkatastrophen.lavabombe": "Lavabombe",
        "subtitles.naturkatastrophen.tornado": "Tornado tost",
        "subtitles.naturkatastrophen.erdbeben": "Erde grollt",
        "subtitles.naturkatastrophen.tsunami": "Flutwelle rauscht",
        "subtitles.naturkatastrophen.vulkan_ausbruch": "Vulkan explodiert",
        "subtitles.naturkatastrophen.vulkan_grollen": "Vulkan grollt",
        "gamerule.katastrophenAktiv": "Zufällige Naturkatastrophen",
        "gamerule.katastrophenIntervall": "Katastrophen-Intervall (Minuten)",
        "gamerule.katastrophenZerstoerung": "Katastrophen verändern die Welt",
    }
    en = {
        "block.naturkatastrophen.vulkangestein": "Volcanic Rock",
        "block.naturkatastrophen.lavagestein": "Lava Rock",
        "block.naturkatastrophen.gluehendes_lavagestein": "Glowing Lava Rock",
        "block.naturkatastrophen.bimsstein": "Pumice",
        "block.naturkatastrophen.vulkanasche": "Volcanic Ash",
        "block.naturkatastrophen.vulkanasche_block": "Volcanic Ash Block",
        "entity.naturkatastrophen.tornado": "Tornado",
        "entity.naturkatastrophen.lavabombe": "Lava Bomb",
        "subtitles.naturkatastrophen.tornado": "Tornado roars",
        "subtitles.naturkatastrophen.erdbeben": "Ground rumbles",
        "subtitles.naturkatastrophen.tsunami": "Tsunami rushes",
        "subtitles.naturkatastrophen.vulkan_ausbruch": "Volcano erupts",
        "subtitles.naturkatastrophen.vulkan_grollen": "Volcano rumbles",
        "gamerule.katastrophenAktiv": "Random natural disasters",
        "gamerule.katastrophenIntervall": "Disaster interval (minutes)",
        "gamerule.katastrophenZerstoerung": "Disasters change the world",
    }
    schreibe(f"{A}/lang/de_de.json", de)
    schreibe(f"{A}/lang/en_us.json", en)


if __name__ == "__main__":
    bloecke()
    loot_und_tags()
    partikel()
    sounds()
    sprache()
    print("Ressourcen erzeugt.")
