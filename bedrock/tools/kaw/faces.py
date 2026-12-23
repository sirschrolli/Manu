"""Gesichter, die der Export nicht kennt: Er zeichnet von manchen Leuten nur das erste. Bild und Teile der anderen stehen in den Zeichnern der Java-Mod
(client/…/ArchaeologistRenderer und Geschwister, client/model/CitizenModel) – hier werden sie zur Aufzeichnung ergänzt, als hätte er sie gesehen.

Das letzte Gesicht ist immer eine Frau: langes Haar, Rock. Welche Teile einer trägt, sagt sonst die Zeichnung des ersten."""
import copy

#: Teile, die CitizenModel ein- und ausschaltet
SWITCHED = {"brim", "crown", "cap", "feather", "tall_hat", "lamp", "pouch", "scroll", "hood", "satchel", "pack", "long_hair", "flap_front", "flap_back"}
WOMAN = {"long_hair", "flap_front", "flap_back"}
TRAVELER = {"pilgrim": {"brim", "crown", "flap_front", "flap_back", "satchel"}, "merchant": {"cap", "feather", "flap_front", "flap_back", "pouch"}, "mercenary": {"brim", "crown", "pouch"}}
#: Name -> Gesichter: (Schlüssel, Bild unter textures/entity, was es trägt oder None wie das erste, was dazukommt)
FACES = {
    "archaeologist": [(str(i), f"villager/archaeologist_{i + 1}", None, WOMAN if i == 2 else set()) for i in range(3)],
    "dungeon_trader": [(str(i), f"villager/dungeon_trader_{i + 1}", None, WOMAN if i == 2 else set()) for i in range(3)],
    "guild_herald": [(str(i), f"villager/herald_{i + 1}", None, WOMAN if i == 2 else set()) for i in range(3)],
    "caravan_leader": [(str(i), f"villager/traveler_{i + 1}", None, WOMAN if i == 2 else set()) for i in range(3)],
    "wanderer": [(str(i), f"traveler/wanderer_{i + 1}", None, WOMAN if i == 2 else set()) for i in range(3)],
    "priest": [(str(i), f"priest/priest_{i + 1}", None, WOMAN | {"hood"} if i == 2 else set()) for i in range(3)],
    "traveler": [(f"{kind}/{i}", f"traveler/{kind}_{i + 1}", parts, WOMAN if i == 2 else set()) for kind, parts in TRAVELER.items() for i in range(3)],
}


def complete(name: str, shot: dict) -> dict:
    """Ergänzt die Aufzeichnung um die fehlenden Gesichter (nur, solange der Export sie nicht selbst nennt)."""
    if name not in FACES or len(shot["looks"].get("list", [])) > 1:
        return shot
    base = shot["drawings"][shot["looks"]["base"]]
    drawings, looks = list(shot["drawings"]), []
    for key, picture, wears, more in FACES[name]:
        nodes = copy.deepcopy(base)
        for node in nodes:
            parts = node.get("parts")
            if parts is None or "/entity/" not in node.get("tex", ""):
                continue
            node["tex"] = f"kingdomsatwar:textures/entity/{picture}.png"
            for part in SWITCHED:
                hidden = parts.get(part, {}).get("v") == 0
                shown = part in more or (part in wears if wears is not None else not hidden)
                if shown and hidden:
                    del parts[part]["v"]
                    if not parts[part]:
                        del parts[part]
                elif not shown:
                    parts.setdefault(part, {})["v"] = 0
        looks.append({**dict(zip(("Kind", "Variant") if "/" in key else ("Variant",), key.split("/"))), "draw": len(drawings)})
        drawings.append(nodes)
    return {**shot, "drawings": drawings, "looks": {**shot["looks"], "base": looks[0]["draw"], "list": looks}}
