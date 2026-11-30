#!/usr/bin/env python3
"""
Captures of the editor on the computer (T39): the real page (app/src/main/assets/web/index.html) served by a small
local stand-in for the tablet, with sample data, and photographed by Chrome headless in Portuguese and in English.
The texts come from the app's own strings (the same map the tablet sends), so the page says exactly what it says on
the tablet.
    tools/screenshots_web.py <folder>        (writes <folder>/pt-BR/*.png and <folder>/en/*.png)
"""
import html
import json
import re
import subprocess
import sys
import tempfile
import threading
import struct
import zlib
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PAGE = ROOT / "app/src/main/assets/web/index.html"
SERVER = ROOT / "app/src/main/java/br/app/stagebook/data/web/WebEditorServer.kt"
CHROME = "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"
LANGS = {"pt-BR": ROOT / "app/src/main/res/values-pt-rBR/strings.xml", "en": ROOT / "app/src/main/res/values/strings.xml"}


def app_strings(xml):
    """name → text of an Android strings.xml (plain strings; the page only uses those)."""
    out = {}
    for m in re.finditer(r'<string name="([^"]+)"[^>]*>(.*?)</string>', xml.read_text(encoding="utf-8"), re.S):
        out[m.group(1)] = html.unescape(m.group(2)).replace("\\'", "'").replace('\\"', '"').replace("\\n", "\n")
    return out


def page_strings(lang):
    """The texts the tablet sends the page (WEB_STRINGS), in [lang], with the chords profile's lyrics label."""
    kt = SERVER.read_text(encoding="utf-8")
    block = kt[kt.index("val WEB_STRINGS = mapOf("):]
    block = block[:block.index("\n        )")]
    names = dict(re.findall(r'"(\w+)" to R\.string\.(\w+)', block))
    texts = app_strings(LANGS[lang])
    out = {k: texts.get(v, "") for k, v in names.items()}
    out["lyrics"] = texts.get("editor_lyrics_chords", out.get("lyrics", ""))
    # plurals come as three texts (0, 1, other), as WebEditorServer.texts sends them; Portuguese counts 0 as "one"
    xml = LANGS[lang].read_text(encoding="utf-8")
    for name, res in (("songCount", "song_count"), ("breakCount", "break_count"), ("pdfFacts", "editor_pdf_facts"), ("plays", "songs_plays"),
                      ("historySummary", "history_summary"), ("historyDays", "history_days"),
                      ("reviewReady", "scan_ready"), ("reviewDecide", "scan_to_decide"), ("reviewMissing", "scan_missing_count")):
        forms = dict(re.findall(r'<item quantity="(\w+)">(.*?)</item>', re.search(rf'<plurals name="{res}">(.*?)</plurals>', xml, re.S).group(1)))
        other = forms["other"]
        out[name + "0"] = forms["one"] if lang == "pt-BR" else other
        out[name + "1"], out[name + "N"] = forms["one"], other
    return out


# sample library: made-up lyrics (never a real song's), the same names as the app's own captures
SAMPLE = {
    "pt-BR": {
        "tags": ["Nacional", "Internacional", "Rock"],
        "lyrics": "[Intro]\n[G]  [D]  [Em]  [C]\n\n[Verso 1]\n[G]Uma linha de e[D]xemplo\n[Em]Outra linha in[C]ventada\n\n[Refrão]\n[G]O refrão de [D]teste\n[C]Fica aqui de e[D]xemplo",
        "set": "Show de sábado", "from": "Celular da Ana", "app": "Tablet do palco",
        "days": ["Sábado, 21 de novembro de 2026", "Sábado, 14 de novembro de 2026", "Sábado, 7 de novembro de 2026"],
    },
    "en": {
        "tags": ["Local", "International", "Rock"],
        "lyrics": "[Intro]\n[G]  [D]  [Em]  [C]\n\n[Verse 1]\n[G]A sample line of [D]words\n[Em]Another made-up [C]line\n\n[Chorus]\n[G]The chorus for [D]testing\n[C]Stays here as a [D]sample",
        "set": "Saturday show", "from": "Ana's phone", "app": "Stage tablet",
        "days": ["Saturday, November 21, 2026", "Saturday, November 14, 2026", "Saturday, November 7, 2026"],
    },
}


def library(lang):
    s = SAMPLE[lang]
    nat, intl, rock = s["tags"]
    # id, title, artist, year, key, tags, bpm, capo, backing track: the rows show key, BPM, capo and the wave like the device's
    songs = [
        ("1", "Hazard", "Richard Marx", "1991", "D", [intl], 96, 0, False), ("2", "Malandragem", "Cássia Eller", "1994", "C", [nat, rock], 120, 2, True),
        ("3", "Tempo Perdido", "Legião Urbana", "1986", "Am", [nat, rock], 0, 0, False), ("4", "Wild Horses", "The Rolling Stones", "1971", "G", [intl], 72, 3, False),
        ("5", "Por Enquanto", "Legião Urbana", "1985", "E", [nat], 0, 0, True), ("6", "Sem Nada", "Banda Fictícia", "", "", [], 0, 0, False),
    ]
    return [{"id": i, "title": t, "author": a, "year": y, "key": k, "tags": tg, "bpm": bpm, "capo": capo, "hasTrack": track}
            for i, t, a, y, k, tg, bpm, capo, track in songs]


