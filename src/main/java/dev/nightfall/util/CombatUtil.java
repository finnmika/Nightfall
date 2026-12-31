package dev.nightfall.util;

import net.minecraft.class_1293;
import net.minecraft.class_1294;
import net.minecraft.class_1304;
import net.minecraft.class_1799;
import net.minecraft.class_1887;
import net.minecraft.class_1890;
import net.minecraft.class_1893;
import net.minecraft.class_2378;
import net.minecraft.class_5134;
import net.minecraft.class_7924;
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

   /** Kristall-Schaden an mir selbst, mit Ruestung, Haerte, Schutz-Verzauberungen und Resistenz. */
   public static double crystalSelfDamage(class_243 center) {
      class_310 mc = class_310.method_1551();
      class_746 me = mc.field_1724;
      double d = Math.sqrt(new class_243(me.method_23317(), me.method_23318(), me.method_23321()).method_1025(center)) / 12.0;
      if (d >= 1.0) return 0.0;
      double impact = 1.0 - d;
      double damage = (impact * impact + impact) / 2.0 * 84.0 + 1.0;
      double armor = me.method_6096(), toughness = me.method_45325(class_5134.field_23725);
      damage *= 1.0 - Math.min(20.0, Math.max(armor / 5.0, armor - damage / (2.0 + toughness / 4.0))) / 25.0;
      class_1293 resistance = me.method_6112(class_1294.field_5907);
      if (resistance != null) damage *= Math.max(0.0, 1.0 - 0.2 * (resistance.method_5578() + 1));
      class_2378<class_1887> enchantments = mc.field_1687.method_30349().method_30530(class_7924.field_41265);
      int points = 0;
      for (class_1304 slot : new class_1304[]{class_1304.field_6169, class_1304.field_6174, class_1304.field_6172, class_1304.field_6166}) {
         class_1799 stack = me.method_6118(slot);
         points += class_1890.method_8225(enchantments.method_46747(class_1893.field_9111), stack);
         points += 2 * class_1890.method_8225(enchantments.method_46747(class_1893.field_9107), stack);
      }
      return damage * (1.0 - Math.min(20, points) / 25.0);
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
