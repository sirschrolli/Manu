"""Klänge von Minecraft: Wie heißt ein Klang der Java-Fassung in Bedrock? Nur Kennungen – keine Datei von Minecraft kommt ins Paket.

    bedrock("block.amethyst_block.chime")   -> "chime.amethyst_block"
    bedrock("entity.cod.ambient")           -> ""      (gibt es, ist aber stumm)
    bedrock("gibt.es.nicht")                -> None
    file("mob/dolphin/idle_water1")         -> "sounds/mob/dolphin/water/idle1"

Drei Stufen: die Tabelle EXACT, dann Regeln für Blöcke (block.<art>.<break|step|place|hit|fall>) und Wesen (entity.<art>.<laut>). Welche Kennungen
es in Bedrock wirklich gibt, sagt NAMES (aus Mojangs Beispielpaket gelesen, wenn es da ist; sonst gilt die Regel ungeprüft)."""
import json
import os
import re
from functools import lru_cache
from pathlib import Path

SAMPLES = Path(os.environ.get("BEDROCK_SAMPLES", "/home/claude/mojang/bedrock-samples"))

#: Blockarten, die in Bedrock anders heißen
BLOCKS = {
    "wool": "cloth", "metal": "iron", "rooted_dirt": "dirt_with_roots", "crop": "grass", "wet_grass": "grass", "lily_pad": "grass", "polished_deepslate": "deepslate",
    "deepslate_tiles": "deepslate", "coral_block": "coral", "nether_bricks": "nether_brick", "netherite_block": "netherite", "wart_block": "nether_wart", "vine": "vines",
    "slime_block": "slime", "frogspawn": "frog_spawn", "small_dripleaf": "big_dripleaf", "flowering_azalea": "azalea", "moss_carpet": "moss", "leaves": "grass",
    "mossy_carpet": "moss", "snow_block": "snow", "bush": "grass", "leaf_litter": "leaf_litter", "nether_ore": "netherrack", "hay_block": "grass", "cactus": "cloth", "glass": "stone",
}
#: Wesen, die in Bedrock anders heißen
MOBS = {
    "polar_bear": "polarbear", "evoker": "evocation_illager", "illusioner": "evocation_illager", "elder_guardian": "elderguardian", "iron_golem": "irongolem",
    "snow_golem": "snowgolem", "magma_cube": "magmacube", "enderman": "endermen", "ender_dragon": "enderdragon", "wandering_trader": "wanderingtrader",
    "evoker_fangs": "evocation_fangs", "donkey": "horse.donkey", "mule": "horse.mule", "skeleton_horse": "horse.skeleton", "zombie_horse": "horse.zombie",
    "wolf_big": "wolf.big", "wolf_cute": "wolf.cute", "wolf_grumpy": "wolf.grumpy", "wolf_angry": "wolf.mad", "wolf_puglin": "wolf.puglin", "wolf_sad": "wolf.sad",
    "small_sulfur_cube": "sulfur_cube.small", "trader_llama": "llama",
}
#: Laute, die in Bedrock anders heißen (der erste, den es gibt, gewinnt)
WORDS = {
    "ambient": ["ambient", "idle", "say", "breathe", "bark"], "ambient_land": ["land_idle", "ambient", "idle"], "ambient_water": ["idle_water", "say_water", "ambient.in.water", "ambient", "idle"],
    "hurt": ["hurt", "hit"], "hurt_land": ["land_hit", "hurt", "hit"], "hurt_water": ["hurt_water", "hurt.in.water", "hurt"], "death": ["death", "kill"], "death_land": ["land_death", "death"],
    "death_water": ["death_water", "death.in.water", "death"], "idle": ["idle", "ambient"], "idle_air": ["idle_air", "idle"], "idle_ground": ["idle_ground", "idle"], "attack": ["attack", "bite"], "bite": ["bite", "attack"], "prepare_ram": ["prepare_ram"],
    "shoot": ["shoot"], "step": ["step", "walk"], "growl": ["growl", "angry"], "angry": ["angry", "mad"], "celebrate": ["celebrate"], "item_taken": ["item_taken"],
}

