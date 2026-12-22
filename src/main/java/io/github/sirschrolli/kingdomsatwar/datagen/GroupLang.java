package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte zum gemeinsamen Spiel (1.0 Beta 18): Gruppen, Aufhelfen, gemeinsame Aufträge, Kombo-Schläge, verliehene Truppen. */
final class GroupLang {
    private GroupLang() {}

    static void register(HeroLang.Text text) {
        String m = "group.kingdomsatwar.";
        text.add("key.kingdomsatwar.group", "Group", "Gruppe");

        // einladen, beitreten, gehen
        text.add(m + "invitation", "%s invites you to their group.", "%s lädt dich in seine Gruppe ein.");
        text.add(m + "accept", "[Accept]", "[Annehmen]");
        text.add(m + "accept.hint", "Join the group of %s", "Der Gruppe von %s beitreten");
        text.add(m + "decline", "[Decline]", "[Ablehnen]");
        text.add(m + "invited", "Invitation sent to %s.", "Einladung an %s geschickt.");
        text.add(m + "welcome", "You joined the group of %s.", "Du gehörst jetzt zur Gruppe von %s.");
        text.add(m + "joined", "%s joins the group.", "%s ist der Gruppe beigetreten.");
        text.add(m + "declined", "Invitation declined.", "Einladung abgelehnt.");
        text.add(m + "declined_by", "%s declines your invitation.", "%s lehnt deine Einladung ab.");
        text.add(m + "left", "%s leaves the group.", "%s hat die Gruppe verlassen.");
        text.add(m + "you_left", "You left the group.", "Du hast die Gruppe verlassen.");
        text.add(m + "kicked", "%s was removed from the group.", "%s wurde aus der Gruppe entfernt.");
        text.add(m + "you_were_kicked", "You were removed from the group.", "Du wurdest aus der Gruppe entfernt.");
        text.add(m + "new_leader", "%s now leads the group.", "%s führt jetzt die Gruppe an.");
        text.add(m + "dissolved", "The group is no more.", "Die Gruppe hat sich aufgelöst.");
        text.add(m + "leader", "(leader)", "(Anführer)");
        text.add(m + "list", "Your group (%s of %s):", "Deine Gruppe (%s von %s):");
        text.add(m + "chat", "[Group] %s: %s", "[Gruppe] %s: %s");
        text.add(m + "chat_on", "Your chat now goes to your group only. /g switches back.", "Dein Chat geht jetzt nur an deine Gruppe. Mit /g schaltest du zurück.");
        text.add(m + "chat_off", "Your chat goes to everyone again.", "Dein Chat geht wieder an alle.");
        text.add(m + "refused.self", "You can't invite yourself.", "Dich selbst kannst du nicht einladen.");
        text.add(m + "refused.already", "%s is already in your group.", "%s gehört schon zu deiner Gruppe.");
        text.add(m + "refused.full", "The group is full (at most %s players).", "Die Gruppe ist voll (höchstens %s Spieler).");
        text.add(m + "refused.taken", "%s already belongs to another group.", "%s gehört schon zu einer anderen Gruppe.");
        text.add(m + "refused.expired", "This invitation is no longer valid.", "Diese Einladung gilt nicht mehr.");
        text.add(m + "refused.in_group", "You already belong to a group. Leave it first.", "Du gehörst schon zu einer Gruppe. Verlasse sie zuerst.");
        text.add(m + "refused.alone", "You are not in a group. Press O to invite someone.", "Du bist in keiner Gruppe. Mit der Taste O lädst du jemanden ein.");
        text.add(m + "refused.not_leader", "Only the leader can do that.", "Das kann nur der Anführer.");
        text.add(m + "refused.empty", "There is nothing to say.", "Da steht nichts zu sagen.");
        text.add(m + "refused.gone", "This player is no longer here.", "Dieser Spieler ist nicht mehr da.");

        // Truppen verleihen
        text.add(m + "troops.received", "%s puts %s soldiers under your command.", "%s unterstellt dir %s Soldaten.");
        text.add(m + "troops.lent", "%s soldiers now follow %s.", "%s Soldaten hören jetzt auf %s.");
        text.add(m + "troops.recalled", "%s soldiers return to you.", "%s Soldaten kehren zu dir zurück.");
        text.add(m + "troops.gone", "%s calls %s soldiers back.", "%s ruft %s Soldaten zurück.");
        text.add(m + "troops.keeps_gear", "%s keeps the gear of their lord.", "%s behält das Rüstzeug seines Herrn.");
        text.add(m + "refused.too_far", "%s is too far away.", "%s ist zu weit weg.");
        text.add(m + "refused.no_troops", "Choose soldiers who follow you and stand nearby.", "Wähle Soldaten, die dir folgen und in der Nähe sind.");
        text.add(m + "refused.none_lent", "You have lent no soldiers to this player.", "Diesem Spieler hast du keine Soldaten geliehen.");

        // gemeinsame Aufträge
        text.add(m + "quest.accepted", "%s accepted the quest “%s”.", "%s hat den Auftrag „%s“ angenommen.");
        text.add(m + "quest.join", "[Join in]", "[Mitmachen]");
        text.add(m + "quest.join.hint", "You get the same quest with the same reward. Hunts count for everyone nearby.",
                "Du bekommst denselben Auftrag mit derselben Belohnung. Jagden zählen für alle in der Nähe.");
        text.add(m + "quest.joined", "You join in: “%s”.", "Du machst mit: „%s“.");
        text.add(m + "refused.quest_gone", "This quest can no longer be shared.", "Bei diesem Auftrag kannst du nicht mehr mitmachen.");
        text.add(m + "refused.quest_full", "You already have this quest, or %s open ones.", "Du hast diesen Auftrag schon oder bereits %s offene.");

        // aufhelfen
        text.add(m + "downed.fallen", "%s is down! Hold the use key on them within %s seconds to help them up.",
                "%s liegt am Boden! Halte in den nächsten %s Sekunden die Benutzen-Taste auf ihm gedrückt, um ihm aufzuhelfen.");
        text.add(m + "downed.revived", "%s helps %s up.", "%s hilft %s auf.");
        String h = "hud.kingdomsatwar.";
        text.add(h + "downed.title", "You are down", "Du liegst am Boden");
        text.add(h + "downed.wait", "A teammate can help you up", "Ein Mitspieler kann dir aufhelfen");
        text.add(h + "downed.being_helped", "Someone is helping you up …", "Jemand hilft dir auf …");
        text.add(h + "downed.give_up", "Hold %s to give up", "%s gedrückt halten: aufgeben");
        text.add(h + "downed.help", "Hold %s: help %s up (%s s)", "%s gedrückt halten: %s aufhelfen (%s s)");
        text.add(h + "downed.helping", "Helping %s up …", "Du hilfst %s auf …");

        // Anzeige und Kombo
        text.add(h + "group.blocks", "%s m", "%s m");
        text.add(h + "group.offline", "offline", "nicht da");
        // Minecraft selbst hat für seine drei Welten keine Namen
        text.add("dimension.minecraft.overworld", "Overworld", "Oberwelt");
        text.add("dimension.minecraft.the_nether", "The Nether", "Der Nether");
        text.add("dimension.minecraft.the_end", "The End", "Das Ende");
        text.add(h + "combo", "Combo ×%s", "Kombo ×%s");
        text.add(h + "combo.burst", "Combo Strike!", "Kombo-Schlag!");

        // das Fenster
        String w = "gui.kingdomsatwar.group.";
        text.add(w + "title", "Group", "Gruppe");
        text.add(w + "alone", "You travel alone", "Du bist allein unterwegs");
        text.add(w + "explain", "Invite up to seven friends (%s in all). In a group you see each other's health and direction, don't hurt each other, share "
                        + "hero experience and hunts, and lend each other troops.",
                "Lade bis zu sieben Freunde ein (zusammen %s). In einer Gruppe seht ihr Leben und Richtung der anderen, verletzt einander nicht, teilt "
                        + "Heldenerfahrung und Jagden und leiht euch Truppen.");
        text.add(w + "members", "Members (%s of %s)", "Mitglieder (%s von %s)");
        text.add(w + "invitations", "Invitations", "Einladungen");
        text.add(w + "invites_you", "%s invites you", "%s lädt dich ein");
        text.add(w + "accept", "Accept", "Annehmen");
        text.add(w + "decline", "Decline", "Ablehnen");
        text.add(w + "invite", "Invite players", "Mitspieler einladen");
        text.add(w + "waiting", "invited", "eingeladen");
        text.add(w + "nobody", "Nobody else is here right now who could join.", "Gerade ist niemand da, den du einladen könntest.");
        text.add(w + "level", "Lv. %s", "St. %s");
        text.add(w + "leave", "Leave", "Verlassen");
        text.add(w + "chat.all", "Chat: all", "Chat: alle");
        text.add(w + "chat.group", "Chat: group", "Chat: Gruppe");
        text.add(w + "member", "Member", "Mitglied");
        text.add(w + "back", "Back", "Zurück");
        text.add(w + "lead", "Make leader", "Anführer");
        text.add(w + "kick", "Remove", "Entfernen");
        text.add(w + "away", "%s blocks away", "%s Blöcke entfernt");
        text.add(w + "troops", "Lend troops that follow you", "Truppen verleihen, die dir folgen");
        text.add(w + "no_troops", "No soldiers are following you right now.", "Gerade folgen dir keine Soldaten.");
        text.add(w + "lend", "Lend", "Verleihen");
        text.add(w + "recall", "Recall (%s)", "Zurück (%s)");
        text.add("kingdomsatwar.configuration.helpUp", "Help each other up", "Einander aufhelfen");
        text.add("kingdomsatwar.configuration.helpUp.tooltip",
                "Multiplayer: whoever falls near a teammate lies on the ground for half a minute first and can be helped up.",
                "Mehrspieler: Wer in der Nähe eines Mitspielers fällt, liegt erst eine halbe Minute am Boden, und der andere kann ihm aufhelfen.");
    }
}
