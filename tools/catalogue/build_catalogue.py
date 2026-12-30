#!/usr/bin/env python3
"""Build the bundled Pacific USA catalogue asset from the curated species lists.

Reads three hand-authored inputs — `region.json` (header + the seven ecosystems),
`curated_animals.json` (224 animals) and `curated_fungi.json` (30 fungi) —
enriches each entry from GBIF and Wikipedia/Wikimedia Commons, and writes
`app/src/main/assets/catalogue/pacific.json` in the shape ARCHITECTURE.md
sections 3.2 and 11.1 specify.

Plants left the catalogue in v8 (DESIGN.md D59, ARCHITECTURE.md 12.2), and the
Dr. Duke's ethnobotanical join went with them. No dataset decides a fungal
caution: every one is the curator's own sentence, checked by nothing, and the
build enforces what it can instead — a fungus carries no use tag, ever, and its
note must be a `Caution:` sentence that makes no claim about edibility (M35).

Usage:
    python3 build_catalogue.py                       # default --out path
    python3 build_catalogue.py --out /some/where.json
    python3 build_catalogue.py --refresh             # ignore the cache
    python3 build_catalogue.py --fungi /tmp/f.json   # swap an input file

Standard library only (no `requests` on this machine).  Every HTTP response is
cached under `cache/`, so a re-run makes zero requests.
"""

from __future__ import annotations

import argparse
import base64
import hashlib
import json
import os
import re
import sys
import csv
import io
import time
import struct
import unicodedata
import zipfile
import zlib
import urllib.error
import urllib.parse
import urllib.request
from collections import Counter, defaultdict
from pathlib import Path

HERE = Path(__file__).resolve().parent
CACHE_DIR = HERE / "cache"
ASSET_DIR = HERE / ".." / ".." / "app" / "src" / "main" / "assets" / "catalogue"
DEFAULT_OUT = ASSET_DIR / "pacific.json"

USER_AGENT = "BioDex/1.0 (personal Android app; https://github.com/Tshort76/biodex)"

FUNGUS_CLASSES = ("mushroom", "bracket", "other_fungus")
USES_NOTE_MAX_CHARS = 240

# The one rule that has to hold over every word of fungal text the asset carries,
# whether the curator wrote it or Wikipedia did: **the app never says a mushroom
# is edible** (DESIGN-identification.md M35).
#
# Two pieces of the pattern are deliberate and easy to break by tidying:
#  - `\b` before "edible" leaves "inedible" alone. That is a claim in the safe
#    direction and it stays.
#  - `eaten` is excluded only when it is not `eaten by`. "It is widely eaten"
#    is an edibility claim; "may be eaten by caterpillars of the fungus moth"
#    is ecology, and the turkey tail's habitat prose would lose its best
#    sentence if the two were treated alike.
EDIBILITY_RE = re.compile(
    r"\b(edible|edibility|choice|delicious|tasty|palatable|good eating|safe to eat"
    r"|delicac(?:y|ies)|prized|culinary|for the table)\b"
    r"|\beaten\b(?!\s+by\b)",
    re.I,
)

# `collect_uses_review`'s section filter. A mushroom article keeps what a caution
# has to be written from under "Toxicity", "Similar species" and "Identification"
# rather than under "Uses", so the generic word list would walk straight past it.
FUNGI_REVIEW_WORDS = (
    "toxic", "poison", "similar", "look-alike", "lookalike", "confus",
    "identif", "edib", "safety", "uses",
)

# Input keys that would smuggle a use onto a fungus. Refused outright rather than
# ignored, so a row that means to claim one fails the build instead of shipping
# with the claim quietly dropped.
FUNGUS_FORBIDDEN_KEYS = (
    "edible", "uses", "medicinal", "medicinalActivities", "medicinalRecordCount",
    "usesAttribution", "dukeName",
)

# Politeness delays, per ARCHITECTURE.md 7.2.
DELAY_GBIF = 0.5
DELAY_WIKI = 1.0

# GBIF class -> the app's taxClass enum (ARCHITECTURE.md 7.2).
CLASS_MAP = {
    "aves": "bird",
    "mammalia": "mammal",
    "reptilia": "reptile",
    "squamata": "reptile",
    "testudines": "reptile",
    "crocodylia": "reptile",
    "amphibia": "amphibian",
    "insecta": "insect",
    "actinopterygii": "fish",
    "actinopteri": "fish",
    "teleostei": "fish",
    "chondrichthyes": "fish",
    "elasmobranchii": "fish",
}

# Counters the report reads.
HTTP_REQUESTS = 0
CACHE_HITS = 0


# --------------------------------------------------------------------------
# HTTP with an on-disk cache
# --------------------------------------------------------------------------

def _scrub(url: str) -> str:
    """Strip any `key=` query parameter so it never reaches a log or the report."""
    return re.sub(r"([?&]key=)[^&]*", r"\1<redacted>", url)


def fetch_json(url: str, *, refresh: bool = False, delay: float = 0.0):
    """GET `url` and parse JSON, going through the disk cache.

    Returns (payload, from_cache).  A payload of None means the request failed
    or returned a 404; failures are cached too, so a re-run stays at zero
    requests.
    """
    global HTTP_REQUESTS, CACHE_HITS
    key = hashlib.sha1(url.encode("utf-8")).hexdigest()
    path = CACHE_DIR / f"{key}.json"

    if path.exists() and not refresh:
        CACHE_HITS += 1
        with path.open(encoding="utf-8") as fh:
            return json.load(fh).get("payload"), True

    if delay:
        time.sleep(delay)
    HTTP_REQUESTS += 1
    req = urllib.request.Request(url, headers={"User-Agent": USER_AGENT, "Accept": "application/json"})
    payload = None
    try:
        with urllib.request.urlopen(req, timeout=30) as resp:
            payload = json.loads(resp.read().decode("utf-8"))
    except urllib.error.HTTPError as exc:
        # A 404 is a real answer ("no such page") and is worth caching. Every other
        # HTTP status is a transient server condition — a 429 or a 503 cached as
        # "no match" would silently poison every later run, including the GBIF
        # kingdom check, so it is treated like a network hiccup and not written.
        if exc.code != 404:
            print(f"    ! HTTP {exc.code} for {_scrub(url)}", file=sys.stderr)
            return None, False
    except Exception as exc:  # network hiccup, bad JSON, timeout
        print(f"    ! {type(exc).__name__} for {_scrub(url)}: {exc}", file=sys.stderr)
        # Do not cache a transient failure — let the next run retry it.
        return None, False

    CACHE_DIR.mkdir(parents=True, exist_ok=True)
    with path.open("w", encoding="utf-8") as fh:
        json.dump({"url": _scrub(url), "payload": payload}, fh)
    return payload, False


def fetch_bytes(url: str, dest: Path, *, refresh: bool = False) -> bytes:
    """GET `url` as bytes into `dest`, reusing the file on a re-run.

    Used for the large binaries the pipeline needs (the Natural Earth land zip),
    which the sha1-keyed JSON cache is the wrong shape for.
    """
    global HTTP_REQUESTS, CACHE_HITS
    if dest.exists() and not refresh:
        CACHE_HITS += 1
        return dest.read_bytes()
    HTTP_REQUESTS += 1
    req = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
    with urllib.request.urlopen(req, timeout=180) as resp:
        data = resp.read()
    dest.parent.mkdir(parents=True, exist_ok=True)
    dest.write_bytes(data)
    return data


# --------------------------------------------------------------------------
# GBIF
# --------------------------------------------------------------------------

def gbif_match(scientific_name: str, refresh: bool):
    url = "https://api.gbif.org/v1/species/match?strict=false&name=" + urllib.parse.quote(scientific_name)
    return fetch_json(url, refresh=refresh, delay=DELAY_GBIF)[0]


# D36: the five ranks Nearest Five measures over.  They come out of the match
# we already made, so this costs no request — the pipeline was reading `class`
# and `order` out of the same payload and discarding the rest.
#
# Note the key here is NOT the record's `kingdom`, which is the app's own
# animal/plant/fungus enum.  These are Linnaean rank names ("Animalia"), and
# conflating the two would silently break every `taxClass` lookup.
LINEAGE_RANKS = ("kingdom", "phylum", "class", "order", "family")