EXACT = {
    **{f"item.goat_horn.sound.{i}": f"horn.call.{i}" for i in range(8)},
    # Umgebung, Musik, Oberfläche
    "ambient.soul_sand_valley.additions": "ambient.soulsand_valley.additions", "ambient.soul_sand_valley.loop": "ambient.soulsand_valley.loop",
    "ambient.soul_sand_valley.mood": "ambient.soulsand_valley.mood", "ambient.underwater.loop.additions": "ambient.underwater.additions",
    "ambient.underwater.loop.additions.rare": "ambient.underwater.additions", "ambient.underwater.loop.additions.ultra_rare": "ambient.underwater.additions",
    "music.dragon": "music.game.endboss", "music.end": "music.game.end", "music.creative": "music.game.creative", "music.credits": "music.game.credits", "music.under_water": "music.game.water",
    "music.nether.basalt_deltas": "music.game.basalt_deltas", "music.nether.crimson_forest": "music.game.crimson_forest", "music.nether.soul_sand_valley": "music.game.soulsand_valley",
    "music.nether.nether_wastes": "music.game.nether_wastes", "music.nether.warped_forest": "music.game.warped_forest", "music.overworld.badlands": "music.overworld.mesa",
    "music.overworld.swamp": "music.overworld.swamp_music", "ui.button.click": "random.click", "ui.hud.bubble_pop": "hud.bubble.pop", "ui.stonecutter.select_recipe": "random.click",
    "ui.toast.in": "random.toast", "ui.toast.out": "random.toast", "ui.toast.challenge_complete": "random.levelup", "event.raid.horn": "raid.horn",
    "particle.soul_escape": "particle.soul_escape", "event.mob_effect.bad_omen": "apply_effect.bad_omen", "event.mob_effect.raid_omen": "apply_effect.raid_omen", "event.mob_effect.trial_omen": "apply_effect.trial_omen",
    # Blöcke
    "block.anvil.land": "random.anvil_land", "block.anvil.place": "random.anvil_land", "block.anvil.use": "random.anvil_use", "block.anvil.break": "random.anvil_break",
    "block.anvil.destroy": "random.anvil_break", "block.anvil.step": "step.stone", "block.anvil.fall": "fall.stone",
    "block.beacon.activate": "beacon.activate", "block.beacon.ambient": "beacon.ambient", "block.beacon.deactivate": "beacon.deactivate", "block.beacon.power_select": "beacon.power",
    "block.bell.use": "block.bell.hit", "block.bell.resonate": "block.bell.hit", "block.brewing_stand.brew": "random.potion.brewed",
    "block.bubble_column.bubble_pop": "bubble.pop", "block.bubble_column.upwards_ambient": "bubble.up", "block.bubble_column.upwards_inside": "bubble.upinside",
    "block.bubble_column.whirlpool_ambient": "bubble.down", "block.bubble_column.whirlpool_inside": "bubble.downinside", "block.candle.ambient": "ambient.candle",
    "block.candle.extinguish": "extinguish.candle", "block.cake.add_candle": "cake.add_candle", "block.chest.close": "random.chestclosed", "block.chest.open": "random.chestopen",
    "block.chest.locked": "block.sign.waxed_interact_fail", "block.ender_chest.open": "random.enderchestopen", "block.ender_chest.close": "random.enderchestclosed",
    "block.shulker_box.open": "random.shulkerboxopen", "block.shulker_box.close": "random.shulkerboxclosed", "block.chiseled_bookshelf.pickup.enchanted": "pickup_enchanted.chiseled_bookshelf",
    "block.chiseled_bookshelf.insert.enchanted": "insert_enchanted.chiseled_bookshelf", "block.chorus_flower.grow": "block.chorusflower.grow", "block.chorus_flower.death": "block.chorusflower.death",
    "block.conduit.activate": "conduit.activate", "block.conduit.ambient": "conduit.ambient", "block.conduit.ambient.short": "conduit.short", "block.conduit.deactivate": "conduit.deactivate",
    "block.conduit.attack.target": "conduit.attack", "block.dispenser.launch": "random.bow", "block.dispenser.dispense": "block.dispenser.click", "block.enchantment_table.use": "block.enchanting_table.use",
    "block.fire.ambient": "fire.fire", "block.fire.extinguish": "random.fizz", "block.frogspawn.hatch": "hatch.frog_spawn", "block.fungus.step": "step.roots", "block.fungus.hit": "hit.roots",
    "block.fungus.fall": "step.roots", "block.furnace.fire_crackle": "block.furnace.lit", "block.glass.break": "random.glass", "block.ladder.place": "use.ladder", "block.ladder.break": "dig.wood",
    "block.lava.ambient": "liquid.lava", "block.lava.extinguish": "random.fizz", "block.lava.pop": "liquid.lavapop", "block.water.ambient": "liquid.water", "block.lever.click": "random.lever_click",
    "block.redstone_torch.burnout": "random.fizz", "block.note_block.basedrum": "note.bd", "block.piston.contract": "tile.piston.in", "block.piston.extend": "tile.piston.out",
    "block.portal.ambient": "portal.portal", "block.portal.travel": "portal.travel", "block.portal.trigger": "portal.trigger", "block.end_gateway.spawn": "random.explode",
    "block.sculk_sensor.clicking": "power.on.sculk_sensor", "block.sculk_sensor.clicking_stop": "power.off.sculk_sensor", "block.smithing_table.use": "smithing_table.use",
    "block.sponge.absorb": "sponge.absorb", "block.stone_button.click_on": "random.stone_click", "block.stone_button.click_off": "random.stone_click", "block.wooden_button.click_on": "random.wood_click",
    "block.wooden_button.click_off": "random.wood_click", "block.sweet_berry_bush.pick_berries": "block.sweet_berry_bush.pick", "block.cave_vines.pick_berries": "pick_berries.cave_vines",
    "block.tripwire.attach": "block.tripwire.click", "block.tripwire.detach": "block.tripwire.click", "block.tripwire.click_on": "block.tripwire.click", "block.tripwire.click_off": "block.tripwire.click",
    "block.wooden_door.open": "open.wooden_door", "block.wooden_door.close": "close.wooden_door", "block.pumpkin.carve": "pumpkin.carve", "block.lodestone.place": "place.lodestone",
    "block.comparator.click": "block.comparator.click", "block.composter.fill_success": "block.composter.fill_success", "block.growing_plant.crop": "dig.grass",
    "block.sculk.charge": "charge.sculk", "block.sculk_catalyst.bloom": "bloom.sculk_catalyst", "block.sculk_vein.step": "step.sculk", "block.sign.waxed_interact_fail": "block.sign.waxed_interact_fail",
    "block.pointed_dripstone.drip_lava": "drip.lava.pointed_dripstone", "block.pointed_dripstone.drip_water": "drip.water.pointed_dripstone",
    "block.pointed_dripstone.drip_lava_into_cauldron": "cauldron_drip.lava.pointed_dripstone", "block.pointed_dripstone.drip_water_into_cauldron": "cauldron_drip.water.pointed_dripstone",
    "block.blastfurnace.fire_crackle": "block.blastfurnace.fire_crackle", "block.trial_spawner.ambient_charged": "trial_spawner.ambient_ominous", "block.end_portal_frame.fill": "block.end_portal_frame.fill",
    "block.beehive.shear": "block.beehive.shear", "block.snow.break": "dig.snow", "block.candle.place": "place.candle", "block.suspicious_sand.place": "place.suspicious_sand",
    # Wesen
    "entity.allay.ambient_without_item": "mob.allay.idle", "entity.allay.ambient_with_item": "mob.allay.idle_holding", "entity.arrow.hit": "random.bowhit", "entity.arrow.hit_player": "random.orb",
    "entity.arrow.shoot": "random.bow", "entity.bat.loop": "mob.bat.idle", "entity.bee.loop_aggressive": "mob.bee.aggressive", "entity.blaze.burn": "fire.fire",
    "entity.breeze.wind_burst": "breeze_wind_charge.burst", "entity.cat.ambient": "mob.cat.meow", "entity.cat.stray_ambient": "mob.cat.straymeow", "entity.cat.death": "mob.cat.hit",
    "entity.cat.hurt": "mob.cat.hit", "entity.cat.beg_for_food": "mob.cat.beg_for_food", "entity.cod.ambient": "", "entity.salmon.ambient": "", "entity.tropical_fish.ambient": "",
    "entity.puffer_fish.ambient": "", "entity.snow_golem.ambient": "", "entity.creeper.hurt": "mob.creeper.say", "entity.creeper.primed": "random.fuse",
    "entity.dolphin.ambient_water": "mob.dolphin.idle_water", "entity.donkey.chest": "mob.horse.armor", "entity.donkey.eat": "mob.horse.eat", "entity.mule.eat": "mob.horse.eat", "entity.mule.chest": "mob.horse.armor",
    "entity.dragon_fireball.explode": "random.explode", "entity.ender_dragon.shoot": "mob.ghast.fireball", "entity.ender_dragon.ambient": "mob.enderdragon.growl",
    "entity.enderman.teleport": "mob.endermen.portal", "entity.evoker.cast_spell": "mob.evocation_illager.cast_spell", "entity.experience_bottle.throw": "entity.potion.throw",
    "entity.experience_orb.pickup": "random.orb", "entity.firework_rocket.blast": "firework.blast", "entity.firework_rocket.blast_far": "firework.blast",
    "entity.firework_rocket.large_blast": "firework.large_blast", "entity.firework_rocket.large_blast_far": "firework.large_blast", "entity.firework_rocket.launch": "firework.launch",
    "entity.firework_rocket.shoot": "firework.shoot", "entity.firework_rocket.twinkle": "firework.twinkle", "entity.firework_rocket.twinkle_far": "firework.twinkle",
    "entity.fish.swim": "random.swim", "entity.fishing_bobber.retrieve": "entity.fishing_bobber.throw", "entity.fishing_bobber.splash": "mob.fishing_bobber.splash",
    "entity.generic.big_fall": "damage.fallbig", "entity.generic.small_fall": "damage.fallsmall", "entity.generic.burn": "random.fizz", "entity.generic.death": "game.player.die",
    "entity.generic.drink": "random.drink", "entity.generic.eat": "random.eat", "entity.generic.explode": "random.explode", "entity.generic.extinguish_fire": "random.fizz",
    "entity.generic.hurt": "game.player.hurt", "entity.generic.splash": "random.splash", "entity.generic.swim": "random.swim", "entity.hostile.hurt": "game.player.hurt",
    "entity.hostile.death": "game.player.die", "entity.hostile.splash": "random.splash", "entity.hostile.swim": "random.swim", "entity.hostile.big_fall": "damage.fallbig",
    "entity.hostile.small_fall": "damage.fallsmall", "entity.ghast.ambient": "mob.ghast.moan", "entity.ghast.hurt": "mob.ghast.scream", "entity.ghast.scream": "mob.ghast.affectionate_scream",
    "entity.ghast.shoot": "mob.ghast.fireball", "entity.ghast.warn": "mob.ghast.charge", "entity.goat.long_jump": "mob.goat.prepare_ram", "entity.goat.screaming.ambient": "mob.goat.ambient.screamer",
    "entity.guardian.attack": "mob.guardian.attack_loop", "entity.horse.saddle": "mob.horse.leather", "entity.horse.step": "mob.horse.soft", "entity.horse.step_wood": "mob.horse.wood",
    "entity.illusioner.mirror_move": "mob.shulker.teleport", "entity.illusioner.prepare_mirror": "mob.evocation_illager.prepare_wololo",
    "entity.illusioner.prepare_blindness": "mob.evocation_illager.prepare_attack", "entity.iron_golem.attack": "mob.irongolem.throw", "entity.iron_golem.damage": "mob.irongolem.crack",
    "entity.item.break": "random.break", "entity.item.pickup": "random.pop", "entity.item_frame.add_item": "block.itemframe.add_item", "entity.item_frame.break": "block.itemframe.break",
    "entity.item_frame.place": "block.itemframe.place", "entity.item_frame.remove_item": "block.itemframe.remove_item", "entity.item_frame.rotate_item": "block.itemframe.rotate_item",
    "entity.leash_knot.break": "leashknot.break", "entity.leash_knot.place": "leashknot.place", "entity.lightning_bolt.impact": "ambient.weather.lightning.impact",
    "entity.lightning_bolt.thunder": "ambient.weather.thunder", "entity.magma_cube.squish": "mob.magmacube.big", "entity.magma_cube.squish_small": "mob.magmacube.small",
    "entity.magma_cube.hurt": "mob.magmacube.big", "entity.magma_cube.hurt_small": "mob.magmacube.small", "entity.magma_cube.death": "mob.magmacube.big",
    "entity.magma_cube.death_small": "mob.magmacube.small", "entity.minecart.inside": "minecart.inside", "entity.minecart.riding": "minecart.base", "entity.mooshroom.milk": "mob.cow.milk",
    "entity.ocelot.hurt": "mob.cat.hit", "entity.painting.break": "block.painting.break", "entity.painting.place": "block.painting.place",
    "entity.player.attack.crit": "game.player.attack.critical", "entity.player.attack.knockback": "game.player.attack.strong", "entity.player.attack.nodamage": "game.player.attack.nodamage",
    "entity.player.attack.strong": "game.player.attack.strong", "entity.player.attack.sweep": "item.spear.attack_miss", "entity.player.attack.weak": "game.player.attack.nodamage",
    "entity.player.big_fall": "damage.fallbig", "entity.player.small_fall": "damage.fallsmall", "entity.player.breath": "ambient.underwater.exit", "entity.player.burp": "random.burp",
    "entity.player.death": "game.player.die", "entity.player.hurt": "game.player.hurt", "entity.player.hurt_sweet_berry_bush": "block.sweet_berry_bush.hurt", "entity.player.levelup": "random.levelup",
    "entity.player.splash": "random.splash", "entity.player.splash.high_speed": "entity.generic.splash", "entity.player.swim": "random.swim", "entity.puffer_fish.blow_out": "mob.dolphin.blowhole",
    "entity.puffer_fish.blow_up": "mob.breeze.inhale", "entity.ravager.stunned": "mob.ravager.stun", "entity.shulker.hurt_closed": "mob.shulker.close.hurt",
    "entity.shulker_bullet.hit": "mob.shulker.bullet.hit", "entity.shulker_bullet.hurt": "mob.shulker.bullet.hit", "entity.skeleton.shoot": "random.bow", "entity.slime.squish_small": "mob.slime.small",
    "entity.slime.jump_small": "mob.slime.small", "entity.slime.hurt_small": "mob.slime.small", "entity.slime.death_small": "mob.slime.small", "entity.spider.hurt": "mob.spider.say",
    "entity.squid.squirt": "mob.squid.ink_squirt", "entity.glow_squid.squirt": "mob.glow_squid.ink_squirt", "entity.tnt.primed": "random.fuse", "entity.turtle.egg_crack": "block.turtle_egg.crack",
    "entity.turtle.egg_break": "block.turtle_egg.break", "entity.turtle.egg_hatch": "mob.turtle_baby.born", "entity.warden.attack_impact": "mob.warden.attack", "entity.warden.sonic_boom": "mob.warden.sonic_boom",
    "entity.wind_charge.wind_burst": "wind_charge.burst", "entity.wither.break_block": "mob.wither.break_block", "entity.zombie.attack_iron_door": "mob.irongolem.hit",
    "entity.zombie.attack_wooden_door": "mob.zombie.wood", "entity.zombie.break_wooden_door": "mob.zombie.woodbreak", "entity.zombie.infect": "mob.zombie.remedy",
    "entity.zombie_villager.cure": "mob.zombie.remedy", "entity.zombie_villager.converted": "mob.zombie.unfect", "entity.zombified_piglin.ambient": "mob.zombiepig.zpig",
    "entity.zombified_piglin.angry": "mob.zombiepig.zpigangry", "entity.zombified_piglin.hurt": "mob.zombiepig.zpighurt", "entity.zombified_piglin.death": "mob.zombiepig.zpigdeath",
    "entity.witch.throw": "mob.witch.throw", "entity.wither_skeleton.ambient": "entity.wither_skeleton.ambient", "entity.wither_skeleton.hurt": "entity.wither_skeleton.hurt",
    "entity.wither_skeleton.death": "entity.wither_skeleton.death", "entity.wither_skeleton.step": "entity.wither_skeleton.step", "entity.sheep.shear": "mob.sheep.shear",
    # Gegenstände
    "item.armor.equip_turtle": "armor.equip_generic", "item.axe.strip": "use.wood", "item.axe.scrape": "scrape", "item.axe.wax_off": "copper.wax.off", "item.honeycomb.wax_on": "copper.wax.on",
    "item.bottle.fill_dragonbreath": "bottle.dragonbreath", "item.bucket.empty": "bucket.empty_water", "item.bucket.fill": "bucket.fill_water", "item.bucket.empty_axolotl": "bucket.empty_fish",
    "item.bucket.fill_axolotl": "bucket.fill_fish", "item.bucket.empty_tadpole": "bucket.empty_fish", "item.bucket.fill_tadpole": "bucket.fill_fish", "item.chorus_fruit.teleport": "mob.endermen.portal",
    "item.crop.plant": "block.sweet_berry_bush.place", "item.nether_wart.plant": "block.sweet_berry_bush.place", "item.crossbow.hit": "random.bowhit", "item.crossbow.loading_start": "crossbow.loading.start",
    "item.crossbow.loading_middle": "crossbow.loading.middle", "item.crossbow.loading_end": "crossbow.loading.end", "item.crossbow.quick_charge_1": "crossbow.quick_charge.start",
    "item.crossbow.quick_charge_2": "crossbow.quick_charge.middle", "item.crossbow.quick_charge_3": "crossbow.quick_charge.end", "item.dye.use": "sign.dye.use", "item.ink_sac.use": "sign.ink_sac.use",
    "item.glow_ink_sac.use": "sign.ink_sac.use", "item.elytra.flying": "elytra.loop", "item.flintandsteel.use": "fire.ignite", "item.hoe.till": "use.gravel", "item.shovel.flatten": "use.grass",
    "item.honey_bottle.drink": "random.drink_honey", "item.lead.tied": "leashknot.tied", "item.lead.untied": "leashknot.untied", "item.lead.break": "lead.break",
    "item.lodestone_compass.lock": "lodestone_compass.link_compass_to_lodestone", "item.mace.smash_ground_heavy": "mace.heavy_smash_ground", "item.shield.break": "random.break",
    "item.totem.use": "random.totem", "item.wolf_armor.damage": "armor.damage_wolf", "item.wolf_armor.crack": "armor.crack_wolf", "item.wolf_armor.break": "armor.break_wolf",
    "item.wolf_armor.repair": "armor.repair_wolf", "item.brush.brushing.generic": "brush.generic", "item.brush.brushing.sand": "brush.suspicious_sand", "item.brush.brushing.gravel": "brush.suspicious_gravel",
    "item.brush.brushing.sand.complete": "brush_completed.suspicious_sand", "item.brush.brushing.gravel.complete": "brush_completed.suspicious_gravel", "item.book.put": "item.book.put",
    "item.ominous_bottle.dispose": "ominous_bottle.end_use",
}

