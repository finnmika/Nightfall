package dev.nightfall.modules;

import dev.nightfall.util.BlockScanner;
import dev.nightfall.module.Category;
import dev.nightfall.module.Module;
import dev.nightfall.module.setting.ModeSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.util.Draw;
import dev.nightfall.util.Esp2DRenderer;
import dev.nightfall.util.Projection;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.class_2248;
import net.minecraft.class_2338;
import net.minecraft.class_2378;
import net.minecraft.class_238;
import net.minecraft.class_332;
import net.minecraft.class_7923;

public final class AncientDepri extends Module {
   private static final String ANCIENT_DEBRIS_ID = "minecraft:ancient_debris";
   private static final int[][] NEIGHBORS = {
      {1, 0, 0}, {-1, 0, 0},
      {0, 1, 0}, {0, -1, 0},
      {0, 0, 1}, {0, 0, -1}
   };

   private final NumberSetting range = this.add(new NumberSetting("Reichweite", 48.0, 8.0, 256.0, 4.0));
   private final ModeSetting display = this.add(new ModeSetting("Darstellung", "3D", "3D", "2D", "Aus"));
   private final List<class_238> found = new ArrayList<>();
   private final Set<class_2338> visited = new HashSet<>();
   private int timer;
   private final BlockScanner scanner = new BlockScanner();
   private final List<class_238> pending = new ArrayList<>();
   private boolean completedOnce;

   public AncientDepri() {
      super("Ancient Depri", "Findet vom Server als echte Ancient Debris gelieferte Bloecke; zeigt nur Adern bis 8 Bloecke.", Category.VISUALS);
   }

   private boolean isRealAncientDebris(class_2248 block) {
      class_2378 registry = (class_2378)class_7923.field_41175;
      return ANCIENT_DEBRIS_ID.equals(registry.method_10221(block).toString());
   }

   

   private Vein scanVein(class_2338 start, class_2248 debris) {
      ArrayDeque<class_2338> pending = new ArrayDeque<>();
      Set<class_2338> vein = new HashSet<>();
      pending.add(start);
      vein.add(start);
      int minVX = start.method_10263(), minVY = start.method_10264(), minVZ = start.method_10260();
      int maxVX = minVX, maxVY = minVY, maxVZ = minVZ;

      while (!pending.isEmpty()) {
         class_2338 current = pending.removeFirst();
         int x = current.method_10263(), y = current.method_10264(), z = current.method_10260();
         minVX = Math.min(minVX, x); minVY = Math.min(minVY, y); minVZ = Math.min(minVZ, z);
         maxVX = Math.max(maxVX, x); maxVY = Math.max(maxVY, y); maxVZ = Math.max(maxVZ, z);

         for (int[] direction : NEIGHBORS) {
            class_2338 neighbor = current.method_10069(direction[0], direction[1], direction[2]);
            if (vein.contains(neighbor)) continue;
            int nx = neighbor.method_10263(), ny = neighbor.method_10264(), nz = neighbor.method_10260();
            if (ny < mc.field_1687.method_31607() || ny >= mc.field_1687.method_31600()) continue;
            if (mc.field_1687.method_2935().method_21730(nx >> 4, nz >> 4) == null) continue;
            if (mc.field_1687.method_8320(neighbor).method_26204() == debris) {
               vein.add(neighbor);
               pending.addLast(neighbor);
            }
         }
      }

      this.visited.addAll(vein);
      class_238 bounds = new class_238(minVX, minVY, minVZ, maxVX + 1.0, maxVY + 1.0, maxVZ + 1.0);
      return new Vein(bounds, vein.size());
   }

   @Override
   public void onTick() {
      if (mc.field_1724 == null || mc.field_1687 == null) return;
      if (!this.scanner.isRunning()) {
         if (this.timer-- > 0) return;
         this.timer = 10;
         this.pending.clear();
         this.visited.clear();
         this.scanner.begin(mc.field_1724.method_24515(), this.range.getInt(), this.range.getInt(), this::isRealAncientDebris, (pos, block) -> {
            if (!this.visited.contains(pos)) {
               Vein vein = this.scanVein(pos, block);
               if (vein.size() <= 8) this.pending.add(vein.bounds());
            }
            return true;
         });
      }
      boolean finished = this.scanner.step();
      if (finished || !this.completedOnce) {
         this.found.clear();
         this.found.addAll(this.pending);
      }
      if (finished) this.completedOnce = true;
   }

   @Override
   public void renderHud(class_332 ctx) {
      if (Projection.valid() && !this.display.is("Aus")) {
         for (class_238 box : this.found) {
            if (this.display.is("2D")) {
               Esp2DRenderer.draw(ctx, box, 0xFFFF9A35, 2, 35, true);
            } else {
               Draw.box(ctx, box, 0xFFFF9A35, 2, true);
            }
         }
      }
   }

   @Override
   protected void onDisable() {
      this.scanner.stop();
      this.pending.clear();
      this.found.clear();
      this.visited.clear();
      this.completedOnce = false;
      this.timer = 0;
   }

   @Override
   public void onWorldLeave() {
      this.onDisable();
      this.timer = 0;
   }

   private record Vein(class_238 bounds, int size) {
   }
}
