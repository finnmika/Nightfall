package dev.nightfall.modules;

import dev.nightfall.module.Category;
import dev.nightfall.module.Module;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.ModeSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.util.CombatUtil;
import dev.nightfall.util.WindLaunch;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.class_1268;
import net.minecraft.class_1309;
import net.minecraft.class_1531;
import net.minecraft.class_1657;
import net.minecraft.class_2246;
import net.minecraft.class_2338;
import net.minecraft.class_238;
import net.minecraft.class_243;
import net.minecraft.class_2680;
import net.minecraft.class_3966;
import net.minecraft.class_746;

/**
 * Lenkt den Rueckstoss zur Seite: kurz drehen, einen Tick warten, zuschlagen, zurueckdrehen.
 *
 * Der Server nimmt fuer den Sprint-Rueckstoss die zuletzt gemeldete Blickrichtung des Angreifers. Die Drehung muss
 * deshalb vor dem Schlag beim Server sein. Nur der Sprint- und Knockback-Anteil laesst sich lenken, der normale
 * Rueckstoss zeigt immer vom Angreifer weg.
 */
public final class KnockDisplacement extends Module {
   private static KnockDisplacement instance;
   private static boolean registered;
   private final NumberSetting angle = this.add(new NumberSetting("Winkel (Grad)", 60.0, 5.0, 180.0, 1.0));
   private final ModeSetting side = this.add(new ModeSetting("Richtung", "Abwechselnd", "Links", "Rechts", "Abwechselnd", "Zufällig", "Zur Gefahr (Lava, Abgrund)"));
   private final BoolSetting exact = this.add(new BoolSetting("Genauer Flugwinkel", true));
   private final NumberSetting delay = this.add(new NumberSetting("Schlag-Verzögerung (Ticks)", 1.0, 1.0, 10.0, 1.0));
   private final NumberSetting back = this.add(new NumberSetting("Zurückdrehen nach (Ticks)", 0.0, 0.0, 10.0, 1.0));
   private final BoolSetting resprint = this.add(new BoolSetting("Sprint für jeden Schlag erneuern", true));
   private final BoolSetting players = this.add(new BoolSetting("Spieler", true));
   private final BoolSetting mobs = this.add(new BoolSetting("Mobs", true));
   private class_1309 target;
   private float offset;
   private int ticks;
   private int restoreIn = -1;
   private boolean lastRight;

   public KnockDisplacement() {
      super("Knockback Direction", "Dreht dich beim Schlag blitzschnell um den eingestellten Winkel und zurück, damit der Gegner nach links oder rechts wegfliegt.", Category.COMBAT);
      instance = this;
      if (!registered) {
         registered = true;
         ClientPreAttackCallback.EVENT.register((client, player, clicks) -> {
            KnockDisplacement m = instance;
            if (m == null || !m.isEnabled()) return false;
            if (m.busy()) return true;
            return clicks > 0 && client.field_1765 instanceof class_3966 hit && hit.method_17782() instanceof class_1309 living && m.start(living);
         });
      }
   }

   /** Fuer TriggerBot: true, wenn dieses Modul den Schlag uebernimmt oder gerade mittendrin ist. */
   public static boolean takesOver(class_1309 living) {
      KnockDisplacement m = instance;
      return m != null && m.isEnabled() && (m.busy() || m.start(living));
   }

   private boolean busy() {
      return this.target != null || this.restoreIn >= 0;
   }

   private boolean start(class_1309 living) {
      class_746 me = mc.field_1724;
      if (me == null || mc.field_1761 == null || mc.field_1755 != null || living == me || living instanceof class_1531 || !living.method_5805()
         || WindLaunch.isActive() || FreecamController.isActive()) return false;
      if (living instanceof class_1657 player ? !this.players.get() || CombatUtil.isFriend(player) : !this.mobs.get()) return false;
      // Unter 90 Prozent Aufladung gibt es keinen Sprint-Rueckstoss; Fallschlaege sollen kritisch bleiben.
      if (me.method_7261(0.5F) <= 0.9F || me.field_6017 > 1.5) return false;
      if (!me.method_5624()) {
         boolean canSprint = this.resprint.get() && mc.field_1690.field_1894.method_1434() && !me.method_5715() && !me.method_5799() && !me.method_6115()
            && me.method_7344().method_7586() > 6;
         if (!canSprint) return false;
         me.method_5728(true);
      }

      double dx = living.method_23317() - me.method_23317(), dz = living.method_23321() - me.method_23321();
      if (dx * dx + dz * dz < 0.01) return false;
      float toTarget = (float)Math.toDegrees(Math.atan2(-dx, dz));
      double wanted = this.angle.get();
      boolean right = switch (this.side.get()) {
         case "Links" -> false;
         case "Rechts" -> true;
         case "Zufällig" -> Math.random() < 0.5;
         case "Abwechselnd" -> !this.lastRight;
         default -> {
            double r = this.danger(living, toTarget + wanted), l = this.danger(living, toTarget - wanted);
            yield r == l ? !this.lastRight : r > l;
         }
      };
      this.lastRight = right;
      // Endgeschwindigkeit = 0,2 geradeaus + 0,5 in Blickrichtung. Fuer den gewuenschten Flugwinkel etwas weiter drehen.
      if (this.exact.get()) wanted += Math.toDegrees(Math.asin(0.4 * Math.sin(Math.toRadians(wanted))));
      float yaw = toTarget + (float)(right ? wanted : -wanted);
      this.offset = yaw - me.method_36454();
      this.offset -= 360.0F * Math.round(this.offset / 360.0F);
      this.turn(me, this.offset);
      this.target = living;
      this.ticks = 0;
      this.restoreIn = -1;
      return true;
   }

