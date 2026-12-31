package dev.nightfall.modules;

import dev.nightfall.util.MoveGuard;
import dev.nightfall.module.Category;
import dev.nightfall.module.Module;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.util.MoveUtil;
import net.minecraft.class_243;
import net.minecraft.class_746;

public class Fly extends Module {
   private final NumberSetting speed = this.add(new NumberSetting("Speed (b/s)", 11.5, 0.5, 500.0, 0.5));
   private final NumberSetting vertical = this.add(new NumberSetting("Vertical (b/s)", 9.0, 0.5, 500.0, 0.5));
   private final NumberSetting turbo = this.add(new NumberSetting("Turbo mit Sprint-Taste (x)", 2.0, 1.0, 20.0, 0.1));
   private final NumberSetting smooth = this.add(new NumberSetting("Weichheit (%)", 0.0, 0.0, 95.0, 5.0));
   private final BoolSetting serverLimit = this.add(new BoolSetting("Server-Grenze einhalten", true));

   public Fly() {
      super("Fly", "Clientseitiger Flug: WASD, Space hoch, Shift runter, Sprint-Taste = Turbo.", Category.MOVEMENT);
   }

   @Override
   protected void onEnable() {
      applyFlightVelocity();
   }

   @Override
   public void onTick() {
      applyFlightVelocity();
   }

   @Override
   protected void onDisable() {
      class_746 p = mc.field_1724;
      if (p != null && !p.method_5765() && !p.method_6128()) {
         p.method_18799(class_243.field_1353);
      }
   }

   private void applyFlightVelocity() {
      class_746 p = mc.field_1724;
      if (p != null && !p.method_5765() && !p.method_6128()) {
         class_243 dir = MoveUtil.direction();
         double boost = mc.field_1690.field_1867.method_1434() ? this.turbo.get() : 1.0;
         double h = this.speed.get() / 20.0 * boost;
         double v = this.vertical.get() / 20.0 * boost;
         double vy = mc.field_1690.field_1903.method_1434() ? v : (mc.field_1690.field_1832.method_1434() ? -v : 0.0);
         double keep = this.smooth.get() / 100.0;
         class_243 old = p.method_18798();
         p.method_18799(MoveGuard.limit(
            old.field_1352 * keep + dir.field_1352 * h * (1.0 - keep),
            old.field_1351 * keep + vy * (1.0 - keep),
            old.field_1350 * keep + dir.field_1350 * h * (1.0 - keep), MoveGuard.PLAYER, this.serverLimit.get()
         ));
      }
   }
}
