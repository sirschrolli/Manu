"""Zwei Gestalten, die sich in Bedrock anders wählen als in Java (läuft nach „entities“):

* Meerjungfrauen: jeder Beruf in jeder der sechs Farben (Nummer = Beruf × 6 + Farbe); die Aufzeichnung kennt beides nur für sich.
* Der fahrende Händler: Sein Gesicht richtet sich nach dem Namen, den ihm town/traders.js gibt – so sehen ihn alle Spieler gleich.
"""
import json
import re

from .common import BEDROCK

STEP = 53
LOOK = "query.property('kingdomsatwar:look')"
COLORS = ("coral", "kelp", "pearl", "lagoon", "gold", "abyss")
JOBS = ("pearl_diver", "coral_gardener", "shell_builder", "tide_singer", "guard")


def load(ctx, pack: str, path: str) -> dict:
    return json.loads(((ctx.bp if pack == "bp" else ctx.rp) / path).read_text(encoding="utf-8"))


def looks_table(ctx) -> tuple[str, dict]:
    text = (ctx.bp / "scripts/data/looks.js").read_text(encoding="utf-8")
    return text, json.loads(re.search(r"^export const LOOKS = (.*);$", text, re.M)[1])


def merfolk(ctx, looks: dict) -> None:
    """Meerjungfrauen: Farbe und Beruf zugleich (die Aufzeichnung kennt jede Farbe und jeden Beruf nur für sich)."""
    if len(looks["mermaid"]) > len(COLORS) * len(JOBS) - 1:
        return
    before = {key: i for i, keys in enumerate(looks["mermaid"]) for key in keys}
    client = load(ctx, "rp", "entity/mermaid.entity.json")
    look = client["minecraft:client_entity"]["description"]
    image = lambda color: look["textures"]["default" if before[color] == 0 else f"look{before[color]}"]  # noqa: E731
    look["textures"] = {"default" if i == 0 else f"look{i}": image(color) for i, color in enumerate(COLORS)}
    path = "render_controllers/mermaid.render_controllers.json"
    text = (ctx.rp / path).read_text(encoding="utf-8")
    controllers = json.loads(text)
    body = controllers["render_controllers"]["controller.render.kaw.mermaid"]
    job = f"math.floor({LOOK} / {len(COLORS)})"
    body["textures"] = [f"Array.look[math.mod({LOOK}, {len(COLORS)})]"]
    body["arrays"]["textures"]["Array.look"] = [f"Texture.{key}" for key in look["textures"]]
    rules = []
    for rule in body["part_visibility"]:
        (part, when), = rule.items()
        if isinstance(when, str):
            # „nicht 1, 2, 3, 4“ hieß: die Perlentaucherin – und jede Farbe
            when = f"{job} == 0" if when.startswith("!query.any") else when.replace(LOOK, job)
        rules.append({part: when})
    body["part_visibility"] = rules
    ctx.rewrite("rp", "entity/mermaid.entity.json", client)
    ctx.rewrite("rp", path, controllers)
    mind = load(ctx, "bp", "entities/mermaid.json")
    mind["minecraft:entity"]["description"]["properties"]["kingdomsatwar:look"]["range"] = [0, len(COLORS) * len(JOBS) - 1]
    ctx.rewrite("bp", "entities/mermaid.json", mind)
    looks["mermaid"] = [[f"{job_}/{color}"] + ([job_] if c == 0 else []) + ([color] if j == 0 else []) for j, job_ in enumerate(JOBS) for c, color in enumerate(COLORS)]


def called() -> str:
    """Molang: Trägt es einen Frauennamen?"""
    source = (BEDROCK / "bp/scripts/town/types.js").read_text(encoding="utf-8")
    women = " ".join(re.findall(r'"([^"]*)"', re.search(r"const WOMEN = \((.*?)\)\.split", source, re.S)[1])).split()
    return " || ".join(f"query.get_name == '{name}'" for name in women)


def peddler(ctx) -> None:
    """Der fahrende Händler: Frau oder Mann, wie er heißt."""
    client = load(ctx, "rp", "entity/wandering_trader.entity.json")
    scripts = client["minecraft:client_entity"]["description"]["scripts"]
    rest = [line for line in scripts.get("pre_animation", []) if "variable.chosen" not in line]
    choose = f"variable.chosen < 1 && query.get_name != '' ? {{ variable.look = ({called()}) ? 2 : (math.random(0, 1) < 0.5 ? 0 : 1); variable.chosen = 1; }};"
    scripts["pre_animation"] = [choose, *rest]
    ctx.rewrite("rp", "entity/wandering_trader.entity.json", client)


def run(ctx) -> None:
    text, looks = looks_table(ctx)
    merfolk(ctx, looks)
    peddler(ctx)
    line = f"export const LOOKS = {json.dumps(looks, separators=(',', ':'))};"
    ctx.rewrite("bp", "scripts/data/looks.js", re.sub(r"^export const LOOKS = .*;$", lambda _: line, text, flags=re.M))
    ctx.report(f"{len(looks['mermaid'])} Meerjungfrauen")
