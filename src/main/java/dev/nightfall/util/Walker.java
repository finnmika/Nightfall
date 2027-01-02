package dev.nightfall.util;

import java.util.List;
import net.minecraft.class_2338;
import net.minecraft.class_310;
import net.minecraft.class_315;
import net.minecraft.class_746;

/**
 * Laeuft mit den normalen Bewegungstasten zu einem Punkt: springt Stufen hoch, geht um Hindernisse herum und nie in
 * einen Abgrund oder in Lava.
 */
public final class Walker {
   private static final class_310 MC = class_310.method_1551();
   private final MoveKeys keys = new MoveKeys();
   private List<class_2338> path = List.of();
   private int index;
   private int ticks;
   private int nextPath;

   /** Erst nach dem Zielen aufrufen: Die Tasten richten sich nach der Blickrichtung. */
   public void go(double x, double y, double z, boolean sprint) {
      this.go(x, y, z, sprint, false);
   }

   /** low: lieber um einen Block herum als darauf. Oben stuende man frei in jeder Explosion. */
   public void go(double x, double y, double z, boolean sprint, boolean low) {
      this.go(x, y, z, sprint, low, false);
   }

   /** hop: beim Rennen springen, so kommt man schneller voran. */
   public void go(double x, double y, double z, boolean sprint, boolean low, boolean hop) {
      class_746 me = MC.field_1724;
      this.ticks++;
      double gx = x, gz = z;
      boolean up = false;
      if (Math.hypot(x - me.method_23317(), z - me.method_23321()) > 1.0 && !straight(me, x, z, low)) {
         if (this.path.isEmpty() || this.ticks >= this.nextPath && me.method_24828()) {
            this.nextPath = this.ticks + 10;
            this.path = PathFinder.find(me.method_24515(), class_2338.method_49637(x, y + 0.1, z), 1500, low ? 5.0 : 0.8);
            this.index = Math.min(1, Math.max(0, this.path.size() - 1));
         }
         if (this.path.size() > 1) {
            while (this.index < this.path.size() - 1 && this.away(me, this.path.get(this.index)) < 0.6) this.index++;
            class_2338 node = this.path.get(this.index);
            gx = node.method_10263() + 0.5;
            gz = node.method_10260() + 0.5;
            up = node.method_10264() > me.method_23318() + 0.55 && this.away(me, node) < 1.7;
         }
      } else {
         this.path = List.of();
      }
      double dx = gx - me.method_23317(), dz = gz - me.method_23321(), length = Math.hypot(dx, dz);
      if (length < 0.05 || !safe(me, dx / length, dz / length)) {
         this.hold();
         return;
      }
      double yaw = Math.toRadians(me.method_36454());
      double ahead = (-Math.sin(yaw) * dx + Math.cos(yaw) * dz) / length, left = (Math.cos(yaw) * dx + Math.sin(yaw) * dz) / length;
      class_315 o = MC.field_1690;
      this.keys.set(o.field_1894, ahead > 0.38);
      this.keys.set(o.field_1881, ahead < -0.38);
      this.keys.set(o.field_1913, left > 0.38);
      this.keys.set(o.field_1849, left < -0.38);
      this.keys.set(o.field_1867, sprint);
      this.keys.set(o.field_1903, me.method_5799() || me.method_24828() && (up || me.field_5976 || hop && me.method_5624() && ahead > 0.9));
   }

   private double away(class_746 me, class_2338 node) {
      return Math.hypot(node.method_10263() + 0.5 - me.method_23317(), node.method_10260() + 0.5 - me.method_23321());
   }

   /** Stehen bleiben, auch wenn ich selbst W halte: Beim Zielen wuerde ich sonst auf den Block laufen. */
   public void hold() {
      class_315 o = MC.field_1690;
      for (var key : new net.minecraft.class_304[]{o.field_1894, o.field_1881, o.field_1913, o.field_1849, o.field_1903}) this.keys.set(key, false);
   }

   public void release() {
      this.keys.release();
      this.path = List.of();
   }

   /** Kommt man ohne Umweg hin? */
   private static boolean straight(class_746 me, double x, double z, boolean low) {
      double dx = x - me.method_23317(), dz = z - me.method_23321(), far = Math.hypot(dx, dz);
      int y = (int)Math.floor(me.method_23318() + 0.1);
      for (double way = 0.5; way < Math.min(far, 9.0); way += 0.5) {
         class_2338 feet = class_2338.method_49637(me.method_23317() + dx / far * way, y + 0.1, me.method_23321() + dz / far * way);
         class_2338 ground = PathFinder.free(feet) ? PathFinder.ground(feet, 2) : PathFinder.standable(feet.method_10084()) ? feet.method_10084() : null;
         if (ground == null || !PathFinder.free(ground.method_10084())) return false;
         if (low && ground.method_10264() > y) return false;
         y = ground.method_10264();
         // Auch die Schultern muessen vorbei, sonst bleibt man an einer Ecke haengen.
         for (double side = -0.28; side < 0.3; side += 0.56) {
            class_2338 beside = class_2338.method_49637(feet(me, dx, dz, far, way, side, true), y + 0.1, feet(me, dx, dz, far, way, side, false));
            if (!PathFinder.free(beside.method_10084()) || !PathFinder.free(beside) && !PathFinder.standable(beside.method_10084())) return false;
         }
      }
      return true;
   }

   private static double feet(class_746 me, double dx, double dz, double far, double way, double side, boolean x) {
      return x ? me.method_23317() + dx / far * way - dz / far * side : me.method_23321() + dz / far * way + dx / far * side;
   }

   /** Kein Schritt ins Leere: hoechstens drei Bloecke runter und nichts, was brennt. */
   private static boolean safe(class_746 me, double ux, double uz) {
      for (double way : new double[]{0.5, 1.0}) {
         class_2338 feet = class_2338.method_49637(me.method_23317() + ux * way, me.method_23318() + 0.1, me.method_23321() + uz * way);
         if (Aim.solid(feet) || Aim.solid(feet.method_10084())) return true;
         if (PathFinder.ground(feet, 3) == null) return false;
      }
      return true;
   }
}
