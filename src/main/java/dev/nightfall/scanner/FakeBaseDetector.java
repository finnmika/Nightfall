package dev.nightfall.scanner;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import dev.nightfall.Nightfall;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.class_2338;
import net.minecraft.class_2586;
import net.minecraft.class_2625;
import net.minecraft.class_2669;
import net.minecraft.class_2818;
import net.minecraft.class_638;

/**
 * Erkennt Fake-Basen daran, dass der Server dieselbe Basis mehrfach hinstellt.
 *
 * Verglichen werden ganze Bauten, nicht einzelne Chunks: alle Kisten, Faesser, Trichter, Oefen und so weiter, die
 * beieinander stehen. So stoert es nicht, wenn eine Kopie anders auf den Chunk-Grenzen liegt, gedreht oder gespiegelt
 * ist oder schon ein paar Bloecke fehlen. Eine Basis, die es nur einmal gibt, gilt nie als Fake.
 */
public final class FakeBaseDetector {
   /** So weit duerfen zwei Bloecke auseinander stehen, um noch zum selben Bau zu gehoeren. */
   private static final int LINK = 6;
   private static final int MIN_PARTS = 5;
   private static final int MAX_PARTS = 400;
   private static final int MAX_LAYOUTS = 400;
   private static final long BUDGET_NANOS = 2_000_000L;
   private static final Gson GSON = new Gson();

   /** Ein Bauplan und alle Stellen, an denen er steht. Felder werden so gespeichert. */
   private static final class Layout {
      int[] parts;
      List<Copy> copies = new ArrayList<>();
      long seen;
      /** Einmal als Fake erkannt: Das bleibt so, und jede weitere Kopie ist sofort ausgeblendet. */
      boolean fake;
      transient Map<Integer, Integer> kinds;
   }

   private static final class Copy {
      int x;
      int y;
      int z;
      long[] chunks;
   }

   /** Ein zusammenhaengender Bau in der Welt: je Block x, y, z und Art. */
   private record Build(int[] parts, int x, int y, int z, long[] chunks, int hash) {
   }

   private final List<Layout> layouts = new ArrayList<>();
   private final ArrayDeque<Build> waiting = new ArrayDeque<>();
   private final Map<Integer, Integer> checked = new HashMap<>();
   private final Set<Long> fake = new HashSet<>();
   private final Map<Long, List<int[]>> buildsByChunk = new HashMap<>();
   private int copiesNeeded = 3;
   private double similarity = 0.75;
   private boolean dirty;
   private boolean changed;
   private int newlyFound;
   private long rounds;

   public static long key(int cx, int cz) {
      return cx & 4294967295L | (long)cz << 32;
   }

   public boolean isFake(int cx, int cz) {
      return this.fake.contains(key(cx, cz));
   }

   /** Fertige Durchgaenge. Damit kann der BaseFinder warten, bis ein neuer Chunk wirklich geprueft ist. */
   public long rounds() {
      return this.rounds;
   }

   public int fakeChunks() {
      return this.fake.size();
   }

   public int fakeLayouts() {
      return (int)this.layouts.stream().filter(layout -> this.fake(layout)).count();
   }

   /** Wie oft der zuletzt neu erkannte Bau steht, sonst 0. Setzt sich beim Lesen zurueck. */
   public int takeNewlyFound() {
      int found = this.newlyFound;
      this.newlyFound = 0;
      return found;
   }

   /** true, wenn sich seit dem letzten Aufruf geaendert hat, welche Chunks Fake sind. */
   public boolean takeChanged() {
      boolean result = this.changed;
      this.changed = false;
      return result;
   }

   public void configure(int copies, double similarity) {
      if (copies == this.copiesNeeded && similarity == this.similarity) return;
      if (similarity != this.similarity) this.checked.clear();
      this.copiesNeeded = copies;
      this.similarity = similarity;
      this.rebuild();
   }

   public void clear() {
      this.layouts.clear();
      this.waiting.clear();
      this.checked.clear();
      this.fake.clear();
      this.buildsByChunk.clear();
      this.newlyFound = 0;
      this.dirty = false;
      this.rounds = 0;
   }

