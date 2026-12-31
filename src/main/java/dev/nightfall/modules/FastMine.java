package dev.nightfall.modules;

import dev.nightfall.mixin.BlockBreakingAccessor;
import dev.nightfall.module.Category;
import dev.nightfall.module.Module;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.util.InvUtil;
import net.minecraft.class_2338;
import net.minecraft.class_239;
import net.minecraft.class_2680;
import net.minecraft.class_3965;

/** Baut schneller ab: keine Pause zwischen Bloecken, mehr Tempo und automatisch das beste Werkzeug. */
public final class FastMine extends Module {
   private final NumberSetting speed = this.add(new NumberSetting("Abbau-Tempo (x)", 1.4, 1.0, 20.0, 0.05));
   private final NumberSetting pause = this.add(new NumberSetting("Pause zwischen Blöcken (Ticks)", 0.0, 0.0, 5.0, 1.0));
   private final BoolSetting tool = this.add(new BoolSetting("Bestes Werkzeug wählen", true));
   private final BoolSetting back = this.add(new BoolSetting("Danach zurückwechseln", true));
   private int previousSlot = -1;

   public FastMine() {
      super("FastMine", "Baut Blöcke schneller ab. Bis etwa 1,4x nimmt ein normaler Server den Abbau sofort an, darüber wartet er selbst nach.", Category.WORLD);
   }

   @Override
   protected void onDisable() {
      this.restore();
   }

   @Override
   public void onWorldLeave() {
      this.previousSlot = -1;
   }

   private void restore() {
      if (this.previousSlot >= 0 && mc.field_1724 != null) InvUtil.select(this.previousSlot);
      this.previousSlot = -1;
   }

   @Override
   public void onTick() {
      if (mc.field_1724 == null || mc.field_1687 == null || mc.field_1761 == null) return;
      boolean mining = mc.field_1755 == null && mc.field_1690.field_1886.method_1434() && mc.field_1765 instanceof class_3965 hit
         && hit.method_17783() == class_239.class_240.field_1332;
      if (!mining) {
         this.restore();
         return;
      }
      class_2338 aimed = ((class_3965)mc.field_1765).method_17777();
      if (this.tool.get()) this.selectTool(mc.field_1687.method_8320(aimed));

      BlockBreakingAccessor breaking = (BlockBreakingAccessor)mc.field_1761;
      if (breaking.nightfall$getCooldown() > this.pause.getInt()) breaking.nightfall$setCooldown(this.pause.getInt());
      if (this.speed.get() <= 1.0 || !mc.field_1761.method_2923()) return;
      class_2338 pos = breaking.nightfall$getBreakingPos();
      class_2680 state = mc.field_1687.method_8320(pos);
      if (state.method_26215()) return;
      float step = state.method_26165(mc.field_1724, mc.field_1687, pos);
      if (step > 0.0F) breaking.nightfall$setProgress(breaking.nightfall$getProgress() + step * (float)(this.speed.get() - 1.0));
   }

   private void selectTool(class_2680 state) {
      int selected = InvUtil.selected();
      int best = selected;
      float fastest = InvUtil.hotbarStack(selected).method_7924(state);
      for (int i = 0; i < 9; i++) {
         float value = InvUtil.hotbarStack(i).method_7924(state);
         if (value > fastest + 0.01F) {
            fastest = value;
            best = i;
         }
      }
      if (best == selected) return;
      if (this.previousSlot < 0 && this.back.get()) this.previousSlot = selected;
      InvUtil.select(best);
   }
}
