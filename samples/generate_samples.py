"""Generate real .apkg samples for the Fiche parser tests.

Uses the official `anki` Python package (same Rust backend as Anki desktop)
to export modern and legacy packages, and `genanki` for an older third-party
schema-11 style package.

Run with the venv at E:\\fiche-tools\\venv (Python 3.12):
    /e/fiche-tools/venv/Scripts/python.exe samples/generate_samples.py
"""
from __future__ import annotations

import math
import os
import shutil
import struct
import tempfile
import wave
import zlib
from pathlib import Path

HERE = Path(__file__).resolve().parent
MEDIA_SRC = HERE / "media_src"
OUT = HERE / "out"


def make_png(path: Path, w: int, h: int, rgb: tuple[int, int, int]) -> None:
    def chunk(tag: bytes, data: bytes) -> bytes:
        return (
            struct.pack(">I", len(data))
            + tag
            + data
            + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)
        )

    raw = b"".join(b"\x00" + bytes(rgb) * w for _ in range(h))
    data = b"\x89PNG\r\n\x1a\n"
    data += chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 2, 0, 0, 0))
    data += chunk(b"IDAT", zlib.compress(raw, 9))
    data += chunk(b"IEND", b"")
    path.write_bytes(data)


def make_wav(path: Path, seconds: float = 0.25, freq: float = 440.0, rate: int = 8000) -> None:
    n = int(seconds * rate)
    frames = b"".join(
        struct.pack("<h", int(12000 * math.sin(2 * math.pi * freq * i / rate))) for i in range(n)
    )
    with wave.open(str(path), "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(rate)
        w.writeframes(frames)


def make_media():
    MEDIA_SRC.mkdir(parents=True, exist_ok=True)
    make_png(MEDIA_SRC / "cell.png", 96, 48, (80, 140, 220))
    make_png(MEDIA_SRC / "slide1.png", 120, 60, (230, 170, 60))
    make_png(MEDIA_SRC / "slide2.png", 120, 60, (90, 190, 120))
    make_png(MEDIA_SRC / "中文 图.png", 40, 40, (200, 90, 120))
    make_wav(MEDIA_SRC / "hello.wav")
    (MEDIA_SRC / "diagram.svg").write_text(
        '<svg xmlns="http://www.w3.org/2000/svg" width="80" height="40">'
        '<rect x="2" y="2" width="76" height="36" fill="#4a90d9"/></svg>',
        encoding="utf-8",
    )


def build_official(path: Path, legacy: bool) -> None:
    from anki.collection import Collection
    from anki.import_export_pb2 import ExportAnkiPackageOptions, ExportLimit

    col_path = Path(tempfile.mkdtemp(prefix="fiche_gen_")) / "collection.anki2"
    col = Collection(str(col_path))
    try:
        # Library import: media files are added before notes so the HTML can reference them.
        media = {}
        for name in ["cell.png", "slide1.png", "slide2.png", "中文 图.png", "hello.wav", "diagram.svg"]:
            media[name] = col.media.add_file(str(MEDIA_SRC / name))

        # --- Basic note type (built-in): Front / Back ---
        basic = col.models.by_name("Basic")
        deck_vocab = col.decks.id("Fiche::Vocab EN")

        def add_basic(front: str, back: str) -> None:
            note = col.new_note(basic)
            note["Front"] = front
            note["Back"] = back
            note.tags = ["vocab"]
            col.add_note(note, deck_vocab)

        add_basic(
            "photosynthesis",
            "The process by which green plants convert light energy into chemical energy."
            "<br><br><i>Chlorophyll</i> captures the light.",
        )
        add_basic(
            f'<div style="color:#5b3a97">mitochondria</div>',
            'The <b>powerhouse</b> of the cell.'
            f'<br><img src="{media["cell.png"]}">'
            f'<br>[sound:{media["hello.wav"]}]',
        )
        add_basic(
            "curriculum",
            "The subjects comprising a course of study."
            f'<br><img src="{media["中文 图.png"]}">',
        )

        # --- Cloze note type (built-in): Text / Back Extra ---
        cloze = col.models.by_name("Cloze")
        deck_cloze = col.decks.id("Fiche::Cloze")

        def add_cloze(text: str, extra: str = "") -> None:
            note = col.new_note(cloze)
            note["Text"] = text
            note["Back Extra"] = extra
            note.tags = ["cloze"]
            col.add_note(note, deck_cloze)

        add_cloze("Photosynthesis occurs in the {{c1::chloroplast}} and produces {{c2::glucose}}.")
        add_cloze(
            "The mitochondrion is the site of {{c1::ATP synthesis::which process}}.",
            "Also called the powerhouse of the cell.",
        )
        add_cloze(
            "Water is split during {{c1::photolysis}}, releasing {{c2::oxygen}} and {{c3::protons}}."
        )

        # --- Rich note type: custom fields, HTML, LaTeX, media, unsupported tags ---
        rich = col.models.new("Rich Note")
        for fld in ["Expression", "Reading", "Meaning", "Example", "Notes"]:
            col.models.add_field(rich, col.models.new_field(fld))
        tmpl = col.models.new_template("Card 1")
        tmpl["qfmt"] = "<div class=expr>{{Expression}}</div><div class=reading>{{Reading}}</div>"
        tmpl["afmt"] = (
            "{{FrontSide}}<hr id=answer><div class=meaning>{{Meaning}}</div>"
            "<div>{{Example}}</div><div class=notes>{{Notes}}</div>"
        )
        col.models.add_template(rich, tmpl)
        rich["css"] = ".card { font-family: arial; font-size: 20px; text-align: center; color: #222; background: #fafafa; }"
        col.models.add(rich)
        deck_rich = col.decks.id("Fiche::Rich")

        def add_rich(**kw: str) -> None:
            note = col.new_note(rich)
            for k, v in kw.items():
                note[k] = v
            col.add_note(note, deck_rich)

        add_rich(
            Expression="serendipity",
            Reading="/ˌserənˈdɪpɪti/",
            Meaning="<span style='font-weight:600'>意外发现珍宝的运气</span>",
            Example=(
                "<ul><li>Finding this café was pure <b>serendipity</b>.</li>"
                "<li>We met by <i>chance</i>.</li></ul>"
                f'<img src="{media["slide1.png"]}"><img src="{media["slide2.png"]}">'
                f'<img src="{media["diagram.svg"]}">'
            ),
            Notes="See also: <a href='https://example.com/flexi'>article</a><br>[sound:" + media["hello.wav"] + "]",
        )
        add_rich(
            Expression="质能方程",
            Reading="zhìnéng fāngchéng",
            Meaning="Mass–energy equivalence",
            Example=r"E = mc^2: \(E = mc^2\) and display \[E = mc^2\]",
            Notes="[table][tr][td]cell 1[/td][td]cell 2[/td][/tr][/table]",
        )
        add_rich(
            Expression="unsafe",
            Reading="—",
            Meaning="Contains script and unknown tags",
            Example="<script>alert('x')</script><custom-widget data-x='1'>custom text</custom-widget><p style='color:red'>red paragraph</p>",
            Notes=f"[sound:{media['hello.wav']}]",
        )

        # --- Code note type ---
        code = col.models.new("Code")
        col.models.add_field(code, col.models.new_field("Front"))
        col.models.add_field(code, col.models.new_field("Back"))
        t = col.models.new_template("Card 1")
        t["qfmt"] = "{{Front}}"
        t["afmt"] = "{{FrontSide}}<hr id=answer>{{Back}}"
        col.models.add_template(code, t)
        col.models.add(code)
        deck_code = col.decks.id("Fiche::Code")
        note = col.new_note(code)
        note["Front"] = "What does this print?"
        note["Back"] = (
            "<pre><code>for i in range(3):\n    print(&lt;i&gt;)</code></pre>"
            "<p>Output:<br><code>0</code><br><code>1</code><br><code>2</code></p>"
        )
        col.add_note(note, deck_code)

        # --- give a few cards some scheduling state ---
        cards = col.find_cards('deck:"Fiche::Vocab EN"')
        if len(cards) >= 2:
            c0 = col.get_card(cards[0])
            c0.type = 2
            c0.queue = 2
            c0.ivl = 7
            c0.factor = 2500
            c0.reps = 3
            c0.lapses = 0
            c0.due = 20000
            col.update_card(c0)
            c1 = col.get_card(cards[1])
            c1.type = 2
            c1.queue = 2
            c1.ivl = 21
            c1.factor = 2300
            c1.reps = 5
            c1.lapses = 1
            c1.due = 20010
            col.update_card(c1)
        col.decks.select(deck_vocab)

        col.export_anki_package(
            out_path=str(path),
            options=ExportAnkiPackageOptions(
                with_scheduling=True, with_deck_configs=True, with_media=True, legacy=legacy
            ),
            limit=ExportLimit(whole_collection={}),
        )
    finally:
        col.close()
        shutil.rmtree(col_path.parent, ignore_errors=True)


def build_genanki(path: Path) -> None:
    import genanki

    model = genanki.Model(
        1707394010001,
        "Fiche Genanki Basic",
        fields=[{"name": "Question"}, {"name": "Answer"}],
        templates=[
            {
                "name": "Card 1",
                "qfmt": "{{Question}}",
                "afmt": "{{FrontSide}}<hr id=answer>{{Answer}}",
            }
        ],
        css=".card { font-family: sans-serif; font-size: 18px; text-align: left; }",
    )
    deck = genanki.Deck(1707394010002, "Fiche Genanki Legacy")
    deck.add_note(
        genanki.Note(
            model=model,
            fields=["What is the capital of France?", "Paris<br><b>City of Light</b>"],
            tags=["geo"],
        )
    )
    deck.add_note(
        genanki.Note(
            model=model,
            fields=["Translate: 图书馆", "library"],
            tags=["vocab"],
        )
    )
    media_files = [str(MEDIA_SRC / "slide1.png"), str(MEDIA_SRC / "hello.wav")]
    package = genanki.Package(deck)
    package.media_files = media_files
    package.write_to_file(str(path))


def main() -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    make_media()
    build_official(OUT / "fiche_modern.apkg", legacy=False)
    build_official(OUT / "fiche_legacy_official.apkg", legacy=True)
    build_genanki(OUT / "fiche_genanki_legacy.apkg")
    for p in sorted(OUT.glob("*.apkg")):
        print(f"{p.name}: {p.stat().st_size} bytes")


if __name__ == "__main__":
    main()