def played(lang):
    """What was played this month: three show days, the latest first, and each song with its count."""
    s, lib = SAMPLE[lang], library(lang)
    def line(i, setlist=True): return {"title": lib[i]["title"], "author": lib[i]["author"], "setlist": s["set"] if setlist else ""}
    days = [(s["days"][0], [line(1, False), line(3, False)]), (s["days"][1], [line(2), line(0), line(4)]), (s["days"][2], [line(0), line(1), line(3)])]
    counts = {}
    for _, songs in days:
        for x in songs:
            counts[(x["title"], x["author"])] = counts.get((x["title"], x["author"]), 0) + 1
    return {"total": 8, "songs": 8, "days": [{"day": f"2026-11-{21 - 7 * n}", "name": name, "songs": songs} for n, (name, songs) in enumerate(days)],
            "counts": [{"title": t, "author": a, "times": n} for (t, a), n in sorted(counts.items(), key=lambda kv: (-kv[1], kv[0][0]))]}


def review(lang):
    """What the 3 words bring: one of mine, one that came along, one to choose, one left out."""
    lib = library(lang)
    mine = lib[1]
    return {"token": "t", "name": SAMPLE[lang]["set"], "songsOnly": False, "rows": [
        {"title": mine["title"], "artist": mine["author"], "status": "have", "key": mine["key"], "bpm": mine["bpm"], "capo": mine["capo"], "hasTrack": True, "candidates": []},
        {"title": "Canção do Vento" if lang == "pt-BR" else "Wind Song", "artist": "Banda Fictícia", "status": "came", "key": "Em", "bpm": 88, "capo": 0, "hasTrack": False, "candidates": []},
        {"title": "Tempo Perdido", "artist": "Legião Urbana", "status": "similar", "key": "", "bpm": 0, "capo": 0, "hasTrack": False,
         "candidates": [{"id": "3", "title": "Tempo Perdido", "author": "Legião Urbana"}, {"id": "4", "title": "Tempo Perdido (ao vivo)", "author": "Legião Urbana"}]},
        {"title": "Faixa Ausente" if lang == "pt-BR" else "Missing Song", "artist": "Trio Imaginário", "status": "missing", "key": "", "bpm": 0, "capo": 0, "hasTrack": False, "candidates": []},
    ]}


class Stand(BaseHTTPRequestHandler):
    lang = "pt-BR"
    scene = "musica"

    def send(self, code, body, ctype="application/json"):
        b = body.encode() if isinstance(body, str) else body
        self.send_response(code)
        self.send_header("Content-Type", ctype + "; charset=utf-8")
        self.send_header("Content-Length", str(len(b)))
        self.end_headers()
        self.wfile.write(b)

    def log_message(self, *a):
        pass

    def do_POST(self):
        self.do_GET()

    def do_GET(self):
        lang, s = Stand.lang, SAMPLE[Stand.lang]
        p = self.path.split("?")[0]
        if p == "/frame":
            # the page in a 360 px frame: headless Chrome won't make a window narrower than ~500 px, a frame can be
            return self.send(200, '<body style="margin:0;background:#121212"><iframe src="/" width="360" height="1500" style="border:0"></iframe>', "text/html")
        if p == "/":
            # the real page, and a few lines that drive it to the scene (the page itself doesn't change)
            drive = {
                "musica": "await open('2');",
                "setlist": "tab('sets'); await openSet('s1');",
                "importar": "tab('import');",
                "recebido": "tab('import'); showReview(" + json.dumps(review(lang), ensure_ascii=False) + ", 'words-status'); document.querySelectorAll('#view-import .blocks > div').forEach((d) => { if (!d.contains($('review'))) d.hidden = true; });",
                "pedido": "",
                "pdf": "await open('3');",
                "tocadas": "tab('played');",
            }[Stand.scene]
            js = f"<script>setTimeout(async () => {{ {drive} }}, 400);</script></body>"
            return self.send(200, PAGE.read_text(encoding="utf-8").replace("</body>", js), "text/html")
        if p == "/api/strings":
            return self.send(200, json.dumps(page_strings(lang), ensure_ascii=False))
        if p == "/api/session":
            return self.send(401, "{}") if Stand.scene == "pedido" else self.send(200, json.dumps({"app": s["app"]}, ensure_ascii=False))
        if p == "/api/songs":
            return self.send(200, json.dumps(library(lang), ensure_ascii=False))
        if p.startswith("/api/songs/"):
            song = next(x for x in library(lang) if x["id"] == p.rsplit("/", 1)[1])
            if Stand.scene == "pdf":
                # a song that is a PDF: the card takes the place of the lyrics (the lyrics stay under it)
                return self.send(200, json.dumps({**song, "tempo": "", "text": s["lyrics"], "track": "", "trackName": "", "capo": 0, "pdf": "3-cifra.pdf",
                                                  "pdfName": "Tempo Perdido - cifra.pdf", "pdfPages": 3, "pdfBytes": 412000}, ensure_ascii=False))
            return self.send(200, json.dumps({**song, "tempo": "92", "text": s["lyrics"], "track": song["id"] + "-faixa.ogg",
                                              "trackName": "malandragem-multitrack", "capo": 2}, ensure_ascii=False))
        if p == "/api/sets":
            return self.send(200, json.dumps([{"id": "s1", "name": s["set"], "count": 4}, {"id": "s2", "name": "18/10/2026 20:30", "count": 6}], ensure_ascii=False))
        if p.startswith("/api/sets/"):
            return self.send(200, json.dumps({"id": "s1", "name": s["set"], "songs": library(lang)[:4], "breaks": [2]}, ensure_ascii=False))
        if p == "/api/played":
            return self.send(200, json.dumps(played(lang), ensure_ascii=False))
        if p == "/api/band":
            return self.send(200, json.dumps([{"id": "b1", "from": s["from"], "name": s["set"], "count": 12, "updated": False}], ensure_ascii=False))
        return self.send(404, "{}")


