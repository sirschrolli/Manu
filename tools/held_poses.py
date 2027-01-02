#!/usr/bin/env python3
"""
Haltungen in fremder Hand ausrechnen (seit 1.0 Beta 12) – für ArmoryModels, CreatorModels und den Aetherit-Stab:

* Stäbe („aufrecht“): senkrecht neben der Figur wie ein Wanderstab, der Kopf oben (Haken, Klinge und Zierde nach vorn), die
  Faust um den Schaft, der Fuß knapp über dem Boden. Gerechnet für den Arm in der Haltung „Gegenstand“ (18° nach vorn); der
  Aetherit-Stab hat dazu eine Haltung beim Ausholen (Arm senkrecht nach oben wie beim Dreizack): hoch erhoben, senkrecht.
* Hellebarde („wie ein Speer“): genauso schräg wie die Speere von Minecraft (Drehung 5/270/-40, Arm in Speerhaltung), die Faust
  an derselben Stelle des Schafts wie beim Eisenspeer. Die Spitze der Speere liegt im Bild oben links, der Kopf der Hellebarde
  (wie bei einem Schwert) oben rechts – darum 90° mehr um Z: 5/270/50.

Die Kette ist die des Spiels (ItemInHandLayer, ItemTransform – siehe tools/item_display_preview.py): Körper, Armgelenk, -90° um X,
180° um Y, (1, 2, -10)/16, dann die Anzeige (Verschiebung, Drehung XYZ, Größe) und -0.5. Die Figur blickt nach +z, oben ist +y.

    python3 tools/held_poses.py --vanilla ENTPACKTE_VANILLA_ASSETS [--preview ORDNER]

Gibt je Gegenstand die Werte für "thirdperson_righthand" aus (links gespiegelt wie bei Minecraft: Drehung um Y und Z umgekehrt).
"""
from __future__ import annotations

import argparse
import json
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import block_preview as bp  # noqa: E402
import item_display_preview as idp  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent
OWN_TEX = ROOT / "src" / "main" / "resources" / "assets"

ENTITY = idp._m_rot("y", 180) @ idp._m_scale(-1, -1, 1) @ idp._m_scale(0.9375, 0.9375, 0.9375) @ idp._m_move(0, -1.501, 0)
UP = np.array([0.0, 1.0, 0.0])
FORWARD = np.array([0.0, 0.0, 1.0])
# die Faust: Mitte des rechten Arms, einen Bildpunkt über seinem Ende (Arm von -2 bis 10, x von -3 bis 1)
FIST = np.array([-1 / 16, 9 / 16, 0.0, 1.0])
# Arm in der Haltung "Gegenstand" (stehend: 0 * 0.5 - 18°), beim Ausholen wie mit dem Dreizack (-180°) und als Speer
# (-90° + 45,8° bei geradem Blick, dazu -0,1 um Y)
ITEM_POSE = (-18.0, 0.0)
THROW_POSE = (-180.0, 0.0)
SPEAR_POSE = (-90.0 + math.degrees(0.8), math.degrees(-0.1))


def arm(pose: tuple[float, float]) -> np.ndarray:
    """Das rechte Armgelenk (ModelPart: verschieben, dann rotationZYX(z, y, x))."""
    xrot, yrot = pose
    m = np.eye(4)
    m[:3, :3] = bp.rot_y(math.radians(yrot)) @ bp.rot_x(math.radians(xrot))
    return ENTITY @ idp._m_move(-5 / 16, 2 / 16, 0) @ m


def hand(pose: tuple[float, float]) -> np.ndarray:
    return arm(pose) @ idp._m_rot("x", -90) @ idp._m_rot("y", 180) @ idp._m_move(1 / 16, 2 / 16, -10 / 16)


def euler_xyz(r: np.ndarray) -> tuple[float, float, float]:
    """Winkel (Grad) mit r = Rx(a) Ry(b) Rz(c) – wie Quaternionf.rotationXYZ."""
    b = math.asin(max(-1.0, min(1.0, r[0, 2])))
    a = math.atan2(-r[1, 2], r[2, 2])
    c = math.atan2(-r[0, 1], r[0, 0])
    return tuple(round(math.degrees(v), 2) for v in (a, b, c))


def vertices(model: dict, vanilla: Path | None) -> np.ndarray:
    pts = []
    for corners, *_ in idp.quads([(model, np.zeros(3))], None, vanilla, {}):
        pts.extend(corners)
    return np.array(pts)


