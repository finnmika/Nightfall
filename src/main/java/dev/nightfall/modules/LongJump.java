package dev.nightfall.modules;

import dev.nightfall.util.MoveGuard;
import dev.nightfall.module.Category;
import dev.nightfall.module.Module;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.util.MoveUtil;
import net.minecraft.class_243;
import net.minecraft.class_746;

public class LongJump extends Module {
   private final NumberSetting boost = this.add(new NumberSetting("Boost", 0.55, 0.1, 15.0, 0.05));
   private final NumberSetting height = this.add(new NumberSetting("Sprunghöhe", 0.42, 0.1, 5.0, 0.02));
   private final BoolSetting serverLimit = this.add(new BoolSetting("Server-Grenze einhalten", true));

   public LongJump() {
      super("Long Jump", "Zusaetzlicher Vorwaertsschub beim Absprung.", Category.MOVEMENT);
   }

   @Override
   public void onTick() {
      class_746 p = mc.field_1724;
      if (p != null && p.method_24828() && mc.field_1690.field_1903.method_1434() && !p.method_5799()) {
         class_243 d = MoveUtil.direction();
         if (d != class_243.field_1353) {
            p.method_18799(MoveGuard.limit(d.field_1352 * this.boost.get(), this.height.get(), d.field_1350 * this.boost.get(), MoveGuard.PLAYER, this.serverLimit.get()));
         }
      }
   }
}
