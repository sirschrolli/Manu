#!/usr/bin/env python3
"""Packt das gebaute Addon so, dass man es über einen Bedrock-Server von Mojang entpacken kann (den Server selbst dürfen wir nicht weitergeben):

    server_paket.py PAKET ZIEL.zip

Darin: beide Pakete, die Welt „Kingdoms at War“ mit eingeschalteten Paketen (die Karte erzeugt der Server beim ersten Start), Einstellungen und Anleitung."""
import json
import sys
import zipfile
from pathlib import Path

WORLD = "Kingdoms at War"
PROPERTIES = """# Einstellungen für Kingdoms at War – alles Übrige nimmt der Server von sich aus
server-name=Kingdoms at War
level-name=Kingdoms at War
gamemode=survival
force-gamemode=false
difficulty=hard
allow-cheats=false
max-players=10
online-mode=true
allow-list=false
server-port=19132
server-portv6=19133
enable-lan-visibility=true
view-distance=16
tick-distance=4
player-idle-timeout=0
max-threads=8
default-player-permission-level=member
texturepack-required=true
content-log-file-enabled=true
"""
README = """KINGDOMS AT WAR – DRAGON WARFARE {version}
Eigener Server für Minecraft Bedrock (Handy, Tablet, Windows, Konsole)

DU BRAUCHST
Den kostenlosen „Bedrock Dedicated Server“ von Mojang für Windows oder Linux:
https://www.minecraft.net/download/server/bedrock
Dort fragt Mojang, ob du den Bedingungen (EULA) zustimmst – das kannst nur du selbst tun.

SO GEHT ES
1. Entpacke Mojangs Server in einen neuen, leeren Ordner.
2. Entpacke dieses Paket in denselben Ordner. Fragt der Rechner, ob er „server.properties“ ersetzen soll: ja.
3. Starte „bedrock_server.exe“ (Windows) oder „./bedrock_server“ (Linux). Beim ersten Mal entsteht die Welt; das dauert einen Augenblick.
4. Im Spiel: Spielen > Server > Server hinzufügen. Adresse: die deines Rechners, Port: 19132.
   Im selben WLAN erscheint der Server auch von selbst unter „Freunde“ beziehungsweise „LAN“.
Beim ersten Betreten lädt jedes Gerät die Bilder und Klänge vom Server. Das dauert je nach Leitung eine bis fünf Minuten.

SPIELLEITER
Tippe in das Fenster des Servers:   op DeinName
Danach findest du in der Chronik den Eintrag „Spielleiter“ (Welt wechseln, Bauwerke finden, Bosse rufen …).
Mit „allowlist add Name“ und allow-list=true in server.properties lässt du nur bestimmte Leute herein.

KONSOLEN (Switch, PlayStation, Xbox)
Eine Konsole kann Addons nicht selbst laden und keinen Server über seine Adresse eintragen. Mitspielen geht trotzdem, das Addon lädt sie dabei von
selbst:
- Am einfachsten: Jemand mit Handy oder PC öffnet eine Welt mit dem Addon, die Konsole tritt unter „Freunde“ bei.
- Über einen Realm (siehe unten).
- Auf diesem Server nur, wenn die Konsole im selben Heimnetz ist: Er erscheint dann mit dem Zusatz „LAN“.

REALM
Leg auf Handy oder PC eine Welt mit dem Addon an, dann beim Realm: Bearbeiten > Welt ersetzen > diese Welt. Alle, die beitreten, bekommen das Addon
von selbst.

NEUE FASSUNG EINSPIELEN
Server beenden, die Ordner „behavior_packs/KingdomsAtWar_BP“ und „resource_packs/KingdomsAtWar_RP“ löschen, das neue Paket darüber entpacken, starten.
Deine Welt („worlds/Kingdoms at War/db“) bleibt dabei unberührt. Mach trotzdem vorher eine Kopie des Ordners „worlds“.
"""


def main() -> None:
    source, target = Path(sys.argv[1]), Path(sys.argv[2])
    with zipfile.ZipFile(target, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as out:
        for pack, folder, listing in (("bp", "behavior_packs/KingdomsAtWar_BP", "world_behavior_packs.json"), ("rp", "resource_packs/KingdomsAtWar_RP", "world_resource_packs.json")):
            header = json.loads((source / pack / "manifest.json").read_text(encoding="utf-8"))["header"]
            for file in sorted((source / pack).rglob("*")):
                if file.is_file():
                    out.write(file, f"{folder}/{file.relative_to(source / pack)}")
            out.writestr(f"worlds/{WORLD}/{listing}", json.dumps([{"pack_id": header["uuid"], "version": header["version"]}], indent=2))
        version = ".".join(map(str, header["version"]))
        out.writestr("server.properties", PROPERTIES.replace("\n", "\r\n"))
        out.writestr("LIES MICH.txt", "\ufeff" + README.format(version=version).replace("\n", "\r\n"))
    print(f"{target}: {target.stat().st_size / 1e6:.1f} MB")


main()