#: Konstanten der Java-Fassung (SoundEvents.X), deren Name nicht aus der Kennung folgt
CONSTANTS = {"bell_block": "block.bell.use", "wind_charge_burst": "entity.wind_charge.wind_burst", "breeze_wind_charge_burst": "entity.breeze.wind_burst", "sculk_block_spread": "block.sculk.spread",
             "crop_planted": "item.crop.plant", "sculk_clicking": "block.sculk_sensor.clicking", "bubble_pop": "ui.hud.bubble_pop",
             "soul_escape": "particle.soul_escape"}

#: Klangdateien, die in den beiden Fassungen anders liegen (Anfang des Pfads -> Anfang des Pfads)
FILES = [("block/deadbush/sandblock_version/", "block/deadbush/"), ("mob/dolphin/idle_water", "mob/dolphin/water/idle"), ("block/eyeblossom/eyeblossom_idle", "block/eyeblossom/idle"),
         ("block/firefly_bush/firefly_bush", "block/firefly_bush/ambient"), ("block/dry_grass/wind", "block/sand/wind"), ("block/pale_hanging_moss/pale_hanging_moss", "block/pale_hanging_moss/ambient"),
         ("ambient/nether/warped_forest/creak", "mob/creaking/idle"), ("ambient/underwater/additions/bass_whale", "ambient/underwater/additions_rare/bass_whale"),
         ("mob/pig/big/ambient", "mob/pig/big_pig/ambient")]