   /** Alles Gelernte vergessen, auch in der Datei. */
   public void forget() {
      this.clear();
      this.dirty = true;
      this.changed = true;
   }

   // ------------------------------------------------------------------ Bauten sammeln

   /** Ein Arbeitsschritt pro Tick. */
   public void tick(class_638 world, int pcx, int pcz, int range, long tick) {
      if (this.waiting.isEmpty() && tick % 40L == 0L) {
         this.collect(world, pcx, pcz, range);
         if (this.waiting.isEmpty()) this.finishRound();
         return;
      }
      if (this.waiting.isEmpty()) return;
      long deadline = System.nanoTime() + BUDGET_NANOS;
      while (!this.waiting.isEmpty() && System.nanoTime() < deadline) this.compare(this.waiting.poll());
      if (this.waiting.isEmpty()) this.finishRound();
   }

   private void finishRound() {
      this.rounds++;
      this.rebuild();
   }

   private void collect(class_638 world, int pcx, int pcz, int range) {
      Map<Long, int[]> open = new HashMap<>();
      Set<Long> loaded = new HashSet<>();
      for (int dz = -range; dz <= range; dz++) {
         for (int dx = -range; dx <= range; dx++) {
            class_2818 chunk = world.method_2935().method_21730(pcx + dx, pcz + dz);
            if (chunk == null) continue;
            loaded.add(key(pcx + dx, pcz + dz));
            for (class_2586 block : chunk.method_12214().values()) {
               // Schilder und bewegte Kolben sagen nichts ueber den Bauplan.
               if (block instanceof class_2625 || block instanceof class_2669) continue;
               class_2338 pos = block.method_11016();
               open.put(pos.method_10063(), new int[]{pos.method_10263(), pos.method_10264(), pos.method_10260(), block.getClass().getSimpleName().hashCode()});
            }
         }
      }
      this.buildsByChunk.keySet().removeAll(loaded);
      // In groben Zellen ablegen, damit die Nachbarsuche schnell bleibt.
      Map<Long, List<int[]>> cells = new HashMap<>();
      for (int[] part : open.values()) cells.computeIfAbsent(cell(part[0], part[1], part[2]), k -> new ArrayList<>()).add(part);
      for (int[] first : new ArrayList<>(open.values())) {
         if (open.remove(class_2338.method_10064(first[0], first[1], first[2])) == null) continue;
         List<int[]> group = new ArrayList<>();
         ArrayDeque<int[]> queue = new ArrayDeque<>();
         queue.add(first);
         while (!queue.isEmpty()) {
            int[] at = queue.poll();
            group.add(at);
            for (int x = -1; x <= 1; x++)
               for (int y = -1; y <= 1; y++)
                  for (int z = -1; z <= 1; z++) {
                     List<int[]> near = cells.get(cell(at[0] + x * LINK, at[1] + y * LINK, at[2] + z * LINK));
                     if (near == null) continue;
                     for (int[] other : near) {
                        if (Math.abs(other[0] - at[0]) > LINK || Math.abs(other[1] - at[1]) > LINK || Math.abs(other[2] - at[2]) > LINK) continue;
                        if (open.remove(class_2338.method_10064(other[0], other[1], other[2])) != null) queue.add(other);
                     }
                  }
         }
         this.add(group, loaded);
      }
   }

   private static long cell(int x, int y, int z) {
      return class_2338.method_10064(Math.floorDiv(x, LINK), Math.floorDiv(y, LINK), Math.floorDiv(z, LINK));
   }

