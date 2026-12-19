package dev.nightfall.modules;

import dev.nightfall.module.Category;
import dev.nightfall.module.Module;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.util.Draw;
import dev.nightfall.util.Projection;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.class_2246;
import net.minecraft.class_2338;
import net.minecraft.class_238;
import net.minecraft.class_332;

/**
 * Ancient-debris ESP with a heuristic filter for Paper Anti-Xray engine-mode 3.
 *
 * Paper mode 3 can use one decoy block type per 16x16x16 chunk section.
 * If the server sends a section containing an implausibly large number of
 * ancient-debris states, the entire section is treated as an obfuscated layer.
 * This is a heuristic: client-only code cannot recover hidden server block states.
 */
public final class AncientDepri extends Module {
   private final NumberSetting range = this.add(new NumberSetting("Reichweite", 48.0, 8.0, 64.0, 4.0));
   private final NumberSetting fakeLayerThreshold = this.add(new NumberSetting("Fake-Layer ab", 12.0, 8.0, 64.0, 1.0));
   private final List<class_238> found = new ArrayList<>();
   private int timer;

   public AncientDepri() {
      super("Ancient Depri", "Ancient-Debris-ESP mit Filter fuer gefaelschte Anti-Xray-Layer.", Category.VISUALS);
   }

   private record SectionKey(int chunkX, int chunkZ, int sectionY) {}

   @Override
   public void onTick() {
      if (mc.field_1724 == null || mc.field_1687 == null || this.timer-- > 0) return;
      this.timer = 15;
      this.found.clear();

      class_2338 playerPos = mc.field_1724.method_24515();
      int r = this.range.getInt();
      int minX = playerPos.method_10263() - r;
      int maxX = playerPos.method_10263() + r;
      int minZ = playerPos.method_10260() - r;
      int maxZ = playerPos.method_10260() + r;
      int minY = Math.max(mc.field_1687.method_31607(), playerPos.method_10264() - r);
      int maxY = Math.min(mc.field_1687.method_31600(), playerPos.method_10264() + r);

      List<class_2338> candidates = new ArrayList<>();
      Map<SectionKey, Integer> counts = new HashMap<>();

      for (int cx = minX >> 4; cx <= maxX >> 4; cx++) {
         for (int cz = minZ >> 4; cz <= maxZ >> 4; cz++) {
            if (mc.field_1687.method_2935().method_21730(cx, cz) == null) continue;

            int x0 = Math.max(minX, cx << 4);
            int x1 = Math.min(maxX, (cx << 4) + 15);
            int z0 = Math.max(minZ, cz << 4);
            int z1 = Math.min(maxZ, (cz << 4) + 15);

            for (int x = x0; x <= x1; x++) {
               for (int z = z0; z <= z1; z++) {
                  for (int y = minY; y <= maxY; y++) {
                     class_2338 pos = new class_2338(x, y, z);
                     if (mc.field_1687.method_8320(pos).method_26204() == class_2246.field_22109) {
                        candidates.add(pos);
                        SectionKey key = new SectionKey(cx, cz, y >> 4);
                        counts.merge(key, 1, Integer::sum);
                     }
                  }
               }
            }
         }
      }

      int threshold = this.fakeLayerThreshold.getInt();
      for (class_2338 pos : candidates) {
         SectionKey key = new SectionKey(pos.method_10263() >> 4, pos.method_10260() >> 4, pos.method_10264() >> 4);
         // A natural chunk normally contains only a handful of debris blocks.
         // A dense full-section pattern is characteristic of a mode-3 decoy layer.
         if (counts.getOrDefault(key, 0) <= threshold && this.found.size() < 500) {
            this.found.add(new class_238(pos));
         }
      }
   }

   @Override
   public void renderHud(class_332 ctx) {
      if (Projection.valid()) {
         for (class_238 box : this.found) {
            Draw.box(ctx, box, 0xFFFF8A32, 2, true);
         }
      }
   }

   @Override
   protected void onDisable() {
      this.found.clear();
   }

   @Override
   public void onWorldLeave() {
      this.found.clear();
      this.timer = 0;
   }
}