def lineage(match: dict) -> dict:
    """The taxonomic path GBIF gives for this species, blanks and all.

    A rank GBIF does not fill in stays `None` rather than being guessed at: its
    backbone gives no class to any ray-finned fish and no order to any of our
    reptiles, and the distance measure has a rule for a missing rank that only
    works if the gap is honestly recorded.
    """
    return {rank: (match.get(rank) or None) for rank in LINEAGE_RANKS}


def tax_class_for(gbif_class: str | None, phylum: str | None = None) -> str:
    """Map GBIF's class to the app's taxClass enum.

    GBIF's backbone carries no `class` for ray-finned fishes — the old
    Actinopterygii node is gone and salmon come back with an order
    (Salmoniformes) and nothing above it but the phylum. Birds, mammals,
    reptiles and amphibians all still carry a class, so "a chordate with no
    class" is reliably a fish. Sharks and rays do carry Chondrichthyes /
    Elasmobranchii and are handled by the table.
    """
    if gbif_class:
        mapped = CLASS_MAP.get(gbif_class.strip().lower())
        if mapped:
            return mapped
        return "other_invertebrate"
    if (phylum or "").strip().lower() == "chordata":
        return "fish"
    return "other_invertebrate"


# --------------------------------------------------------------------------
# Range maps (D34)
# --------------------------------------------------------------------------
#
# Every species carries a list of grid cells to shade on the detail screen's
# mini-map, and the region carries one land mask that every species is drawn
# over.  Both are on the same equirectangular grid, which is the whole reason
# the outline can be shared: a cell index means the same patch of the world on
# the map and in the shading.
#
# The shading is **observation density, not a field guide's range polygon.**
# It is where GBIF holds records of the species, so it is honest about being a
# record of where people have looked.  Nobody should later "fix" this into
# published range polygons without reading D34 first — that is a different
# dataset with a different licence and a different meaning.

RANGE_GRID_W = 128
RANGE_GRID_H = 64

# 1024x512 world raster over a 128x64 grid: 8x8 source pixels per cell, which
# divides exactly.  Do not change one of these without the other.
RANGE_TILE_PX = 512
RANGE_CELL_PX = 8

# A pixel counts as drawn at half alpha.  GBIF anti-aliases its points, so the
# faint fringe around a record is not evidence of anything.
RANGE_ALPHA_FLOOR = 128

# What separates a range from a stray record.  Unbinned point rendering makes
# the two look different: one record in a cell lights a handful of pixels, a
# place the species actually lives saturates it.  Measured on the California
# thrasher, whose cells came out as nine at 1px, three between 3 and 9, and six
# between 28 and 55 — the range is the last group.  So a cell is kept when it
# is a fifth as covered as the best cell, and always when it is half full.
RANGE_KEEP_FRACTION = 0.2
RANGE_KEEP_ABSOLUTE = RANGE_CELL_PX * RANGE_CELL_PX // 2
RANGE_MIN_PIXELS = 3

GBIF_MAP_URL = (
    "https://api.gbif.org/v2/map/occurrence/density/0/{x}/0@1x.png"
    "?srs=EPSG%3A4326&style=classic.point&taxonKey={key}"
)

# Natural Earth, public domain, from its own CDN.  110m is the coarsest land
# layer they publish and is already finer than a 2.8-degree grid needs.
NATURAL_EARTH_LAND_URL = "https://naciscdn.org/naturalearth/110m/physical/ne_110m_land.zip"


def decode_png(data: bytes):
    """Decode an 8-bit RGBA PNG to (width, height, pixels) using only the stdlib.

    Deliberately not Pillow.  This pipeline has always been stdlib-only, and
    the one case it needs — colour type 6, bit depth 8, no interlacing, which
    is what the GBIF map API serves — is a page of code.  Anything else raises
    rather than guessing, because a silently mis-decoded tile would shade the
    wrong part of the world and look plausible doing it.
    """
    if data[:8] != b"\x89PNG\r\n\x1a\n":
        raise ValueError("not a PNG")
    width = height = None
    idat = bytearray()
    off = 8
    while off < len(data):
        length, ctype = struct.unpack(">I4s", data[off:off + 8])
        body = data[off + 8:off + 8 + length]
        off += 12 + length  # length + type + body + CRC
        if ctype == b"IHDR":
            width, height, depth, colour, _, _, interlace = struct.unpack(">IIBBBBB", body)
            if (depth, colour, interlace) != (8, 6, 0):
                raise ValueError(f"unsupported PNG: depth={depth} colour={colour} interlace={interlace}")
        elif ctype == b"IDAT":
            idat += body
        elif ctype == b"IEND":
            break

    raw = zlib.decompress(bytes(idat))
    stride = width * 4
    out = bytearray(width * height * 4)
    prev = bytearray(stride)
    pos = 0
    for y in range(height):
        filt = raw[pos]; pos += 1
        line = bytearray(raw[pos:pos + stride]); pos += stride
        # The five PNG filters, each predicting a byte from its neighbours.
        if filt == 1:
            for i in range(4, stride):
                line[i] = (line[i] + line[i - 4]) & 0xFF
        elif filt == 2:
            for i in range(stride):
                line[i] = (line[i] + prev[i]) & 0xFF
        elif filt == 3:
            for i in range(stride):
                left = line[i - 4] if i >= 4 else 0
                line[i] = (line[i] + ((left + prev[i]) >> 1)) & 0xFF
        elif filt == 4:
            for i in range(stride):
                a = line[i - 4] if i >= 4 else 0
                b = prev[i]
                c = prev[i - 4] if i >= 4 else 0
                p = a + b - c
                pa, pb, pc = abs(p - a), abs(p - b), abs(p - c)
                pred = a if (pa <= pb and pa <= pc) else (b if pb <= pc else c)
                line[i] = (line[i] + pred) & 0xFF
        elif filt != 0:
            raise ValueError(f"unknown PNG filter {filt}")
        out[y * stride:(y + 1) * stride] = line
        prev = line
    return width, height, bytes(out)


def accepted_usage_key(match):
    """The GBIF key to ask about, given a species/match payload.

    For a SYNONYM match, `usageKey` is the synonym's own key; the accepted
    taxon is the one carrying the occurrence records, so it comes first.
    """
    return match.get("acceptedUsageKey") or match.get("usageKey") or match.get("speciesKey")


def range_cells(usage_key, refresh: bool):
    """The grid cells to shade for one species, as sorted ints.

    Fetches the two hemisphere tiles that make up an equirectangular world at
    zoom 0.  **A 204 is data, not a failure**: an empty eastern hemisphere is
    the ordinary case for a Pacific USA species, and it is cached like any
    other answer so a re-run stays offline.
    """
    if not usage_key:
        return []

    coverage = defaultdict(int)
    for tile_x in (0, 1):
        url = GBIF_MAP_URL.format(x=tile_x, key=usage_key)
        dest = CACHE_DIR / "range" / f"{usage_key}-{tile_x}.png"
        try:
            data = fetch_bytes(url, dest, refresh=refresh)
        except urllib.error.URLError:
            return []
        if not data:
            continue  # 204: nothing recorded in this half of the world
        width, height, pixels = decode_png(data)
        if (width, height) != (RANGE_TILE_PX, RANGE_TILE_PX):
            raise SystemExit(f"GBIF map tile was {width}x{height}, expected square tiles")
        for y in range(height):
            row = y // RANGE_CELL_PX
            base = y * width * 4
            for x in range(width):
                if pixels[base + x * 4 + 3] >= RANGE_ALPHA_FLOOR:
                    col = (tile_x * RANGE_TILE_PX + x) // RANGE_CELL_PX
                    coverage[row * RANGE_GRID_W + col] += 1

    if not coverage:
        return []
    best = max(coverage.values())
    floor = max(RANGE_MIN_PIXELS, RANGE_KEEP_FRACTION * best)
    return sorted(
        cell for cell, n in coverage.items()
        if n >= floor or n >= RANGE_KEEP_ABSOLUTE
    )