   private void add(List<int[]> group, Set<Long> loaded) {
      if (group.size() < 4) return;
      int x0 = Integer.MAX_VALUE, y0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, y1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
      Set<Long> chunks = new HashSet<>();
      Set<Integer> kinds = new HashSet<>();
      for (int[] p : group) {
         x0 = Math.min(x0, p[0]); y0 = Math.min(y0, p[1]); z0 = Math.min(z0, p[2]);
         x1 = Math.max(x1, p[0]); y1 = Math.max(y1, p[1]); z1 = Math.max(z1, p[2]);
         chunks.add(key(p[0] >> 4, p[2] >> 4));
         kinds.add(p[3]);
      }
      int mx = (x0 + x1) / 2, my = (y0 + y1) / 2, mz = (z0 + z1) / 2;
      for (long chunk : chunks) this.buildsByChunk.computeIfAbsent(chunk, k -> new ArrayList<>()).add(new int[]{mx, my, mz});
      // Zu wenig, um es wiederzuerkennen: eine Kistenreihe sieht ueberall gleich aus.
      if (group.size() < MIN_PARTS || group.size() > MAX_PARTS || kinds.size() < 2 && group.size() < 10) return;
      // Am Rand des geladenen Bereichs fehlt vielleicht noch ein Stueck. Dann spaeter pruefen.
      for (int cx = x0 - LINK >> 4; cx <= x1 + LINK >> 4; cx++)
         for (int cz = z0 - LINK >> 4; cz <= z1 + LINK >> 4; cz++) if (!loaded.contains(key(cx, cz))) return;

      group.sort(Comparator.<int[]>comparingInt(p -> p[1]).thenComparingInt(p -> p[0]).thenComparingInt(p -> p[2]));
      int[] parts = new int[group.size() * 4];
      int n = 0;
      for (int[] p : group) {
         parts[n++] = p[0] - x0;
         parts[n++] = p[1] - y0;
         parts[n++] = p[2] - z0;
         parts[n++] = p[3];
      }
      int hash = Arrays.hashCode(parts), place = Arrays.hashCode(new int[]{mx, my, mz});
      // Unveraendert seit dem letzten Mal.
      if (Integer.valueOf(hash).equals(this.checked.get(place))) return;
      this.checked.put(place, hash);
      this.waiting.add(new Build(parts, mx, my, mz, chunks.stream().mapToLong(Long::longValue).toArray(), hash));
   }

   // ------------------------------------------------------------------ Vergleichen

   private void compare(Build build) {
      Map<Integer, Integer> kinds = count(build.parts());
      Layout match = null;
      for (Layout layout : this.layouts) {
         if (layout.kinds == null) layout.kinds = count(layout.parts);
         if (same(layout.parts, layout.kinds, build.parts(), kinds, this.similarity)) {
            match = layout;
            if (this.fake(layout)) break;
         }
      }
      // Steht hier inzwischen etwas anderes, zaehlt die Stelle nicht mehr fuer den alten Plan.
      for (Layout layout : this.layouts) {
         // Eine gemerkte Fake-Basis, aus der nur etwas fehlt, bleibt eine. Erst ein viel groesserer Bau ist etwas Neues.
         if (layout == match || this.fake(layout) && build.parts().length <= layout.parts.length * 1.5) continue;
         if (layout.copies.removeIf(copy -> near(copy, build))) this.dirty = true;
      }
      this.layouts.removeIf(layout -> layout.copies.isEmpty() && !this.fake(layout));
      Copy copy = new Copy();
      copy.x = build.x();
      copy.y = build.y();
      copy.z = build.z();
      copy.chunks = build.chunks();
      if (match == null) {
         match = new Layout();
         match.parts = build.parts();
         match.kinds = kinds;
         this.layouts.add(match);
      }
      match.copies.removeIf(other -> near(other, build));
      match.copies.add(copy);
      match.seen = System.currentTimeMillis();
      if (!match.fake && match.copies.size() >= this.copiesNeeded) {
         match.fake = true;
         this.newlyFound = match.copies.size();
      }
      this.dirty = true;
      if (this.layouts.size() > MAX_LAYOUTS) {
         // Einzelstuecke zuerst vergessen, erkannte Fakes behalten.
         this.layouts.stream().min(Comparator.<Layout>comparingInt(l -> this.fake(l) ? Integer.MAX_VALUE : l.copies.size()).thenComparingLong(l -> l.seen))
            .ifPresent(this.layouts::remove);
      }
   }

   private boolean fake(Layout layout) {
      return layout.fake || layout.copies.size() >= this.copiesNeeded;
   }

   private static boolean near(Copy copy, Build build) {
      return Math.abs(copy.x - build.x()) < 12 && Math.abs(copy.y - build.y()) < 12 && Math.abs(copy.z - build.z()) < 12;
   }

