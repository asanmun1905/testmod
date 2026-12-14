#!/usr/bin/env python3
"""
Herramienta de desarrollo: convierte SVGs locales de aon_svg/ en plantillas JSON
normalizadas (polilíneas en [-1, 1] con +v hacia arriba) para el reconocedor de AonDor.

No empaqueta los SVG en el mod. Permite también conservar/añadir plantillas propias.
Uso: python tools/svg_to_aon_json.py [carpeta_svg] [carpeta_salida]
"""
import json
import math
import pathlib
import re
import sys
import xml.etree.ElementTree as ET

# Metadatos documentados del dossier (glosa, modo de activación, efecto, coste base)
AON_META = {
    "ehe":  {"gloss": "Fuego / Calor", "effect": "fire_column", "activation": "AUTO", "mana": 45.0, "learned": False, "sizeTo": "diameter", "rotTo": "direction"},
    "daa":  {"gloss": "Energía / Explosión", "effect": "light_burst", "activation": "AUTO", "mana": 55.0, "learned": False, "sizeTo": "power", "rotTo": "direction"},
    "edo":  {"gloss": "Protección / Escudo", "effect": "light_wall", "activation": "AUTO", "mana": 40.0, "learned": False, "sizeTo": "width", "rotTo": "facing"},
    "ashe": {"gloss": "Luz / Iluminación", "effect": "cool_light", "activation": "TOCAR_CENTRO", "mana": 20.0, "learned": False, "sizeTo": "radius", "rotTo": "none"},
    "tia":  {"gloss": "Viaje / Teletransporte", "effect": "teleport", "activation": "TOCAR_CENTRO", "mana": 70.0, "learned": True, "sizeTo": "distance", "rotTo": "heading"},
    "ien":  {"gloss": "Sabiduría / Curación", "effect": "heal", "activation": "AUTO", "mana": 50.0, "learned": True, "sizeTo": "potency", "rotTo": "none"},
    "rao":  {"gloss": "Espíritu / Amplificación", "effect": "amplify", "activation": "AUTO", "mana": 60.0, "learned": True, "sizeTo": "boost", "rotTo": "none"},
    "ene":  {"gloss": "Razón / Enlace", "effect": "link_timing", "activation": "AUTO", "mana": 30.0, "learned": True, "sizeTo": "none", "rotTo": "none"},
    "omi":  {"gloss": "Amor / Afecto", "effect": "calm_link", "activation": "AUTO", "mana": 30.0, "learned": True, "sizeTo": "potency", "rotTo": "none"},
    "shao": {"gloss": "Transformación / Ilusión", "effect": "illusion", "activation": "AUTO", "mana": 45.0, "learned": True, "sizeTo": "scale", "rotTo": "none"},
    "ala":  {"gloss": "Belleza", "effect": "minor_aura", "activation": "AUTO", "mana": 20.0, "learned": False, "sizeTo": "radius", "rotTo": "none"},
    "aon":  {"gloss": "Primero / Origen", "effect": "dor_pulse", "activation": "AUTO", "mana": 25.0, "learned": False, "sizeTo": "radius", "rotTo": "none"},
    "dii":  {"gloss": "Bosque / Madera", "effect": "growth", "activation": "AUTO", "mana": 35.0, "learned": False, "sizeTo": "radius", "rotTo": "none"},
    "eno":  {"gloss": "Agua / Río", "effect": "water_surge", "activation": "AUTO", "mana": 35.0, "learned": False, "sizeTo": "radius", "rotTo": "direction"},
    "mea":  {"gloss": "Valle / Fertilidad", "effect": "life_bloom", "activation": "AUTO", "mana": 35.0, "learned": False, "sizeTo": "radius", "rotTo": "none"},
    "rii":  {"gloss": "Riqueza / Metal", "effect": "ore_sense", "activation": "AUTO", "mana": 35.0, "learned": False, "sizeTo": "radius", "rotTo": "none"},
}

