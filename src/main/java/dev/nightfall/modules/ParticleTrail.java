package dev.nightfall.modules;

import dev.nightfall.module.Category;
import dev.nightfall.module.FxSettings;
import dev.nightfall.module.Module;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.ModeSetting;
import dev.nightfall.module.setting.NumberSetting;
import net.minecraft.class_243;

/** Eigene Partikelspur hinter dem Spieler. */
public final class ParticleTrail extends Module {
   private final ModeSetting pattern = this.add(new ModeSetting("Muster", "Helix", "Helix", "Wolke", "Band", "Flügel", "Fußspur"));
   private final NumberSetting density = this.add(new NumberSetting("Dichte", 4.0, 1.0, 50.0, 1.0));
   private final NumberSetting width = this.add(new NumberSetting("Breite", 0.45, 0.05, 4.0, 0.05));
   private final BoolSetting onlyMoving = this.add(new BoolSetting("Nur beim Bewegen", true));
   private final FxSettings fx = new FxSettings(this, "Stern", 0x7A5CFF, 0x39E0FF, 0.09, 1.3, -0.15);
   private class_243 last;
   private double phase;

   public ParticleTrail() {
      super("Particle Trail", "Eigene leuchtende Partikelspur hinter dir mit Mustern, Formen und Farben (nur du siehst sie).", Category.VISUALS);
   }

   @Override
   protected void onEnable() {
      this.last = null;
   }

   @Override
   public void onWorldLeave() {
      this.last = null;
   }

   @Override
   public void onTick() {
      if (mc.field_1724 == null || mc.field_1687 == null) return;
      class_243 now = new class_243(mc.field_1724.method_23317(), mc.field_1724.method_23318(), mc.field_1724.method_23321());
      class_243 before = this.last == null || this.last.method_1025(now) > 400.0 ? now : this.last;
      this.last = now;
      double dx = now.field_1352 - before.field_1352, dy = now.field_1351 - before.field_1351, dz = now.field_1350 - before.field_1350;
      double moved = Math.sqrt(dx * dx + dz * dz);
      if (this.onlyMoving.get() && moved < 0.02 && Math.abs(dy) < 0.02) return;
      double yaw = moved > 0.02 ? Math.atan2(dz, dx) : Math.toRadians(mc.field_1724.method_36454() + 90.0F);
      double sideX = -Math.sin(yaw), sideZ = Math.cos(yaw);
      double w = this.width.get();
      int n = this.density.getInt();
      for (int i = 0; i < n; i++) {
         double t = i / (double)n;
         double x = before.field_1352 + dx * t, y = before.field_1351 + dy * t, z = before.field_1350 + dz * t;
         this.phase += 0.45 / Math.max(1.0, n / 4.0);
         switch (this.pattern.get()) {
            case "Wolke" -> this.fx.spawn(x + (Math.random() - 0.5) * 2.0 * w, y + 0.1 + Math.random() * 1.6, z + (Math.random() - 0.5) * 2.0 * w,
               -dx * 2.0, 0.1, -dz * 2.0, Math.random(), 1.0);
            case "Band" -> {
               double u = (i % 2 == 0 ? 1.0 : -1.0) * w * Math.random();
               this.fx.spawn(x + sideX * u, y + 0.95 + Math.sin(this.phase) * 0.12, z + sideZ * u, 0.0, 0.0, 0.0, Math.abs(u) / w, 0.9);
            }
            case "Flügel" -> {
               double u = Math.random(), side = i % 2 == 0 ? 1.0 : -1.0, back = -0.25 - u * 0.45;
               double flap = Math.sin(this.phase * 0.6) * 0.35 * u;
               this.fx.spawn(x + sideX * side * u * w * 2.6 + Math.cos(yaw) * back, y + 1.15 + Math.sin(u * Math.PI) * 0.75 + flap - u * 0.25,
                  z + sideZ * side * u * w * 2.6 + Math.sin(yaw) * back, sideX * side * 0.15, -0.15, sideZ * side * 0.15, u, 1.1 - u * 0.5);
            }
            case "Fußspur" -> {
               double side = i % 2 == 0 ? 0.16 : -0.16;
               this.fx.spawn(x + sideX * side, y + 0.06, z + sideZ * side, (Math.random() - 0.5) * 0.3, 0.15, (Math.random() - 0.5) * 0.3, t, 1.0);
            }
            default -> {
               double a = this.phase + (i % 2) * Math.PI;
               this.fx.spawn(x + sideX * Math.cos(a) * w, y + 0.95 + Math.sin(a) * w * 1.3, z + sideZ * Math.cos(a) * w, 0.0, 0.0, 0.0, i % 2, 1.0);
            }
         }
      }
   }
}