def generated_model(layers: list[str], vanilla: Path | None) -> dict:
    """Ein flaches Bild wie "builtin/generated": je undurchsichtigem Bildpunkt ein Würfel (z 7.5 bis 8.5)."""
    elements = []
    textures = {}
    for i, ref in enumerate(layers):
        textures[f"layer{i}"] = ref
        img = bp.load_texture(ref, vanilla, OWN_TEX).convert("RGBA")
        img = img.crop((0, 0, img.width, img.width))
        px = img.width / 16.0
        alpha = np.array(img)[..., 3]
        for y in range(img.height):
            for x in range(img.width):
                if alpha[y, x] > 0:
                    u0, v0 = x / px, y / px
                    elements.append({"from": [u0, 16 - v0 - 1 / px, 7.5], "to": [u0 + 1 / px, 16 - v0, 8.5],
                                     "faces": {f: {"texture": f"#layer{i}", "uv": [u0, v0, u0 + 1 / px, v0 + 1 / px]}
                                               for f in ("north", "south", "east", "west", "up", "down")}})
    return {"textures": textures, "elements": elements, "display": {}}


def shaft(pts: np.ndarray, axis: np.ndarray) -> tuple[np.ndarray, np.ndarray, float, float]:
    """Achse durch die Mitte (Block 0.5/0.5/0.5) in Richtung {@code axis}; dazu die Seite, zu der der Kopf ausladet, Fuß und Kopf."""
    center = np.array([0.5, 0.5, 0.5])
    lam = (pts - center) @ axis
    lo, hi = float(lam.min()), float(lam.max())
    head = pts[lam > hi - 0.3 * (hi - lo)]
    off = (head - center) - np.outer((head - center) @ axis, axis)
    off[:, 2] = 0.0
    side = np.array([axis[1], -axis[0], 0.0])
    mean = off.mean(axis=0)
    if float(mean @ side) < 0:
        side = -side
    return center, side, lo, hi


def solve_upright(pts, axis, pose, foot=0.06, top=1.95, grip_at=None, scale=None):
    """Senkrecht, Kopf oben, Ausladung nach vorn, die Faust um den Schaft."""
    center, side, lo, hi = shaft(pts, axis)
    w = np.cross(axis, side)
    m = np.column_stack([axis, side, w])
    t_ = np.column_stack([UP, FORWARD, np.cross(UP, FORWARD)])
    h = hand(pose)
    hrot = h[:3, :3]
    # die Figur ist auf 0.9375 verkleinert: Drehung und Maßstab trennen
    k = float(np.cbrt(np.linalg.det(hrot)))
    r = (hrot / k).T @ t_ @ m.T
    fist = (arm(pose) @ FIST)[:3]
    s = scale if scale is not None else (top - foot) / (hi - lo) / k
    lam_g = lo + (fist[1] - foot) / (s * k) if grip_at is None else lo + grip_at * (hi - lo)
    g = center + lam_g * axis
    t = np.linalg.inv(hrot) @ (fist - h[:3, 3]) - r @ (s * (g - 0.5))
    return r, t, s, (lam_g - lo) / (hi - lo)


def display(r, t, s, rotation=None) -> dict:
    rx, ry, rz = rotation if rotation else euler_xyz(r)
    tr = [round(float(v) * 16, 2) for v in t]
    sc = [round(float(s), 3)] * 3
    return {"thirdperson_righthand": {"rotation": [rx, ry, rz], "translation": tr, "scale": sc},
            "thirdperson_lefthand": {"rotation": [rx, -ry, -rz], "translation": tr, "scale": sc}}


def check(r, t, s, pts, pose):
    """Die Lage in der Welt: Fuß, Kopf (Höhe) und wie weit die Achse von der Senkrechten abweicht."""
    h = hand(pose)
    world = (h[:3, :3] @ (t[:, None] + r @ (s * (pts - 0.5)).T)).T + h[:3, 3]
    return world[:, 1].min(), world[:, 1].max(), world


def spear_grip(vanilla: Path):
    """Wo die Faust den Eisenspeer von Minecraft hält: Anteil der Länge vom Ende und der Punkt in der Welt."""
    model = generated_model(["minecraft:item/iron_spear_in_hand"], vanilla)
    pts = vertices(model, vanilla)
    r = idp.euler_xyz(5, 270, -40)
    t = np.array([0, 2, 2]) / 16
    s = np.array([1.7, 1.7, 0.85])
    h = hand(SPEAR_POSE)
    fist = (arm(SPEAR_POSE) @ FIST)[:3]
    # Achse des Bilds (Hauptrichtung) durch den Schwerpunkt – die Spitze liegt bei Minecraft oben links
    c = pts.mean(axis=0)
    _, _, vt = np.linalg.svd(pts - c)
    axis = vt[0] if vt[0][1] > 0 else -vt[0]
    lam = (pts - c) @ axis
    world_of = lambda p: h[:3, :3] @ (t + r @ (s * (p - 0.5))) + h[:3, 3]  # noqa: E731
    best = min(np.linspace(lam.min(), lam.max(), 400), key=lambda l_: float(np.linalg.norm(world_of(c + l_ * axis) - fist)))
    frac = (best - lam.min()) / (lam.max() - lam.min())
    return frac, world_of(c + best * axis), (lam.max() - lam.min()) * 1.7


