package dev.nightfall.util;

import net.minecraft.class_1293;
import net.minecraft.class_1294;
import net.minecraft.class_1304;
import net.minecraft.class_1799;
import net.minecraft.class_1887;
import net.minecraft.class_1890;
import net.minecraft.class_1893;
import net.minecraft.class_5134;
import net.minecraft.class_7924;
import net.minecraft.class_9892;
import dev.nightfall.combat.Armor;
import dev.nightfall.module.ModuleManager;
import dev.nightfall.modules.FriendManager;
import net.minecraft.class_1309;
import net.minecraft.class_1657;
import net.minecraft.class_243;
import net.minecraft.class_310;
import net.minecraft.class_746;

public final class CombatUtil {
   private CombatUtil() {
   }

   public static double explosionDamage(class_243 center, class_1309 e, double power) {
      double q = power * 2.0;
      double d = e.method_73189().method_1022(center) / q;
      if (d > 1.0) {
         return 0.0;
      } else {
         double impact = 1.0 - d;
         double dmg = (impact * impact + impact) / 2.0 * 7.0 * q + 1.0;
         double armor = e.method_6096();
         double f = Math.min(20.0, Math.max(armor / 5.0, armor - dmg / 2.0)) / 25.0;
         return dmg * (1.0 - f);
      }
   }

   /**
    * Kristall-Schaden an mir selbst: mit dem, was die Explosion wirklich von mir sieht, mit Ruestung, Haerte, Schutz,
    * Resistenz und der Schwierigkeit. Auf "Schwer" macht ein Kristall anderthalbmal so viel Schaden.
    */
   public static double crystalSelfDamage(class_243 center) {
      class_746 me = class_310.method_1551().field_1724;
      double distance = Math.sqrt(new class_243(me.method_23317(), me.method_23318(), me.method_23321()).method_1025(center));
      return distance > 12.0 ? 0.0 : armor(me).left(Armor.raw(distance, class_9892.method_61731(center, me)), 0.0);
   }

   /** Was jemand an Explosionen abhaelt, soweit man es sehen kann. */
   public static Armor armor(class_1309 e) {
      Armor armor = new Armor().of(e.method_6096(), e.method_45325(class_5134.field_23725), enchantment(e, class_1893.field_9111) + 2.0 * enchantment(e, class_1893.field_9107));
      class_1293 resistance = e.method_6112(class_1294.field_5907);
      armor.resistance = resistance == null ? 0 : resistance.method_5578() + 1;
      // Die Schwierigkeit zaehlt nur fuer Spieler.
      armor.difficulty = e instanceof class_1657 ? e.method_73183().method_8407().method_5461() : 2;
      return armor;
   }

   /** Alle Stufen dieser Verzauberung auf der Ruestung zusammen. */
   public static int enchantment(class_1309 e, net.minecraft.class_5321<class_1887> which) {
      var entry = e.method_73183().method_30349().method_46751(class_7924.field_41265).method_46747(which);
      int levels = 0;
      for (class_1304 slot : new class_1304[]{class_1304.field_6169, class_1304.field_6174, class_1304.field_6172, class_1304.field_6166}) levels += class_1890.method_8225(entry, e.method_6118(slot));
      return levels;
   }

   /** Netherit-Ruestung haelt Rueckstoss auf, 0,1 pro Teil. Der Server verraet den Wert nicht, also von der Ruestung ablesen. */
   public static double firmness(class_1309 e) {
      double firm = 0.0;
      for (class_1304 slot : new class_1304[]{class_1304.field_6169, class_1304.field_6174, class_1304.field_6172, class_1304.field_6166})
         if (e.method_6118(slot).method_7909().toString().contains("netherite_")) firm += 0.1;
      return firm;
   }

   /** Angriffsschaden einer Waffe mit Schaerfe, so wie er bei voller Aufladung rausgeht. */
   public static double weaponDamage(class_1799 stack) {
      String id = stack.method_7909().toString();
      double level = id.contains("netherite") ? 4.0 : id.contains("diamond") ? 3.0 : id.contains("iron") || id.contains("copper") ? 2.0 : id.contains("stone") ? 1.0 : 0.0;
      double damage = id.endsWith("_sword") ? 4.0 + level : id.endsWith("_axe") ? Math.min(10.0, 7.0 + level * 0.75) : id.endsWith("mace") ? 6.0 : id.endsWith("trident") ? 9.0 : 1.0;
      int sharp = level(stack, class_1893.field_9118);
      return damage + (sharp > 0 ? 0.5 * sharp + 0.5 : 0.0);
   }

   /** So viele Ticks dauert es mit dieser Waffe, bis ein Schlag wieder voll zaehlt. */
   public static double attackPeriod(class_1799 stack) {
      double[] speed = {4.0};
      var modifiers = (net.minecraft.class_9285)stack.method_58694(net.minecraft.class_9334.field_49636);
      if (modifiers != null) modifiers.method_57482(class_1304.field_6173, (attribute, modifier) -> {
         if (modifier.comp_2450() == net.minecraft.class_1322.class_1323.field_6328 && attribute.method_55840().endsWith("attack_speed")) speed[0] += modifier.comp_2449();
      });
      for (var effect : class_310.method_1551().field_1724.method_6026()) {
         String id = effect.method_5579().method_55840();
         if (id.endsWith(":haste")) speed[0] *= 1.0 + 0.1 * (effect.method_5578() + 1);
         else if (id.endsWith(":mining_fatigue")) speed[0] *= Math.max(0.1, 1.0 - 0.1 * (effect.method_5578() + 1));
      }
      return 20.0 / Math.max(0.1, speed[0]);
   }

   public static int level(class_1799 stack, net.minecraft.class_5321<class_1887> which) {
      return class_1890.method_8225(class_310.method_1551().field_1687.method_30349().method_46751(class_7924.field_41265).method_46747(which), stack);
   }

   public static double effectiveHealth(class_1309 e) {
      return e.method_6032() + e.method_6067();
   }

   public static boolean isFriend(class_1657 p) {
      String name = p.method_5477().getString();
      return ModuleManager.get(FriendManager.class).isFriend(name);
   }

   public static class_1657 nearestPlayer(double range) {
      class_310 mc = class_310.method_1551();
      class_746 me = mc.field_1724;
      if (me != null && mc.field_1687 != null) {
         class_1657 best = null;
         double bd = range * range;

         for (class_1657 p : mc.field_1687.method_18456()) {
            if (p != me && p.method_5805() && !p.method_7325() && !isFriend(p)) {
               double d = p.method_5858(me);
               if (d < bd) {
                  bd = d;
                  best = p;
               }
            }
         }

         return best;
      } else {
         return null;
      }
   }
}
