package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte zum Start der Welt (1.0 Beta 17): die Frage „allein oder gemeinsam“, der Warteraum und die Einstellungen dazu. */
final class LobbyLang {
    private LobbyLang() {}

    static void register(HeroLang.Text text) {
        // seit 1.1.7: Auf dem Server läuft eine andere Fassung als hier
        String v = "message.kingdomsatwar.version.";
        text.add(v + "server_old", "Kingdoms at War: This server still runs an older version than yours (%s). New things and fixes only apply here once your file is on the server, too.",
                "Kingdoms at War: Auf diesem Server liegt noch eine ältere Fassung als bei dir (%s). Neues und Behobenes gilt hier erst, wenn deine Datei auch auf dem Server liegt.");
        text.add(v + "differs", "Kingdoms at War: This server runs %1$s, you have %2$s. It is best if everyone uses the same file.",
                "Kingdoms at War: Auf diesem Server läuft %1$s, bei dir %2$s. Am besten haben alle dieselbe Datei.");
        // die Frage in der eigenen Welt …
        String s = "gui.kingdomsatwar.start.";
        text.add(s + "title", "How do you want to play?", "Wie möchtest du spielen?");
        text.add(s + "alone", "Play alone", "Allein spielen");
        text.add(s + "alone.text", "Your world, your adventure.\nYou start right away.", "Deine Welt, dein Abenteuer.\nDu legst sofort los.");
        text.add(s + "together", "Play together", "Gemeinsam spielen");
        text.add(s + "together.text", "Friends join you by the fire, then you all start at the same moment.",
                "Freunde kommen zu dir ans Feuer, dann startet ihr alle im selben Augenblick.");
        text.add(s + "remember", "Remember for this world", "Für diese Welt merken");
        text.add(s + "moment", "One moment …", "Einen Augenblick …");
        // … und an den ersten Spieler eines eigenen Servers
        text.add(s + "server.title", "You are the first one here!", "Du bist der Erste hier!");
        text.add(s + "server.alone", "Start right away", "Sofort loslegen");
        text.add(s + "server.alone.text", "Whoever comes later simply joins in.", "Wer später kommt, spielt einfach mit.");
        text.add(s + "server.together", "Wait for friends", "Auf Freunde warten");
        text.add(s + "server.together.text", "You all meet by the fire, then the adventure begins for everyone.",
                "Ihr trefft euch am Feuer, dann beginnt das Abenteuer für alle zugleich.");

        // der Warteraum
        String w = "gui.kingdomsatwar.lobby.";
        text.add(w + "title", "Waiting room", "Warteraum");
        text.add(w + "host", "host", "Gastgeber");
        text.add(w + "is_ready", "ready", "bereit");
        text.add(w + "is_waiting", "not ready yet", "wartet noch");
        text.add(w + "is_waiting.short", "waiting", "wartet");   // wenn sieben oder acht nebeneinander stehen
        text.add(w + "more", "+%s more", "+%s weitere");
        text.add(w + "ready", "I'm ready!", "Bereit!");
        text.add(w + "unready", "Not yet after all", "Doch noch nicht");
        text.add(w + "start", "Start together", "Gemeinsam starten");
        text.add(w + "start.sure", "Start anyway?", "Trotzdem starten?");
        text.add(w + "not_all", "Still missing: %s – start without waiting?", "Noch nicht bereit: %s – trotzdem los?");
        text.add(w + "alone_here", "You are still alone here.", "Noch bist du allein hier.");
        text.add(w + "all_ready", "Everyone is ready!", "Alle sind bereit!");
        text.add(w + "count", "%s of %s are ready", "%s von %s sind bereit");
        text.add(w + "intro", "Watch the intro together", "Intro zusammen ansehen");
        text.add(w + "intro.host", "The host decides this.", "Das entscheidet der Gastgeber.");
        text.add(w + "invite", "Invite friends", "Freunde einladen");
        text.add(w + "invite.hint", "Opens the pause menu. With the Essential mod you can invite friends over the internet there. After that you come back here.",
                "Öffnet das Pausenmenü. Mit der Mod Essential lädst du dort Freunde übers Internet ein. Danach kommst du hierher zurück.");
        text.add(w + "alone", "Play alone after all", "Doch allein spielen");
        text.add(w + "alone.hint", "Closes the waiting room, and you start on your own.", "Schließt den Warteraum, und du legst allein los.");
        text.add(w + "alone.company", "Friends are already here.", "Es sind schon Freunde da.");
        text.add(w + "menu", "Menu (Esc)", "Menü (Esc)");
        text.add(w + "go", "Start on my own", "Schon loslegen");
        text.add(w + "go.hint", "You leave the waiting room and start playing right away.", "Du verlässt den Warteraum und spielst sofort los.");
        text.add(w + "safe", "Nothing happens to you here, and time stands still.", "Hier passiert euch nichts, und die Zeit steht still.");
        text.add(w + "safe.server", "Nothing happens to you here until you start.", "Hier passiert euch nichts, bis ihr startet.");
        text.add(w + "soon", "Here we go …", "Gleich geht es los …");
        text.add(w + "write", "Write a message …", "Nachricht schreiben …");
        text.add(w + "quiet", "Nobody has said anything yet.", "Noch hat niemand etwas gesagt.");

        // wie Freunde dazukommen
        text.add(w + "join.lan", "Same Wi-Fi: open “Multiplayer”, this world is listed there.", "Im selben WLAN: „Mehrspieler“ öffnen, dort steht diese Welt.");
        text.add(w + "join.opening", "The world is being opened for friends …", "Die Welt wird für Freunde geöffnet …");
        text.add(w + "join.failed", "The world could not be opened for your Wi-Fi.", "Die Welt ließ sich nicht fürs WLAN öffnen.");
        text.add(w + "join.failed.hint", "“Invite friends” still works, or you start as you are.", "„Freunde einladen“ geht trotzdem – oder ihr startet so.");
        text.add(w + "join.server", "Your friends open “Multiplayer” and join this server.", "Deine Freunde öffnen „Mehrspieler“ und betreten diesen Server.");
        text.add(w + "address", "Or connect directly: %s", "Oder direkt verbinden: %s");
        text.add(w + "address.server", "Address: %s", "Adresse: %s");
        text.add(w + "copy", "Click to copy", "Klicken zum Kopieren");
        text.add(w + "copied", "Copied!", "Kopiert!");

        text.add("lobby.kingdomsatwar.new_host", "%s is the host now.", "%s ist jetzt Gastgeber.");
        text.add("group.kingdomsatwar.gathered", "You travel as a group now, led by %s. Press O to see it.", "Ihr seid jetzt eine Gruppe, angeführt von %s. Taste O zeigt sie.");

        // im Gruppenfenster: was beim Betreten der eigenen Welt geschieht
        String g = "gui.kingdomsatwar.group.start.";
        text.add(g + "ask", "At the start: ask me", "Beim Start: fragen");
        text.add(g + "alone", "At the start: alone", "Beim Start: allein");
        text.add(g + "together", "At the start: together", "Beim Start: gemeinsam");
        text.add(g + "hint", "What happens when you enter this world. Click to change it.", "Was geschieht, wenn du diese Welt betrittst. Ein Klick ändert es.");

        text.add("kingdomsatwar.configuration.askFirstPlayer", "Meet in the waiting room", "Erst im Warteraum treffen");
        text.add("kingdomsatwar.configuration.askFirstPlayer.tooltip",
                "Dedicated server: in a fresh world everyone meets in the waiting room first and you start together. Off: everyone starts right away.",
                "Eigener Server: In einer frischen Welt treffen sich alle zuerst im Warteraum und starten gemeinsam. Aus: Alle legen gleich los.");
    }
}
