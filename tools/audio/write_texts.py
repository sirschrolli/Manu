#!/usr/bin/env python3
"""
Schreibt die Texte des Erzählers aus lines.py und lines_mehr.py in die Datenerzeugung der Mod (seit 1.0 Beta 17), damit Untertitel, Buch
und Stimme immer wörtlich gleich sind:

    python3 tools/audio/write_texts.py      → src/main/java/…/datagen/NarrationTexts.java

Danach die Daten neu erzeugen (runData). Ob am Ende alles zusammenpasst – auch die Tondateien –, prüft check_texts.py.
"""
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
from lines import BOSSES, MOMENTS, NARRATION, PAGES, SONG, STORY  # noqa: E402

TARGET = HERE.parent.parent / "src/main/java/io/github/sirschrolli/kingdomsatwar/datagen/NarrationTexts.java"


def quote(text: str) -> str:
    return '"' + text.replace("\\", "\\\\").replace('"', '\\"').replace("\n", "\\n") + '"'


def add(out: list[str], key: str, en: str, de: str) -> None:
    out.append(f'        out.text("{key}",')
    out.append(f'                {quote(en)},')
    out.append(f'                {quote(de)});')


def main() -> None:
    out = ['package io.github.sirschrolli.kingdomsatwar.datagen;', '',
           '/**',
           ' * Die Texte des Erzählers – erzeugt aus {@code tools/audio/lines.py} und {@code lines_mehr.py} mit {@code tools/audio/write_texts.py}.',
           ' * Nicht von Hand ändern: Die Stimme spricht genau diese Worte.',
           ' */',
           'final class NarrationTexts {',
           '    private NarrationTexts() {}', '',
           '    static void add(StoryTexts.Sink out) {',
           '        story(out);',
           '        moments(out);',
           '        bosses(out);',
           '        pages(out);',
           '    }', '',
           '    /** Das Intro und die Kapitel. */',
           '    private static void story(StoryTexts.Sink out) {']
    for i, line in enumerate(NARRATION, start=1):
        add(out, f"intro.kingdomsatwar.line{i}", line["en"], line["de"])
    for i, line in enumerate(SONG, start=1):
        add(out, f"intro.kingdomsatwar.song{i}", line["en"], line["de"])
    for line in STORY:
        add(out, f"story.kingdomsatwar.narration.{line['id']}", line["en"], line["de"])
    out += ['    }', '', '    /** Besondere Augenblicke (siehe {@code story.Moments}). */', '    private static void moments(StoryTexts.Sink out) {']
    for line in MOMENTS:
        add(out, f"story.kingdomsatwar.narration.{line['id']}", line["en"], line["de"])
    out += ['    }', '', '    /** Ein Satz zu jedem Boss (siehe {@code client.story.BossNarration}). */', '    private static void bosses(StoryTexts.Sink out) {']
    for line in BOSSES:
        add(out, f"story.kingdomsatwar.narration.{line['id']}", line["en"], line["de"])
    out += ['    }', '', '    /** Die Seiten der Chronik (der Erzähler liest sie Absatz für Absatz vor). */', '    private static void pages(StoryTexts.Sink out) {']
    for page in PAGES:
        add(out, f"chronicle.kingdomsatwar.{page['id']}.text", "\n\n".join(page["en"]), "\n\n".join(page["de"]))
    out += ['    }', '}', '']
    TARGET.write_text("\n".join(out), encoding="utf-8")
    print(f"{TARGET.name}: {len(NARRATION)} Intro-Zeilen, {len(STORY)} Kapitelzeilen, {len(MOMENTS)} Augenblicke, {len(BOSSES)} Bosse, "
          f"{len(PAGES)} Seiten")


if __name__ == "__main__":
    main()
