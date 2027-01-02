package dev.nightfall.scanner;

import dev.nightfall.util.Lang;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.class_1297;
import net.minecraft.class_1309;
import net.minecraft.class_1321;
import net.minecraft.class_1429;
import net.minecraft.class_1531;
import net.minecraft.class_1533;
import net.minecraft.class_1542;
import net.minecraft.class_1657;
import net.minecraft.class_2338;
import net.minecraft.class_2680;
import net.minecraft.class_2741;
import net.minecraft.class_2818;
import net.minecraft.class_2826;
import net.minecraft.class_638;
import net.minecraft.class_7923;

/**
 * Sucht Spuren von Spielern in einem geladenen Chunk: gegrabene Gaenge, Treppen und Schaechte, gesetzte Bloecke, die dort
 * nicht natuerlich vorkommen, Dinge, die nur in lange geladenen Chunks wachsen, und Items oder Entities, die jemand hinterlassen hat.
 */
public final class ActivityScanner {
   /** Ergebnis fuer einen Chunk. */
   public record Activity(double score, List<String> reasons) {
   }

   /** Was in einem Chunk gerade an Entities liegt oder steht. */
   private static final class Left {
      private int items;
      private int stuff;
      private int named;
      private int animals;
   }

   private static final byte PLAIN = 0, OPEN = 1, PLACED = 2, CLUSTER = 3, BUD = 4, BUDDING = 5, KELP = 6, NEST = 7, MINESHAFT = 8, DUNGEON = 9, DEEPSLATE = 10;
   private final Map<class_2680, Byte> kinds = new IdentityHashMap<>();
   private final Map<Long, Left> left = new HashMap<>();
   private class_638 world;
   private class_2818 chunk;
   private byte[] open = new byte[0];
   private int bottom;
   private int height;
   private int baseX;
   private int baseZ;

   private static byte kindOf(class_2680 state) {
      String id = class_7923.field_41175.method_10221(state.method_26204()).method_12832();
      if (id.equals("amethyst_cluster")) return CLUSTER;
      if (id.endsWith("_amethyst_bud")) return BUD;
      if (id.equals("budding_amethyst")) return BUDDING;
      if (id.equals("kelp")) return KELP;
      if (id.equals("bee_nest") || id.equals("beehive")) return NEST;
      if (id.equals("cobweb") || id.endsWith("rail")) return MINESHAFT;
      if (id.equals("mossy_cobblestone") || id.equals("spawner") || id.contains("sculk") || id.startsWith("trial_") || id.contains("tuff_brick")) return DUNGEON;
      if (id.equals("deepslate")) {
         String text = state.toString();
         return text.contains("axis=x") || text.contains("axis=z") ? DEEPSLATE : PLAIN;
      }
      if (id.endsWith("torch") || id.equals("ladder") || id.equals("scaffolding") || id.equals("cobblestone") || id.equals("cobbled_deepslate") || id.equals("crafting_table")
         || id.endsWith("_bed") || id.endsWith("_planks") || id.endsWith("glass") || id.endsWith("lantern") && !id.contains("sea") || id.endsWith("_sign")) return PLACED;
      return PLAIN;
   }

   private boolean passable(class_2680 state) {
      return state.method_26215() || state.method_26227().method_15769() && state.method_26220(this.world, class_2338.field_10980).method_1110();
   }

   /** Einmal pro Sekunde: zaehlt Entities je Chunk. */
   public void readEntities(class_638 world) {
      this.left.clear();
      for (class_1297 entity : world.method_18112()) {
         if (entity instanceof class_1657) continue;
         Left here = this.left.computeIfAbsent(key(entity.method_31477() >> 4, entity.method_31479() >> 4), k -> new Left());
         String id = class_7923.field_41177.method_10221(entity.method_5864()).method_12832();
         if (entity instanceof class_1542) here.items++;
         else if (entity instanceof class_1531 || entity instanceof class_1533 || id.endsWith("boat") || id.endsWith("raft") || id.equals("minecart") || id.equals("hopper_minecart")
            || id.equals("ender_pearl") || id.equals("leash_knot") || id.endsWith("_display")) here.stuff++;
         else if (entity instanceof class_1309 && (entity.method_16914() || entity instanceof class_1321 pet && pet.method_6181())) here.named++;
         else if (entity instanceof class_1429) here.animals++;
      }
   }

   private static long key(int cx, int cz) {
      return cx & 4294967295L | (long)cz << 32;
   }