def solve_spear(pts, axis, frac, grip_world, scale, right_z=0.0):
    """
    Wie der Eisenspeer: Drehung 5/270/-40; ein Modell mit dem Kopf oben rechts (wie ein Schwert) dreht vorher {@code right_z} Grad
    um Z durch die Mitte ("right_rotation" der Anzeige), damit der Kopf wie die Speerspitze oben links liegt.
    """
    r = idp.euler_xyz(5, 270, -40)
    rr = bp.rot_z(math.radians(right_z))
    center = np.array([0.5, 0.5, 0.5])
    lam = (pts - center) @ axis
    lo, hi = float(lam.min()), float(lam.max())
    g = center + (lo + frac * (hi - lo)) * axis
    h = hand(SPEAR_POSE)
    t = np.linalg.inv(h[:3, :3]) @ (grip_world - h[:3, 3]) - r @ (scale * (rr @ (g - 0.5)))
    return r, t, scale


DIAG = np.array([math.sqrt(0.5), math.sqrt(0.5), 0.0])       # senkrecht gebaut, um -45° gekippt (Kopf oben rechts)
DIAG_LEFT = np.array([-math.sqrt(0.5), math.sqrt(0.5), 0.0])  # um +45° gekippt (Kopf oben links)

STAVES = {
    "shepherd_crook": ("kingdomsatwar:item/shepherd_crook_in_hand", DIAG),
    "sea_witch_staff": ("kingdomsatwar:item/sea_witch_staff_in_hand", DIAG),
    "soul_scythe": ("kingdomsatwar:item/soul_scythe_in_hand", DIAG),
    "creator_scepter": ("kingdomsatwar:item/creator_scepter_in_hand", DIAG_LEFT),
}


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--vanilla", type=Path, required=True)
    ap.add_argument("--preview", type=Path)
    args = ap.parse_args()
    out = {}
    previews = []
    for name, (ref, axis) in STAVES.items():
        model = idp.load_model(ref, args.vanilla)
        pts = vertices(model, args.vanilla)
        r, t, s, grip = solve_upright(pts, axis, ITEM_POSE)
        lo, hi, _ = check(r, t, s, pts, ITEM_POSE)
        out[name] = display(r, t, s)
        print(f"{name}: Griff bei {grip:.0%} der Länge, Fuß {lo:.2f}, Kopf {hi:.2f} -> {json.dumps(out[name]['thirdperson_righthand'])}")
        previews.append((name, model, out[name]))
    # der Aetherit-Stab: flaches Bild (zwei Ebenen); ruhend aufrecht, beim Ausholen hoch erhoben
    staff = generated_model(["kingdomsatwar:item/aetherit_staff_archmage", "kingdomsatwar:item/aetherit_staff_archmage_crystal"],
                            args.vanilla)
    pts = vertices(staff, args.vanilla)
    c = pts.mean(axis=0)
    _, _, vt = np.linalg.svd(pts - c)
    axis = vt[0] if vt[0][1] > 0 else -vt[0]
    axis = np.array([axis[0], axis[1], 0.0]) / np.linalg.norm(axis[:2])
    r, t, s, grip = solve_upright(pts, axis, ITEM_POSE, top=1.8)
    lo, hi, _ = check(r, t, s, pts, ITEM_POSE)
    out["aetherit_staff"] = display(r, t, s)
    print(f"aetherit_staff (Achse {np.round(axis, 3)}): Griff bei {grip:.0%}, Fuß {lo:.2f}, Kopf {hi:.2f} -> "
          f"{json.dumps(out['aetherit_staff']['thirdperson_righthand'])}")
    r2, t2, s2, grip2 = solve_upright(pts, axis, THROW_POSE, grip_at=0.42, scale=s)
    lo2, hi2, _ = check(r2, t2, s2, pts, THROW_POSE)
    out["aetherit_staff_casting"] = display(r2, t2, s2)
    print(f"aetherit_staff beim Ausholen: Fuß {lo2:.2f}, Kopf {hi2:.2f} -> {json.dumps(out['aetherit_staff_casting']['thirdperson_righthand'])}")
    previews.append(("aetherit_staff", staff, out["aetherit_staff"]))
    # die Hellebarde wie ein Speer
    frac, grip_world, spear_len = spear_grip(args.vanilla)
    model = idp.load_model("kingdomsatwar:item/steel_halberd_in_hand", args.vanilla)
    pts = vertices(model, args.vanilla)
    lam = (pts - 0.5) @ DIAG
    scale = spear_len / float(lam.max() - lam.min()) * 1.0
    # Rx(5) Ry(270) Rz(-40) Rz(90) = Rx(5) Ry(270) Rz(50): als eine Drehung (eine "right_rotation" schriebe NeoForge als
    # "left_rotation", die das Spiel nicht liest)
    r, t, s = solve_spear(pts, DIAG, frac, grip_world, scale, right_z=90.0)
    out["steel_halberd"] = display(r, t, s, rotation=(5, 270, 50))
    print(f"Eisenspeer: Faust bei {frac:.0%} vom Ende, Länge {spear_len:.2f}; steel_halberd (Größe {s:.3f}) -> "
          f"{json.dumps(out['steel_halberd']['thirdperson_righthand'])}")
    if args.preview:
        args.preview.mkdir(parents=True, exist_ok=True)
        for name, model, disp in previews:
            m = dict(model)
            m["display"] = {**model.get("display", {}), **disp}
            layers = [(m, np.zeros(3))]
            pose_note = SPEAR_POSE if name == "steel_halberd" else ITEM_POSE
            side = third_person(layers, args.vanilla, (-3.2, 1.0, 0.0), pose_note)
            back = third_person(layers, args.vanilla, (-1.2, 1.9, -3.4), pose_note)
            sheet = Image.new("RGBA", (800, 400))
            sheet.paste(side, (0, 0))
            sheet.paste(back, (400, 0))
            sheet.save(args.preview / f"{name}.png")
    json.dump(out, sys.stdout if not args.preview else open(args.preview / "displays.json", "w"), indent=1)
    print()