@lru_cache(maxsize=1)
def names() -> frozenset | None:
    file = SAMPLES / "resource_pack/sounds/sound_definitions.json"
    return frozenset(json.loads(file.read_text(encoding="utf-8"))["sound_definitions"]) if file.is_file() else None


@lru_cache(maxsize=1)
def files() -> frozenset | None:
    file = SAMPLES / "resource_pack/sounds/sound_definitions.json"
    if not file.is_file():
        return None
    found = set()
    for definition in json.loads(file.read_text(encoding="utf-8"))["sound_definitions"].values():
        found |= {s if isinstance(s, str) else s["name"] for s in definition["sounds"]}
    return frozenset(found)


def _guesses(java: str):
    part = java.split(".")
    if part[0] == "block" and len(part) >= 3:
        kind, word = BLOCKS.get(part[1], part[1]), ".".join(part[2:])
        yield f"block.{part[1]}.{word}"
        for k in dict.fromkeys((part[1], kind)):
            if word == "break":
                yield from (f"dig.{k}", f"break.{k}", f"block.{k}.break")
            else:
                yield from (f"{word}.{k}", f"block.{k}.{word}", f"{k}.{word}")
                if word in ("place", "hit"):
                    yield from (f"dig.{k}", f"break.{k}")
                if word == "fall":
                    yield f"step.{k}"
        yield f"note.{part[-1]}" if part[1] == "note_block" else f"{part[1]}.{word}"
        if word in ("open", "close") and part[1].endswith(("door", "gate", "trapdoor")):
            yield f"{word}.wooden_door"
    elif part[0] == "entity" and len(part) >= 3:
        kind, word = MOBS.get(part[1], part[1]), ".".join(part[2:])
        yield f"mob.{kind}.{word}"
        for w in WORDS.get(word, []):
            yield f"mob.{kind}.{w}"
        yield f"mob.{part[1]}.{word}"
    elif part[0] == "music_disc":
        yield "record." + part[-1]
    elif part[0] == "item":
        yield from (java, ".".join(part[1:]))
    yield java


