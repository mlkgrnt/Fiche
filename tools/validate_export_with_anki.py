#!/usr/bin/env python3
"""Import a Fiche-exported .apkg with the official Anki backend to verify compatibility.

Usage (from the repository root, using a Python environment with the official anki package):
    python tools/validate_export_with_anki.py path/to/fiche-export.apkg
"""
from __future__ import annotations

import shutil
import sys
import tempfile
from pathlib import Path

from anki.collection import Collection
from anki.import_export_pb2 import ImportAnkiPackageOptions, ImportAnkiPackageRequest


def main() -> int:
    if len(sys.argv) != 2:
        print(__doc__)
        return 2
    package = Path(sys.argv[1]).resolve()
    if not package.is_file():
        print(f"Package not found: {package}")
        return 1
    work = Path(tempfile.mkdtemp(prefix="fiche-anki-validate-"))
    col = Collection(str(work / "collection.anki2"))
    try:
        result = col.import_anki_package(
            ImportAnkiPackageRequest(
                package_path=str(package),
                options=ImportAnkiPackageOptions(with_scheduling=True, with_deck_configs=True),
            )
        )
        print("import:", str(result).replace("\n", " ")[:400])
        print("notes:", col.note_count(), "cards:", col.card_count())
        for cid in col.find_cards(""):
            c = col.get_card(cid)
            print(
                "card:",
                {
                    "type": c.type,
                    "queue": c.queue,
                    "due": c.due,
                    "ivl": c.ivl,
                    "factor": c.factor,
                    "reps": c.reps,
                    "lapses": c.lapses,
                },
            )
        print("revlog:", col.db.all("select id,cid,ease,ivl,lastIvl,factor,time,type from revlog"))
        return 0
    finally:
        col.close()
        shutil.rmtree(work, ignore_errors=True)


if __name__ == "__main__":
    raise SystemExit(main())
