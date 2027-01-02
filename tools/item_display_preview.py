#!/usr/bin/env python3
"""
Vorschau, wie ein Gegenstand gezeigt und gehalten wird – ohne Minecraft zu starten: im Inventar (GUI, wie im Spiel ohne
Perspektive) und in der rechten Hand aus eigener Sicht (Blickfeld 70°, Bild 16:9, die Hand rechts unten wie im Spiel:
erst um (0.56, -0.52, -0.72) verschoben, dann die Anzeige-Transformation des Modells). Dazu der Block selbst aus zwei
Blickwinkeln. Liest die Gegenstandsdefinition (items/NAME.json) mit "model" und "composite" (samt "transformation"),
die Blockmodelle samt Eltern (Elemente, Texturen, "display") – eigene aus src/generated und src/main, Vanilla aus --vanilla.

    python3 tools/item_display_preview.py ITEM AUSGABE.png --vanilla PFAD   # ITEM z. B. tent

Die Schattierung ist vereinfacht (nach der Seite, der eine Fläche am nächsten zeigt) – für Lage und Größe genügt das.
"""
from __future__ import annotations

import argparse
import json
import math
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

import block_preview as bp

ROOT = Path(__file__).resolve().parent.parent
GEN = ROOT / "src" / "generated" / "resources" / "assets"
OWN = ROOT / "src" / "main" / "resources" / "assets"

SHADE = {"up": 1.0, "down": 0.5, "north": 0.8, "south": 0.8, "west": 0.6, "east": 0.6}


def load_model(ref: str, vanilla: Path | None) -> dict:
    """Ein Modell mit allem, was es von seinen Eltern erbt (Elemente, Texturen, display)."""
    ns, _, path = ref.partition(":") if ":" in ref else ("minecraft", ":", ref)
    candidates = [GEN / ns / "models" / f"{path}.json", OWN / ns / "models" / f"{path}.json"]
    if vanilla:
        candidates.append(vanilla / "assets" / ns / "models" / f"{path}.json")
    for file in candidates:
        if file.exists():
            model = json.loads(file.read_text())
            break
    else:
        return {}
    parent = model.get("parent")
    if parent:
        base = load_model(parent, vanilla)
        merged = {"textures": {**base.get("textures", {}), **model.get("textures", {})},
                  "display": {**base.get("display", {}), **model.get("display", {})},
                  "elements": model.get("elements", base.get("elements", []))}
        return merged
    return {"textures": model.get("textures", {}), "display": model.get("display", {}), "elements": model.get("elements", [])}


def item_layers(item: str, vanilla: Path | None) -> list[tuple[dict, np.ndarray]]:
    """(Modell, Verschiebung in Blöcken) je Schicht des Gegenstands."""
    ns, _, name = item.partition(":") if ":" in item else ("kingdomsatwar", ":", item)
    definition = json.loads((GEN / ns / "items" / f"{name}.json").read_text())["model"]
    out = []

    def walk(node: dict) -> None:
        kind = node.get("type", "").replace("minecraft:", "")
        if kind == "composite":
            for child in node["models"]:
                walk(child)
        elif kind == "model":
            shift = np.array(node.get("transformation", {}).get("translation", [0, 0, 0]), dtype=float)
            out.append((load_model(node["model"], vanilla), shift))
        else:
            raise ValueError(f"Gegenstandsmodell {kind!r} wird hier nicht gezeigt")
    walk(definition)
    return out


def euler_xyz(rx: float, ry: float, rz: float) -> np.ndarray:
    """Wie Quaternionf.rotationXYZ: erst um Z, dann Y, dann X."""
    return bp.rot_x(math.radians(rx)) @ bp.rot_y(math.radians(ry)) @ bp.rot_z(math.radians(rz))