   private static Map<Integer, Integer> count(int[] parts) {
      Map<Integer, Integer> kinds = new HashMap<>();
      for (int i = 3; i < parts.length; i += 4) kinds.merge(parts[i], 1, Integer::sum);
      return kinds;
   }

   /** Passen genug Bloecke aufeinander, wenn man den einen Bau dreht, spiegelt und verschiebt? */
   private static boolean same(int[] a, Map<Integer, Integer> kindsA, int[] b, Map<Integer, Integer> kindsB, double similarity) {
      int na = a.length / 4, nb = b.length / 4;
      int needed = Math.max(4, (int)Math.ceil(Math.max(na, nb) * similarity));
      if (Math.min(na, nb) < needed) return false;
      int shared = 0;
      for (Map.Entry<Integer, Integer> kind : kindsA.entrySet()) shared += Math.min(kind.getValue(), kindsB.getOrDefault(kind.getKey(), 0));
      if (shared < needed) return false;
      Map<Long, Integer> votes = new HashMap<>();
      for (int turn = 0; turn < 8; turn++) {
         votes.clear();
         for (int i = 0; i < b.length; i += 4) {
            int x = (turn & 4) == 0 ? b[i] : -b[i], z = b[i + 2];
            int rx = switch (turn & 3) { case 1 -> -z; case 2 -> -x; case 3 -> z; default -> x; };
            int rz = switch (turn & 3) { case 1 -> x; case 2 -> -z; case 3 -> -x; default -> z; };
            for (int j = 0; j < a.length; j += 4) {
               if (a[j + 3] != b[i + 3]) continue;
               // Jedes passende Paar stimmt fuer eine Verschiebung. Die echte Kopie sammelt viele Stimmen auf einer.
               if (votes.merge(class_2338.method_10064(a[j] - rx, a[j + 1] - b[i + 1], a[j + 2] - rz), 1, Integer::sum) >= needed) return true;
            }
         }
      }
      return false;
   }

   private void rebuild() {
      Set<Long> now = new HashSet<>();
      List<Copy> fakes = new ArrayList<>();
      for (Layout layout : this.layouts) {
         if (!this.fake(layout)) continue;
         if (!layout.fake) this.dirty = layout.fake = true;
         for (Copy copy : layout.copies) {
            fakes.add(copy);
            for (long chunk : copy.chunks) now.add(chunk);
         }
      }
      // Steht im selben Chunk noch ein anderer Bau, der kein Fake ist, bleibt der Chunk sichtbar.
      now.removeIf(chunk -> {
         for (int[] build : this.buildsByChunk.getOrDefault(chunk, List.of())) {
            boolean covered = false;
            for (Copy copy : fakes) covered |= Math.abs(copy.x - build[0]) < 12 && Math.abs(copy.y - build[1]) < 12 && Math.abs(copy.z - build[2]) < 12;
            if (!covered) return true;
         }
         return false;
      });
      if (now.equals(this.fake)) return;
      this.fake.clear();
      this.fake.addAll(now);
      this.changed = true;
   }

   // ------------------------------------------------------------------ Datei

   public void load(Path file) {
      this.clear();
      if (!Files.exists(file)) return;
      try {
         List<Layout> read = GSON.fromJson(Files.readString(file), new TypeToken<List<Layout>>() {}.getType());
         if (read != null) {
            for (Layout layout : read) {
               if (layout == null || layout.parts == null || layout.parts.length < 16 || layout.parts.length % 4 != 0 || layout.copies == null) continue;
               layout.copies.removeIf(copy -> copy == null || copy.chunks == null);
               if (!layout.copies.isEmpty() || layout.fake) this.layouts.add(layout);
            }
         }
         this.rebuild();
      } catch (IOException | RuntimeException error) {
         Nightfall.LOGGER.error("Fake-Basen nicht lesbar: {}", file, error);
      }
   }

   public void save(Path file) {
      if (!this.dirty) return;
      try {
         Path part = file.resolveSibling(file.getFileName() + ".neu");
         Files.writeString(part, GSON.toJson(this.layouts));
         Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
         this.dirty = false;
      } catch (IOException error) {
         Nightfall.LOGGER.error("Fake-Basen nicht gespeichert: {}", file, error);
      }
   }
}
