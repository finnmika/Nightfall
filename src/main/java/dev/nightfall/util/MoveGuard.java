package dev.nightfall.util;

import dev.nightfall.module.Module;
import dev.nightfall.module.ModuleManager;
import dev.nightfall.modules.BoatFly;
import dev.nightfall.modules.ElytraFly;
import dev.nightfall.modules.Fly;
import dev.nightfall.modules.LongJump;
import dev.nightfall.modules.Speed;
import java.util.List;
import net.minecraft.class_243;

/**
 * Haelt die Bewegung in den Grenzen, die ein normaler Server annimmt: hoechstens 10 Bloecke pro Tick, mit Elytra
 * etwa 17. Setzt der Server trotzdem staendig zurueck, werden die Bewegungs-Module ausgeschaltet.
 */
public final class MoveGuard {
   public static final double PLAYER = 9.0;
   public static final double ELYTRA = 16.0;
   private static final List<Class<? extends Module>> MOVERS = List.of(Fly.class, ElytraFly.class, Speed.class, LongJump.class, BoatFly.class);
   private static long windowStart;
   private static int setbacks;

   private MoveGuard() {
   }

   public static class_243 limit(double x, double y, double z, double perTick, boolean active) {
      double length = Math.sqrt(x * x + y * y + z * z);
      double factor = active && length > perTick ? perTick / length : 1.0;
      return new class_243(x * factor, y * factor, z * factor);
   }

   /** Der Server hat die Position vorgegeben. Einmal ist ein Teleport, oft hintereinander ist ein Zuruecksetzen. */
   public static void onServerPosition() {
      long now = System.nanoTime();
      if (now - windowStart > 4_000_000_000L) {
         windowStart = now;
         setbacks = 0;
      }
      if (++setbacks < 4) return;
      setbacks = 0;
      StringBuilder names = new StringBuilder();
      for (Class<? extends Module> type : MOVERS) {
         Module module = ModuleManager.get(type);
         if (!module.isEnabled()) continue;
         module.setEnabled(false);
         names.append(names.isEmpty() ? "" : ", ").append(module.getName());
      }
      if (!names.isEmpty()) NotificationCenter.push(Lang.t("Bewegung"), Lang.t("Der Server setzt dich zurück, ausgeschaltet: ") + names);
   }
}