   public Activity scan(class_638 world, class_2818 chunk, int cx, int cz) {
      this.world = world;
      this.chunk = chunk;
      this.baseX = cx << 4;
      this.baseZ = cz << 4;
      this.bottom = world.method_31607();
      class_2826[] sections = chunk.method_12006();
      this.height = sections.length * 16;
      if (this.open.length != this.height * 256) this.open = new byte[this.height * 256];
      boolean nether = world.method_27983().method_29177().method_12832().contains("nether");
      int placed = 0, turned = 0, clusters = 0, buds = 0, budding = 0, kelp = 0, grown = 0, nests = 0, shaftBlocks = 0, dungeon = 0;
      for (int s = 0; s < sections.length; s++) {
         class_2826 section = sections[s];
         int offset = s * 4096;
         if (section == null || section.method_38292()) {
            java.util.Arrays.fill(this.open, offset, offset + 4096, OPEN);
            continue;
         }
         for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            class_2680 state = section.method_12254(x, y, z);
            this.open[offset + y * 256 + z * 16 + x] = this.passable(state) ? OPEN : PLAIN;
            if (state.method_26215()) continue;
            Byte kind = this.kinds.get(state);
            if (kind == null) {
               kind = kindOf(state);
               this.kinds.put(state, kind);
            }
            switch (kind) {
               // Oben stehen Doerfer, dort sagt ein gesetzter Block nichts.
               case PLACED -> placed += nether || this.bottom + s * 16 + y < 50 ? 1 : 0;
               case DEEPSLATE -> turned++;
               case CLUSTER -> clusters++;
               case BUD -> buds++;
               case BUDDING -> budding++;
               case MINESHAFT -> shaftBlocks++;
               case DUNGEON -> dungeon++;
               case KELP -> {
                  kelp++;
                  Optional<Integer> age = state.method_28500(class_2741.field_12517);
                  // Die Welt erzeugt Seetang mit Alter 20 bis 23. Alles darueber ist erst danach gewachsen.
                  if (age.isPresent() && age.get() >= 24) grown++;
               }
               case NEST -> nests += state.toString().contains("honey_level=5") ? 1 : 0;
               default -> {
               }
            }
         }
      }

