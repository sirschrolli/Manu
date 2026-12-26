"""Welches Bild ein Gegenstand in einem Fenster hat (Knöpfe zeigen nur Bilder, keine Gegenstände): `scripts/data/icons.js` nennt alle, deren Bild nicht
heißt wie sie selbst. Blöcke haben im Inventar kein Bild, sie werden dort als Block gezeichnet – die Waren der Händler malt darum dieser Umwandler.
Benutzt wird es über `iconOf(kennung)` aus core/icons.js."""
import io
import json
import tarfile

from .common import BEDROCK, MOD
from .itemmodel import ItemModels

STEP = 55
ARCHIVE = BEDROCK / "export/bauplaene.tar.xz"
FOLDER = "textures/kaw/item/"
#: Blöcke aus Bildern von Minecraft: ein ähnliches Bild, das jedes Spiel schon hat
LENT = {"animal_trap": "textures/blocks/trip_wire_source", "glass_bench": "textures/blocks/glass"}
#: Blöcke, die sonst in Fenstern stehen
MORE = ("statuette", "ancient_crown")


def goods() -> set:
    """Alle Gegenstände der Mod, die ein Händler führt oder nimmt."""
    if not ARCHIVE.is_file():
        return set()
    with tarfile.open(ARCHIVE) as tar:
        member = next((m for m in tar if m.name.removeprefix("./") == "offers.json"), None)
        offers = json.load(io.TextIOWrapper(tar.extractfile(member), "utf-8")) if member else {}
    found = set()

    def walk(value):
        if isinstance(value, dict):
            if isinstance(value.get("id"), str) and value["id"].startswith(MOD + ":"):
                found.add(value["id"].split(":")[1])
            for v in value.values():
                walk(v)
        elif isinstance(value, list):
            for v in value:
                walk(v)
    walk(offers)
    return found


def face(ctx, models, name: str) -> str | None:
    """Ein voller Block (die Form dazu hat Minecraft): seine Seite als Bild."""
    ref, _ = models.pick(models.definition(name), "gui")[0]
    textures = models.model(ref)["textures"]
    for key in ("all", "side", "front", "end", *textures):
        found = textures.get(key, "")
        while isinstance(found, dict) or found.startswith("#"):
            found = found["sprite"] if isinstance(found, dict) else textures.get(found[1:], "")
        path = f"textures/kaw/{found.split(':')[-1]}"
        if found.startswith(MOD) and (ctx.rp / (path + ".png")).is_file():
            return path
    return None


def run(ctx) -> None:
    models, own = ItemModels(ctx), {}
    for key, value in ctx.item_textures.items():
        name, path = key.removeprefix("kaw."), value["textures"]
        if key.startswith("kaw.") and isinstance(path, str) and path != FOLDER + name:
            own[name] = path
    # Gegenstände, die sich das Bild eines anderen teilen (die sechs Tontafeln)
    for file in (ctx.bp / "items").glob("*.json"):
        icon = json.loads(file.read_text(encoding="utf-8"))["minecraft:item"]["components"].get("minecraft:icon")
        texture = (icon.get("textures", {}).get("default") if isinstance(icon, dict) else icon) or ""
        if texture and texture != "kaw." + file.stem and texture in ctx.item_textures:
            own[file.stem] = ctx.item_textures[texture]["textures"]
    painted = 0
    for name in sorted(goods() | set(MORE)):
        if name in own or "kaw." + name in ctx.item_textures or f"{MOD}:{name}" not in ctx.items:
            continue
        target = ctx.rp / f"{FOLDER}{name}_icon.png"
        ctx._make_room(target)
        before = len(ctx.warnings)
        try:
            path = models.icon(name) or face(ctx, models, name)
        except FileNotFoundError:          # trägt ein Bild von Minecraft, das nehmen wir nicht mit
            path = LENT.get(name)
        del ctx.warnings[before:]
        if path:
            own[name] = path
            painted += 1
        else:
            ctx.warn(f"Fensterbild: {name} hat keins")
    own = {k: v.removeprefix(FOLDER) if v.startswith(FOLDER) else "/" + v for k, v in sorted(own.items())}
    ctx.rewrite("bp", "scripts/data/icons.js", "// Erzeugt von tools/kaw/icons.py: Gegenstände, deren Bild anders heißt als sie selbst (unter textures/kaw/item/, mit / davor: ganzer Pfad).\n"
                f"export const ICONS = {json.dumps(own, separators=(',', ':'))};\n")
    ctx.report(f"{len(own)} Bilder mit eigenem Namen, {painted} Blöcke gemalt")
