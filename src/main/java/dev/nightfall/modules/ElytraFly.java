package dev.nightfall.modules;

import dev.nightfall.util.MoveGuard;
import dev.nightfall.module.Category;
import dev.nightfall.module.Module;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.util.MoveUtil;
import net.minecraft.class_243;
import net.minecraft.class_746;

public final class ElytraFly extends Module {
   private final NumberSetting horizontal = this.add(new NumberSetting("Horizontal (b/s)", 26.0, 1.0, 500.0, 1.0));
   private final NumberSetting vertical = this.add(new NumberSetting("Vertical (b/s)", 9.0, 1.0, 300.0, 1.0));
   private final NumberSetting turbo = this.add(new NumberSetting("Turbo mit Sprint-Taste (x)", 2.0, 1.0, 20.0, 0.1));
   private final BoolSetting hover = this.add(new BoolSetting("Höhe halten", false));
   private final BoolSetting stop = this.add(new BoolSetting("Ohne Taste anhalten", false));
   private final BoolSetting serverLimit = this.add(new BoolSetting("Server-Grenze einhalten", true));

   public ElytraFly() {
      super("Elytra Fly", "Steuert den Gleitflug: WASD, Space hoch, Shift runter.", Category.MOVEMENT);
   }

   @Override
   public void onTick() {
      class_746 player = mc.field_1724;
      if (player != null && player.method_6128() && !player.method_5765()) {
         class_243 direction = MoveUtil.direction();
         class_243 velocity = player.method_18798();
         double boost = mc.field_1690.field_1867.method_1434() ? this.turbo.get() : 1.0;
         double horizontalSpeed = this.horizontal.get() / 20.0 * boost;
         double verticalSpeed = this.vertical.get() / 20.0 * boost;
         double x = direction.method_1027() > 0.0 ? direction.field_1352 * horizontalSpeed : (this.stop.get() ? 0.0 : velocity.field_1352);
         double z = direction.method_1027() > 0.0 ? direction.field_1350 * horizontalSpeed : (this.stop.get() ? 0.0 : velocity.field_1350);
         double y = mc.field_1690.field_1903.method_1434() ? verticalSpeed : (mc.field_1690.field_1832.method_1434() ? -verticalSpeed : (this.hover.get() ? 0.0 : velocity.field_1351));
         player.method_18799(MoveGuard.limit(x, y, z, MoveGuard.ELYTRA, this.serverLimit.get()));
      }
   }
}
