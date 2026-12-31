package dev.nightfall.util;

import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import net.minecraft.class_2248;
import net.minecraft.class_2338;
import net.minecraft.class_2818;
import net.minecraft.class_2826;
import net.minecraft.class_310;

/**
 * Durchsucht Bloecke rund um den Spieler, verteilt auf mehrere Ticks. Gesucht wird in Kreisen von innen nach
 * aussen, Blocksaeule fuer Blocksaeule, und nicht Chunk fuer Chunk.
 */
public final class BlockScanner {
   private static final long BUDGET_NANOS = 3_000_000L;
   private static int cachedRadius = -1;
   /** Saeulen nach Abstand sortiert: Abstand² << 24 | (dx+256) << 12 | (dz+256). */
   private static long[] cachedColumns = new long[0];
   private final Map<class_2248, Boolean> filterCache = new IdentityHashMap<>();
   private long[] columns = new long[0];
   private Predicate<class_2248> filter;
   private BiPredicate<class_2338, class_2248> onHit;
   private int centerX, centerY, centerZ, radius, height;
   private boolean sphere;
   private int index;
   private boolean running;

   public boolean isRunning() {
      return this.running;
   }

   public void stop() {
      this.running = false;
      this.filterCache.clear();
   }

   private static long[] columnsFor(int radius) {
      if (radius == cachedRadius) return cachedColumns;
      long[] result = new long[(radius * 2 + 1) * (radius * 2 + 1)];
      int n = 0;
      for (int dx = -radius; dx <= radius; dx++) {
         for (int dz = -radius; dz <= radius; dz++) {
            long distance = (long)dx * dx + (long)dz * dz;
            if (distance <= (long)radius * radius) result[n++] = distance << 24 | (long)(dx + 1024) << 12 | dz + 1024;
         }
      }
      result = Arrays.copyOf(result, n);
      Arrays.sort(result);
      cachedRadius = radius;
      cachedColumns = result;
      return result;
   }

   /** Zylinder um den Spieler. onHit liefert false, sobald genug Treffer gefunden wurden. */
   public void begin(class_2338 center, int radius, int height, Predicate<class_2248> filter, BiPredicate<class_2338, class_2248> onHit) {
      this.begin(center, radius, height, false, filter, onHit);
   }

   /** Kugel um den Spieler. */
   public void beginSphere(class_2338 center, int radius, Predicate<class_2248> filter, BiPredicate<class_2338, class_2248> onHit) {
      this.begin(center, radius, radius, true, filter, onHit);
   }

   private void begin(class_2338 center, int radius, int height, boolean sphere, Predicate<class_2248> filter, BiPredicate<class_2338, class_2248> onHit) {
      this.stop();
      if (class_310.method_1551().field_1687 == null) return;
      this.filter = filter;
      this.onHit = onHit;
      this.centerX = center.method_10263();
      this.centerY = center.method_10264();
      this.centerZ = center.method_10260();
      this.radius = Math.max(1, Math.min(1000, radius));
      this.height = height;
      this.sphere = sphere;
      this.columns = columnsFor(this.radius);
      this.index = 0;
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
      int bottom = mc.field_1687.method_31607(), top = mc.field_1687.method_31600();
      class_2818 chunk = null;
      int chunkX = Integer.MIN_VALUE, chunkZ = Integer.MIN_VALUE;
      while (this.index < this.columns.length) {
         long packed = this.columns[this.index++];
         int x = this.centerX + (int)(packed >> 12 & 4095) - 1024;
         int z = this.centerZ + (int)(packed & 4095) - 1024;
         if (x >> 4 != chunkX || z >> 4 != chunkZ) {
            chunkX = x >> 4;
            chunkZ = z >> 4;
            chunk = mc.field_1687.method_2935().method_21730(chunkX, chunkZ);
         }
         if (chunk != null) {
            int reach = this.sphere ? (int)Math.sqrt(Math.max(0L, (long)this.radius * this.radius - (packed >> 24))) : this.height;
            int maxY = Math.min(top - 1, this.centerY + reach);
            class_2826[] sections = chunk.method_12006();
            for (int y = Math.max(bottom, this.centerY - reach); y <= maxY; y++) {
               int s = (y - bottom) >> 4;
               if (s >= 0 && s < sections.length && (sections[s] == null || sections[s].method_38292())) {
                  // Leere 16er-Abschnitte ueberspringen.
                  y = bottom + (s + 1) * 16 - 1;
                  continue;
               }
               class_2248 block = s >= 0 && s < sections.length
                  ? sections[s].method_12254(x & 15, y & 15, z & 15).method_26204()
                  : mc.field_1687.method_8320(new class_2338(x, y, z)).method_26204();
               Boolean wanted = this.filterCache.get(block);
               if (wanted == null) {
                  wanted = this.filter.test(block);
                  this.filterCache.put(block, wanted);
               }
               if (wanted && !this.onHit.test(new class_2338(x, y, z), block)) {
                  this.stop();
                  return true;
               }
            }
         }
         if ((this.index & 15) == 0 && System.nanoTime() >= deadline) return false;
      }
      this.stop();
      return true;
   }
}