def quads(layers: list[tuple[dict, np.ndarray]], context: str | None, vanilla: Path | None,
          cache: dict) -> list[tuple[list[np.ndarray], Image.Image, tuple, float, int]]:
    """Alle Flächen in Blockeinheiten, nach der Anzeige-Transformation {@code context} (oder unverändert)."""
    out = []
    for model, shift in layers:
        display = model.get("display", {}).get(context, {}) if context else {}
        if context and context.endswith("lefthand") and context not in model.get("display", {}):
            display = model.get("display", {}).get(context.replace("lefthand", "righthand"), {})
        t = np.array(display.get("translation", [0, 0, 0]), dtype=float) / 16.0
        rx, ry, rz = display.get("rotation", [0, 0, 0])
        if context and context.endswith("lefthand"):
            # wie ItemTransform.apply für die linke Hand: gespiegelt (Drehung um Y und Z, Verschiebung in X umgekehrt)
            t[0], ry, rz = -t[0], -ry, -rz
        r = euler_xyz(rx, ry, rz)
        s = np.array(display.get("scale", [1, 1, 1]), dtype=float)
        textures = model.get("textures", {})
        for e in model.get("elements", []):
            f = np.array(e["from"], dtype=float)
            to = np.array(e["to"], dtype=float)
            m, origin = bp.element_rotation(e.get("rotation"))
            for face, spec in e.get("faces", {}).items():
                corners = [m @ (p - origin) + origin for p in bp.face_corners(f, to, face)]
                corners = [p / 16.0 + shift for p in corners]
                if context:
                    corners = [t + r @ (s * (p - 0.5)) for p in corners]
                n = (r if context else np.eye(3)) @ (m @ np.array(bp.NORMALS[face], dtype=float))
                near = max(bp.NORMALS, key=lambda k: float(np.dot(bp.NORMALS[k], n)))
                light = 1.0 if e.get("light_emission", 0) >= 12 else SHADE[near]
                ref = bp.resolve(textures, spec.get("texture", ""))
                if ref not in cache:
                    cache[ref] = bp.load_texture(ref, vanilla, OWN)
                uv = spec.get("uv") or bp.default_uv(e["from"], e["to"], face)
                out.append((corners, cache[ref], uv, light, spec.get("rotation", 0), n))
    return out


