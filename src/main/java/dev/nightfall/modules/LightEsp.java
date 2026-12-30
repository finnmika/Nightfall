package dev.nightfall.modules;

import dev.nightfall.util.BlockScanner;
import dev.nightfall.module.Category;
import dev.nightfall.module.Module;
import dev.nightfall.module.setting.ColorSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.util.Draw;
import dev.nightfall.util.Projection;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.class_2248;
import net.minecraft.class_2338;
import net.minecraft.class_238;
import net.minecraft.class_332;
import net.minecraft.class_7923;

/** Marks player-placeable light sources and invisible light blocks through walls. */
public final class LightEsp extends Module {
   private final NumberSetting range = this.add(new NumberSetting("Reichweite", 32.0, 4.0, 128.0, 4.0));
   private final NumberSetting height = this.add(new NumberSetting("Hoehenbereich", 24.0, 4.0, 128.0, 4.0));
   private final NumberSetting scanInterval = this.add(new NumberSetting("Scan-Intervall", 20.0, 1.0, 100.0, 1.0));
   private final NumberSetting maxResults = this.add(new NumberSetting("Max. Markierungen", 1500.0, 50.0, 8000.0, 50.0));
   private final NumberSetting lineWidth = this.add(new NumberSetting("Linienstaerke", 2.5, 1.0, 10.0, 0.5));
   private final ColorSetting lightBlockColor = this.add(new ColorSetting("Lichtblock-Farbe", 0xFF00FF));
   private final ColorSetting otherLightColor = this.add(new ColorSetting("Lichtquellen-Farbe", 0xFFDD33));
   private final List<class_238> lightBlocks = new ArrayList<>();
   private final List<Integer> colors = new ArrayList<>();
   private final BlockScanner scanner = new BlockScanner();
   private final List<class_238> pending = new ArrayList<>();
   private final List<Integer> pendingColors = new ArrayList<>();
   private boolean completedOnce;
   private int timer;

   public LightEsp() {
      super("Light ESP", "Markiert platzierbare Lichtquellen und unsichtbare Lichtbloecke durch Waende.", Category.VISUALS);
   }

   private boolean isPlaceableLight(String id) {
      int separator = id.indexOf(':');
      String name = separator >= 0 ? id.substring(separator + 1) : id;
      return name.equals("light")
         || name.endsWith("torch")
         || name.endsWith("lantern")
         || name.endsWith("candle")
         || name.endsWith("campfire")
         || name.endsWith("froglight")
         || name.endsWith("copper_bulb")
         || name.equals("glowstone")
         || name.equals("shroomlight")
         || name.equals("end_rod")
         || name.equals("redstone_lamp")
         || name.equals("beacon");
   }

   @Override
   public void onTick() {
      if (mc.field_1724 == null || mc.field_1687 == null) {
         this.resetScan();
         return;
      }
      if (!this.scanner.isRunning()) {
         if (this.timer-- > 0) return;
         this.timer = this.scanInterval.getInt();
         this.pending.clear();
         this.pendingColors.clear();
         class_2338 center = mc.field_1724.method_24515();
         int r = this.range.getInt();
         int max = this.maxResults.getInt();
         this.scanner.begin(center, r, this.height.getInt(), block -> this.isPlaceableLight(blockId(block)), (pos, block) -> {
            int dx = pos.method_10263() - center.method_10263();
            int dz = pos.method_10260() - center.method_10260();
            if (dx * dx + dz * dz <= r * r) {
               this.pending.add(new class_238(pos));
               this.pendingColors.add(blockId(block).endsWith(":light") ? this.lightBlockColor.rgb() : this.otherLightColor.rgb());
            }
            return this.pending.size() < max;
         });
      }
      boolean finished = this.scanner.step();
      if (finished || !this.completedOnce) {
         this.clearResults();
         this.lightBlocks.addAll(this.pending);
         this.colors.addAll(this.pendingColors);
      }
      if (finished) this.completedOnce = true;
   }

   private static String blockId(class_2248 block) {
      return class_7923.field_41175.method_10221(block).toString();
   }

   @Override
   public void renderHud(class_332 ctx) {
      if (!Projection.valid()) return;
      int thickness = this.lineWidth.getInt();
      for (int i = 0; i < this.lightBlocks.size(); i++) {
         int argb = 0xFF000000 | this.colors.get(i);
         Draw.box(ctx, this.lightBlocks.get(i), argb, thickness, true, true);
      }
   }

   private void clearResults() {
      this.lightBlocks.clear();
      this.colors.clear();
   }

   @Override
   protected void onDisable() {
      this.resetScan();
   }

   @Override
   public void onWorldLeave() {
      this.resetScan();
   }

   private void resetScan() {
      this.scanner.stop();
      this.pending.clear();
      this.completedOnce = false;
      this.timer = 0;
      this.pendingColors.clear();
      this.clearResults();
   }
}