   private void turn(class_746 me, float by) {
      me.method_36456(me.method_36454() + by);
      me.field_5982 += by;
   }

   /** Bewertet, wie gefaehrlich es fuer den Gegner in dieser Flugrichtung ist. */
   private double danger(class_1309 living, double yaw) {
      double x = -Math.sin(Math.toRadians(yaw)), z = Math.cos(Math.toRadians(yaw)), best = 0.0;
      int feet = (int)Math.floor(living.method_23318() + 0.01), bottom = mc.field_1687.method_31607();
      for (double step = 1.0; step <= 5.0; step += 0.5) {
         int bx = (int)Math.floor(living.method_23317() + x * step), bz = (int)Math.floor(living.method_23321() + z * step);
         if (this.solid(bx, feet + 1, bz)) break;
         for (int depth = 0; depth <= 24; depth++) {
            int y = feet - depth;
            if (y < bottom) {
               best = Math.max(best, 100.0);
               break;
            }
            class_2680 state = mc.field_1687.method_8320(new class_2338(bx, y, bz));
            if (state.method_27852(class_2246.field_10164)) best = Math.max(best, 60.0);
            else if (state.method_27852(class_2246.field_10036)) best = Math.max(best, 20.0);
            else if (state.method_27852(class_2246.field_10343)) best = Math.max(best, 10.0);
            else if (!this.solid(bx, y, bz)) continue;
            if (depth > 3) best = Math.max(best, depth);
            break;
         }
      }
      return best;
   }

   private boolean solid(int x, int y, int z) {
      class_2338 pos = new class_2338(x, y, z);
      return !mc.field_1687.method_8320(pos).method_26220(mc.field_1687, pos).method_1110();
   }

   private static boolean inReach(class_746 me, class_1309 living) {
      class_243 eye = me.method_33571();
      class_238 box = living.method_5829();
      double dx = Math.max(0.0, Math.max(box.field_1323 - eye.field_1352, eye.field_1352 - box.field_1320));
      double dy = Math.max(0.0, Math.max(box.field_1322 - eye.field_1351, eye.field_1351 - box.field_1325));
      double dz = Math.max(0.0, Math.max(box.field_1321 - eye.field_1350, eye.field_1350 - box.field_1324));
      return dx * dx + dy * dy + dz * dz <= 3.0 * 3.0;
   }

   @Override
   public void onTick() {
      class_746 me = mc.field_1724;
      if (me == null || !this.busy()) return;
      if (this.target != null) {
         // Am Ende des Ticks ist die gedrehte Blickrichtung schon beim Server.
         if (++this.ticks < this.delay.getInt()) return;
         if (this.target.method_5805() && mc.field_1761 != null && inReach(me, this.target)) {
            mc.field_1761.method_2918(me, this.target);
            me.method_6104(class_1268.field_5808);
         }
         this.target = null;
         this.restoreIn = this.back.getInt();
      } else {
         this.restoreIn--;
      }
      if (this.restoreIn <= 0) this.restore();
   }

   private void restore() {
      if (mc.field_1724 != null && this.offset != 0.0F) this.turn(mc.field_1724, -this.offset);
      this.offset = 0.0F;
      this.target = null;
      this.restoreIn = -1;
   }

   @Override
   protected void onDisable() {
      this.restore();
   }

   @Override
   public void onWorldLeave() {
      this.offset = 0.0F;
      this.target = null;
      this.restoreIn = -1;
   }
}
