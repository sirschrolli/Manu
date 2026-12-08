package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte der Spiegelwelt (3.2.2): Spiegel, Spiegelglas, Scherben, das Spiegelbild, das Spiegelreich und seine Hinweise. */
final class MirrorLang {
    private MirrorLang() {}

    static void register(HeroLang.Text text) {
        text.add("block.kingdomsatwar.ancient_mirror", "Ancient Mirror", "Alter Spiegel");
        text.add("lore.kingdomsatwar.ancient_mirror.1", "Whoever looks into it steps through", "Wer hineinblickt, tritt hindurch");
        text.add("lore.kingdomsatwar.ancient_mirror.2", "Each mirror opens only once", "Jeder Spiegel öffnet sich nur einmal");
        text.add("block.kingdomsatwar.return_mirror", "Return Mirror", "Rückspiegel");
        text.add("lore.kingdomsatwar.return_mirror.1", "It shows home – and leads back there", "Er zeigt die Heimat – und führt dorthin zurück");
        text.add("block.kingdomsatwar.mirror_glass", "Mirror Glass", "Spiegelglas");
        text.add("lore.kingdomsatwar.mirror_glass.1", "Silver panes from the mirror realm", "Silberne Tafeln aus dem Spiegelreich");
        text.add("item.kingdomsatwar.mirror_shard", "Mirror Shard", "Spiegelscherbe");
        text.add("lore.kingdomsatwar.mirror_shard.1", "Four make a pane of mirror glass", "Vier ergeben eine Tafel Spiegelglas");
        text.add("entity.kingdomsatwar.mirror_image", "Mirror Image", "Spiegelbild");
        text.add("item.kingdomsatwar.mirror_image_spawn_egg", "Mirror Image Spawn Egg", "Spiegelbild-Spawn-Ei");
        text.add("biome.kingdomsatwar.mirror_realm", "Mirror Realm", "Spiegelreich");
        text.add("block.kingdomsatwar.bed.mirror_realm", "No one finds sleep in the mirror realm", "Im Spiegelreich findet niemand Schlaf");

        String m = "message.kingdomsatwar.mirror.";
        text.add(m + "enter", "You step through the mirror …", "Du trittst durch den Spiegel …");
        text.add(m + "again", "The island is quiet – its treasure has been taken", "Die Insel ist still – ihr Schatz ist gehoben");
        text.add(m + "cracked", "The mirror is cracked – it leads nowhere now", "Der Spiegel hat einen Sprung – er führt nirgendwohin mehr");
        text.add(m + "shattered", "Behind you the ancient mirror shatters", "Hinter dir zerspringt der alte Spiegel");
        text.add(m + "awaken", "Your reflection steps out of the glass!", "Dein Spiegelbild tritt aus dem Glas!");
        text.add(m + "awaken_two", "Two of your reflections step out of the glass!", "Zwei deiner Spiegelbilder treten aus dem Glas!");
        text.add(m + "gate", "The mirror gate shatters – the treasure lies open", "Das Spiegeltor zerspringt – der Schatz liegt offen");
        text.add(m + "caught", "The glass catches you and sets you down at the arrival", "Das Glas fängt dich auf und setzt dich auf den Ankunftsplatz");
        text.add(m + "forbidden", "Nothing can be built or broken in the mirror realm", "Im Spiegelreich lässt sich nichts bauen und nichts abbauen");
        text.add(m + "no_leap", "The mirror realm lets no one leap", "Das Spiegelreich lässt niemanden springen");
        text.add("message.kingdomsatwar.mirror_image.immune", "Only one thing wounds this reflection: %s",
                "Dieses Spiegelbild verwundet nur eins: %s");
        text.add("message.kingdomsatwar.mirror_image.bare_hands", "bare hands", "leere Hände");
    }
}
