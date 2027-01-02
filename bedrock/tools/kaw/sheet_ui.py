"""Das Heldenblatt: links steht der Held selbst (mit allem, was er trägt), daneben Kacheln zu allem, was zu ihm gehört, rechts sein Stand und seine Werte – das
Fenster, das in Java auf der Heldentaste liegt.

    list(player, { …, sheet: true, middle: Name und Stufe })        core/menu.js; bis zu acht Einträge, dazu `middle` unter der Figur"""
from PIL import Image, ImageDraw, ImageFilter

from .hero_ui import FLAT, SIDE, WINDOW, corners, golden, mix, save, side_column

HOME = "textures/kaw/gui/fenster"
#: Bühne des Helden, Größe seines Felds (er selbst ist knapp doppelt so hoch), wo sein Scheitel ist; Kacheln: linke obere Ecke, Abstand, Spalten, Zahl
STAGE, FIGURE, HEAD = (5, 5, 116, 206), 62, 34
START, STEP, ACROSS, TILES = (124, 5), (59, 52), 2, 8


def art(ctx, bar: int, tile: tuple) -> None:
    base, pen = golden()
    wide, high = WINDOW
    x0, y0, w, h = (v * FLAT for v in STAGE)
    back = Image.new("RGB", (1, h))
    for y in range(h):
        back.putpixel((0, y), mix((66, 50, 96), (22, 17, 36), (y / h) ** 0.75))
    base.paste(back.resize((w, h)), (x0, y0))
    # Licht von oben auf den Helden und das Podest, auf dem er steht
    middle, foot = x0 + w // 2, round((HEAD + FIGURE * 1.93) * FLAT)
    glow = Image.new("L", (base.width // 4, base.height // 4))
    ImageDraw.Draw(glow).polygon([(middle / 4 - 9, 0), (middle / 4 + 9, 0), (middle / 4 + 25, foot / 4), (middle / 4 - 25, foot / 4)], fill=96)
    ImageDraw.Draw(glow).ellipse((middle / 4 - 25, foot / 4 - 5, middle / 4 + 25, foot / 4 + 7), fill=140)
    glow = glow.filter(ImageFilter.GaussianBlur(4)).resize(base.size, Image.BICUBIC)
    glow.paste(0, (x0 + w, 0, base.width, base.height))
    glow.paste(0, (0, y0 + h, base.width, base.height))
    base.paste(Image.new("RGB", base.size, (250, 214, 140)), (0, 0), glow.point(lambda v: v // 3))
    pen = ImageDraw.Draw(base)
    for i, (r, deep, color) in enumerate(((86, 14, (52, 41, 74)), (78, 11, (84, 66, 112)), (70, 8, (62, 49, 88)))):
        pen.ellipse((middle - r, foot - deep + 2 - i * 3, middle + r, foot + deep + 2 - i * 3), fill=color)
    shade = Image.new("L", (30, 7))
    ImageDraw.Draw(shade).ellipse((3, 1, 26, 5), fill=170)
    shade = shade.filter(ImageFilter.GaussianBlur(1)).resize((104, 24), Image.BICUBIC)
    base.paste(Image.new("RGB", shade.size, (15, 11, 26)), (middle - 52, foot - 16), shade)
    pen = ImageDraw.Draw(base)
    pen.rectangle((x0 + 4, y0 + h - 46, x0 + w - 5, y0 + h - 5), fill=(20, 15, 32), outline=(104, 78, 40))       # Name und Stufe
    # die Kacheln liegen in einem Regal
    side = SIDE[0] * FLAT - 3
    pen.rectangle((x0 + w, 6, side - 3, (bar - 3) * FLAT), fill=(20, 16, 32))
    pen.line((x0 + w, 6, x0 + w, (bar - 3) * FLAT), fill=(120, 88, 38))
    for i in range(TILES):
        x, y = START[0] + i % ACROSS * STEP[0], START[1] + i // ACROSS * STEP[1]
        pen.rounded_rectangle((x * FLAT, y * FLAT, (x + tile[0]) * FLAT - 1, (y + tile[1]) * FLAT - 1), radius=5, fill=(26, 20, 41), outline=(44, 35, 66))
    side_column(pen)
    pen.rectangle((6, (bar - 3) * FLAT, side - 3, high * FLAT - 7), fill=(30, 23, 46))
    pen.line((6, (bar - 3) * FLAT, side - 3, (bar - 3) * FLAT), fill=(120, 88, 38))
    pen.rectangle((side, 28 * FLAT + 1, wide * FLAT - 7, high * FLAT - 7), fill=(24, 19, 38))                     # rechts nur Text: ohne die Felder des Talentbaums
    corners(pen)
    save(ctx, "blatt", base, HOME)


def page(scroll: dict, tile: tuple) -> dict:
    corner = {"anchor_from": "top_left", "anchor_to": "top_left"}
    tiles = [{f"kachel{i}@kaw_gitter.kachel": {"collection_index": 1 + i, "$t": list(tile), "offset": [START[0] + i % ACROSS * STEP[0], START[1] + i // ACROSS * STEP[1]],
                                               "$kuerzel": f"button.slot{i + 1}", "$ohne_kuerzel": False, "$ziffer": f"§7{i + 1}"}} for i in range(TILES)]
    return {"heldenblatt": {"type": "panel", "size": list(WINDOW), "controls": [
        {"grund@kaw_gitter.bild": {"size": ["100%", "100%"], "texture": f"{HOME}/blatt", "layer": 0}},
        {"buehne": {"type": "panel", "size": [STAGE[2], STAGE[3] - 25], "layer": 1, "clips_children": True, **corner, "offset": list(STAGE[:2]), "controls": [
            {"held": {"type": "panel", "size": [FIGURE, FIGURE], "anchor_from": "top_middle", "anchor_to": "top_middle", "offset": [0, HEAD - STAGE[1]], "controls": [
                {"figur": {"type": "custom", "renderer": "live_player_renderer", "property_bag": {"#look_at_cursor": True}, "layer": 8}}]}}]}},
        {"kopf@kaw_gitter.kopf": {"layer": 14}},
        {"ruhe@kaw_gitter.ruhe": {"layer": 1}},
        {"text@common.scrolling_panel": {**scroll, **corner, "size": [153, 208], "offset": [243, 32], "layer": 12, "$scrolling_content": "kaw_gitter.langtext"}},
        {"leiste@kaw_menue.leiste": {"layer": 13}},
        {"plaetze": {"type": "collection_panel", "size": ["100%", "100%"], "collection_name": "form_buttons", "layer": 13, "controls": [
            *tiles,
            {"schild": {"type": "panel", "size": [STAGE[2] - 6, 20], **corner, "offset": [STAGE[0] + 3, STAGE[1] + STAGE[3] - 22], "collection_index": 1 + TILES, "controls": [
                {"wort@kaw_gitter.knopftext": {"color": [1, 1, 1], "size": ["100%", "default"], "font_scale_factor": 0.8, "text_alignment": "center", "shadow": True, "anchor_from": "center", "anchor_to": "center"}}]}}]}}]}}
