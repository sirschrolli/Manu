#!/bin/sh
# Kingdoms at War - Dragon Warfare: Server starten (Linux und macOS)
# Aufruf im Terminal, in diesem Ordner:  sh start.sh

NEOFORGE="26.3.0.98"
LIB="libraries/net/neoforged/neoforge/$NEOFORGE"
INSTALLER="neoforge-$NEOFORGE-installer.jar"
URL="https://maven.neoforged.net/releases/net/neoforged/neoforge/$NEOFORGE/$INSTALLER"
FERTIG="libraries/neoforge-$NEOFORGE-eingerichtet.txt"   # entsteht erst, wenn die Einrichtung ganz geklappt hat
JAVA_MIN=25

# Meldung zeigen, das Fenster offen lassen, Schluss
halt() {
    printf '\n%s\n' "$1"
    if [ -t 0 ]; then
        printf '\nZum Schließen die Eingabetaste drücken ... '
        read -r _
    fi
    exit "${2:-1}"
}

CDPATH= cd -- "$(dirname -- "$0")" || halt "Der Ordner des Servers lässt sich nicht öffnen."

printf '\nKingdoms at War - Dragon Warfare: Server\n----------------------------------------\n\n'

if [ ! -f server.properties ] || [ ! -d mods ]; then
    halt "Hier fehlen Dateien des Server-Pakets. Bitte entpacke das ganze ZIP und starte start.sh in dem entpackten Ordner."
fi
[ -w . ] || halt "In diesen Ordner darf ich nicht schreiben. Bitte lege ihn an eine andere Stelle, zum Beispiel in deinen Benutzerordner."

# ---- Java 25 suchen ----
JAVA=""
GEFUNDEN=""
pruefe_java() {
    [ -z "$JAVA" ] || return 0
    command -v "$1" >/dev/null 2>&1 || return 0
    fassung=$("$1" -version 2>&1 | sed -n 's/.* version "\([^"]*\)".*/\1/p' | head -n 1)
    haupt=${fassung%%[!0-9]*}
    [ -n "$haupt" ] || return 0
    GEFUNDEN="$fassung"
    if [ "$haupt" -ge "$JAVA_MIN" ]; then
        JAVA="$1"
    fi
    return 0
}
[ -z "$JAVA_HOME" ] || pruefe_java "$JAVA_HOME/bin/java"
pruefe_java java
if [ -x /usr/libexec/java_home ]; then
    MAC_JAVA=$(/usr/libexec/java_home -v "$JAVA_MIN" 2>/dev/null)
    [ -z "$MAC_JAVA" ] || pruefe_java "$MAC_JAVA/bin/java"
fi
for ordner in /usr/lib/jvm/*; do
    pruefe_java "$ordner/bin/java"
done
# Minecraft bringt sein eigenes Java mit: Wer hier schon gespielt hat, muss nichts installieren
for ordner in "$HOME"/.minecraft/runtime/java-runtime-*/linux*/java-runtime-* \
        "$HOME/Library/Application Support/minecraft"/runtime/java-runtime-*/mac-os*/java-runtime-*/jre.bundle/Contents/Home; do
    pruefe_java "$ordner/bin/java"
done
if [ -z "$JAVA" ]; then
    if [ -n "$GEFUNDEN" ]; then
        printf 'Dein Java ist zu alt: gefunden wurde Java %s, der Server braucht Java %s.\n' "$GEFUNDEN" "$JAVA_MIN"
    else
        printf 'Auf diesem Rechner ist kein Java installiert. Der Server braucht Java %s.\n' "$JAVA_MIN"
    fi
    halt "Hol es dir kostenlos auf https://adoptium.net (Temurin $JAVA_MIN), installiere es und starte dann noch einmal."
fi
printf 'Java %s gefunden.\n' "$GEFUNDEN"

