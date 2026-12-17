"""Line-positioned TrueType fonts (``resourcepack/fonts/<set>/fonts.yml``).

Container titles are one text component drawn at a fixed point, so multi-line text inside a GUI is
drawn with one font per line: the same TTF loaded by several ``ttf`` providers whose ``shift``
moves every glyph down to that line. Horizontal placement uses ``resona:space``.

Declaration::

    id: screen                    # font ids resona:screen/<face>_<top>, plugin file screen_fonts.json
    origin_y: 6                   # GUI y of the title text the fonts are drawn from (chest and anvil: 6)
    license: galmuri_ofl.txt      # shipped next to the TTF files (required)
    faces:
      body:
        file: galmuri9.ttf        # resourcepack/fonts/<set>/<file>, copied to assets/resona/font/<set>/
        size: 10                  # pixels per em; must make every advance a whole pixel (pixel fonts)
        cap: 9                    # pixels from baseline to the top of a Hangul syllable
        tops: [22, 34]            # GUI y of the glyph top (Hangul) for each line font

Client rules (26.4 ``TrueTypeGlyphProvider``/``GlyphBitmap``, checked against client.jar):
``FT_Set_Pixel_Sizes(round(size * oversample))``; the glyph is moved by ``shift`` (y down) through
``FT_Set_Transform`` before rasterising; a glyph's top = text y + 7 - bitmap_top. With
``oversample: 1`` one font pixel is one GUI pixel and the font atlas samples NEAREST, so a pixel font
whose outlines sit on the em grid renders crisp at every GUI scale. Hence for a line whose glyph
top should be at GUI y ``top``: ``shift_y = top - (origin_y + 7 - cap)``.

The plugin measures text with the advance table written to
``plugin/src/main/resources/<id>_fonts.json`` (``gg.resona.ui.screen.text.FontMetrics``).
"""
from __future__ import annotations

import struct

import yaml

from .ctx import NS, BuildContext


class TtfError(Exception):
    pass


def _tables(data: bytes) -> dict:
    if len(data) < 12:
        raise TtfError("file too short")
    tag = data[:4]
    if tag not in (b"\x00\x01\x00\x00", b"true"):
        raise TtfError("not a TrueType (glyf) font")
    num = struct.unpack(">H", data[4:6])[0]
    out = {}
    for i in range(num):
        off = 12 + 16 * i
        t, _chk, o, ln = struct.unpack(">4sIII", data[off:off + 16])
        out[t.decode("latin-1")] = (o, ln)
    return out


def _cmap(data: bytes, tables: dict) -> dict:
    """Unicode code point -> glyph id (format 12 preferred, else format 4)."""
    base, _ = tables["cmap"]
    n = struct.unpack(">H", data[base + 2:base + 4])[0]
    subs = []
    for i in range(n):
        pid, eid, off = struct.unpack(">HHI", data[base + 4 + 8 * i:base + 12 + 8 * i])
        fmt = struct.unpack(">H", data[base + off:base + off + 2])[0]
        subs.append((pid, eid, fmt, base + off))
    pick = next((s for s in subs if s[2] == 12 and (s[0], s[1]) in ((3, 10), (0, 4), (0, 6))), None)
    pick = pick or next((s for s in subs if s[2] == 4 and (s[0], s[1]) in ((3, 1), (0, 3), (0, 4))), None)
    if pick is None:
        raise TtfError("no Unicode cmap (format 4 or 12)")
    _pid, _eid, fmt, o = pick
    out = {}
    if fmt == 12:
        ngroups = struct.unpack(">I", data[o + 12:o + 16])[0]
        for g in range(ngroups):
            start, end, gid = struct.unpack(">III", data[o + 16 + 12 * g:o + 28 + 12 * g])
            for k in range(end - start + 1):
                out[start + k] = gid + k
        return out
    segx2 = struct.unpack(">H", data[o + 6:o + 8])[0]
    seg = segx2 // 2
    ends = struct.unpack(f">{seg}H", data[o + 14:o + 14 + segx2])
    starts_off = o + 16 + segx2
    starts = struct.unpack(f">{seg}H", data[starts_off:starts_off + segx2])
    deltas = struct.unpack(f">{seg}h", data[starts_off + segx2:starts_off + 2 * segx2])
    ro_off = starts_off + 2 * segx2
    ranges = struct.unpack(f">{seg}H", data[ro_off:ro_off + segx2])
    for s in range(seg):
        for cp in range(starts[s], ends[s] + 1):
            if cp == 0xFFFF:
                continue
            if ranges[s] == 0:
                gid = (cp + deltas[s]) & 0xFFFF
            else:
                addr = ro_off + 2 * s + ranges[s] + 2 * (cp - starts[s])
                gid = struct.unpack(">H", data[addr:addr + 2])[0]
                if gid:
                    gid = (gid + deltas[s]) & 0xFFFF
            if gid:
                out[cp] = gid
    return out


