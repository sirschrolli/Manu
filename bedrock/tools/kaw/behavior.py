"""Nur das Verhalten: mischt tools/kaw/minds/*.json in die Wesen eines fertigen Grundpakets (eine Sekunde statt hundert für „entities“).

    python3 bedrock/tools/build.py ZIEL --grund GRUNDPAKET --ohne-ton --nur behavior

Beim vollen Bau hat „entities“ das schon getan; dann geschieht hier nichts. Steckt eine Datei schon im Grundpaket, ändert ein zweites Mischen
nichts – nur was man aus einer Datei wieder herausgenommen hat, bleibt bis zum nächsten vollen Bau stehen."""
import json

from .entity_minds import extras, merge, shift


def run(ctx):
    if not ctx.from_base:
        return
    count = 0
    for name, more in extras().items():
        file = ctx.bp / f"entities/{name}.json"
        if not file.exists():
            ctx.warn(f"minds: es gibt kein Wesen {name}")
            continue
        if file not in ctx.from_base:            # eben erst gebaut (KAW_WESEN): schon gemischt
            continue
        data = json.loads(file.read_text(encoding="utf-8"))
        entity = data["minecraft:entity"]
        description = entity["description"]
        for part in more:
            for old in part.get("remove", []):
                entity.get("components", {}).pop(old, None)
            if part.get("move"):
                shift(entity["components"], entity.setdefault("component_groups", {}), part)
            merge(description, part.get("description", {}))
            if part.get("properties"):
                merge(description.setdefault("properties", {}), part["properties"])
            for key in ("components", "component_groups", "events"):
                if part.get(key):
                    merge(entity.setdefault(key, {}), json.loads(json.dumps(part[key])))
        ctx.write("bp", f"entities/{name}.json", data)
        count += 1
    ctx.report(f"{count} Wesen ergänzt")
