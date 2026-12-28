"""Der ganze Bildschirm im Spiel, ohne Spiel: Mojangs Anordnung (bedrock-samples, nur gelesen) samt unseren Änderungen, gerechnet mit jsonui.py. Damit prüft
check.py die Anzeigen, und leiste_vorschau.py zeichnet sie.

    schirm = Screen(rp, 960, 540)                 # Punkte der Oberfläche: PS5 am Fernseher 960 × 540, kleines Fenster 480 × 270
    schirm.send(state(held="l0070…", satz="…"))   # eine Nachricht, wie core/screen.js sie schickt
    schirm.send("kaw:karte…", untertitel)
    schirm.bar("…"); schirm.item("…")             # Aktionsleiste, Name des Gegenstands
    schirm.paint(bild)"""
from pathlib import Path

from PIL import Image

from . import jsonui
from .anzeigen import STATE

ZERO = {"kaw:held": "l1000a0x1000t1000", "kaw:neu": "n00000", "kaw:blut": "b10101010", "kaw:leben": "r0xx1000", "kaw:gold": "r0xx1000", "kaw:panzer": "r0xx1000", "kaw:weh": "w01000",
        "kaw:magie": "a0x1000s1000mana............m0c1000e1n0000r000h1", "kaw:zauber": "z0s1000fire.......1", "kaw:ritt": "m00x1000n0000", "kaw:szene": "a0b0", "kaw:tor": "t0", "kaw:stein": "s0000", "kaw:vorrat": "v0",
        "kaw:wirk": "w" + "0" * 15}


def state(satz: str = "", **parts) -> str:
    """Die Zustandsnachricht, zusammengesetzt wie in core/screen.js."""
    out = ""
    for name, room in STATE:
        piece = parts.get(name[4:]) or ZERO.get(name, "")
        wide = len(piece.encode())
        if wide > room:
            raise ValueError(f"{name}: {piece} hat {wide} Stellen statt {room}")
        out += piece + "." * (room - wide)
    return f"kaw:z{out}{satz}"


def hero(level: int, missing: int, before=0, kind=2) -> str:
    """Das Feld „kaw:held“ wie in scripts/hero/hud.js; `kind`: was oben links steht (HERE in leiste.py; 2: der Held in der großen Fassung)."""
    return f"l{min(4, len(str(level)))}{level % 1000:03d}a{kind}x{missing:04d}t{before or missing:04d}"


def rows(level: int, free="", plus="", missing="", goal="") -> str:
    """Die Zeilen neben dem Abzeichen („kaw:satz“)."""
    return "\n".join(f"§r{part}" for part in (f"Stufe {level}", free, plus, missing, goal))


#: Farbzeichen der Zahl neben einer Reihe, je Schicht (INK und STEEL in scripts/hero/hud.js)
INK = {"a": "§c", "b": "§6", "c": "§d", "d": "§u", "e": "§9", "f": "§b", "g": "§a", "h": "§f", "k": "§p", "v": "§q", "w": "§7", "y": "§b"}
STEEL = {"a": "§f", "b": "§6", "c": "§b", "d": "§u"}


def layers(points: int, letters: str, text: str, ink=None) -> str:
    """Eine Reihe Herzen oder Rüstung („kaw:leben“, „kaw:gold“, „kaw:panzer“) wie in scripts/hero/hud.js: `letters` nennt die Farben der Schichten, von unten nach oben."""
    tier, rest = (points - 1) // 20, (points - 1) % 20 + 1
    color = lambda n: letters[n % len(letters)]  # noqa: E731
    return f"r1{color(tier - 1) if tier else 'x'}{color(tier)}{0 if rest == 20 else round(1000 - 1000 * (4 * rest + 0.5) / 81):04d}{(ink or STEEL)[color(tier)]}{text}"


def hearts(points: int, letters="abcdefgh") -> str:
    return layers(points, letters, f"{points // 2}{',5' if points % 2 else ''}" if letters != "k" or points > 20 else "", INK)


def magic(now: int, most: int, ability="", rest=0.0, seconds=0, cost=0, above=1) -> str:
    """Das Feld „kaw:magie“ wie in scripts/hero/hud.js: Mana, Fähigkeit und wie viel sie noch ruht."""
    gone, enough = lambda s: f"{round(1000 - 1000 * s):04d}", now >= cost  # noqa: E731
    return (f"a{int(bool(ability))}x{gone(now / most)}s{gone(rest)}{(ability or 'mana').ljust(16, '.')}m1c{gone((now - cost if enough else now) / most)}e{int(enough)}n{now:04d}r{seconds:03d}h{above}")


