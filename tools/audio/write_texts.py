#!/usr/bin/env python3
"""
Schreibt die Texte des Erzählers aus lines.py in die Datenerzeugung der Mod (seit 1.0 Beta 17), damit Untertitel und Stimme immer
wörtlich gleich sind:

    python3 tools/audio/write_texts.py      → src/main/java/…/datagen/NarrationTexts.java

Danach die Daten neu erzeugen (runData). Ob am Ende alles zusammenpasst – auch die Tondateien –, prüft check_texts.py.
"""
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from lines import NARRATION, STORY  # noqa: E402

TARGET = HERE.parent.parent / "src/main/java/io/github/sirschrolli/kingdomsatwar/datagen/NarrationTexts.java"


def quote(text: str) -> str:
    return '"' + text.replace("\\", "\\\\").replace('"', '\\"') + '"'


def main() -> None:
    out = ['package io.github.sirschrolli.kingdomsatwar.datagen;', '',
           '/**',
           ' * Die Texte des Erzählers – erzeugt aus {@code tools/audio/lines.py} mit {@code tools/audio/write_texts.py}. Nicht von Hand ändern:',
           ' * Die Stimme spricht genau diese Worte.',
           ' */',
           'final class NarrationTexts {',
           '    private NarrationTexts() {}', '',
           '    static void add(StoryTexts.Sink out) {',
           '        // das Intro']
    for i, line in enumerate(NARRATION, start=1):
        out.append(f'        out.text("intro.kingdomsatwar.line{i}",')
        out.append(f'                {quote(line["en"])},')
        out.append(f'                {quote(line["de"])});')
    out.append('        // die Kapitel')
    for line in STORY:
        out.append(f'        out.text("story.kingdomsatwar.narration.{line["id"]}",')
        out.append(f'                {quote(line["en"])},')
        out.append(f'                {quote(line["de"])});')
    out += ['    }', '}', '']
    TARGET.write_text("\n".join(out), encoding="utf-8")
    print(f"{TARGET.name}: {len(NARRATION)} Intro-Zeilen, {len(STORY)} Kapitelzeilen")


if __name__ == "__main__":
    main()