def paint(canvas: Image.Image, items: list, project, facing) -> None:
    """
    Maler-Algorithmus: projiziert (x, y, Tiefe), zeichnet von hinten nach vorn; Flächen, die {@code facing(Normale, Ecken)}
    als abgewandt erkennt, fallen weg.
    """
    drawn = []
    for corners, tex, uv, light, uvrot, n in items:
        if not facing(n, corners):
            continue
        pts = [project(p) for p in corners]
        if any(p is None for p in pts):
            continue
        drawn.append((sum(p[2] for p in pts) / 4, pts, tex, uv, light, uvrot))
    for _, pts, tex, uv, light, uvrot in sorted(drawn, key=lambda d: d[0]):
        xs = [p[0] for p in pts]
        ys = [p[1] for p in pts]
        bx0, by0 = max(0, int(math.floor(min(xs)))), max(0, int(math.floor(min(ys))))
        bx1, by1 = min(canvas.width, int(math.ceil(max(xs))) + 1), min(canvas.height, int(math.ceil(max(ys))) + 1)
        if bx1 <= bx0 or by1 <= by0:
            continue
        res = tex.width / 16.0
        u0, v0, u1, v1 = (c * res for c in uv)
        dst = [(u0, v0), (u1, v0), (u1, v1), (u0, v1)]
        for _ in range(int(uvrot) // 90):
            dst = dst[1:] + dst[:1]
        local = [(p[0] - bx0, p[1] - by0) for p in pts]
        try:
            coeffs = bp.homography(local, dst)
        except np.linalg.LinAlgError:
            continue
        img = tex
        if light < 0.999:
            arr = np.array(tex, dtype=np.float32)
            arr[..., :3] *= light
            img = Image.fromarray(arr.clip(0, 255).astype(np.uint8), "RGBA")
        warped = img.transform((bx1 - bx0, by1 - by0), Image.PERSPECTIVE, coeffs, Image.NEAREST, fillcolor=(0, 0, 0, 0))
        canvas.alpha_composite(bp.clip(warped, local), (bx0, by0))


def gui_view(layers, vanilla, cache, size: int = 256) -> Image.Image:
    canvas = Image.new("RGBA", (size, size), (139, 139, 139, 255))
    d = ImageDraw.Draw(canvas)
    d.rectangle([0, 0, size - 1, size - 1], outline=(55, 55, 55, 255))
    scale = size  # ein Feld (16 Pixel) = 1 Block

    def project(p):
        return (size / 2 + p[0] * scale, size / 2 - p[1] * scale, p[2])
    paint(canvas, quads(layers, "gui", vanilla, cache), project, lambda n, c: n[2] > 1e-6)
    return canvas


def first_person(layers, vanilla, cache, width: int = 800, height: int = 450, left: bool = False) -> Image.Image:
    canvas = Image.new("RGBA", (width, height), (120, 160, 210, 255))
    d = ImageDraw.Draw(canvas)
    d.rectangle([0, int(height * 0.62), width, height], fill=(96, 140, 72, 255))
    d.line([(width / 2 - 8, height / 2), (width / 2 + 8, height / 2)], fill=(255, 255, 255, 255))
    d.line([(width / 2, height / 2 - 8), (width / 2, height / 2 + 8)], fill=(255, 255, 255, 255))
    f = 1.0 / math.tan(math.radians(70) / 2)
    aspect = width / height
    side = -1.0 if left else 1.0
    arm = np.array([0.56 * side, -0.52, -0.72])
    items = []
    for corners, tex, uv, light, uvrot, n in quads(layers, "firstperson_lefthand" if left else "firstperson_righthand", vanilla, cache):
        items.append(([arm + p for p in corners], tex, uv, light, uvrot, n))

    def project(p):
        if p[2] >= -0.01:
            return None
        x = (p[0] / -p[2]) * f / aspect
        y = (p[1] / -p[2]) * f
        return (width / 2 + x * width / 2, height / 2 - y * height / 2, p[2])
    paint(canvas, items, project, lambda n, c: float(np.dot(n, np.mean(c, axis=0))) < -1e-6)
    return canvas


def _m_rot(axis: str, deg: float) -> np.ndarray:
    m = np.eye(4)
    m[:3, :3] = {"x": bp.rot_x, "y": bp.rot_y, "z": bp.rot_z}[axis](math.radians(deg))
    return m


def _m_move(x: float, y: float, z: float) -> np.ndarray:
    m = np.eye(4)
    m[:3, 3] = (x, y, z)
    return m


def _m_scale(x: float, y: float, z: float) -> np.ndarray:
    return np.diag([x, y, z, 1.0])


# Spielermodell (Pixel, y nach unten): Teil -> (Drehpunkt, Ecke, Größe, Farbe)
PLAYER = {
    "head": ((0, 0, 0), (-4, -8, -4), (8, 8, 8), (214, 170, 130)),
    "body": ((0, 0, 0), (-4, 0, -2), (8, 12, 4), (47, 80, 166)),
    "right_arm": ((-5, 2, 0), (-3, -2, -2), (4, 12, 4), (60, 96, 180)),
    "left_arm": ((5, 2, 0), (-1, -2, -2), (4, 12, 4), (60, 96, 180)),
    "right_leg": ((-1.9, 12, 0), (-2, 0, -2), (4, 12, 4), (70, 70, 80)),
    "left_leg": ((1.9, 12, 0), (-2, 0, -2), (4, 12, 4), (70, 70, 80)),
}


def third_person(layers, vanilla, cache, cam_pos, width: int = 400, height: int = 400) -> Image.Image:
    """
    Ein Spieler (nach Süden blickend, rechter Arm in Haltung "Gegenstand", also 18° nach vorn) hält den Gegenstand in der
    rechten Hand – Kette wie im Spiel: Körper (180° gedreht, gespiegelt, 0.9375), Armgelenk, -90° um X, 180° um Y,
    (1, 2, -10)/16, dann die Anzeige-Transformation "thirdperson_righthand". Kamera bei {@code cam_pos}, Blick auf die Brust.
    """
    canvas = Image.new("RGBA", (width, height), (120, 160, 210, 255))
    entity = _m_rot("y", 180) @ _m_scale(-1, -1, 1) @ _m_scale(0.9375, 0.9375, 0.9375) @ _m_move(0, -1.501, 0)
    items = []
    # der Spieler aus einfarbigen Quadern
    for part, (pivot, corner, size, color) in PLAYER.items():
        m = entity @ _m_move(*(np.array(pivot) / 16.0))
        if part == "right_arm":
            m = m @ _m_rot("x", -18)
        tex = Image.new("RGBA", (16, 16), color + (255,))
        f = np.array(corner, dtype=float)
        to = f + np.array(size, dtype=float)
        for face in bp.NORMALS:
            corners = [(m @ np.append(p / 16.0, 1.0))[:3] for p in bp.face_corners(f, to, face)]
            n = m[:3, :3] @ np.array(bp.NORMALS[face], dtype=float)
            n = n / (np.linalg.norm(n) or 1.0)
            near = max(bp.NORMALS, key=lambda k: float(np.dot(bp.NORMALS[k], n)))
            items.append((corners, tex, (0, 0, 16, 16), SHADE[near], 0, n))
    hand = entity @ _m_move(-5 / 16, 2 / 16, 0) @ _m_rot("x", -18) @ _m_rot("x", -90) @ _m_rot("y", 180) @ _m_move(1 / 16, 2 / 16, -10 / 16)
    for corners, tex, uv, light, uvrot, n in quads(layers, "thirdperson_righthand", vanilla, cache):
        world = [(hand @ np.append(p, 1.0))[:3] for p in corners]
        nw = hand[:3, :3] @ n
        nw = nw / (np.linalg.norm(nw) or 1.0)
        near = max(bp.NORMALS, key=lambda k: float(np.dot(bp.NORMALS[k], nw)))
        items.append((world, tex, uv, SHADE[near] if light < 0.999 else light, uvrot, nw))
    # Kamera: Blick von cam_pos auf (0, 1.2, 0)
    eye = np.array(cam_pos, dtype=float)
    forward = np.array([0, 1.2, 0]) - eye
    forward /= np.linalg.norm(forward)
    right = np.cross(forward, [0, 1, 0])
    right /= np.linalg.norm(right)
    up = np.cross(right, forward)
    f = 1.0 / math.tan(math.radians(50) / 2)

    def to_cam(p):
        d = p - eye
        return np.array([d @ right, d @ up, -(d @ forward)])

    def project(p):
        c = to_cam(p)
        if c[2] >= -0.01:
            return None
        return (width / 2 + (c[0] / -c[2]) * f * width / 2, height / 2 - (c[1] / -c[2]) * f * height / 2, c[2])

    def facing(n, corners):
        center = np.mean(corners, axis=0)
        return float(np.dot(n, eye - center)) > 1e-6
    paint(canvas, items, project, facing)
    return canvas


def world_view(layers, vanilla, cache, yaw: float, pitch: float, size: int = 320) -> Image.Image:
    """Der Block (alle Schichten in Blockeinheiten) von schräg oben, orthografisch."""
    canvas = Image.new("RGBA", (size, size), (38, 40, 46, 255))
    cam = bp.rot_x(math.radians(pitch)) @ bp.rot_y(math.radians(yaw))
    all_quads = quads(layers, None, vanilla, cache)
    pts = [p for q in all_quads for p in q[0]]
    center = np.mean(pts, axis=0) if pts else np.zeros(3)
    scale = size / 2.6

    def project(p):
        c = cam @ (p - center)
        return (size / 2 + c[0] * scale, size / 2 - c[1] * scale, c[2])
    paint(canvas, all_quads, project, lambda n, c: (cam @ n)[2] > 1e-6)
    return canvas


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("item")
    ap.add_argument("out")
    ap.add_argument("--vanilla", type=Path)
    args = ap.parse_args()
    cache: dict = {}
    layers = item_layers(args.item, args.vanilla)
    gui = gui_view(layers, args.vanilla, cache)
    fp = first_person(layers, args.vanilla, cache)
    fpl = first_person(layers, args.vanilla, cache, left=True)
    w1 = world_view(layers, args.vanilla, cache, 35, 25)
    w2 = world_view(layers, args.vanilla, cache, 215, 20)
    t1 = third_person(layers, args.vanilla, cache, (-1.6, 1.9, 2.6))
    t2 = third_person(layers, args.vanilla, cache, (-2.4, 1.8, -1.8))
    sheet = Image.new("RGBA", (800 + 256 + 30 + 420, 450 * 2 + 20), (20, 22, 26, 255))
    sheet.paste(fp, (0, 0))
    sheet.paste(fpl, (0, 470))
    sheet.paste(gui, (820, 0))
    sheet.paste(w1.resize((256, 256)), (820, 276))
    sheet.paste(w2.resize((256, 256)), (820, 552))
    sheet.paste(t1, (1096, 0))
    sheet.paste(t2, (1096, 470))
    sheet.save(args.out)


if __name__ == "__main__":
    main()