class Screen:
    """`kind`: „tastatur“ (auch Gamepad), „tippen“ (Leiste in der Mitte, mit dem Finger) oder „handy“ (Herzen oben links). `world`: was das Spiel sonst noch meldet
    ({"#show_survival_ui": False} im Kreativmodus)."""

    def __init__(self, rp, vanilla, wide=960, high=540, kind="tastatur", world=()):
        self.rp, self.vanilla, self.wide, self.high = Path(rp), Path(vanilla), wide, high
        self.screens, self.problems = jsonui.Screens(self.vanilla / "ui", self.rp / "ui"), []
        self.root = jsonui.grow(self.screens, "bild@hud.root_panel", {"size": ["100%", "100%"]}, {}, "hud")
        self.root.children = [node for node in self.root.children if not node.name.startswith("layout_customization")]      # Mojangs Fenster zum Verschieben der Leisten
        off = dict.fromkeys(("#interact_visible", "#hotbar_no_xp_bar", "#hotbar_with_locator_bar", "#hotbar_visible_not_centered_resizable", "#boss_hud_touch_padding", "#emote_tips_visible",
                             "#auto_save_animation_visible", "#paper_doll_visible", "#editor_chat_layout_active"), False)
        self.world = {**off, "#hud_title_text_string": "", "#hud_subtitle_text_string": "", "#item_text": "", "#gamertag": "", "#show_survival_ui": True, "#is_armor_visible": True,
                      "#hud_visible_centered": kind == "tastatur", "#hud_visible_centered_touch": kind == "tippen", "#hud_visible_not_centered": kind == "handy",
                      "#hotbar_visible_not_centered": kind == "handy", "#hotbar_with_xp_bar": True, "#boss_hud_padding": True, "#item_name_text_offset": [0, -36.5],
                      "#left_helper_count": 0, "#right_helper_count": 0, "#creative_horse_hearts": False, "#survival_horse_hearts": False, "#horse_hearts_touch": False, **dict(world)}
        self.settle()

    def settle(self, frames=12) -> None:
        jsonui.settle(self.root, self.world, frames)

    def send(self, title: str, subtitle: str = "", frames=12) -> None:
        """Ein Titel kommt an. `frames`: so viele Bilder zeichnet das Gerät, bevor der nächste kommt."""
        self.world |= {"#hud_title_text_string": title, "#hud_subtitle_text_string": subtitle}
        self.settle(frames)

    def bar(self, text: str) -> None:
        jsonui.announce(self.root, "hud_actionbar_text_factory", "hud_actionbar_text", {"$actionbar_text": jsonui.Engine(text), "$actionbar_text_background_alpha": 0.6})
        self.settle()

    def item(self, text: str) -> None:
        self.world["#item_text"] = text
        for node in list(self.root.walk()):
            made = (node.get("control_ids") or {}).get("item_text") if node.name == "item_text_factory" else None
            if made:
                node.children = [jsonui.grow(self.screens, f"item_text@{made.split('@')[-1]}", {}, {}, "hud", node, 1)]
        self.settle()

    def find(self, path: str):
        """Das Element, dessen Pfad so endet."""
        return next((node for node in self.root.walk() if node.path.endswith(path)), None)

    def seen(self, path: str) -> bool:
        """Ist es zu sehen (es selbst und alles, worin es liegt)?"""
        node = found = self.find(path)
        while node and node.visible:
            node = node.parent
        return found is not None and node is None

    def measure(self) -> None:
        jsonui.measure(self.root, (0, 0, self.wide, self.high))

    def paint(self, image: Image.Image, seconds=0.5) -> Image.Image:
        """Malt alles auf `image` (seine Breite bestimmt die Vergrößerung); was auf dem Gerät anders aussähe, als es gemeint ist, steht danach in `problems`."""
        for node in self.root.walk():
            node.clock = seconds
        self.measure()
        painter = jsonui.Painter(self.rp, image.width / self.wide)
        painter.paint(image, self.root)
        self.problems = sorted(line for line in painter.problems | set(jsonui.trouble) if "$hud_player_rend_desktop_offset" not in line)
        jsonui.trouble.clear()
        return image
