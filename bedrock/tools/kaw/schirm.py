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

ZERO = {"kaw:held": "l0000a0x1000h000k00r00t0000", "kaw:magie": "a0x1000s0000mana"}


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


def magic(share: float, rest: float, ability: str, text: str) -> str:
    """Das Feld „kaw:magie“ wie in scripts/hero/hud.js."""
    gone = lambda s: f"{round(1000 - 1000 * s):04d}"  # noqa: E731
    return f"a1x{gone(share)}s{gone(rest)}{ability.ljust(16, '.')}{text}{' ' * (28 - len(text.encode()))}"


class Screen:
    """`kind`: „tastatur“ (auch Gamepad), „tippen“ (Leiste in der Mitte, mit dem Finger) oder „handy“ (Herzen oben links)."""

    def __init__(self, rp, vanilla, wide=960, high=540, kind="tastatur"):
        self.rp, self.vanilla, self.wide, self.high = Path(rp), Path(vanilla), wide, high
        self.screens, self.problems = jsonui.Screens(self.vanilla / "ui", self.rp / "ui"), []
        self.root = jsonui.grow(self.screens, "bild@hud.root_panel", {"size": ["100%", "100%"]}, {}, "hud")
        for node in self.root.walk():
            if node.name.startswith("layout_customization"):                       # Mojangs Fenster zum Verschieben der Leisten
                node.own["visible"], node.own["bindings"] = False, []
        off = dict.fromkeys(("#interact_visible", "#hotbar_no_xp_bar", "#hotbar_with_locator_bar", "#hotbar_visible_not_centered_resizable", "#boss_hud_touch_padding", "#emote_tips_visible",
                             "#auto_save_animation_visible", "#paper_doll_visible", "#editor_chat_layout_active"), False)
        self.world = {**off, "#hud_title_text_string": "", "#hud_subtitle_text_string": "", "#item_text": "", "#gamertag": "", "#show_survival_ui": True, "#is_armor_visible": True,
                      "#hud_visible_centered": kind == "tastatur", "#hud_visible_centered_touch": kind == "tippen", "#hud_visible_not_centered": kind == "handy",
                      "#hotbar_visible_not_centered": kind == "handy", "#hotbar_with_xp_bar": True, "#boss_hud_padding": True, "#item_name_text_offset": [0, -36.5],
                      "#left_helper_count": 0, "#right_helper_count": 0}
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