def parse_transform(attr):
    if not attr:
        return 1.0, 0.0, 0.0, 1.0, 0.0, 0.0
    m = re.search(r"translate\(\s*([^,\s)]+)[,\s]*([^)]*)\)", attr)
    if m:
        tx = float(m.group(1))
        ty = float(m.group(2)) if m.group(2) else 0.0
        return 1.0, 0.0, 0.0, 1.0, tx, ty
    m = re.search(r"matrix\(\s*([^)]+)\)", attr)
    if m:
        vals = [float(x) for x in re.split(r"[,\s]+", m.group(1).strip())]
        if len(vals) == 6:
            return tuple(vals)
    return 1.0, 0.0, 0.0, 1.0, 0.0, 0.0


def apply_tf(pt, tf):
    a, b, c, d, e, f = tf
    x, y = pt
    return (a * x + c * y + e, b * x + d * y + f)


def parse_path_d(d_str):
    # Development dependency only: pip install svgpathtools
    from svgpathtools import Line, parse_path
    for path in parse_path(d_str).continuous_subpaths():
        if not path:
            continue
        points = [path.start]
        for segment in path:
            steps = 1 if isinstance(segment, Line) else 24
            points.extend(segment.point(i / steps) for i in range(1, steps + 1))
        yield [(p.real, p.imag) for p in points]


def extract_svg_strokes(svg_path):
    tree = ET.parse(svg_path)
    root = tree.getroot()
    strokes = []

    def walk(elem, tf):
        tag = elem.tag.split("}")[-1]
        if tag in ("defs", "clipPath", "mask", "metadata", "symbol") or elem.get("display") == "none" or "display:none" in elem.get("style", "").replace(" ", ""):
            return
        a, b, c, d, x, y = tf
        A, B, C, D, X, Y = parse_transform(elem.get("transform"))
        combined = (a*A+c*B, b*A+d*B, a*C+c*D, b*C+d*D, a*X+c*Y+x, b*X+d*Y+y)
        if tag == "path":
            for s in parse_path_d(elem.attrib.get("d", "")):
                strokes.append([apply_tf(p, combined) for p in s])
        elif tag == "line":
            x1 = float(elem.attrib.get("x1", 0))
            y1 = float(elem.attrib.get("y1", 0))
            x2 = float(elem.attrib.get("x2", 0))
            y2 = float(elem.attrib.get("y2", 0))
            strokes.append([apply_tf((x1, y1), combined), apply_tf((x2, y2), combined)])
        elif tag == "rect":
            x = float(elem.attrib.get("x", 0))
            y = float(elem.attrib.get("y", 0))
            w = float(elem.attrib.get("width", 0))
            h = float(elem.attrib.get("height", 0))
            if w > 0 and h > 0:
                pts = [(x, y), (x + w, y), (x + w, y + h), (x, y + h), (x, y)]
                strokes.append([apply_tf(p, combined) for p in pts])
        elif tag == "circle":
            cx = float(elem.attrib.get("cx", 0))
            cy = float(elem.attrib.get("cy", 0))
            r = float(elem.attrib.get("r", 0))
            if r > 0:
                pts = [(cx + r * math.cos(2 * math.pi * k / 20), cy + r * math.sin(2 * math.pi * k / 20)) for k in range(21)]
                strokes.append([apply_tf(p, combined) for p in pts])
        elif tag == "ellipse":
            cx = float(elem.attrib.get("cx", 0))
            cy = float(elem.attrib.get("cy", 0))
            rx = float(elem.attrib.get("rx", 0))
            ry = float(elem.attrib.get("ry", 0))
            if rx > 0 and ry > 0:
                pts = [(cx + rx * math.cos(2 * math.pi * k / 20), cy + ry * math.sin(2 * math.pi * k / 20)) for k in range(21)]
                strokes.append([apply_tf(p, combined) for p in pts])
        elif tag in ("polyline", "polygon"):
            nums = [float(v) for v in re.findall(r"[-+]?(?:\d*\.\d+|\d+)", elem.attrib.get("points", ""))]
            pts = [(nums[k], nums[k + 1]) for k in range(0, len(nums) - 1, 2)]
            if tag == "polygon" and len(pts) >= 2:
                pts.append(pts[0])
            if len(pts) >= 2:
                strokes.append([apply_tf(p, combined) for p in pts])

        for child in elem:
            walk(child, combined)

    walk(root, (1.0, 0.0, 0.0, 1.0, 0.0, 0.0))
    return strokes