def _land_rings(shp: bytes):
    """Every ring of every polygon in a shapefile, as lists of (lon, lat)."""
    rings, off = [], 100  # 100-byte file header
    while off < len(shp):
        _, content_words = struct.unpack(">ii", shp[off:off + 8])
        off += 8
        end = off + content_words * 2
        if struct.unpack("<i", shp[off:off + 4])[0] == 5:  # polygon
            n_parts, n_points = struct.unpack("<ii", shp[off + 36:off + 44])
            parts = struct.unpack(f"<{n_parts}i", shp[off + 44:off + 44 + 4 * n_parts])
            base = off + 44 + 4 * n_parts
            xy = struct.unpack(f"<{n_points * 2}d", shp[base:base + 16 * n_points])
            for i, start in enumerate(parts):
                stop = parts[i + 1] if i + 1 < n_parts else n_points
                rings.append([(xy[2 * j], xy[2 * j + 1]) for j in range(start, stop)])
        off = end
    return rings


def land_mask(refresh: bool) -> str:
    """The shared map outline: one bit per grid cell, base64, land set.

    Natural Earth rather than anything derived from occurrence records.  The
    obvious shortcut — GBIF's density with no taxon filter — was tried and is
    not land-shaped: strict thresholds hole out the Sahara and the Amazon,
    where few people record anything, and loose ones fill the oceans with ship
    tracks and GPS noise.  A land polygon is a land polygon.
    """
    data = fetch_bytes(NATURAL_EARTH_LAND_URL, CACHE_DIR / "natural-earth-land.zip", refresh=refresh)
    with zipfile.ZipFile(io.BytesIO(data)) as archive:
        name = next(n for n in archive.namelist() if n.endswith(".shp"))
        rings = _land_rings(archive.read(name))

    bits = bytearray((RANGE_GRID_W * RANGE_GRID_H + 7) // 8)
    for row in range(RANGE_GRID_H):
        lat = 90.0 - (row + 0.5) * 180.0 / RANGE_GRID_H
        # Only the segments spanning this latitude can be crossed by its ray.
        spanning = [
            (x1, y1, x2, y2)
            for ring in rings
            for (x1, y1), (x2, y2) in zip(ring, ring[1:])
            if (y1 > lat) != (y2 > lat)
        ]
        for col in range(RANGE_GRID_W):
            lon = -180.0 + (col + 0.5) * 360.0 / RANGE_GRID_W
            crossings = 0
            for x1, y1, x2, y2 in spanning:
                if lon < x1 + (lat - y1) * (x2 - x1) / (y2 - y1):
                    crossings += 1
            if crossings % 2:
                cell = row * RANGE_GRID_W + col
                bits[cell // 8] |= 1 << (cell % 8)
    return base64.b64encode(bytes(bits)).decode("ascii")


# --------------------------------------------------------------------------
# Wikipedia / Wikimedia Commons
# --------------------------------------------------------------------------

WIKI_API = "https://en.wikipedia.org/w/api.php"
WIKI_REST = "https://en.wikipedia.org/api/rest_v1/page/summary/"
COMMONS_API = "https://commons.wikimedia.org/w/api.php"


def wiki_summary(title: str, refresh: bool):
    url = WIKI_REST + urllib.parse.quote(title.replace(" ", "_"), safe="")
    payload, _ = fetch_json(url, refresh=refresh, delay=DELAY_WIKI)
    if not payload or payload.get("type") == "https://mediawiki.org/wiki/HyperSwitch/errors/not_found":
        return None
    if payload.get("title", "").lower() in ("not found.",):
        return None
    return payload


def wiki_sections(title: str, refresh: bool):
    url = WIKI_API + "?" + urllib.parse.urlencode(
        {"action": "parse", "page": title, "prop": "sections", "format": "json", "formatversion": "2"}
    )
    payload, _ = fetch_json(url, refresh=refresh, delay=DELAY_WIKI)
    if not payload or "parse" not in payload:
        return []
    return payload["parse"].get("sections", [])


def wiki_section_wikitext(title: str, index: str, refresh: bool):
    url = WIKI_API + "?" + urllib.parse.urlencode(
        {
            "action": "parse",
            "page": title,
            "section": index,
            "prop": "wikitext",
            "format": "json",
            "formatversion": "2",
        }
    )
    payload, _ = fetch_json(url, refresh=refresh, delay=DELAY_WIKI)
    if not payload or "parse" not in payload:
        return None
    return payload["parse"].get("wikitext")


def pick_habitat_section(sections):
    """Prefer a section titled habitat, then distribution, then range, then ecology."""
    # "Ecology" is last: on some articles (Sea Otter) it is about metabolism,
    # while "Distribution" and "Range" are reliably about where the animal lives.
    for want in ("habitat", "distribution", "range", "ecology"):
        for sec in sections:
            line = (sec.get("line") or "").strip().lower()
            if want in line:
                return sec
    return None


TEMPLATE_RE = re.compile(r"\{\{[^{}]*\}\}")
REF_RE = re.compile(r"<ref[^>]*?/>|<ref[^>]*?>.*?</ref>", re.S | re.I)
COMMENT_RE = re.compile(r"<!--.*?-->", re.S)
TAG_RE = re.compile(r"<[^>]+>")
TABLE_RE = re.compile(r"\{\|.*?\|\}", re.S)
FILE_LINK_START_RE = re.compile(r"\[\[(?:File|Image|Category)\s*:", re.I)
CONVERT_RE = re.compile(r"\{\{\s*(?:convert|cvt)\s*\|([^{}]*)\}\}", re.I)
FRAC_RE = re.compile(r"\{\{\s*(?:frac|fraction|sfrac)\s*\|([^{}]*)\}\}", re.I)


def expand_convert(text: str) -> str:
    """Turn `{{convert|10|m|ft}}` into `10 m` before templates are stripped.

    Measurements are common in habitat prose ("to a depth of between 10 and 50
    m"), and dropping the template wholesale leaves sentences like
    "to a depth of between ." behind.
    """

    def repl(m):
        args = [a.strip() for a in m.group(1).split("|") if a.strip() and "=" not in a]
        if not args:
            return ""
        numeric = re.compile(r"^[\d.,]+$")
        if len(args) >= 4 and not numeric.match(args[1]) and numeric.match(args[2]):
            # Range form: {{convert|10|to|50|m|ft}}, {{convert|15|to(-)|23|m}}, …
            # The separator argument has many spellings; normalise it to "to".
            return f"{args[0]} to {args[2]} {args[3]}"
        if len(args) >= 2:
            return f"{args[0]} {args[1]}"
        return args[0]

    for _ in range(3):
        new = CONVERT_RE.sub(repl, text)
        if new == text:
            break
        text = new

    def frac(m):
        args = [a.strip() for a in m.group(1).split("|") if a.strip()]
        if len(args) == 1:
            return f"1/{args[0]}"
        if len(args) == 2:
            return f"{args[0]}/{args[1]}"
        return f"{args[0]} {args[1]}/{args[2]}"

    return FRAC_RE.sub(frac, text)


def strip_file_links(text: str) -> str:
    """Remove [[File:...]] / [[Image:...]] / [[Category:...]] including nested links.

    Captions routinely contain their own [[wiki links]], so a non-greedy regex
    stops at the wrong `]]` and leaves caption debris in the prose.
    """
    out = []
    i = 0
    while i < len(text):
        m = FILE_LINK_START_RE.match(text, i)
        if not m:
            out.append(text[i])
            i += 1
            continue
        depth = 0
        j = i
        while j < len(text):
            if text.startswith("[[", j):
                depth += 1
                j += 2
            elif text.startswith("]]", j):
                depth -= 1
                j += 2
                if depth == 0:
                    break
            else:
                j += 1
        i = j
    return "".join(out)


def strip_wikitext(text: str) -> str:
    if not text:
        return ""
    text = COMMENT_RE.sub("", text)
    text = REF_RE.sub("", text)
    text = expand_convert(text)
    text = TABLE_RE.sub("", text)
    text = strip_file_links(text)
    # Templates can nest; peel a few layers.
    for _ in range(5):
        new = TEMPLATE_RE.sub("", text)
        if new == text:
            break
        text = new
    # [[target|label]] -> label ; [[target]] -> target
    text = re.sub(r"\[\[([^\]|]*)\|([^\]]*)\]\]", r"\2", text)
    text = re.sub(r"\[\[([^\]]*)\]\]", r"\1", text)
    # [http://x label] -> label
    text = re.sub(r"\[https?://\S+\s+([^\]]*)\]", r"\1", text)
    text = re.sub(r"\[https?://\S+\]", "", text)
    text = TAG_RE.sub("", text)
    text = text.replace("'''", "").replace("''", "")
    # Drop headings, list markers and leftover pipes.
    lines = []
    for line in text.splitlines():
        line = line.strip()
        if not line or line.startswith("=") or line.startswith("|") or line.startswith("!"):
            continue
        line = re.sub(r"^[*#:;]+\s*", "", line)
        lines.append(line)
    text = " ".join(lines)
    text = re.sub(r"&nbsp;", " ", text)
    text = re.sub(r"\s+", " ", text).strip()
    return text


SENTENCE_RE = re.compile(r"(?<=[.!?])\s+(?=[A-Z0-9\"'(])")


def first_sentences(text: str, count: int, max_chars: int = 600) -> str:
    if not text:
        return ""
    parts = SENTENCE_RE.split(text)
    out = " ".join(parts[:count]).strip()
    if len(out) > max_chars:
        # Trim back to a sentence boundary if we can.
        cut = out[:max_chars].rsplit(". ", 1)[0]
        out = (cut + ".") if cut else out[:max_chars].rstrip() + "…"
    return out


def clean_image_url(url: str | None) -> str | None:
    """Drop the REST API's utm_* tracking query string from an upload URL."""
    if not url:
        return None
    return url.split("?", 1)[0]


def commons_filename(image_url: str) -> str:
    """Recover the Commons File: name from an upload.wikimedia.org URL.

    Plain URLs end in the file name.  Thumbnail URLs look like
    `.../commons/thumb/4/40/<name>.jpg/3840px-<name>.jpg`, where the real file
    name is the segment *before* the last one.
    """
    path = urllib.parse.urlsplit(image_url).path
    parts = [p for p in path.split("/") if p]
    name = parts[-1]
    if "/thumb/" in path and len(parts) >= 2:
        name = parts[-2]
    return urllib.parse.unquote(name)


def commons_attribution(image_url: str, refresh: bool):
    """Build `Wikimedia Commons · <license> · <author>` from extmetadata."""
    if not image_url:
        return None
    filename = commons_filename(image_url)
    url = COMMONS_API + "?" + urllib.parse.urlencode(
        {
            "action": "query",
            "titles": "File:" + filename,
            "prop": "imageinfo",
            "iiprop": "extmetadata",
            "format": "json",
            "formatversion": "2",
        }
    )
    payload, _ = fetch_json(url, refresh=refresh, delay=DELAY_WIKI)
    if not payload:
        return None
    pages = payload.get("query", {}).get("pages", [])
    if not pages or "imageinfo" not in pages[0]:
        return None
    meta = pages[0]["imageinfo"][0].get("extmetadata", {})

    def val(key):
        raw = meta.get(key, {}).get("value")
        if not raw:
            return None
        return strip_html(str(raw))

    license_name = val("LicenseShortName") or val("License") or "see Commons"
    author = val("Artist") or val("Credit") or "unknown"
    author = re.sub(r"\s+", " ", author).strip(" ·,;")
    if len(author) > 80:
        author = author[:77].rstrip() + "…"
    return f"Wikimedia Commons · {license_name} · {author}"


def strip_html(value: str) -> str:
    value = re.sub(r"<[^>]+>", " ", value)
    value = re.sub(r"&amp;", "&", value)
    value = re.sub(r"&#\d+;", "", value)
    value = unicodedata.normalize("NFC", value)
    return re.sub(r"\s+", " ", value).strip()


# --------------------------------------------------------------------------
# Assembly
# --------------------------------------------------------------------------

def slugify(name: str) -> str:
    text = unicodedata.normalize("NFKD", name).encode("ascii", "ignore").decode("ascii")
    text = text.lower().replace("'", "").replace("’", "")
    text = re.sub(r"[^a-z0-9]+", "-", text)
    return text.strip("-")


def apply_shared_ids(built, region):
    """D95: a species another region's asset already carries takes that region's id.

    One species is one row in the app, whichever dexes list it, so a catch counts in every
    region. The match is on the scientific name GBIF resolved, which both builds share.
    """
    shared = region.get("sharesIdsWith")
    if not shared:
        return
    other = json.loads((ASSET_DIR / shared).read_text(encoding="utf-8"))
    by_name = {s["scientificName"]: s["id"] for s in other["species"]}
    for record in built:
        record["id"] = by_name.get(record["scientificName"], record["id"])


USES_SECTION_WORDS = ("uses", "culinary", "edib", "medicin", "ethnobot")


def collect_uses_review(title, sections, refresh, common, uses_review, words=USES_SECTION_WORDS):
    """Append any uses-ish section's prose to the curator's review file.

    This is a *check* on the hand-written `usesNote`, never a source for it —
    the asset's `provenance.uses` is always "curated" for the edible half
    (11.3 step 3). Nothing here is copied into the catalogue.

    `words` selects which section titles count. Fungi want toxicity, similar
    species and identification, which is where the material for a caution
    actually lives (FUNGI_REVIEW_WORDS).
    """
    for section in sections:
        line = (section.get("line") or "").strip()
        if not any(word in line.lower() for word in words):
            continue
        wikitext = wiki_section_wikitext(title, str(section.get("index")), refresh)
        prose = strip_wikitext(wikitext or "")
        if not prose:
            continue
        uses_review.append(f"### {common} — {title} § {line}\n{prose[:600]}\n")


def fetch_wikipedia(
    entry, accepted, common, refresh, report, prov, warnings,
    uses_review=None, review_words=USES_SECTION_WORDS,
):
    """The Wikipedia/Commons half of a record, shared by all three kingdoms.

    `uses_review` is the curator aid the fungus path passes: when a list
    is given, any section whose title matches `review_words` is stripped and
    appended for review. Nothing it collects ever reaches the asset (11.3 step 3).
    """
    habitat_text = None
    description = None
    image_url = None
    info_url = None
    image_attr = None
    habitat_source = None

    wiki_title = None
    pinned = entry.get("wikipediaTitle")
    if pinned:
        # The curator pinned the article — GBIF's accepted name resolves to the
        # wrong page (a lump, a synonym redirect) often enough to need this.
        summary = wiki_summary(pinned, refresh)
        if summary:
            wiki_title = summary.get("title")
            prov["wikipediaTitle"] = f"wikipedia:pinned:{wiki_title}"
        else:
            warnings.append(f"pinned wikipediaTitle '{pinned}' did not resolve")
    else:
        summary = None

    if not summary:
        summary = wiki_summary(accepted, refresh)
        if summary:
            wiki_title = summary.get("title")
            prov["wikipediaTitle"] = f"wikipedia:scientific:{wiki_title}"
        else:
            summary = wiki_summary(common, refresh)
            if summary:
                wiki_title = summary.get("title")
                prov["wikipediaTitle"] = f"wikipedia:common:{wiki_title}"

    if summary:
        description = first_sentences(strip_html(summary.get("extract") or ""), 2)
        if description:
            prov["description"] = "wikipedia:summary"
        image_url = clean_image_url((summary.get("originalimage") or {}).get("source"))
        if image_url:
            prov["imageUrl"] = "wikipedia:summary:originalimage"
        info_url = (summary.get("content_urls") or {}).get("desktop", {}).get("page")
        if info_url:
            prov["infoUrl"] = "wikipedia:summary"

        sections = wiki_sections(wiki_title, refresh)
        section = pick_habitat_section(sections)
        if section:
            wikitext = wiki_section_wikitext(wiki_title, str(section.get("index")), refresh)
            prose = strip_wikitext(wikitext or "")
            candidate = first_sentences(prose, 3)
            if len(candidate) >= 60:
                habitat_text = candidate
                habitat_source = f"wikipedia:section:{section.get('line')}"
        if not habitat_text and description:
            habitat_text = first_sentences(strip_html(summary.get("extract") or ""), 3)
            habitat_source = "wikipedia:lede"
            report["lede_fallback"].append(common)
    else:
        warnings.append("no Wikipedia page found by scientific or common name")
        report["no_wikipedia"].append(common)

    if habitat_source:
        prov["habitatText"] = habitat_source

    if image_url:
        image_attr = commons_attribution(image_url, refresh)
        if image_attr:
            prov["imageAttribution"] = "wikimedia:imageinfo:extmetadata"

    if uses_review is not None and summary and wiki_title:
        collect_uses_review(wiki_title, sections, refresh, common, uses_review, review_words)

    return {
        "habitatText": habitat_text,
        "description": description,
        "imageUrl": image_url,
        "infoUrl": info_url,
        "imageAttribution": image_attr,
    }


def build_species(entry, ecosystem_ids, refresh, report):
    common = entry["commonName"]
    curated_sci = entry["scientificName"]
    slug = slugify(common)
    prov = {}
    warnings = []

    # --- GBIF -------------------------------------------------------------
    match = gbif_match(curated_sci, refresh) or {}
    accepted = match.get("species") or match.get("canonicalName") or curated_sci
    match_type = match.get("matchType", "NONE")
    confidence = match.get("confidence", 0)
    rank = match.get("rank")
    gbif_class = match.get("class")

    if match_type != "EXACT" or confidence < 95 or match.get("status") not in (None, "ACCEPTED"):
        warnings.append(
            f"GBIF {match_type}/{confidence}%/{match.get('status')} "
            f"curated='{curated_sci}' accepted='{accepted}'"
        )
    if rank and rank != "SPECIES":
        warnings.append(f"GBIF rank is {rank}, not SPECIES")

    gbif_kingdom = match.get("kingdom")
    if (gbif_kingdom or "").strip().lower() != "animalia":
        # 11.3: a kingdom contradiction is a curator typo that must not ship.
        raise SystemExit(
            f"{common}: declared an animal but GBIF matched '{accepted}' in "
            f"kingdom {gbif_kingdom or 'NONE'}"
        )
    prov["kingdom"] = f"gbif:kingdom:{gbif_kingdom}"

    gbif_phylum = match.get("phylum")
    tax_class = tax_class_for(gbif_class, gbif_phylum)
    prov["scientificName"] = "gbif"
    if gbif_class:
        prov["taxClass"] = f"gbif:class:{gbif_class}"
    elif gbif_phylum:
        prov["taxClass"] = f"gbif:phylum:{gbif_phylum}:no-class"
    else:
        prov["taxClass"] = "gbif:unmatched"
    if not gbif_class and not gbif_phylum:
        warnings.append("GBIF returned neither class nor phylum; taxClass is a guess")

    # --- Wikipedia --------------------------------------------------------
    wiki = fetch_wikipedia(entry, accepted, common, refresh, report, prov, warnings)
    habitat_text = wiki["habitatText"]
    description = wiki["description"]
    image_url = wiki["imageUrl"]
    info_url = wiki["infoUrl"]
    image_attr = wiki["imageAttribution"]

    record = {
        "id": slug,
        "dexNumber": entry["dexNumber"],
        "commonName": common,
        "scientificName": accepted,
        "taxClass": tax_class,
        "ecosystemIds": entry["ecosystemIds"],
        "habitatText": habitat_text,
        "description": description,
        "imageUrl": image_url,
        "infoUrl": info_url,
        "imageAttribution": image_attr,
        "silhouetteRes": f"sil_{tax_class}",
        # D48: an animal carries the edible tag when the curator marked it
        # `foodSource` — game and the shellfish and insects that are eaten. It is
        # the tag and nothing else: no note is written, because a season and a
        # bag limit are a regulator's answer and change every year.
        "kingdom": "animal",
        "uses": ["edible"] if entry.get("foodSource") else [],
        "usesNote": None,
        # D34: where GBIF holds records of this species, as grid cells.
        "rangeCells": range_cells(accepted_usage_key(match), refresh),
        # D36: the taxonomic path, for the hop count on Nearest Five.
        "lineage": lineage(match),
        "provenance": prov,
    }

    if "sexingHint" in entry:
        hint = entry["sexingHint"]
        if not isinstance(hint, str) or not hint.strip():
            raise SystemExit(f"{common}: sexingHint must be a nonempty field mark")
        record["sexingHint"] = hint.strip()

    # --- curator overrides, applied last ----------------------------------
    for field, value in (entry.get("overrides") or {}).items():
        record[field] = value
        prov[field] = "override"

    for warn in warnings:
        report["gbif_warnings"].append(f"#{entry['dexNumber']:3d} {common}: {warn}")

    unknown_eco = [e for e in entry["ecosystemIds"] if e not in ecosystem_ids]
    if unknown_eco:
        raise SystemExit(f"{common}: undeclared ecosystemIds {unknown_eco}")

    return record



# A character-for-character mirror of the app's `UsesNote.CAUTION` regex
# (domain/Models.kt): anchored at a sentence start — the beginning of the
# string, or just after `.`, `!`, `?` or a newline — so "use caution: it stains"
# mid-sentence is left alone.
CAUTION_RE = re.compile(r"(^|[.!?\n]\s*)caution:", re.I)


def caution_split(note):
    """`(body, caution)` — the app's `UsesNote.cautionSplit` (11.2), in Python.

    The build enforces the caution rule and the screen renders the emphasis, so
    the two must be the same rule or a note can pass validation and then render
    with its warning buried in the body.
    """
    text = (note or "").strip()
    if not text:
        return "", None
    match = CAUTION_RE.search(text)
    if not match:
        return text, None
    start = match.start() + len(match.group(1))
    return text[:start].strip(), (text[start:].strip() or None)


def has_caution(note) -> bool:
    """True when the note carries a sentence beginning `Caution:`."""
    return caution_split(note)[1] is not None


def kept_uses_note(note, uses):
    """The app's `keptUsesNote` (domain/UserSpecies.kt), in Python.

    A tagged species keeps its note whole. An untagged one keeps the `Caution:`
    sentence and nothing else — the rest of a note describes a use no longer
    claimed, but a warning outlives the tags it arrived with. Slice 12 made this
    the rule on the user-added write path, on backup restore and in the curated
    importer (`CatalogueReconciler`), which is what lets the pipeline write a
    caution-only note at all.
    """
    text = (note or "").strip()
    if not text:
        return None
    if uses:
        return text
    return caution_split(text)[1]


def drop_edibility_sentences(text, dropped):
    """`text` with every sentence that makes an edibility claim taken out.

    The fetched prose is as much "the app" as the curated note is, and the lede
    of a mushroom article routinely opens "... is an edible mushroom found in
    ...". M35 says the app makes no edibility claim about a fungus anywhere, so
    the claim has to come out of the fetched half too.

    Whole sentences are dropped rather than reworded. What survives is still
    Wikipedia's own words, just fewer of them; rewriting would add a second body
    of unsourced prose to the one kingdom that already has more of it than the
    curator can check. Every dropped sentence is appended to `dropped` and lands
    in the report, because a species whose description loses its only sentence
    needs a curator override rather than a silence.
    """
    if not text:
        return text
    kept = []
    for sentence in SENTENCE_RE.split(text):
        if EDIBILITY_RE.search(sentence):
            dropped.append(sentence.strip())
        else:
            kept.append(sentence)
    return " ".join(kept).strip() or None


def build_fungus(entry, ecosystem_ids, refresh, report, caution_review):
    """One fungal record. The animal builder plus a caution and two guards.

    No dataset sources a fungal caution or makes one mandatory, so the curator's
    sentence is checked by nothing. The two guards stand in for what no source
    can do here:

      1. A fungus carries `uses: []` unconditionally. Not "usually empty" —
         there is no input, no override and no derivation that can put a tag on
         one, and the function refuses the row rather than dropping the claim
         quietly.
      2. No text on the record may claim edibility, curated or fetched.
    """
    common = entry["commonName"]
    curated_sci = entry["scientificName"]
    fungus_class = entry.get("fungusClass")
    slug = slugify(common)
    prov = {}
    warnings = []

    if fungus_class not in FUNGUS_CLASSES:
        raise SystemExit(
            f"{common}: fungusClass must be one of {FUNGUS_CLASSES}, got {fungus_class!r}"
        )

    overrides = entry.get("overrides") or {}
    smuggled = sorted(
        {k for k in FUNGUS_FORBIDDEN_KEYS if k in entry}
        | {k for k in FUNGUS_FORBIDDEN_KEYS if k in overrides}
    )
    if smuggled:
        raise SystemExit(
            f"{common}: fungi carry no uses (M35); this row sets {smuggled}. "
            f"A caution belongs in usesNote, and nothing else does."
        )

    # --- GBIF -------------------------------------------------------------
    match = gbif_match(curated_sci, refresh) or {}
    accepted = match.get("species") or match.get("canonicalName") or curated_sci
    match_type = match.get("matchType", "NONE")
    confidence = match.get("confidence", 0)
    rank = match.get("rank")
    gbif_kingdom = match.get("kingdom")

    if (gbif_kingdom or "").strip().lower() != "fungi":
        raise SystemExit(
            f"{common}: declared a fungus but GBIF matched '{accepted}' in "
            f"kingdom {gbif_kingdom or 'NONE'}"
        )
    prov["kingdom"] = f"gbif:kingdom:{gbif_kingdom}"
    prov["scientificName"] = "gbif"
    # Growth form is editorial judgment (D13): GBIF's
    # orders cut across cap-and-stem and shelf, so the curator names it.
    prov["taxClass"] = "curated"
    prov["silhouetteRes"] = "curated"
    # Written out rather than left absent, so a reader of the asset can see that
    # the empty uses list is a rule and not a species that happened to miss one.
    prov["uses"] = "none:fungi-carry-no-uses"

    if match_type != "EXACT" or confidence < 95 or match.get("status") not in (None, "ACCEPTED"):
        warnings.append(
            f"GBIF {match_type}/{confidence}%/{match.get('status')} "
            f"curated='{curated_sci}' accepted='{accepted}'"
        )
    if rank and rank != "SPECIES":
        warnings.append(f"GBIF rank is {rank}, not SPECIES")

    # --- Wikipedia (and the curator's caution-review aid) -------------------
    wiki = fetch_wikipedia(
        entry, accepted, common, refresh, report, prov, warnings,
        caution_review, FUNGI_REVIEW_WORDS,
    )

    dropped = []
    description = drop_edibility_sentences(wiki["description"], dropped)
    habitat_text = drop_edibility_sentences(wiki["habitatText"], dropped)
    if dropped:
        prov["edibilityScrub"] = f"dropped {len(dropped)} sentence(s)"
        report["fungi_edibility_dropped"].extend(f"{common}: {d}" for d in dropped)
    if wiki["description"] and not description:
        warnings.append("every sentence of the description claimed edibility; needs an override")
    if wiki["habitatText"] and not habitat_text:
        warnings.append("every sentence of the habitat text claimed edibility; needs an override")

    uses_note = (entry.get("usesNote") or "").strip() or None

    record_out = {
        "id": slug,
        "dexNumber": entry["dexNumber"],
        "commonName": common,
        "scientificName": accepted,
        "taxClass": fungus_class,
        "kingdom": "fungus",
        "ecosystemIds": entry["ecosystemIds"],
        "habitatText": habitat_text,
        "description": description,
        "imageUrl": wiki["imageUrl"],
        "infoUrl": wiki["infoUrl"],
        "imageAttribution": wiki["imageAttribution"],
        "silhouetteRes": f"sil_{fungus_class}",
        # M35, unconditionally. `kept_uses_note` with no tags keeps the
        # `Caution:` sentence and discards the rest, which is the same rule the
        # app applies on import — so what is written here is what will render.
        "uses": [],
        "usesNote": kept_uses_note(uses_note, []),
        # D34: where GBIF holds records of this species, as grid cells.
        "rangeCells": range_cells(accepted_usage_key(match), refresh),
        # D36: the taxonomic path, for the hop count on Nearest Five.
        "lineage": lineage(match),
        "provenance": prov,
        # Pipeline-internal, stripped before the asset is written.
        "_curatedNote": uses_note,
        "_edibilityDropped": len(dropped),
    }

    for field, value in overrides.items():
        record_out[field] = value
        prov[field] = "override"

    # The assertion the whole builder exists to make, taken after the overrides
    # so nothing applied last can undo it. A plain `assert` would vanish under
    # `python3 -O`, and this one is a safety rule rather than a sanity check.
    if record_out["uses"]:
        raise SystemExit(f"{common}: a fungus ended the build carrying a use")
    if EDIBILITY_RE.search(record_out["usesNote"] or ""):
        raise SystemExit(
            f"{common}: the caution uses an edibility word. The app makes no edibility "
            f"claim about a fungus (M35) — say what the species does, not what it is "
            f"good for."
        )

    for warn in warnings:
        report["gbif_warnings"].append(f"F{entry['dexNumber']:03d} {common}: {warn}")

    unknown_eco = [e for e in entry["ecosystemIds"] if e not in ecosystem_ids]
    if unknown_eco:
        raise SystemExit(f"{common}: undeclared ecosystemIds {unknown_eco}")

    return record_out


ANIMAL_CLASSES = {"bird", "mammal", "reptile", "amphibian", "fish", "insect", "other_invertebrate"}


def build_cactus(entry, refresh):
    name = entry["scientificName"]
    match = gbif_match(name, refresh) or {}
    if (match.get("family") != "Cactaceae" or match.get("rank") != "SPECIES"
            or match.get("canonicalName") != name or match.get("status") != "ACCEPTED"):
        raise SystemExit(f"{name}: expected an accepted Cactaceae species in GBIF")
    key = match["usageKey"]
    return {
        **entry,
        "id": slugify(entry["commonName"]),
        "kingdom": "cacti",
        "taxClass": "cactus",
        "silhouetteRes": "sil_cactus",
        "uses": [],
        "usesNote": None,
        "lineage": lineage(match),
        "rangeCells": range_cells(key, refresh),
        "infoUrl": f"https://www.gbif.org/species/{key}",
        "imageUrl": None,
        "imageAttribution": None,
        "provenance": {"scientificName": f"gbif:{key}", "description": "curated", "habitatText": "curated"},
    }


def validate(catalogue, ecosystem_ids, internals, expected_counts):
    """Everything section 11.3 says must hold before the asset is written.

    `internals` maps a species id to the pipeline-only facts the asset does not
    carry — the curator's note as written, before `kept_uses_note` trimmed it.
    """
    species = catalogue["species"]
    problems = []

    animals = [s for s in species if s["kingdom"] == "animal"]
    fungi = [s for s in species if s["kingdom"] == "fungus"]
    cacti = [s for s in species if s["kingdom"] == "cacti"]
    # The counts come from the curated inputs rather than from literals here. The check
    # this is: every species the curator listed reached the asset, and the numbering is a
    # gapless 1..N per kingdom. Hardcoding the totals meant every expansion failed the
    # build on its own success, which teaches whoever hits it to edit the guard — and a
    # guard nobody trusts catches nothing.
    for kingdom, built_species in (("animal", animals), ("fungus", fungi), ("cacti", cacti)):
        wanted = expected_counts.get(kingdom, 0)
        if len(built_species) != wanted:
            problems.append(
                f"expected {wanted} {kingdom}s from the curated input, "
                f"got {len(built_species)}"
            )
        numbers = sorted(s["dexNumber"] for s in built_species)
        if numbers != list(range(1, len(built_species) + 1)):
            problems.append(
                f"{kingdom} dexNumbers are not exactly 1..{len(built_species)} "
                f"with no duplicates"
            )
    if len(species) != sum(expected_counts.values()):
        problems.append(
            f"expected {sum(expected_counts.values())} species, got {len(species)}"
        )

    dupes = [i for i, n in Counter(s["id"] for s in species).items() if n > 1]
    if dupes:
        problems.append(f"duplicate species ids: {dupes}")

    for s in species:
        sid = s["id"]
        for field in ("id", "commonName", "scientificName", "taxClass", "silhouetteRes", "kingdom"):
            if not s.get(field):
                problems.append(f"{sid}: missing {field}")
        if not s["ecosystemIds"]:
            problems.append(f"{sid}: no ecosystemIds")
        for eco in s["ecosystemIds"]:
            if eco not in ecosystem_ids:
                problems.append(f"{sid}: undeclared ecosystem {eco}")
        if set(s["uses"]) - {"edible"}:
            problems.append(f"{sid}: uses outside {{edible}}: {s['uses']}")
        if not s["uses"] and s["usesNote"] and not has_caution(s["usesNote"]):
            problems.append(f"{sid}: usesNote with no use tag and no Caution: sentence")
        for gone in ("medicinalActivities", "medicinalRecordCount", "usesAttribution"):
            if gone in s:
                problems.append(f"{sid}: carries {gone}, a Duke's field that left with the plants")

        if s["kingdom"] == "animal":
            if s["taxClass"] not in ANIMAL_CLASSES:
                problems.append(f"{sid}: bad animal taxClass {s['taxClass']}")
            elif s["silhouetteRes"] != f"sil_{s['taxClass']}":
                problems.append(f"{sid}: silhouetteRes does not match taxClass")
            # D48: an animal may carry the edible tag and nothing else; no note is
            # written, because a season and a bag limit go stale within the year.
            if s["usesNote"]:
                problems.append(f"{sid}: an animal carries a note")
        elif s["kingdom"] == "cacti":
            if s["taxClass"] != "cactus" or s["silhouetteRes"] != "sil_cactus":
                problems.append(f"{sid}: invalid cactus class or silhouette")
        elif s["kingdom"] == "fungus":
            internal = internals.get(sid, {})
            if s["taxClass"] not in FUNGUS_CLASSES:
                problems.append(f"{sid}: bad fungus taxClass {s['taxClass']}")
            elif s["silhouetteRes"] != f"sil_{s['taxClass']}":
                problems.append(f"{sid}: silhouetteRes does not match taxClass")
            # M35, checked again on the finished asset rather than only inside the
            # builder: this is the assertion a reviewer can run against a file
            # somebody hand-edited, which is the failure the builder cannot see.
            if s["uses"]:
                problems.append(f"{sid}: a fungus carries a use tag")
            # A fungus used to be *required* to carry a caution, harmless ones
            # included. That rule wrote a warning onto the turkey tail and the
            # puffball, and what it produced was not safety but noise: thirty
            # paragraphs of look-alike keys in an app whose whole point is that
            # collecting things is fun. This is a dex, not a foraging guide, and
            # nobody decides what to eat from it. A note is now written only when
            # the species itself is dangerous, and it is one short sentence.
            if s["usesNote"] and len(s["usesNote"]) > USES_NOTE_MAX_CHARS:
                problems.append(
                    f"{sid}: usesNote is {len(s['usesNote'])} characters, over {USES_NOTE_MAX_CHARS}"
                )
            # A fungus has no use tag by construction, so anything written outside
            # the caution sentence is dropped on import; refuse it rather than
            # discard it.
            curated = internal.get("curatedNote")
            if curated and caution_split(curated)[0]:
                problems.append(
                    f"{sid}: a fungal usesNote must be a 'Caution:' sentence only — a "
                    f"fungus carries no use for the rest of it to describe"
                )
            for field in ("usesNote", "description", "habitatText"):
                if EDIBILITY_RE.search(s.get(field) or ""):
                    problems.append(
                        f"{sid}: {field} claims something about edibility; the app makes "
                        f"no edibility claim about a fungus (M35)"
                    )
        else:
            problems.append(f"{sid}: unknown kingdom {s['kingdom']}")

    return problems


def write_report(catalogue, report, path, internals):
    species = catalogue["species"]
    animals = [s for s in species if s["kingdom"] == "animal"]
    fungi = [s for s in species if s["kingdom"] == "fungus"]
    cacti = [s for s in species if s["kingdom"] == "cacti"]
    lines = []
    add = lines.append
    add("BioDex — catalogue build report")
    add(f"generated: {time.strftime('%Y-%m-%d %H:%M:%S')}")
    add(f"HTTP requests made: {HTTP_REQUESTS}   cache hits: {CACHE_HITS}")
    add("")

    def coverage(title, group):
        total = len(group)
        if not total:
            return
        add(title)
        add(f"  species              {total}")
        add(f"  habitatText          {sum(1 for s in group if s['habitatText'])}/{total}")
        add(f"  description          {sum(1 for s in group if s['description'])}/{total}")
        add(f"  imageUrl             {sum(1 for s in group if s['imageUrl'])}/{total}")
        add(f"  imageAttribution     {sum(1 for s in group if s['imageAttribution'])}/{total}")
        add(f"  infoUrl              {sum(1 for s in group if s['infoUrl'])}/{total}")
        add("")

    add(f"COVERAGE  (lede fallback across all groups: {len(report['lede_fallback'])})")
    add("")
    coverage("ANIMALS", animals)
    coverage("FUNGI", fungi)
    coverage("CACTI", cacti)

    add("CLASS DISTRIBUTION")
    for kingdom, group in (("animal", animals), ("fungus", fungi), ("cacti", cacti)):
        add(f"  {kingdom}")
        for cls, n in sorted(Counter(s["taxClass"] for s in group).items(), key=lambda kv: -kv[1]):
            add(f"    {cls:20s} {n}")
    add("")

    add("ECOSYSTEM DISTRIBUTION (a species counts in each of its ecosystems)")
    animal_eco, fungus_eco = Counter(), Counter()
    cactus_eco = Counter(e for s in cacti for e in s["ecosystemIds"])
    for s in animals:
        animal_eco.update(s["ecosystemIds"])
    for s in fungi:
        fungus_eco.update(s["ecosystemIds"])
    for eco in catalogue["ecosystems"]:
        add(
            f"  {eco['name']:30s} {animal_eco[eco['id']]:3d} animals  "
            f"{fungus_eco[eco['id']]:3d} fungi  {cactus_eco[eco['id']]:3d} cacti"
        )
    add("")

    def block(title, items):
        add(f"{title} ({len(items)})")
        for item in items:
            add(f"  - {item}")
        add("")

    # D34: a species with no cells draws no map at all, which is a real outcome and not
    # an error — but a long list here means the range fetch is failing rather than the
    # species being genuinely unrecorded, and that is worth seeing at a glance.
    block(
        "NO RANGE MAP — GBIF HAS NO OCCURRENCE RECORDS",
        [
            f"{sp['commonName']} ({sp['scientificName']})"
            for sp in catalogue["species"] if not sp.get("rangeCells")
        ],
    )
    add(
        f"Range maps: {sum(1 for sp in catalogue['species'] if sp.get('rangeCells'))} "
        f"of {len(catalogue['species'])} species shaded, "
        f"{RANGE_GRID_W}x{RANGE_GRID_H} grid"
    )
    add("")

    # D36.  A blank rank is expected rather than wrong — GBIF's backbone gives
    # no class to a ray-finned fish and no order to our reptiles — but a rank
    # going blank for a species that used to have one would change every hop
    # count around it, so the build says out loud where the gaps are.
    gaps = [
        f"{sp['commonName']} ({sp['scientificName']}) — no "
        + ", ".join(r for r in LINEAGE_RANKS if not (sp.get("lineage") or {}).get(r))
        for sp in catalogue["species"]
        if any(not (sp.get("lineage") or {}).get(r) for r in LINEAGE_RANKS)
    ]
    block("LINEAGE GAPS — GBIF FILLS NO VALUE AT THIS RANK", gaps)
    add(
        f"Lineage: {sum(1 for sp in catalogue['species'] if sp.get('lineage'))} "
        f"of {len(catalogue['species'])} species classified, {len(gaps)} with a gap"
    )
    add("")

    block("GBIF MATCHES NEEDING CURATOR REVIEW", report["gbif_warnings"])
    add("FUNGI — EVERY CAUTION BELOW IS UNSOURCED")
    add("  No dataset decided which of these species needs a warning or what it should")
    add("  say. Nothing downstream checks this text.")
    add("  It is the deliverable of the fungi slice, and it is read by a human or by")
    add("  nobody. Read every line.")
    add("")
    for s in sorted(fungi, key=lambda r: r["dexNumber"]):
        add(f"  F{s['dexNumber']:03d} {s['commonName']} ({s['scientificName']}) [{s['taxClass']}]")
        add(f"        {s['usesNote']}")
    add("")
    block(
        "FUNGI — EDIBILITY SENTENCES DROPPED FROM FETCHED PROSE (M35)",
        report["fungi_edibility_dropped"],
    )
    block("HABITAT TEXT FELL BACK TO THE SUMMARY LEDE", report["lede_fallback"])
    block("NO WIKIPEDIA PAGE FOUND", report["no_wikipedia"])
    block("NO IMAGE URL", [s["commonName"] for s in species if not s["imageUrl"]])
    block("NO IMAGE ATTRIBUTION", [s["commonName"] for s in species if not s["imageAttribution"]])
    block("NO HABITAT TEXT AT ALL", [s["commonName"] for s in species if not s["habitatText"]])

    text = "\n".join(lines)
    path.write_text(text, encoding="utf-8")
    return text


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--out", default=str(DEFAULT_OUT), help="path of the generated pacific.json")
    ap.add_argument("--region", default=str(HERE / "region.json"))
    ap.add_argument("--animals", default=str(HERE / "curated_animals.json"))
    ap.add_argument("--fungi", default=str(HERE / "curated_fungi.json"))
    ap.add_argument("--refresh", action="store_true", help="ignore the cache and re-fetch everything")
    ap.add_argument("--only", type=int, default=0, help="build only the first N of each kingdom")
    args = ap.parse_args()

    with open(args.region, encoding="utf-8") as fh:
        region = json.load(fh)
    with open(args.animals, encoding="utf-8") as fh:
        animals_input = json.load(fh)
    with open(args.fungi, encoding="utf-8") as fh:
        fungi_input = json.load(fh)

    with Path(args.region).with_name("curated_cacti.json").open(encoding="utf-8") as fh:
        cactus_entries = json.load(fh)["species"]

    ecosystems = region["ecosystems"]
    ecosystem_ids = {e["id"] for e in ecosystems}
    animal_entries = animals_input["species"]
    fungus_entries = fungi_input["species"]
    # What the curator asked for, which is what `validate` holds the asset to.
    expected_counts = {
        "animal": len(animal_entries),
        "fungus": len(fungus_entries),
        "cacti": len(cactus_entries),
    }
    if args.only:
        animal_entries = animal_entries[: args.only]
        fungus_entries = fungus_entries[: args.only]
        cactus_entries = cactus_entries[: args.only]

    report = defaultdict(list)
    built = []
    failures = []

    for i, entry in enumerate(animal_entries, 1):
        print(f"[animal {i:3d}/{len(animal_entries)}] {entry['commonName']}", flush=True)
        try:
            built.append(build_species(entry, ecosystem_ids, args.refresh, report))
        except SystemExit:
            raise
        except Exception as exc:
            failures.append(f"{entry['commonName']}: {type(exc).__name__}: {exc}")
            print(f"    !! FAILED: {exc}", file=sys.stderr)

    caution_review = []
    for i, entry in enumerate(fungus_entries, 1):
        print(f"[fungus {i:3d}/{len(fungus_entries)}] {entry['commonName']}", flush=True)
        try:
            built.append(
                build_fungus(entry, ecosystem_ids, args.refresh, report, caution_review)
            )
        except SystemExit:
            raise
        except Exception as exc:
            failures.append(f"{entry['commonName']}: {type(exc).__name__}: {exc}")
            print(f"    !! FAILED: {exc}", file=sys.stderr)

    built.extend(build_cactus(entry, args.refresh) for entry in cactus_entries)

    # Each group starts at 1,
    # and the importer applies the per-kingdom base (11.1).
    kingdom_order = {"animal": 0, "fungus": 1, "cacti": 2}
    built.sort(key=lambda s: (kingdom_order[s["kingdom"]], s["dexNumber"]))

    # C03: every region's species share one table, keyed by a slug of the common name, so a
    # second region's House Sparrow needs an id the Pacific's cannot already hold.
    id_prefix = region.get("idPrefix", "")
    for record in built:
        record["id"] = id_prefix + record["id"]
    apply_shared_ids(built, region)

    # Lift the pipeline-only facts out of the records before anything is written.
    internals = {}
    for record in built:
        internals[record["id"]] = {
            "curatedNote": record.pop("_curatedNote", None),
            "edibilityDropped": record.pop("_edibilityDropped", 0),
        }

    catalogue = {
        "catalogueVersion": region.get("catalogueVersion", 1),
        "regionId": region["regionId"],
        "regionName": region["regionName"],
        # D34: the map outline every species is drawn over, once for the whole
        # region rather than once per species — it is the same world each time.
        "rangeGridWidth": RANGE_GRID_W,
        "rangeGridHeight": RANGE_GRID_H,
        "landMask": land_mask(args.refresh),
        "ecosystems": ecosystems,
        "species": built,
    }

    CACHE_DIR.mkdir(parents=True, exist_ok=True)
    # Where a caution is written FROM, because nothing else sources one.
    caution_path = CACHE_DIR / (
        "fungi_caution_review.txt" if not id_prefix
        else f"fungi_caution_review-{region['regionId']}.txt"
    )
    caution_path.write_text(
        "Wikipedia toxicity / similar-species / identification section text, for\n"
        "WRITING and then CHECKING the hand-written cautions in curated_fungi.json.\n"
        "Never copied into the asset verbatim.\n\n"
        + "\n".join(caution_review),
        encoding="utf-8",
    )

    out = Path(args.out).resolve()

    # One report per region, so building the second does not overwrite the first's.
    report_name = "report.txt" if not id_prefix else f"report-{region['regionId']}.txt"
    report_text = write_report(catalogue, report, CACHE_DIR / report_name, internals)
    print("\n" + report_text)

    if failures:
        print("SPECIES THAT FAILED ENTIRELY:", file=sys.stderr)
        for f in failures:
            print(f"  - {f}", file=sys.stderr)
        return 1

    if not args.only:
        problems = validate(catalogue, ecosystem_ids, internals, expected_counts)
        if problems:
            print("VALIDATION FAILED:", file=sys.stderr)
            for p in problems:
                print(f"  - {p}", file=sys.stderr)
            return 1

    # The trap this closes: the app imports the asset only when `catalogueVersion`
    # differs from the one already in the database (ARCHITECTURE.md 3.3), so a
    # content change shipped under the old number installs and changes nothing —
    # silently, on a phone, after a full build. Caught here instead, where the fix
    # is one line in region.json.
    if not args.only and out.exists():
        try:
            previous = json.loads(out.read_text(encoding="utf-8"))
        except (OSError, ValueError):
            previous = None
        if previous is not None:
            same_version = previous.get("catalogueVersion") == catalogue.get("catalogueVersion")
            changed = {k: v for k, v in catalogue.items() if k != "catalogueVersion"} != \
                {k: v for k, v in previous.items() if k != "catalogueVersion"}
            if same_version and changed:
                print(
                    f"REFUSING TO WRITE: the catalogue's content changed but "
                    f"catalogueVersion is still {catalogue.get('catalogueVersion')}. "
                    f"A phone that already imported that version would ignore this "
                    f"asset. Bump catalogueVersion in {args.region}.",
                    file=sys.stderr,
                )
                return 1

    out.parent.mkdir(parents=True, exist_ok=True)
    with out.open("w", encoding="utf-8") as fh:
        json.dump(catalogue, fh, ensure_ascii=False, indent=2)
        fh.write("\n")
    print(f"\nwrote {out} ({len(built)} species)")
    print(f"report: {CACHE_DIR / report_name}")
    print(f"caution review: {caution_path}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
