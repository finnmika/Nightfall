package dev.nightfall.modules;

import dev.nightfall.util.BlockScanner;
import dev.nightfall.module.Category;
import dev.nightfall.module.Module;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.ColorSetting;
import dev.nightfall.module.setting.ModeSetting;
import dev.nightfall.module.setting.ListSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.util.Draw;
import dev.nightfall.util.Esp2DRenderer;
import dev.nightfall.util.Projection;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.class_2246;
import net.minecraft.class_2248;
import net.minecraft.class_2338;
import net.minecraft.class_238;
import net.minecraft.class_7923;
import net.minecraft.class_1799;
import net.minecraft.class_332;

public final class BlockESP extends Module {
   private final NumberSetting range = this.add(new NumberSetting("Reichweite", 12.0, 2.0, 256.0, 1.0));
   private final NumberSetting maxBlocks = this.add(new NumberSetting("Max Markierungen", 600.0, 20.0, 5000.0, 20.0));
   private final ModeSetting style = this.add(new ModeSetting(
      "Rahmen-Stil", "Block-Outline", "Ecken", "Voll", "Leuchten", "Block-Outline", "2D"
   ));
   private final NumberSetting outline = this.add(new NumberSetting("Outline-Stärke", 2.0, 1.0, 10.0, 1.0));
   private final ModeSetting innerStyle = this.add(new ModeSetting("Innen-Leuchten", "Aus", "Aus", "Leuchten", "Voll"));
   private final NumberSetting innerOpacity = this.add(new NumberSetting("Innen-Deckkraft", 0.22, 0.0, 1.0, 0.05));
   private final ColorSetting color = this.add(new ColorSetting("Farbe", 0x62D8FF));
   private final BoolSetting customSelection = this.add(new BoolSetting("Eigene Blockauswahl verwenden", false));
   private final ListSetting blockIds = this.add(new ListSetting("Eigene Block-IDs"));
   private final BoolSetting diamonds = this.add(new BoolSetting("Diamanterz", true));
   private final BoolSetting ancient = this.add(new BoolSetting("Antiker Schrott", true));
   private final BoolSetting chests = this.add(new BoolSetting("Kisten", true));
   private final BoolSetting spawners = this.add(new BoolSetting("Spawner", true));
   private final BoolSetting obsidian = this.add(new BoolSetting("Obsidian", false));
   private final BoolSetting gold = this.add(new BoolSetting("Golderz", false));
   private final BoolSetting emerald = this.add(new BoolSetting("Smaragderz", false));
   private final Map<class_2338, class_238> found = new HashMap<>();
   private final List<class_2338> order = new ArrayList<>();
   private int cursor;
   private final List<String> allBlockIds = new ArrayList<>();
   private final Map<String, class_2248> blockById = new HashMap<>();
   private final BlockScanner scanner = new BlockScanner();
   private int timer;

   public BlockESP() {
      super("Block ESP", "Waehlt Blocktypen einzeln aus und markiert sie in einem Kreis um dich herum.", Category.VISUALS);
   }

   private void ensureBlockList() {
      if (!this.allBlockIds.isEmpty()) return;
      for (class_2248 block : class_7923.field_41175) {
         if (new class_1799(block).method_7960()) continue;
         String id = class_7923.field_41175.method_10221(block).toString();
         this.blockById.put(id, block);
         this.allBlockIds.add(id);
      }
      this.allBlockIds.sort(String::compareTo);
   }

   public List<String> allBlockIds() {
      this.ensureBlockList();
      return this.allBlockIds;
   }

   public class_2248 blockFor(String id) {
      this.ensureBlockList();
      return this.blockById.get(id);
   }

   public boolean isBlockSelected(String id) {
      return this.blockIds.has(id);
   }

   public void toggleBlock(String id) {
      this.customSelection.set(true);
      if (!this.blockIds.remove(id)) this.blockIds.add(id);
   }

   public void clearBlockSelection() {
      this.customSelection.set(true);
      this.blockIds.get().clear();
   }

