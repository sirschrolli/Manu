"""Was die Anzeige ein Gerät je Bild kostet, wenn nichts geschieht: gerechnet am gemeinsamen Modell (kaw/jsonui.py, kaw/schirm.py), verglichen mit Minecraft ohne uns.

    python3 tools/anzeige_kosten.py RP [RP …] [--art tastatur|tippen|handy] [--genau]        RP: Ordner eines Ressourcenpakets; --genau nennt die Teile einzeln

So arbeitet das Spiel (am Programm gelesen und gemessen, Windows 1.26.70/71):
- Gezeichnet wird, was zu sehen ist, jedes Bild neu. Gleiches (Schicht, Deckkraft, Ausschnitt, Farbe, Bild) geht zusammen hinaus: Es zählen die Bündel. Ein Bild kostet
  rund 4 Mikrosekunden, ein Text 5 – auch ein fast durchsichtiger Punkt. Unsichtbare Zweige werden nicht einmal betreten.
- `always` fragt jedes Bild, `always_when_visible` solange es zu sehen ist; andere globale Bindungen, sooft das Spiel etwas an der Anzeige ändert. Eine Ansichts-Bindung
  rechnet nur, wenn sich ändert, woraus sie liest – dann aber auch auf unsichtbaren Teilen, einmal je Eigenschaft in ihrer Rechnung.
- Bewegungen laufen auch auf unsichtbaren Teilen weiter; eine von `size` oder `offset` lässt jedes Bild alle Plätze neu berechnen. Endlose gehören in eine Fabrik."""
import argparse
import os
import re
import sys
from pathlib import Path

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).parent))
from kaw import jsonui, schirm  # noqa: E402

SAMPLES = Path(os.environ.get("BEDROCK_SAMPLES", "/home/claude/mojang/bedrock-samples")) / "resource_pack"
PICTURE, WORDS, ASK, MOVE = 3.8, 5.0, 5.0, 16.0                                    # Mikrosekunden je Stück (Windows; ein Handy braucht ein Mehrfaches)
#: Was am Bildschirm steht, wenn einer einfach nur dasteht: die heutige Fassung und die bis 1.0.3
REST = [schirm.state("§a3 Punkte frei", held=schirm.hero(70, 654, 3), leben=schirm.hearts(47), panzer=schirm.layers(23, "abcd", "23"), magie=schirm.magic(1, 0, "whirlwind", "§b60§7/60"))]
HIT, HIT_OLD = schirm.state("§a3 Punkte frei", held=schirm.hero(70, 654, 3), leben=schirm.hearts(44), panzer=schirm.layers(23, "abcd", "23"), magie=schirm.magic(1, 0, "whirlwind", "§b60§7/60")), "kaw:hudH044"
REST_OLD = ["kaw:hudH047", "kaw:hudG23", "kaw:hudAwhirlwind", "kaw:hudW§b||||||||||§r§b60§7/60", "kaw:hudL§e70", "kaw:hudP§a||||||§8||||§r§a3 Punkte frei"]


def bindings(node) -> list:
    return [{k: jsonui.value(v, node.env) if isinstance(v, str) and v.startswith("$") else v for k, v in b.items()} for b in node.own.get("bindings") or [] if isinstance(b, dict)]


def ripple(one, message: str) -> int:
    """So viele Rechnungen löst eine Nachricht aus: Ändert sich eine Eigenschaft, rechnet jede Ansichts-Bindung, die daraus liest – einmal je Stelle, an der sie vorkommt."""
    pairs = []
    for node in one.root.walk():
        for b in bindings(node):
            if b.get("binding_type") == "view":
                source = jsonui.seek(node, b["source_control_name"], b.get("resolve_sibling_scope")) if b.get("source_control_name") else node
                pairs += [(source, name) for name in re.findall(r"#\w+", b["source_property_name"])] if source else []
    look = lambda: [source.bag.get(name) for source, name in pairs]  # noqa: E731
    total, before = 0, look()
    one.world["#hud_title_text_string"] = message
    for _ in range(12):
        going = jsonui.frame(one.root, one.world)
        now = look()
        total, before = total + sum(a != b for a, b in zip(before, now)), now
        if not going:
            break
    return total