      List<String> reasons = new ArrayList<>();
      double score = 0.0;
      int[] tunnels = this.tunnels();
      if (tunnels[0] > 0) score += add(reasons, Math.min(9.0, 3.0 + tunnels[0] * 1.5 + tunnels[1] * 0.1), tunnels[0] + Lang.t(" gegrabene Gänge 1x2/1x3 (") + tunnels[1] + Lang.t(" Blöcke lang)"));
      int stairs = this.stairs();
      if (stairs > 0) score += add(reasons, Math.min(9.0, 2.5 + stairs * 3.0), stairs + Lang.t(" gegrabene Treppen nach unten"));
      int shafts = this.shafts();
      if (shafts > 0) score += add(reasons, Math.min(8.0, 2.5 + shafts * 2.5), shafts + Lang.t(" senkrechte Schächte 1x1"));
      // In Minen und Dungeons stehen solche Bloecke von Natur aus.
      if (placed > 0 && shaftBlocks < 3 && dungeon == 0) score += add(reasons, Math.min(6.0, placed * 0.6), placed + Lang.t(" gesetzte Blöcke unter der Erde"));
      if (turned > 0) score += add(reasons, Math.min(6.0, turned * 1.5), turned + Lang.t(" gedrehter Tiefenschiefer"));
      if (budding >= 3 && clusters + buds <= budding / 6) score += add(reasons, 3.0, Lang.t("Geode abgeerntet"));
      // Frisch erzeugt ist nur etwa jede vierte Knospe ausgewachsen.
      if (clusters >= 5 && clusters >= (clusters + buds) * 0.6) score += add(reasons, Math.min(6.0, 2.0 + clusters * 0.25), clusters + Lang.t(" von ") + (clusters + buds) + Lang.t(" Amethyst-Clustern ausgewachsen, Chunk war lange geladen"));
      if (grown >= 2) score += add(reasons, Math.min(6.0, grown * 0.6), grown + Lang.t(" von ") + kelp + Lang.t(" Seetang nachgewachsen"));
      if (nests > 0) score += add(reasons, Math.min(3.0, nests), nests + Lang.t(" volle Bienenstöcke"));
      Left here = this.left.get(key(cx, cz));
      if (here != null) {
         if (here.items > 0) score += add(reasons, Math.min(5.5, 2.5 + here.items * 0.5), here.items + Lang.t(" Items auf dem Boden"));
         if (here.stuff > 0) score += add(reasons, Math.min(6.0, here.stuff * 2.0), here.stuff + Lang.t(" Boote, Loren, Rahmen oder Rüstungsständer"));
         if (here.named > 0) score += add(reasons, Math.min(6.0, here.named * 2.5), here.named + Lang.t(" gezähmte oder benannte Tiere"));
         if (here.animals >= 12) score += add(reasons, 4.0, here.animals + Lang.t(" Tiere auf einem Haufen"));
      }
      this.chunk = null;
      return new Activity(score, reasons);
   }

   private static double add(List<String> reasons, double points, String text) {
      reasons.add(text + String.format(java.util.Locale.ROOT, " (+%.1f)", points));
      return points;
   }

   // ---------------------------------------------------------------- Formen, die nur Spieler graben

   /** x und z duerfen einen Block ueber den Chunk hinausgehen. Ist der Nachbar nicht geladen, gilt er als offen. */
   private boolean open(int x, int y, int z) {
      if (y < 0 || y >= this.height) return true;
      if (x >= 0 && x < 16 && z >= 0 && z < 16) return this.open[y * 256 + z * 16 + x] == OPEN;
      int wx = this.baseX + x, wz = this.baseZ + z;
      if (this.world.method_2935().method_21730(wx >> 4, wz >> 4) == null) return true;
      return this.passable(this.world.method_8320(new class_2338(wx, this.bottom + y, wz)));
   }

   /** Ein Block breit, zwei oder drei hoch, ringsum fest. */
   private boolean corridor(int x, int y, int z, boolean alongX) {
      if (!this.open(x, y, z) || !this.open(x, y + 1, z) || this.open(x, y - 1, z)) return false;
      int tall = this.open(x, y + 2, z) ? 3 : 2;
      if (tall == 3 && this.open(x, y + 3, z)) return false;
      int sx = alongX ? 0 : 1, sz = alongX ? 1 : 0;
      for (int h = 0; h < tall; h++) if (this.open(x + sx, y + h, z + sz) || this.open(x - sx, y + h, z - sz)) return false;
      return true;
   }

   private int[] tunnels() {
      int runs = 0, blocks = 0;
      for (int y = 1; y + 3 < this.height; y++) for (int side = 0; side < 16; side++) for (int dir = 0; dir < 2; dir++) {
         int length = 0;
         for (int i = 0; i <= 16; i++) {
            if (i < 16 && this.corridor(dir == 0 ? i : side, y, dir == 0 ? side : i, dir == 0)) {
               length++;
               continue;
            }
            if (length >= 6) {
               runs++;
               blocks += length;
            }
            length = 0;
         }
      }
      return new int[]{runs, blocks};
   }

   /** Ein Block breit, jede Stufe einen Block tiefer, zwei bis vier hoch. */
   private boolean step(int x, int y, int z, boolean alongX) {
      if (!this.open(x, y, z) || !this.open(x, y + 1, z) || this.open(x, y - 1, z)) return false;
      int tall = 2;
      while (tall < 5 && this.open(x, y + tall, z)) tall++;
      if (tall >= 5) return false;
      int sx = alongX ? 0 : 1, sz = alongX ? 1 : 0;
      for (int h = 0; h < 2; h++) if (this.open(x + sx, y + h, z + sz) || this.open(x - sx, y + h, z - sz)) return false;
      return true;
   }

   private int stairs() {
      int found = 0;
      int[][] ways = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
      for (int[] way : ways) for (int y = this.height - 6; y > 4; y--) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
         boolean alongX = way[0] != 0;
         if (this.open[y * 256 + z * 16 + x] != OPEN || !this.step(x, y, z, alongX)) continue;
         // Nur am oberen Anfang zaehlen.
         int bx = x - way[0], bz = z - way[1];
         if (bx >= 0 && bx < 16 && bz >= 0 && bz < 16 && this.step(bx, y + 1, bz, alongX)) continue;
         int length = 1;
         while (length < 16) {
            int nx = x + way[0] * length, nz = z + way[1] * length;
            if (nx < 0 || nx > 15 || nz < 0 || nz > 15 || y - length < 1 || !this.step(nx, y - length, nz, alongX)) break;
            length++;
         }
         if (length >= 4) found++;
      }
      return found;
   }

   private int shafts() {
      int found = 0;
      for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
         int length = 0;
         for (int y = 1; y < this.height; y++) {
            boolean narrow = this.open[y * 256 + z * 16 + x] == OPEN && !this.open(x + 1, y, z) && !this.open(x - 1, y, z) && !this.open(x, y, z + 1) && !this.open(x, y, z - 1);
            if (narrow) {
               length++;
               continue;
            }
            if (length >= 8) found++;
            length = 0;
         }
      }
      return found;
   }
}