def rdp_2d(pts, eps=0.015):
    if len(pts) <= 2:
        return pts
    ax, ay = pts[0]
    bx, by = pts[-1]
    dx, dy = bx - ax, by - ay
    len_sq = dx * dx + dy * dy
    max_d = -1.0
    idx = -1
    for i in range(1, len(pts) - 1):
        px, py = pts[i]
        if len_sq < 1e-9:
            d = math.hypot(px - ax, py - ay)
        else:
            d = abs(dy * px - dx * py + bx * ay - by * ax) / math.sqrt(len_sq)
        if d > max_d:
            max_d = d
            idx = i
    if max_d > eps and idx != -1:
        left = rdp_2d(pts[: idx + 1], eps)
        right = rdp_2d(pts[idx:], eps)
        return left[:-1] + right
    return [pts[0], pts[-1]]


def normalize_strokes(strokes):
    all_pts = [p for s in strokes for p in s]
    if not all_pts:
        return []
    min_x = min(p[0] for p in all_pts)
    max_x = max(p[0] for p in all_pts)
    min_y = min(p[1] for p in all_pts)
    max_y = max(p[1] for p in all_pts)
    cx = (min_x + max_x) * 0.5
    cy = (min_y + max_y) * 0.5
    scale = max(max_x - min_x, max_y - min_y, 1e-4) * 0.5

    norm = []
    seen = set()
    for s in strokes:
        scaled = [((p[0] - cx) / scale, -(p[1] - cy) / scale) for p in s]
        simp = rdp_2d(scaled, 0.006)
        ns = [[round(p[0], 4), round(p[1], 4)] for p in simp]
        # Some source layers repeat the same contour dozens of times. Match
        # undirected segments, also when a closed path starts at a different vertex.
        points = [(round(x, 3), round(y, 3)) for x, y in ns]
        edges = frozenset((min(a, b), max(a, b)) for a, b in zip(points, points[1:]) if a != b)
        if edges and edges not in seen:
            seen.add(edges)
            norm.append(ns)
    return norm


def main():
    svg_dir = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else "aon_svg")
    out_dir = pathlib.Path(sys.argv[2] if len(sys.argv) > 2 else "src/main/resources/assets/frieren_magic/aondor/templates")
    out_dir.mkdir(parents=True, exist_ok=True)

    if not svg_dir.exists():
        print(f"Carpeta {svg_dir} no encontrada.")
        return

    ids = []
    for svg_file in sorted(svg_dir.glob("*.svg")):
        raw_name = svg_file.stem.lower()
        aon_id = raw_name[4:] if raw_name.startswith("aon_") else raw_name
        if aon_id.endswith("_prev"):
            continue
        strokes = extract_svg_strokes(svg_file)
        norm = normalize_strokes(strokes)
        if not norm:
            continue

        meta = AON_META.get(aon_id, {
            "gloss": aon_id.capitalize(),
            "effect": "minor_aura",
            "activation": "AUTO",
            "mana": 25.0,
            "learned": False,
            "sizeTo": "radius",
            "rotTo": "none"
        })

        tpl = {
            "id": aon_id,
            "gloss": meta["gloss"],
            "strokes": norm,
            "chasmLine": {"u0": 0.42, "v0": -0.78, "u1": 0.85, "v1": -0.88},
            "activationMode": meta["activation"],
            "effect": meta["effect"],
            "params": {"sizeTo": meta["sizeTo"], "rotationTo": meta["rotTo"]},
            "manaCost": meta["mana"],
            "requiresLearned": meta["learned"],
        }
        target = out_dir / f"{aon_id}.json"
        if target.exists():
            tpl.update(json.loads(target.read_text(encoding="utf-8")))
            tpl["strokes"] = norm
        target.write_text(json.dumps(tpl, indent=2, ensure_ascii=False), encoding="utf-8")
        ids.append(aon_id)

    (out_dir / "index.json").write_text(json.dumps(sorted(ids), indent=2), encoding="utf-8")
    print(f"Generadas {len(ids)} plantillas JSON en {out_dir}")


if __name__ == "__main__":
    main()
