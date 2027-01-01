"""Himmel und Licht je Bühne (für die Vorschau)."""
from .blick import himmel_malen


def zu(name: str) -> dict:
    if name == "firmament":
        return dict(himmel=himmel_malen("#0a0430", "#5a2a9a", "#e0a8ff", 2.2), nebel="#6a3ab0", umgebung=(0.50, 0.46, 0.78), sonnenfarbe=(0.85, 0.72, 1.05))
    if name == "sonne":
        return dict(himmel=himmel_malen("#5a1404", "#ffa030", "#ffe8a0", 0.3), nebel="#ff9a40", umgebung=(0.86, 0.56, 0.36), sonnenfarbe=(1.30, 0.95, 0.60))
    if name == "all":
        return dict(himmel=himmel_malen("#02020a", "#0a1030", "#101840", 3.2), nebel="#0c1238", umgebung=(0.36, 0.42, 0.66), sonnenfarbe=(0.55, 0.66, 1.0), nebel_von=160.0)
    return {}
