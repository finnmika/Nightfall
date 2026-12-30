package dev.nightfall.util;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import net.minecraft.class_2248;
import net.minecraft.class_2338;
import net.minecraft.class_310;

/**
 * Durchsucht Bloecke rund um den Spieler, verteilt auf mehrere Ticks.
 * Nahe Chunks kommen zuerst dran, damit ein Marker-Limit nicht nur eine Ecke fuellt.
 */
public final class BlockScanner {
   private static final long BUDGET_NANOS = 3_000_000L;
   private final List<int[]> chunks = new ArrayList<>();
   private final Map<class_2248, Boolean> filterCache = new IdentityHashMap<>();
   private Predicate<class_2248> filter;
   private BiPredicate<class_2338, class_2248> onHit;
   private int minX, maxX, minY, maxY, minZ, maxZ;
   private int chunkIndex;
   private int column;
   private boolean running;

   public boolean isRunning() {
      return this.running;
   }

   public void stop() {
      this.running = false;
      this.chunks.clear();
      this.filterCache.clear();
   }

   /** onHit liefert false, sobald genug Treffer gefunden wurden. */
   public void begin(class_2338 center, int radius, int height, Predicate<class_2248> filter, BiPredicate<class_2338, class_2248> onHit) {
      this.stop();
      class_310 mc = class_310.method_1551();
      if (mc.field_1687 == null) return;
      this.filter = filter;
      this.onHit = onHit;
      this.minX = center.method_10263() - radius;
      this.maxX = center.method_10263() + radius;
      this.minZ = center.method_10260() - radius;
      this.maxZ = center.method_10260() + radius;
      this.minY = Math.max(mc.field_1687.method_31607(), center.method_10264() - height);
      this.maxY = Math.min(mc.field_1687.method_31600(), center.method_10264() + height);
      int centerX = center.method_10263() >> 4;
      int centerZ = center.method_10260() >> 4;
      for (int cx = this.minX >> 4; cx <= this.maxX >> 4; cx++) {
         for (int cz = this.minZ >> 4; cz <= this.maxZ >> 4; cz++) {
            int dx = cx - centerX;
            int dz = cz - centerZ;
            this.chunks.add(new int[]{cx, cz, dx * dx + dz * dz});
         }
      }
      this.chunks.sort(Comparator.comparingInt(entry -> entry[2]));
      this.chunkIndex = 0;
      this.column = 0;
      this.running = true;
   }

   /** Arbeitet hoechstens etwa drei Millisekunden. Liefert true, wenn der Scan fertig ist. */
   public boolean step() {
      class_310 mc = class_310.method_1551();
      if (!this.running || mc.field_1687 == null) {
         this.stop();
         return true;
      }
      long deadline = System.nanoTime() + BUDGET_NANOS;
      while (this.chunkIndex < this.chunks.size()) {
         int[] chunk = this.chunks.get(this.chunkIndex);
         if (mc.field_1687.method_2935().method_21730(chunk[0], chunk[1]) != null) {
            while (this.column < 256) {
               int x = (chunk[0] << 4) + (this.column & 15);
               int z = (chunk[1] << 4) + (this.column >> 4);
               this.column++;
               if (x < this.minX || x > this.maxX || z < this.minZ || z > this.maxZ) continue;
               for (int y = this.minY; y <= this.maxY; y++) {
                  class_2338 pos = new class_2338(x, y, z);
                  class_2248 block = mc.field_1687.method_8320(pos).method_26204();
                  Boolean wanted = this.filterCache.get(block);
                  if (wanted == null) {
                     wanted = this.filter.test(block);
                     this.filterCache.put(block, wanted);
                  }
                  if (wanted && !this.onHit.test(pos, block)) {
                     this.stop();
                     return true;
                  }
               }
               if (System.nanoTime() >= deadline) return false;
            }
         }
         this.column = 0;
         this.chunkIndex++;
      }
      this.stop();
      return true;
   }
}
