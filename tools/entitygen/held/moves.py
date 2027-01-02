"""
Die Sprache der Bewegungen (Clip, gait, breathe …) ist dieselbe wie bei den Herrschern: Der Quelltext von rulers/moves.py läuft hier noch einmal, nur mit dem
Gerüst des Spielers (``from .rig import …`` meint hier held/rig.py).
"""
from pathlib import Path

_source = Path(__file__).resolve().parents[1] / "rulers" / "moves.py"
exec(compile(_source.read_text(encoding="utf-8"), str(_source), "exec"), globals())