# each scene's height: the import tab is a long page, the others fit a laptop screen
HEIGHTS = {"pedido": 600, "musica": 940, "setlist": 820, "importar": 1900, "recebido": 820, "pdf": 820, "tocadas": 900}
EXTRA = 120   # headless Chrome repeats the top of the page in the last rows: shot taller, then the bottom is cut


def crop_top(path, height):
    """Keeps the top [height] rows of a PNG. Only the first rows stay, so each row's filter (which looks at the row
    above) still holds: the data is cut, never decoded."""
    data = Path(path).read_bytes()
    pos, chunks = 8, []
    while pos < len(data):
        n = struct.unpack(">I", data[pos:pos + 4])[0]
        chunks.append((data[pos + 4:pos + 8], data[pos + 8:pos + 8 + n]))
        pos += 12 + n
    ihdr = next(d for t, d in chunks if t == b"IHDR")
    w, h, depth, ctype = struct.unpack(">IIBB", ihdr[:10])
    if h <= height: return
    channels = {0: 1, 2: 3, 4: 2, 6: 4}[ctype]
    stride = 1 + w * channels * depth // 8
    raw = zlib.decompress(b"".join(d for t, d in chunks if t == b"IDAT"))[:stride * height]
    def chunk(t, d): return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)
    out = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">II", w, height) + ihdr[8:]) + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b"")
    Path(path).write_bytes(out)


def shoot(url, out, profile, height, width=1440):
    subprocess.run([CHROME, "--headless=new", f"--user-data-dir={profile}", "--no-first-run", "--disable-gpu", "--hide-scrollbars",
                    "--force-device-scale-factor=1", f"--window-size={width},{height + EXTRA}", "--virtual-time-budget=4000",
                    f"--screenshot={out}", url], check=True, capture_output=True, timeout=60)
    crop_top(out, height)


def main(dest, narrow=False):
    server = ThreadingHTTPServer(("127.0.0.1", 0), Stand)
    threading.Thread(target=server.serve_forever, daemon=True).start()
    url = f"http://127.0.0.1:{server.server_port}/"
    with tempfile.TemporaryDirectory() as profile:
        if narrow:
            # a phone's width (the page is responsive): only for checking, never for the help
            for lang in LANGS:
                folder = Path(dest) / f"{lang}-360"
                folder.mkdir(parents=True, exist_ok=True)
                for scene in ("musica", "setlist", "recebido"):
                    Stand.lang, Stand.scene = lang, scene
                    shoot(url + "frame", str(folder / f"editor_web_{scene}_360.png"), profile, 1500, 400)
            server.shutdown()
            return
        for lang in LANGS:
            folder = Path(dest) / lang
            folder.mkdir(parents=True, exist_ok=True)
            for n, scene in enumerate(["pedido", "musica", "setlist", "importar", "recebido", "pdf", "tocadas"], 1):
                Stand.lang, Stand.scene = lang, scene
                shoot(url, str(folder / f"editor_web_{n}_{scene}.png"), profile, HEIGHTS[scene])
    server.shutdown()
    print("capturas do editor web em:", dest)


if __name__ == "__main__":
    main(sys.argv[1], "--narrow" in sys.argv[2:])
