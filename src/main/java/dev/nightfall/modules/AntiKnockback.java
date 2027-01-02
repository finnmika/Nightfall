package dev.nightfall.modules;

import dev.nightfall.module.Category;
import dev.nightfall.module.Module;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.ModeSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.util.WindLaunch;
import net.minecraft.class_243;
import net.minecraft.class_746;

/**
 * Weniger Rueckstoss. Vergleicht die eigene Geschwindigkeit vor und nach dem Rueckstoss-Paket und behaelt nur den
 * eingestellten Anteil. Deshalb bleibt der eigene Schwung erhalten, statt dass man auf der Stelle stehen bleibt.
 */
public final class AntiKnockback extends Module {
   private static AntiKnockback instance;
   private final ModeSetting mode = this.add(new ModeSetting("Art", "Verringern", "Verringern", "Gegenspringen", "Beides"));
   private final NumberSetting sideways = this.add(new NumberSetting("Rückstoß zur Seite (%)", 0.0, 0.0, 100.0, 5.0));
   private final NumberSetting upwards = this.add(new NumberSetting("Rückstoß nach oben (%)", 0.0, 0.0, 100.0, 5.0));
   private final BoolSetting explosions = this.add(new BoolSetting("Auch bei Explosionen", true));
   private final NumberSetting explosionShare = this.add(new NumberSetting("Explosion behalten (%)", 0.0, 0.0, 100.0, 5.0));
   private final BoolSetting onlyHits = this.add(new BoolSetting("Nur wenn ich getroffen werde", true));
   private final BoolSetting onlyGround = this.add(new BoolSetting("Nur am Boden", false));
   private class_243 before;
   private boolean grounded;

   public AntiKnockback() {
      super("Anti Knockback", "Du fliegst bei Treffern weniger oder gar nicht weg. Wie viel übrig bleibt, stellst du selbst ein.", Category.COMBAT);
      instance = this;
   }

   /** Direkt bevor der Client das Paket verarbeitet. */
   public static void before() {
      AntiKnockback a = instance;
      if (a == null || !mc.method_18854()) return;
      class_746 me = mc.field_1724;
      a.before = me != null && a.isEnabled() ? me.method_18798() : null;
      a.grounded = me != null && me.method_24828();
   }

   /** Direkt danach. Hat sich nichts geaendert, war das Paket nicht fuer mich. */
   public static void after(boolean explosion) {
      AntiKnockback a = instance;
      if (a == null || a.before == null || !mc.method_18854()) return;
      class_243 old = a.before;
      a.before = null;
      class_746 me = mc.field_1724;
      if (me == null) return;
      class_243 now = me.method_18798();
      double dx = now.field_1352 - old.field_1352, dy = now.field_1351 - old.field_1351, dz = now.field_1350 - old.field_1350;
      if (dx * dx + dy * dy + dz * dz < 1.0E-6) return;
      if (a.onlyGround.get() && !a.grounded) return;
      // Der eigene Windcharge-Sprung soll weiter hochwerfen.
      if (WindLaunch.isActive() || explosion && !a.explosions.get()) return;
      if (!explosion && a.onlyHits.get() && me.field_6235 <= 0) return;
      if (!a.mode.is("Gegenspringen")) {
         double side = (explosion ? a.explosionShare : a.sideways).get() / 100.0;
         double up = (explosion ? a.explosionShare : a.upwards).get() / 100.0;
         me.method_18800(old.field_1352 + dx * side, old.field_1351 + dy * up, old.field_1350 + dz * side);
      }
      if (!a.mode.is("Verringern") && a.grounded && !explosion) me.method_6043();
   }

   @Override
   protected void onDisable() {
      this.before = null;
   }
}