   private boolean selected(class_2248 b) {
      if (this.customSelection.get()) {
         String id = class_7923.field_41175.method_10221(b).toString();
         return this.blockIds.has(id);
      }
      return this.diamonds.get() && (b == class_2246.field_10442 || b == class_2246.field_29029)
         || this.ancient.get() && b == class_2246.field_22109
         || this.chests.get() && (b == class_2246.field_10034 || b == class_2246.field_10380 || b == class_2246.field_16328)
         || this.spawners.get() && b == class_2246.field_10260
         || this.obsidian.get() && b == class_2246.field_10540
         || this.gold.get() && (b == class_2246.field_10571 || b == class_2246.field_29026)
         || this.emerald.get() && (b == class_2246.field_10013 || b == class_2246.field_29220);
   }

   @Override
   public void onTick() {
      if (mc.field_1724 == null || mc.field_1687 == null) return;
      class_2338 center = mc.field_1724.method_24515();
      int r = this.range.getInt();
      this.prune(center, r);
      if (!this.scanner.isRunning()) {
         if (this.timer-- > 0) return;
         this.timer = 4;
         // Kreis um dich herum, von innen nach aussen. Treffer erscheinen sofort.
         this.scanner.beginSphere(center, r, this::selected, (pos, block) -> {
            if (this.found.containsKey(pos)) return true;
            if (this.found.size() >= this.maxBlocks.getInt() && !this.dropFarther(center, pos)) return false;
            this.found.put(pos, new class_238(pos));
            return true;
         });
      }
      this.scanner.step();
   }

   private static double distance(class_2338 a, class_2338 b) {
      double dx = a.method_10263() - b.method_10263(), dy = a.method_10264() - b.method_10264(), dz = a.method_10260() - b.method_10260();
      return dx * dx + dy * dy + dz * dz;
   }

   /** Entfernt Treffer ausserhalb des Kreises und abgebaute Bloecke, pro Tick hoechstens 1500 davon. */
   private void prune(class_2338 center, int r) {
      if (this.found.isEmpty()) return;
      List<class_2338> keys = this.order;
      if (this.cursor >= keys.size()) {
         keys.clear();
         keys.addAll(this.found.keySet());
         this.cursor = 0;
      }
      int end = Math.min(keys.size(), this.cursor + 1500);
      for (; this.cursor < end; this.cursor++) {
         class_2338 pos = keys.get(this.cursor);
         if (distance(pos, center) > (double)r * r || !this.selected(mc.field_1687.method_8320(pos).method_26204())) this.found.remove(pos);
      }
   }

   /** Bei vollem Limit weicht der weiteste Treffer einem naeheren. */
   private boolean dropFarther(class_2338 center, class_2338 candidate) {
      class_2338 farthest = null;
      double limit = distance(candidate, center);
      for (class_2338 pos : this.found.keySet()) {
         double d = distance(pos, center);
         if (d > limit) {
            limit = d;
            farthest = pos;
         }
      }
      return farthest != null && this.found.remove(farthest) != null;
   }

   @Override
   public void renderHud(class_332 ctx) {
      if (Projection.valid()) {
         int rgb = this.color.rgb();
         int argb = 0xFF000000 | rgb;
         int thickness = this.outline.getInt();
         boolean threeD = this.style.is("Block-Outline") || this.style.is("Leuchten");
         boolean smooth = !this.style.is("Voll");

         for (class_238 box : this.found.values()) {
            if (!this.innerStyle.is("Aus")) {
               float opacity = this.innerOpacity.get().floatValue() * (this.innerStyle.is("Leuchten") ? 0.55F : 1.0F);
               int fill = (Math.max(1, Math.min(255, Math.round(opacity * 255.0F))) << 24) | rgb;
               Draw.fillProjectedBounds(ctx, box, fill);
            }
            if (this.style.is("2D")) {
               Esp2DRenderer.draw(ctx, box, argb, thickness, 35, true);
               continue;
            }
            if (this.style.is("Leuchten")) {
               Draw.box(ctx, box, (0x35 << 24) | rgb, thickness + 4, true, true);
            }
            Draw.box(ctx, box, argb, thickness, threeD, smooth);
         }
      }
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
      this.order.clear();
      this.cursor = 0;
      this.timer = 0;
      this.found.clear();
   }
}