def ttf_advances(data: bytes) -> tuple[int, dict]:
    """(unitsPerEm, {code point: advance width in font units}) for a TrueType font."""
    tables = _tables(data)
    for need in ("head", "hhea", "hmtx", "cmap", "glyf"):
        if need not in tables:
            raise TtfError(f"missing '{need}' table")
    ho, _ = tables["head"]
    upm = struct.unpack(">H", data[ho + 18:ho + 20])[0]
    hh, _ = tables["hhea"]
    nmetrics = struct.unpack(">H", data[hh + 34:hh + 36])[0]
    mo, _ = tables["hmtx"]
    adv = struct.unpack(f">{2 * nmetrics}H", data[mo:mo + 4 * nmetrics])[0::2]
    out = {}
    for cp, gid in _cmap(data, tables).items():
        out[cp] = adv[gid] if gid < nmetrics else adv[-1]
    return upm, out


def runs(widths: dict) -> list:
    """[[first, last, advance], ...] over sorted code points (consecutive points with equal advance)."""
    out = []
    for cp in sorted(widths):
        w = widths[cp]
        if out and out[-1][1] == cp - 1 and out[-1][2] == w:
            out[-1][1] = cp
        else:
            out.append([cp, cp, w])
    return out


def build_ttf_fonts(ctx: BuildContext):
    """Every resourcepack/fonts/<set>/fonts.yml -> ttf line fonts + plugin metrics (ctx.ttf_sets)."""
    root = ctx.rp / "fonts"
    sets = {}
    for decl in sorted(root.glob("*/fonts.yml")):
        rel = decl.relative_to(ctx.root)
        folder = decl.parent
        with open(decl, encoding="utf-8") as f:
            cfg = yaml.safe_load(f) or {}
        sid = cfg.get("id")
        if not sid or sid != folder.name:
            ctx.error(f"{rel}: id must equal the folder name '{folder.name}'")
            continue
        origin = int(cfg.get("origin_y", 6))
        lic = cfg.get("license")
        if not lic or not (folder / lic).exists():
            ctx.error(f"{rel}: license file '{lic}' missing (fonts ship with their license)")
            continue
        ctx.put_bytes(f"assets/{NS}/font/{sid}/{lic}", (folder / lic).read_bytes())
        out_faces = {}
        shipped = set()
        for face, fc in (cfg.get("faces") or {}).items():
            where = f"{rel}: faces.{face}"
            path = folder / str(fc.get("file", ""))
            if not path.is_file():
                ctx.error(f"{where}: font file '{fc.get('file')}' missing")
                continue
            if path.name != path.name.lower():
                ctx.error(f"{where}: font file names must be lower case")
                continue
            data = path.read_bytes()
            try:
                upm, adv_units = ttf_advances(data)
            except (TtfError, struct.error, KeyError) as e:
                ctx.error(f"{where}: {path.name}: {e}")
                continue
            size = int(fc["size"])
            cap = int(fc["cap"])
            widths, off_grid = {}, 0
            for cp, units in adv_units.items():
                px = units * size / upm
                if abs(px - round(px)) > 1e-6:
                    off_grid += 1
                widths[cp] = int(round(px))
            if off_grid:
                ctx.warn(f"{where}: {off_grid} advance(s) are not whole pixels at size {size}; text may blur")
            for need in (0x20, ord("A"), 0xAC00, 0xD7A3):
                if need not in widths:
                    ctx.error(f"{where}: {path.name} lacks U+{need:04X} (needs Latin + full Hangul)")
            if path.name not in shipped:
                ctx.put_bytes(f"assets/{NS}/font/{sid}/{path.name}", data)
                shipped.add(path.name)
            fonts = {}
            for top in sorted(set(int(t) for t in fc.get("tops", []))):
                shift = top - (origin + 7 - cap)
                if not -512 <= shift <= 512:
                    ctx.error(f"{where}: top {top} needs shift {shift} outside the client range -512..512")
                    continue
                fid = f"{face}_{top}"
                ctx.put_json(f"assets/{NS}/font/{sid}/{fid}.json", {"providers": [{
                    "type": "ttf", "file": f"{NS}:{sid}/{path.name}", "size": size, "oversample": 1.0,
                    "shift": [0, shift], "skip": "",
                }]})
                fonts[str(top)] = f"{NS}:{sid}/{fid}"
            if not fonts:
                ctx.error(f"{where}: no line tops declared")
            out_faces[face] = {
                "file": path.name, "size": size, "cap": cap,
                "line_height": int(fc.get("line_height", size + 2)),
                "fonts": fonts, "widths": runs(widths),
            }
        sets[sid] = {"origin_y": origin, "faces": out_faces}
        ctx.manifest.setdefault("ttf_fonts", {})[sid] = {
            face: {"file": v["file"], "size": v["size"], "lines": sorted(int(t) for t in v["fonts"])}
            for face, v in out_faces.items()}
    ctx.ttf_sets = sets
