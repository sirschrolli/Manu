// Spiegelbilder: Rüstung und Gegenstand des Spielers als Abschrift; nichts davon fällt.
import { EnchantmentType, EquipmentSlot, ItemStack } from "@minecraft/server";
import { dress, mirrorWriting, WEAPON } from "../dungeon/mirror/image.js";
import { probe } from "./lib/probe.js";

probe("Spiegelbild: Gestalt", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player();
  const worn = me.getComponent("minecraft:equippable");
  const helmet = new ItemStack("minecraft:diamond_helmet");
  helmet.getComponent("minecraft:enchantable").addEnchantment({ type: new EnchantmentType("protection"), level: 2 });
  worn.setEquipment(EquipmentSlot.Head, helmet);
  worn.setEquipment(EquipmentSlot.Chest, new ItemStack("kingdomsatwar:steel_chestplate"));
  worn.setEquipment(EquipmentSlot.Feet, new ItemStack("minecraft:iron_boots"));
  const image = dimension.spawnEntity("kingdomsatwar:mirror_image", { x: at.x + 4.5, y: at.y, z: at.z + 0.5 });
  await wait(2);
  console.warn(`[KAW] Spiegelbild hat minecraft:equippable: ${!!image.getComponent("minecraft:equippable")}`);
  const has = (slot, id) => image.runCommand(`testfor @s[hasitem={item=${id},location=${slot}}]`).successCount > 0;
  dress(image, me, new ItemStack("minecraft:iron_sword"));
  await wait(2);
  ok(has("slot.armor.head", "minecraft:diamond_helmet"), "Helm fehlt");
  ok(has("slot.armor.chest", "kingdomsatwar:steel_chestplate"), "Brustpanzer fehlt");
  ok(!has("slot.armor.legs", "minecraft:iron_leggings"), "Beine sollten leer sein");
  ok(has("slot.armor.feet", "minecraft:iron_boots"), "Stiefel fehlen");
  ok(has("slot.weapon.mainhand", "minecraft:iron_sword"), "Schwert fehlt");
  equal(image.getProperty("kingdomsatwar:weapon"), WEAPON.MELEE, "Schwert");
  const copy = image.getComponent("minecraft:equippable")?.getEquipment(EquipmentSlot.Head);
  if (copy) equal(copy.getComponent("minecraft:enchantable")?.getEnchantment(new EnchantmentType("protection"))?.level, 2, "Verzauberung des Helms");
  for (const [id, wanted] of [["minecraft:bow", WEAPON.BOW], ["kingdomsatwar:rime_bow", WEAPON.BOW], ["minecraft:crossbow", WEAPON.CROSSBOW], ["kingdomsatwar:storm_trident", WEAPON.TRIDENT]]) {
    dress(image, me, new ItemStack(id));
    await wait(1);
    ok(has("slot.weapon.mainhand", id), `${id} fehlt`);
    equal(image.getProperty("kingdomsatwar:weapon"), wanted, id);
  }
  dress(image, me, undefined);
  await wait(1);
  ok(!has("slot.weapon.mainhand", "kingdomsatwar:storm_trident"), "leere Hände");
  image.remove();
  // nichts von der Abschrift fällt
  const place = { x: at.x + 8.5, y: at.y, z: at.z + 0.5 };
  for (let i = 0; i < 12; i++) {
    const other = dimension.spawnEntity("kingdomsatwar:mirror_image", place);
    dress(other, me, new ItemStack("minecraft:iron_sword"));
    await wait(1);
    other.kill();
  }
  await wait(30);
  const fallen = dimension.getEntities({ type: "minecraft:item", location: place, maxDistance: 8 }).map(e => e.getComponent("minecraft:item").itemStack.typeId).filter(id => id !== "kingdomsatwar:mirror_shard");
  equal(fallen, [], "Gefallenes");
  equal(mirrorWriting("Änne7"), "7ennÄ", "Spiegelschrift");
}, { seconds: 40 });