def count(rp: Path, kind: str, messages: list, hit: str = "") -> dict:
    one = schirm.Screen(rp, SAMPLES, kind=kind)
    for text in messages:
        one.send(text)
    one.send("")
    for node in one.root.walk():
        node.clock = 30.0
    one.measure()
    out = dict.fromkeys(("Teile", "zu sehen", "Bilder", "Texte", "Bündel", "jedes Bild gefragt", "sonst global", "Ansichts-Bindungen", "je Nachricht gerechnet", "Bewegungen", "davon unsichtbar", "davon Größe/Ort"), 0)
    parts, keys = {}, set()
    from_us = lambda node: "kaw" in node.path  # noqa: E731

    def note(node, what: str) -> None:
        if from_us(node):
            row = parts.setdefault("/".join(node.path.split("/")[1:3]), {})
            row[what] = row.get(what, 0) + 1

    for node in one.root.walk():
        shown = jsonui.seen(node)
        out["Teile"] += 1
        out["zu sehen"] += shown
        note(node, "Teile")
        for b in bindings(node):
            when = b.get("binding_condition")
            if b.get("binding_type", "global") == "view":
                out["Ansichts-Bindungen"] += 1
            elif when == "always" or when == "always_when_visible" and shown:
                out["jedes Bild gefragt"] += 1
                note(node, "gefragt")
            elif b.get("binding_type", "global") == "global":
                out["sonst global"] += 1
                note(node, "global")
        for move in jsonui.endless(node):
            out["Bewegungen"] += 1
            out["davon unsichtbar"] += not shown
            out["davon Größe/Ort"] += move in ("size", "offset")
            note(node, f"Bewegung {move}{'' if shown else ' unsichtbar'}")
    for z, node, alpha, clip in jsonui.items(one.root):
        kind_ = node.get("type")
        x, y, w, h = node.box
        if kind_ not in ("image", "label", "custom") or alpha < 1e-6 or x >= one.wide or y >= one.high or x + w <= 0 or y + h <= 0 or (kind_ == "label" and not jsonui.said(node)):
            continue
        if kind_ == "image" and not (jsonui.value(node.get("texture"), node.env) if not str(node.get("texture")).startswith("#") else node.bag.get(node.get("texture"))):
            continue
        out["Texte" if kind_ == "label" else "Bilder"] += 1
        note(node, "gezeichnet")
        picture = node.get("texture")
        keys.add((z, round(alpha, 3), clip, kind_ == "label" or (str(node.get("color")), node.bag.get(picture, picture) if isinstance(picture, str) else node.get("renderer"))))
    out["Bündel"] = len(keys)
    out["je Nachricht gerechnet"] = ripple(one, hit)
    out["Mikrosekunden"] = round(PICTURE * out["Bilder"] + WORDS * out["Texte"] + ASK * out["jedes Bild gefragt"] + MOVE * out["Bewegungen"])
    jsonui.trouble.clear()
    return {"summe": out, "teile": parts}


def main() -> None:
    p = argparse.ArgumentParser()
    p.add_argument("rp", nargs="*", type=Path)
    p.add_argument("--art", default="tastatur")
    p.add_argument("--genau", action="store_true")
    a = p.parse_args()
    table = {"Minecraft allein": count(Path("/nirgends"), a.art, [], "Ein Titel")}
    for rp in a.rp:
        old = "kaw:hudL" in (rp / "ui/kaw_post.json").read_text(encoding="utf-8")
        table[f"{rp.parent.name}/{rp.name}"[-24:]] = count(rp, a.art, REST_OLD if old else REST, HIT_OLD if old else HIT)
    print(f"{'':24s}" + "".join(f"{name:>26s}" for name in table))
    for key in table["Minecraft allein"]["summe"]:
        print(f"{key:24s}" + "".join(f"{one['summe'][key]:26d}" for one in table.values()))
    if a.genau:
        for name, one in table.items():
            if one["teile"]:
                print(f"\n{name}")
            for part, row in sorted(one["teile"].items(), key=lambda item: -item[1].get("gezeichnet", 0) - 4 * sum(v for k, v in item[1].items() if k.startswith("Bewegung") or k == "gefragt")):
                if set(row) != {"Teile"}:
                    print(f"  {part:56s}" + ", ".join(f"{k} {v}" for k, v in row.items()))


if __name__ == "__main__":
    main()
