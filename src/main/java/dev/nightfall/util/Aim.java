package dev.nightfall.util;

import net.minecraft.class_1268;
import net.minecraft.class_1269;
import net.minecraft.class_1297;
import net.minecraft.class_2338;
import net.minecraft.class_2350;
import net.minecraft.class_238;
import net.minecraft.class_239;
import net.minecraft.class_243;
import net.minecraft.class_2680;
import net.minecraft.class_310;
import net.minecraft.class_3959;
import net.minecraft.class_3965;
import net.minecraft.class_746;

/**
 * Wirkliches Hinschauen: dreht den Spieler auf einen Punkt. Gesetzt oder geschlagen wird erst einen Tick spaeter,
 * dann kennt der Server die neue Blickrichtung schon.
 */
public final class Aim {
   private static final double[][] SPOTS = {{0, 0}, {0.3, 0.3}, {-0.3, 0.3}, {0.3, -0.3}, {-0.3, -0.3}, {0.42, 0}, {-0.42, 0}, {0, 0.42}, {0, -0.42}};
   private static final class_310 MC = class_310.method_1551();

   private Aim() {
   }

   public static void look(class_243 point) {
      dev.nightfall.modules.CalmCamera.aiming();
      class_746 me = MC.field_1724;
      class_243 eye = me.method_33571();
      double dx = point.field_1352 - eye.field_1352, dy = point.field_1351 - eye.field_1351, dz = point.field_1350 - eye.field_1350;
      double flat = Math.sqrt(dx * dx + dz * dz);
      if (flat > 1.0E-4) {
         float turn = (float)Math.toDegrees(Math.atan2(-dx, dz)) - me.method_36454();
         turn -= 360.0F * Math.round(turn / 360.0F);
         me.method_36456(me.method_36454() + turn);
      }
      me.method_36457((float)Math.max(-90.0, Math.min(90.0, -Math.toDegrees(Math.atan2(dy, flat)))));
   }

   /** Wie look, aber die ruhige Kamera ist in ticksLeft Ticks genau am Ziel: Beim Setzen soll man den Block wirklich im Fadenkreuz sehen. */
   public static void lookAtBlock(class_243 point, int ticksLeft) {
      look(point);
      dev.nightfall.modules.CalmCamera.exact(ticksLeft);
   }

   public static class_243 center(class_1297 entity) {
      class_238 b = entity.method_5829();
      return new class_243((b.field_1323 + b.field_1320) * 0.5, b.field_1322 + (b.field_1325 - b.field_1322) * 0.6, (b.field_1321 + b.field_1324) * 0.5);
   }

   /** Abstand vom Auge zur Hitbox. */
   public static double reachTo(class_1297 entity) {
      class_243 eye = MC.field_1724.method_33571();
      class_238 b = entity.method_5829();
      double dx = Math.max(0.0, Math.max(b.field_1323 - eye.field_1352, eye.field_1352 - b.field_1320));
      double dy = Math.max(0.0, Math.max(b.field_1322 - eye.field_1351, eye.field_1351 - b.field_1325));
      double dz = Math.max(0.0, Math.max(b.field_1321 - eye.field_1350, eye.field_1350 - b.field_1324));
      return Math.sqrt(dx * dx + dy * dy + dz * dz);
   }

   public static boolean solid(class_2338 pos) {
      return !MC.field_1687.method_8320(pos).method_26220(MC.field_1687, pos).method_1110();
   }

   public static boolean replaceable(class_2338 pos) {
      class_2680 state = MC.field_1687.method_8320(pos);
      return state.method_26215() || state.method_45474();
   }

   /** Punkt auf dieser Seite des Blocks, den man von hier wirklich sieht, sonst null. */
   public static class_3965 visibleFace(class_2338 block, class_2350 side, double reach) {
      return visibleFace(MC.field_1724.method_33571(), block, side, reach);
   }

   /** Dasselbe von einer anderen Stelle aus, zum Beispiel vom hoechsten Punkt eines Sprungs. */
   public static class_3965 visibleFace(class_243 eye, class_2338 block, class_2350 side, double reach) {
      class_243 middle = class_243.method_24953(block).method_1031(side.method_10148() * 0.5, side.method_10164() * 0.5, side.method_10165() * 0.5);
      for (double[] spot : SPOTS) {
         double ax = side.method_10148() != 0 ? 0.0 : spot[0];
         double ay = side.method_10164() != 0 ? 0.0 : side.method_10148() != 0 ? spot[0] : spot[1];
         double az = side.method_10165() != 0 ? 0.0 : spot[1];
         class_243 point = middle.method_1031(ax, ay, az);
         if (eye.method_1025(point) > reach * reach) continue;
         // Ein kleines Stueck in den Block hinein, damit der Strahl ihn sicher trifft.
         class_243 end = point.method_1031(-side.method_10148() * 0.02, -side.method_10164() * 0.02, -side.method_10165() * 0.02);
         class_3965 hit = MC.field_1687.method_17742(new class_3959(eye, end, class_3959.class_3960.field_17559, class_3959.class_242.field_1348, MC.field_1724));
         if (hit.method_17783() == class_239.class_240.field_1332 && hit.method_17777().equals(block) && hit.method_17780() == side) {
            return new class_3965(point, side, block, false);
         }
      }
      return null;
   }

   /** Womit man einen Block an diese Stelle setzen kann. Mit onlyVisible nur ueber Flaechen, die man sieht. */
   public static class_3965 placement(class_2338 pos, double reach, boolean onlyVisible) {
      return placement(MC.field_1724.method_33571(), pos, reach, onlyVisible);
   }

   public static class_3965 placement(class_243 eye, class_2338 pos, double reach, boolean onlyVisible) {
      class_3965 hidden = null;
      for (class_2350 direction : class_2350.values()) {
         class_2338 neighbour = pos.method_10093(direction);
         if (!solid(neighbour)) continue;
         class_2350 side = direction.method_10153();
         class_3965 seen = visibleFace(eye, neighbour, side, reach);
         if (seen != null) return seen;
         class_243 point = class_243.method_24953(neighbour).method_1031(side.method_10148() * 0.5, side.method_10164() * 0.5, side.method_10165() * 0.5);
         if (hidden == null && eye.method_1025(point) <= reach * reach) hidden = new class_3965(point, side, neighbour, false);
      }
      return onlyVisible ? null : hidden;
   }

   public static boolean use(class_3965 hit) {
      class_1269 result = MC.field_1761.method_2896(MC.field_1724, class_1268.field_5808, hit);
      if (!result.method_23665()) return false;
      MC.field_1724.method_6104(class_1268.field_5808);
      return true;
   }

   public static void attack(class_1297 entity) {
      MC.field_1761.method_2918(MC.field_1724, entity);
      MC.field_1724.method_6104(class_1268.field_5808);
   }
}
