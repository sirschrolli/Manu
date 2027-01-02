package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte des Angelwettbewerbs (3.7.8): die Pokale, die Ansage, der Stand, die Leiste, die Siegerehrung und der Befehl. */
final class AnglingLang {
    private AnglingLang() {}

    static void register(HeroLang.Text text) {
        text.add("block.kingdomsatwar.gold_angler_trophy", "Golden Angler's Trophy", "Goldener Angelpokal");
        text.add("block.kingdomsatwar.silver_angler_trophy", "Silver Angler's Trophy", "Silberner Angelpokal");
        text.add("block.kingdomsatwar.bronze_angler_trophy", "Bronze Angler's Trophy", "Bronzener Angelpokal");
        text.add("lore.kingdomsatwar.angler_trophy.1", "A prize from a village fishing contest", "Ein Preis vom Angelwettbewerb im Dorf");
        text.add("lore.kingdomsatwar.angler_trophy.contest", "Fishing contest %s", "Angelwettbewerb %s");
        text.add("lore.kingdomsatwar.angler_trophy.catch", "%s: %s, %s cm", "%s: %s, %s cm");

        text.add("message.kingdomsatwar.fishing_contest.in", "in %s", "in %s");
        text.add("message.kingdomsatwar.fishing_contest.village", "in the village", "im Dorf");
        text.add("message.kingdomsatwar.fishing_contest.name", "fishing contest", "Angelwettbewerb");
        text.add("message.kingdomsatwar.fishing_contest.today",
                "Today is the %s! Whoever catches the biggest fish by the water of a village with a fisherman before sunset wins the golden angler's trophy.",
                "Heute ist %s! Wer bis Sonnenuntergang am Wasser eines Dorfs mit Fischer den größten Fisch fängt, gewinnt den goldenen Angelpokal.");
        text.add("message.kingdomsatwar.fishing_contest.joined", "You join the fishing contest %s: %s, %s cm – place %s of %s",
                "Du angelst mit beim Angelwettbewerb %s: %s, %s cm – Platz %s von %s");
        text.add("message.kingdomsatwar.fishing_contest.better", "Your biggest fish yet at the fishing contest %s: %s, %s cm – place %s of %s",
                "Dein bisher größter Fisch beim Angelwettbewerb %s: %s, %s cm – Platz %s von %s");
        text.add("message.kingdomsatwar.fishing_contest.smaller", "Not bigger – your best at the fishing contest %s is still %s, %s cm (place %s)",
                "Nicht größer – dein bester beim Angelwettbewerb %s bleibt %s, %s cm (Platz %s)");
        text.add("message.kingdomsatwar.fishing_contest.you_lead", "You lead the fishing contest %s!", "Du führst beim Angelwettbewerb %s!");
        text.add("message.kingdomsatwar.fishing_contest.leads", "%1$s now leads the fishing contest %4$s – %2$s, %3$s cm",
                "%1$s führt jetzt beim Angelwettbewerb %4$s – %2$s, %3$s cm");
        text.add("message.kingdomsatwar.fishing_contest.over", "The fishing contest %s is over:", "Der Angelwettbewerb %s ist vorbei:");
        text.add("message.kingdomsatwar.fishing_contest.rank", "%s. %s – %s, %s cm", "%s. %s – %s, %s cm");
        text.add("message.kingdomsatwar.fishing_contest.placed", "You came in at place %s of %s – maybe next time!",
                "Du bist auf Platz %s von %s gekommen – vielleicht beim nächsten Mal!");

        text.add("bossbar.kingdomsatwar.fishing_contest", "Fishing contest %s", "Angelwettbewerb %s");
        text.add("bossbar.kingdomsatwar.fishing_contest.none", " – who catches the biggest fish?", " – wer fängt den größten Fisch?");
        text.add("bossbar.kingdomsatwar.fishing_contest.lead", " – leading: %s with %s, %s cm", " – vorn: %s mit %s, %s cm");
        text.add("title.kingdomsatwar.fishing_contest.place.1", "First place!", "Erster Platz!");
        text.add("title.kingdomsatwar.fishing_contest.place.2", "Second place!", "Zweiter Platz!");
        text.add("title.kingdomsatwar.fishing_contest.place.3", "Third place!", "Dritter Platz!");
        text.add("title.kingdomsatwar.fishing_contest.catch", "Fishing contest %s – %s, %s cm", "Angelwettbewerb %s – %s, %s cm");

        text.add("command.kingdomsatwar.fishing_contest.today", "Today is the fishing contest – until sunset",
                "Heute ist Angelwettbewerb – bis Sonnenuntergang");
        text.add("command.kingdomsatwar.fishing_contest.morning", "The fishing contest begins this morning at seven",
                "Heute früh um sieben beginnt der Angelwettbewerb");
        text.add("command.kingdomsatwar.fishing_contest.tomorrow", "The next fishing contest is tomorrow", "Morgen ist Angelwettbewerb");
        text.add("command.kingdomsatwar.fishing_contest.next", "The next fishing contest is in %s days", "Der nächste Angelwettbewerb ist in %s Tagen");
        text.add("command.kingdomsatwar.fishing_contest.set", "It is the morning of the fishing contest", "Es ist der Morgen des Angelwettbewerbs");
        text.add("command.kingdomsatwar.fishing_contest.ended", "Today's fishing contests are over", "Die Angelwettbewerbe von heute sind vorbei");
    }
}