def third_person(layers, vanilla, cam_pos, pose, width: int = 400, height: int = 400) -> Image.Image:
    """Wie item_display_preview.third_person, aber mit beliebiger Armhaltung."""
    canvas = Image.new("RGBA", (width, height), (120, 160, 210, 255))
    items = []
    for part, (pivot, corner, size, color) in idp.PLAYER.items():
        m = ENTITY @ idp._m_move(*(np.array(pivot) / 16.0))
        if part == "right_arm":
            m = arm(pose)
        tex = Image.new("RGBA", (16, 16), color + (255,))
        f = np.array(corner, dtype=float)
        to = f + np.array(size, dtype=float)
        for face in bp.NORMALS:
            corners = [(m @ np.append(p / 16.0, 1.0))[:3] for p in bp.face_corners(f, to, face)]
            n = m[:3, :3] @ np.array(bp.NORMALS[face], dtype=float)
            n = n / (np.linalg.norm(n) or 1.0)
            near = max(bp.NORMALS, key=lambda k: float(np.dot(bp.NORMALS[k], n)))
            items.append((corners, tex, (0, 0, 16, 16), idp.SHADE[near], 0, n))
    h = hand(pose)
    for corners, tex, uv, light, uvrot, n in idp.quads(layers, "thirdperson_righthand", vanilla, {}):
        world = [(h @ np.append(p, 1.0))[:3] for p in corners]
        nw = h[:3, :3] @ n
        nw = nw / (np.linalg.norm(nw) or 1.0)
        near = max(bp.NORMALS, key=lambda k: float(np.dot(bp.NORMALS[k], nw)))
        items.append((world, tex, uv, idp.SHADE[near] if light < 0.999 else light, uvrot, nw))
    # Boden
    eye = np.array(cam_pos, dtype=float)
    look = np.array([0, 1.0, 0])
    forward = look - eye
    forward /= np.linalg.norm(forward)
    right = np.cross(forward, [0, 1, 0])
    right /= np.linalg.norm(right)
    up = np.cross(right, forward)
    f = 1.0 / math.tan(math.radians(60) / 2)

    def project(p):
        d = p - eye
        c = np.array([d @ right, d @ up, -(d @ forward)])
        if c[2] >= -0.01:
            return None
        return (width / 2 + (c[0] / -c[2]) * f * width / 2, height / 2 - (c[1] / -c[2]) * f * height / 2, c[2])

    idp.paint(canvas, items, project, lambda n, c: float(np.dot(n, eye - np.mean(c, axis=0))) > 1e-6)
    # die Bodenlinie (y = 0) zur Orientierung
    a, b = project(np.array([-1.5, 0.0, -1.5])), project(np.array([1.5, 0.0, 1.5]))
    if a and b:
        from PIL import ImageDraw
        ImageDraw.Draw(canvas).line([(a[0], a[1]), (b[0], b[1])], fill=(40, 90, 40, 255), width=3)
    return canvas


if __name__ == "__main__":
    main()