def bedrock(java: str) -> str | None:
    """Die Kennung in Bedrock; „“, wenn der Klang dort (oder schon in Java) stumm ist; None, wenn ihn niemand kennt."""
    java = java.removeprefix("minecraft:")
    known = names()
    if java in EXACT:
        return EXACT[java]
    for guess in _guesses(java):
        if known is None or guess in known:
            return guess
    return None


def file(java: str) -> str | None:
    """Der Pfad einer Klangdatei von Minecraft in Bedrock („mob/fox/idle1“ -> „sounds/mob/fox/idle1“)."""
    java = java.removeprefix("minecraft:")
    known = files()
    for old, new in [("", "")] + FILES:
        if java.startswith(old):
            path = "sounds/" + new + java[len(old):]
            if known is None or path in known:
                return path
    return None


def in_scripts(folder: Path) -> set:
    """Alle Namen von Klängen aus Java, die unsere Scripts nennen: „minecraft:item.goat_horn.sound.3“ überall, ohne „minecraft:“ in den üblichen Bereichen."""
    found = set()
    for f in folder.rglob("*.js"):
        if f.relative_to(folder).parts[0] in ("data", "schau"):
            continue
        for name in re.findall(r'"(minecraft:[a-z_]+(?:\.[a-z0-9_]+){2,}|(?:entity|block|item|ui|event|ambient|weather)(?:\.[a-z0-9_]+){2,})"', f.read_text(encoding="utf-8")):
            plain = name.removeprefix("minecraft:")
            if not re.search(r"(^|\.)(kingdomsatwar|minecraft)(\.|$)|\.name$", plain):      # „item.paper.name“ ist ein Text, kein Klang
                found.add(plain)
    return found


def used(java_source: Path) -> dict:
    """Alle Klänge von Minecraft, die der Java-Quelltext nennt: Konstante -> Kennung, soweit sie sich aus dem Namen ableiten lässt."""
    found = set()
    for f in java_source.rglob("*.java"):
        found |= set(re.findall(r"SoundEvents\.([A-Z][A-Z0-9_]+)", f.read_text(encoding="utf-8")))
    return found