# ---- Liegt die Mod im Ordner? ----
mods=0
for datei in mods/*.jar; do
    [ ! -f "$datei" ] || mods=$((mods + 1))
done
if [ "$mods" -eq 0 ]; then
    halt "Im Ordner mods liegt noch keine Mod. Lege dort die Datei kingdomsatwar-....jar hinein und starte noch einmal."
fi

# ---- NeoForge einrichten (nur beim ersten Mal) ----
if [ ! -f "$FERTIG" ]; then
    if [ ! -f "$INSTALLER" ]; then
        printf '\nErster Start: Ich lade NeoForge %s von der offiziellen Seite ...\n' "$NEOFORGE"
        rm -f "$INSTALLER.teil"
        if command -v curl >/dev/null 2>&1; then
            curl -fL --retry 2 -o "$INSTALLER.teil" "$URL"
            geladen=$?
        elif command -v wget >/dev/null 2>&1; then
            wget -O "$INSTALLER.teil" "$URL"
            geladen=$?
        else
            geladen=1
        fi
        if [ "$geladen" -ne 0 ] || [ ! -s "$INSTALLER.teil" ]; then
            rm -f "$INSTALLER.teil"
            halt "NeoForge ließ sich nicht laden. Bitte prüfe das Internet und starte noch einmal.
Oder lade die Datei selbst im Browser und lege sie in diesen Ordner:
$URL"
        fi
        mv "$INSTALLER.teil" "$INSTALLER" || halt "Die geladene Datei lässt sich nicht umbenennen."
    fi
    printf '\nIch richte NeoForge ein. Das dauert ein paar Minuten ...\n\n'
    [ ! -f user_jvm_args.txt ] || cp user_jvm_args.txt user_jvm_args.sicherung
    "$JAVA" -jar "$INSTALLER" --installServer
    eingerichtet=$?
    if [ -f user_jvm_args.sicherung ]; then
        cp user_jvm_args.sicherung user_jvm_args.txt && rm -f user_jvm_args.sicherung
    fi
    if [ "$eingerichtet" -ne 0 ] || { [ ! -f "$LIB/unix_args.txt" ] && [ ! -f run.sh ]; }; then
        halt "NeoForge ließ sich nicht einrichten (die Gründe stehen oben).
Bitte prüfe das Internet, lösche die Datei $INSTALLER und starte noch einmal."
    fi
    printf 'ok\n' > "$FERTIG"
    rm -f "$INSTALLER" "$INSTALLER.log" installer.log
    printf '\nNeoForge ist eingerichtet.\n'
fi
[ -f user_jvm_args.txt ] || printf '%s\n' '-Xms2G' '-Xmx4G' > user_jvm_args.txt

# ---- Die Vereinbarung von Minecraft (EULA): nur mit deinem Ja ----
if ! grep -Eiq '^[[:space:]]*eula[[:space:]]*=[[:space:]]*true[[:cntrl:]]*$' eula.txt 2>/dev/null; then
    printf '\nWer einen Minecraft-Server betreibt, muss der Endnutzer-Vereinbarung (EULA)\nvon Minecraft zustimmen. Hier kannst du sie lesen:\n\n    https://aka.ms/MinecraftEULA\n\n'
    while :; do
        printf 'Stimmst du ihr zu? Tippe ja oder nein: '
        read -r antwort || antwort="nein"
        case "$antwort" in
            [Jj][Aa]) break ;;
            [Nn][Ee][Ii][Nn] | "") halt "Ohne deine Zustimmung darf der Server nicht starten. Du kannst start.sh jederzeit noch einmal aufrufen." ;;
            *) printf 'Bitte tippe ja oder nein.\n' ;;
        esac
    done
    printf 'eula=true\n' > eula.txt || halt "Die Datei eula.txt lässt sich nicht schreiben."
fi

# ---- Los geht es ----
printf '\nDer Server startet. Zum Beenden hier stop eintippen und die Eingabetaste drücken.\n\n'
if [ -f "$LIB/unix_args.txt" ]; then
    "$JAVA" @user_jvm_args.txt "@$LIB/unix_args.txt" nogui "$@"
    ende=$?
else
    # falls der Installer nur run.sh anlegt: Das ruft "java" auf, also muss das gefundene Java vorn im Suchpfad stehen
    case "$JAVA" in */*) PATH="$(dirname -- "$JAVA"):$PATH"; export PATH ;; esac
    sh run.sh nogui "$@"
    ende=$?
fi
if [ "$ende" -ne 0 ]; then
    halt "Der Server wurde mit einem Fehler beendet (Code $ende).
Was los war, steht oben und in der Datei logs/latest.log." "$ende"
fi
printf '\nDer Server ist beendet.\n'
