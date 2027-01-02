"""Der Wegkompass in der Hand: Seine Nadel dreht sich wie in Java (seit Java 1.1 ohne Ziel nach Norden, sonst zum Wegstein).

Dort sucht das Spiel nach Blickrichtung und Ziel eins von 32 Bildern aus. In Bedrock weiß das Bild in der Hand nicht, wohin man blickt: In der Ich-Sicht sind die
Blickabfragen null (MCPE-219473), und das Ziel kennt es erst recht nicht. Darum rechnet story/waystones.js die Nadel und nennt der Hand nur die Nummer des Bilds – als
Wartezeit einer Art, die kein Gegenstand hat (`startItemCooldown`). Die kennt das Gerät des Spielers, Molang liest sie in Sekunden, und kein Fach der Leiste wird grau.
Weil sie abläuft, gilt jede Nummer für eine Spanne von `step` Ticks; das Skript frischt sie auf, bevor sie in die nächste rutscht.

Zu anderen Spielern kommt keine Wartezeit: Ihr Gerät zeigt weiter das ruhende Bild mit der Nadel nach vorn, wie das Fach im Inventar."""
import numpy as np

from . import sight
from .attach import TO_JAVA, first_view
from .compass_ui import HAND
from .itemrender import move, scaled

NAME = "waystone_compass"
#: Das Bild, auf dem die Nadel nach vorn zeigt (Schwelle 0 in assets/kingdomsatwar/items/waystone_compass.json); die übrigen folgen rechtsherum
AHEAD = 16
#: Das Zifferblatt auf dem Bild: Mitte (Java-Würfel, y nach oben) und wie weit die Nadel reicht; so nah darf es dem Bildrand kommen (Anteil)
DIAL, REACH, EDGE = (8.0, 7.5), 4.6, .02


def view(models, model: dict, shown: dict, side: str) -> tuple:
    """(Größe, Verschiebung) in eigener Sicht, für attach.first. Java lässt die untere Hälfte des Blatts unter den Bildrand ragen, und nur kleiner gemacht wie die übrigen Dinge
    rutscht es noch tiefer: Zeigt die Nadel nach hinten, sähe man ihre Spitze nicht. Darum steht der Kompass so, dass das Blatt knapp über dem unteren Rand endet und nur seine
    Fassung darunter verschwindet (sonst schwebte er). Zur Mitte hin reicht er so weit wie in Java, nach oben höchstens so weit; so groß, wie die Grenzen in sight.py es lassen."""
    s, most = (1, sight.AREA) if side == "right" else (-1, sight.AREA_OFF)
    base = first_view(shown, side) @ np.linalg.inv(TO_JAVA)
    rows, columns = np.nonzero(np.asarray(models.texture(model["textures"]["layer0"]))[..., 3] > 25)
    body = np.array([[(x + (i >> 2), 15 - y + (i >> 1 & 1), 7.5 + (i & 1)) for i in range(8)] for x, y in zip(columns, rows)], float)
    around = np.linspace(0, 2 * np.pi, 33)
    ring = np.stack([DIAL[0] + REACH * np.sin(around), DIAL[1] + REACH * np.cos(around), np.full(33, 8.5)], 1)

    def spots(corners, at) -> tuple:
        """(waagrecht, senkrecht) vom Fadenkreuz aus in halben Bildhöhen, nach innen und nach oben positiv; was hinter dem Auge liegt, fehlt."""
        p = corners.reshape(-1, 3) @ at[:3, :3].T + at[:3, 3]
        p = p[p[:, 2] < -.05]
        return -s * p[:, 0] / -p[:, 2] * sight.ZOOM * 2 / sight.HIGH, p[:, 1] / -p[:, 2] * sight.ZOOM * 2 / sight.HIGH

    def reach(at) -> tuple:
        x, y = spots(body, at)
        return x.max(), y[np.abs(x) <= sight.WIDE / sight.HIGH].max()

    inner, top = reach(base)
    hold = sight.grip(body, base)
    for size in np.arange(1.0, .38, -.04):
        smaller, aside, up = move(*hold) @ scaled(size) @ move(*-hold), 0.0, 0.0
        for _ in range(40):
            at = move(-s * aside, up, 0) @ base @ smaller
            aside, up = aside + (inner - reach(at)[0]) * .4, up - (1 - EDGE * 2 + spots(ring, at)[1].min()) * .4
        away = move(-s * aside, up, 0)
        at = away @ base @ smaller
        if spots(ring, at)[0].min() >= -(1 - EDGE) * sight.WIDE / sight.HIGH and reach(at)[1] <= top and sight.seen(body, at)[0] <= most:
            break
    return np.linalg.inv(TO_JAVA) @ smaller @ TO_JAVA, away


def wait(number: int, left: int = 20) -> int:
    """So viele Ticks sagt das Skript für ein Bild; `left`: so viele fehlen schon bis zum Ende der Spanne."""
    return HAND["base"] + (number + 1) * HAND["step"] - left


def turn(equipment, d: dict) -> None:
    """Gibt dem Attachable alle Bilder und die Regel, welches gerade gilt."""
    count = HAND["count"]
    order = [equipment.ctx.copy_texture(*[f"item/{NAME}_{(AHEAD + i) % count:02d}"] * 2) for i in range(count)]
    assert d["textures"]["default"] == order[0], f"Das ruhende Bild ist nicht {AHEAD}"
    d["textures"] |= {f"n{i}": path for i, path in enumerate(order)}
    d["scripts"]["pre_animation"] = [
        f"variable.rest = q.cooldown_time_remaining('{HAND['sign']}') * 20.0 - {HAND['base']}.0;",
        f"variable.bild = variable.rest < 0.0 ? 0.0 : math.min(math.floor(variable.rest / {HAND['step']}.0), {count - 1}.0);"]
    controller = f"controller.render.kaw.{NAME}"
    equipment.controllers[controller] = {
        "arrays": {"textures": {"Array.nadel": [f"Texture.n{i}" for i in range(count)]}}, "geometry": "Geometry.default",
        "materials": [{"*": "variable.is_enchanted ? Material.enchanted : Material.default"}], "textures": ["Array.nadel[variable.bild]", "Texture.enchanted"]}
    d["render_controllers"] = [controller]
