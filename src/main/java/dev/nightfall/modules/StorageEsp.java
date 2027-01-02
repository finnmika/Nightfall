package dev.nightfall.modules;

import dev.nightfall.Nightfall;
import dev.nightfall.gui.MenuTheme;
import dev.nightfall.module.ModuleManager;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.ModeSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.util.Lang;
import dev.nightfall.util.Draw;
import dev.nightfall.util.EspShape;
import dev.nightfall.util.Projection;
import dev.nightfall.util.Storage;
import dev.nightfall.util.Theme;
import dev.nightfall.util.WorldFx;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.class_11582;
import net.minecraft.class_1767;
import net.minecraft.class_2248;
import net.minecraft.class_2281;
import net.minecraft.class_2338;
import net.minecraft.class_2350;
import net.minecraft.class_238;
import net.minecraft.class_2480;
import net.minecraft.class_2586;
import net.minecraft.class_2595;
import net.minecraft.class_2601;
import net.minecraft.class_2609;
import net.minecraft.class_2611;
import net.minecraft.class_2614;
import net.minecraft.class_2627;
import net.minecraft.class_265;
import net.minecraft.class_2680;
import net.minecraft.class_2745;
import net.minecraft.class_2531;
import net.minecraft.class_2818;
import net.minecraft.class_332;
import net.minecraft.class_3719;
import org.joml.Matrix3x2fStack;
import org.joml.Vector3f;

/**
 * Zeigt Kisten und andere Lager. Die Boxen werden direkt in der Welt gezeichnet, in der echten Form des Blocks.
 * Einmal gesehene Kisten bleiben gemerkt, auch wenn ihr Chunk gerade nicht geladen ist.
 */
public class StorageEsp extends EspBase {
   private enum Kind {
      CHEST("Kiste", "chest", 0xFFB53D),
      TRAPPED("Redstone-Kiste", "trapped_chest", 0xFF5A4D),
      COPPER("Kupferkiste", "copper_chest", 0xE8875A),
      BARREL("Fass", "barrel", 0xC98F55),
      SHULKER("Shulker", "shulker_box", 0xB07CFF),
      ENDER("Endertruhe", "ender_chest", 0x2FE0C2),
      HOPPER("Trichter", "hopper", 0x9AA7C0),
      FURNACE("Ofen", "furnace", 0xFF8A3D),
      DISPENSER("Werfer", "dispenser", 0x7FB2FF);

      private final String label;
      private final String item;
      private final int rgb;

      Kind(String label, String item, int rgb) {
         this.label = label;
         this.item = item;
         this.rgb = rgb;
      }
   }

   private record Entry(long pos, Kind kind, int rgb, class_238 box, boolean large) {
   }

   private record Shown(Entry entry, boolean loaded, double distance) {
   }

   /** Zusammenstehende Lager mit einem gemeinsamen Schild. */
   private static final class Group {
      private class_238 bounds;
      private final Map<Kind, Integer> counts = new EnumMap<>(Kind.class);
      private final List<class_238> boxes = new ArrayList<>();
      private boolean loaded;
      private long id;
   }

   /** Eine gezeichnete Form aus einem oder mehreren Lagern. */
   private record Shape(EspShape form, int rgb, boolean loaded, Group group) {
   }

   private static final int MAX_BOXES = 2500;
   private final BoolSetting chests = this.add(new BoolSetting("Chests", true));
   private final BoolSetting barrels = this.add(new BoolSetting("Barrels", true));
   private final BoolSetting shulkers = this.add(new BoolSetting("Shulker", true));
   private final BoolSetting ender = this.add(new BoolSetting("Ender Chest", false));
   private final BoolSetting hoppers = this.add(new BoolSetting("Hopper", false));
   private final BoolSetting furnaces = this.add(new BoolSetting("Furnace", false));
   private final BoolSetting dispensers = this.add(new BoolSetting("Werfer und Spender", false));
   private final ModeSetting look = this.add(new ModeSetting("3D-Aussehen", "Glas", "Glas", "Ecken", "Nur Linien"));
   private final BoolSetting together = this.add(new BoolSetting("Nebeneinander als eine Box", true));
   private final BoolSetting mixed = this.add(new BoolSetting("Auch verschiedene Arten verbinden", false));
   private final BoolSetting typeColors = this.add(new BoolSetting("Farbe nach Art", true));
   private final ModeSetting innerStyle = this.add(new ModeSetting("Innen-Leuchten", "Leuchten", "Aus", "Leuchten", "Voll"));
   private final NumberSetting innerOpacity = this.add(new NumberSetting("Innen-Deckkraft", 0.22, 0.0, 1.0, 0.05));
   private final ModeSetting signs = this.add(new ModeSetting("Info-Schild", "Nur beim Anschauen", "Nur beim Anschauen", "Immer", "Aus"));
   private final BoolSetting wholeView = this.add(new BoolSetting("Ganze Sichtweite", true));
   private final BoolSetting remember = this.add(new BoolSetting("Gesehene Kisten merken", true));
   private final Map<Long, Map<Long, Entry>> chunks = new HashMap<>();
   private final Set<Long> loaded = new HashSet<>();
   private List<Shown> visible = List.of();
   private List<Group> groups = List.of();
   private List<Shape> shapes = List.of();
   private List<Shape> merged = List.of();
   private long shapeKey;
   private final double[] point = new double[2];
   private final List<float[]> taken = new ArrayList<>();
   /** Wie weit ein Schild nach oben gerueckt ist. Wird behalten, damit es nicht hin und her springt. */
   private final Map<Long, Integer> levels = new HashMap<>();
   private String world = "";
   private boolean dirty;
   private int ticks;

   public StorageEsp() {
      super("Storage ESP", "Zeigt Kisten, Fässer, Shulker und mehr in ihrer echten Form, auch gemerkte aus nicht geladenen Chunks.", 96, 512, 16096779);
      WorldFx.register("Storage ESP", this::renderWorld);
   }

   // ------------------------------------------------------------------ Suchen und merken

   @Override
   public void onTick() {
      if (mc.field_1687 == null || mc.field_1724 == null) return;
      String now = worldName();
      if (!now.equals(this.world)) {
         this.save();
         this.chunks.clear();
         this.world = now;
         this.load();
         this.ticks = 0;
      }
      BaseFinder finder = ModuleManager.get(BaseFinder.class);
      if (finder != null) finder.watchFakes();
      if (this.ticks++ % 5 == 0) {
         this.scan();
         this.collect();
      }
      if (this.ticks % 1200 == 0) this.save();
   }

   private static String worldName() {
      String name = Storage.server();
      if (mc.method_1496() && mc.method_1576() != null) name = "welt_" + mc.method_1576().method_27728().method_150();
      return (name + "_" + Storage.dim()).replaceAll("[^A-Za-z0-9._-]", "_");
   }

   private double reach() {
      double reach = this.range.get();
      return this.wholeView.get() ? Math.max(reach, mc.field_1690.method_38521() * 16.0 + 16.0) : reach;
   }

   private static long chunkKey(int x, int z) {
      return (long)x << 32 | z & 0xFFFFFFFFL;
   }

   private void scan() {
      this.loaded.clear();
      int cx = mc.field_1724.method_24515().method_10263() >> 4, cz = mc.field_1724.method_24515().method_10260() >> 4;
      int around = Math.min(34, (int)(this.reach() / 16.0) + 1);
      for (int x = cx - around; x <= cx + around; x++) {
         for (int z = cz - around; z <= cz + around; z++) {
            class_2818 chunk = mc.field_1687.method_2935().method_21730(x, z);
            if (chunk == null) continue;
            long key = chunkKey(x, z);
            this.loaded.add(key);
            Map<Long, Entry> found = new HashMap<>();
            for (class_2586 block : chunk.method_12214().values()) {
               Entry entry = this.read(block);
               if (entry != null) found.put(entry.pos(), entry);
            }
            Map<Long, Entry> before = found.isEmpty() ? this.chunks.remove(key) : this.chunks.put(key, found);
            if (before == null ? !found.isEmpty() : !before.keySet().equals(found.keySet())) this.dirty = true;
         }
      }
      // Ohne Merken verschwindet alles, was nicht geladen ist.
      if (!this.remember.get() && this.chunks.keySet().retainAll(this.loaded)) this.dirty = true;
   }

   private Entry read(class_2586 block) {
      class_2680 state = block.method_11010();
      class_2248 type = state.method_26204();
      Kind kind;
      if (block instanceof class_2595) kind = type instanceof class_11582 ? Kind.COPPER : type instanceof class_2531 ? Kind.TRAPPED : Kind.CHEST;
      else if (block instanceof class_3719) kind = Kind.BARREL;
      else if (block instanceof class_2627) kind = Kind.SHULKER;
      else if (block instanceof class_2611) kind = Kind.ENDER;
      else if (block instanceof class_2614) kind = Kind.HOPPER;
      else if (block instanceof class_2609) kind = Kind.FURNACE;
      else if (block instanceof class_2601) kind = Kind.DISPENSER;
      else return null;

      class_2338 pos = block.method_11016();
      int rgb = kind.rgb;
      // Shulker in ihrer eigenen Farbe, sehr dunkle etwas aufgehellt, sonst sieht man sie nicht.
      if (type instanceof class_2480 shulker) {
         class_1767 dye = shulker.method_10528();
         if (dye != null) rgb = brighten(dye.method_7787() & 0xFFFFFF);
      }
      class_238 box = shape(state, pos, kind);
      boolean large = false;
      if (kind == Kind.CHEST || kind == Kind.TRAPPED || kind == Kind.COPPER) {
         if (state.method_28498(class_2281.field_10770) && state.method_11654(class_2281.field_10770) != class_2745.field_12569) {
            class_2350 side = class_2281.method_9758(state);
            class_2338 other = pos.method_10093(side);
            class_2680 half = mc.field_1687.method_8320(other);
            if (half.method_26204() == type) {
               // Doppelkiste: nur einmal, als eine lange Box.
               if (other.method_10063() < pos.method_10063()) return null;
               box = box.method_991(shape(half, other, kind));
               large = true;
            }
         }
      }
      return new Entry(pos.method_10063(), kind, rgb, box, large);
   }

   private static class_238 shape(class_2680 state, class_2338 pos, Kind kind) {
      if (kind == Kind.SHULKER) return new class_238(pos);
      class_265 shape = state.method_26218(mc.field_1687, pos);
      return shape.method_1110() ? new class_238(pos) : shape.method_1107().method_996(pos);
   }

   private static int brighten(int rgb) {
      int max = Math.max(rgb >> 16 & 255, Math.max(rgb >> 8 & 255, rgb & 255));
      return max >= 150 ? rgb : Theme.lerp(rgb, 0xFFFFFF, (150 - max) / 300.0F + 0.15F) & 0xFFFFFF;
   }

   private boolean wanted(Kind kind) {
      return switch (kind) {
         case CHEST, TRAPPED, COPPER -> this.chests.get();
         case BARREL -> this.barrels.get();
         case SHULKER -> this.shulkers.get();
         case ENDER -> this.ender.get();
         case HOPPER -> this.hoppers.get();
         case FURNACE -> this.furnaces.get();
         case DISPENSER -> this.dispensers.get();
      };
   }

   private void collect() {
      BaseFinder finder = ModuleManager.get(BaseFinder.class);
      double px = mc.field_1724.method_23317(), py = mc.field_1724.method_23318(), pz = mc.field_1724.method_23321(), reach = this.reach();
      List<Shown> found = new ArrayList<>();
      for (Map.Entry<Long, Map<Long, Entry>> chunk : this.chunks.entrySet()) {
         int x = (int)(chunk.getKey() >> 32), z = (int)(long)chunk.getKey();
         if (Math.abs(x * 16 + 8 - px) > reach + 16 || Math.abs(z * 16 + 8 - pz) > reach + 16) continue;
         // Koeder-Chunks, die der BaseFinder aussortiert hat, bleiben auch hier weg.
         if (finder != null && (finder.isSuppressedChunk(x, z) || finder.isFakeChunk(x, z))) continue;
         boolean here = this.loaded.contains(chunk.getKey());
         for (Entry entry : chunk.getValue().values()) {
            if (!this.wanted(entry.kind())) continue;
            double dx = middle(entry.box().field_1323, entry.box().field_1320) - px, dy = entry.box().field_1322 - py, dz = middle(entry.box().field_1321, entry.box().field_1324) - pz;
            double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (distance <= reach) found.add(new Shown(entry, here, distance));
         }
      }
      found.sort(Comparator.comparingDouble(Shown::distance));
      if (found.size() > MAX_BOXES) found = new ArrayList<>(found.subList(0, MAX_BOXES));
      this.groups = this.signs.is("Aus") ? List.of() : group(found);
      // Von hinten nach vorne, damit nahe Boxen ueber fernen liegen.
      java.util.Collections.reverse(found);
      this.visible = found;
      this.shapes = this.merge(found);
   }

   private static double middle(double a, double b) {
      return (a + b) * 0.5;
   }

   /** Was hoechstens zwei Bloecke auseinander steht, gehoert zusammen. */
   private static List<Group> group(List<Shown> found) {
      Map<Long, Shown> open = new HashMap<>();
      for (Shown shown : found) open.put(shown.entry().pos(), shown);
      List<Group> groups = new ArrayList<>();
      for (Shown first : found) {
         if (open.remove(first.entry().pos()) == null) continue;
         Group group = new Group();
         group.id = Long.MAX_VALUE;
         ArrayDeque<Shown> queue = new ArrayDeque<>(List.of(first));
         while (!queue.isEmpty()) {
            Shown shown = queue.poll();
            Entry entry = shown.entry();
            group.bounds = group.bounds == null ? entry.box() : group.bounds.method_991(entry.box());
            group.counts.merge(entry.kind(), entry.large() ? 2 : 1, Integer::sum);
            group.boxes.add(entry.box());
            group.id = Math.min(group.id, entry.pos());
            group.loaded |= shown.loaded();
            class_2338 pos = class_2338.method_10092(entry.pos());
            for (int x = -3; x <= 3; x++)
               for (int y = -2; y <= 2; y++)
                  for (int z = -3; z <= 3; z++) {
                     Shown next = open.remove(pos.method_10069(x, y, z).method_10063());
                     if (next != null) queue.add(next);
                  }
         }
         groups.add(group);
      }
      return groups;
   }

   // ------------------------------------------------------------------ Datei

   private static Path file(String world) {
      return Storage.dir().resolve("kisten").resolve(world + ".txt");
   }

   private void save() {
      if (!this.dirty || this.world.isEmpty()) return;
      this.dirty = false;
      StringBuilder text = new StringBuilder();
      int lines = 0;
      for (Map<Long, Entry> chunk : this.chunks.values()) {
         for (Entry e : chunk.values()) {
            if (++lines > 50_000) break;
            class_238 b = e.box();
            text.append(e.pos()).append(' ').append(e.kind().name()).append(' ').append(e.rgb()).append(' ').append(e.large() ? 1 : 0);
            for (double v : new double[]{b.field_1323, b.field_1322, b.field_1321, b.field_1320, b.field_1325, b.field_1324}) text.append(' ').append(v);
            text.append('\n');
         }
      }
      Path target = file(this.world);
      Thread writer = new Thread(() -> {
         try {
            Files.createDirectories(target.getParent());
            Path part = target.resolveSibling(target.getFileName() + ".neu");
            Files.writeString(part, text);
            Files.move(part, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
         } catch (IOException error) {
            Nightfall.LOGGER.warn("Kisten nicht gespeichert: {}", target, error);
         }
      }, "Nightfall-Kisten");
      writer.start();
   }

   private void load() {
      if (!this.remember.get()) return;
      Path source = file(this.world);
      if (!Files.exists(source)) return;
      try {
         for (String line : Files.readAllLines(source)) {
            String[] p = line.split(" ");
            if (p.length != 10) continue;
            try {
               long pos = Long.parseLong(p[0]);
               class_238 box = new class_238(Double.parseDouble(p[4]), Double.parseDouble(p[5]), Double.parseDouble(p[6]),
                  Double.parseDouble(p[7]), Double.parseDouble(p[8]), Double.parseDouble(p[9]));
               class_2338 at = class_2338.method_10092(pos);
               this.chunks.computeIfAbsent(chunkKey(at.method_10263() >> 4, at.method_10260() >> 4), key -> new HashMap<>())
                  .put(pos, new Entry(pos, Kind.valueOf(p[1]), Integer.parseInt(p[2]), box, p[3].equals("1")));
            } catch (IllegalArgumentException ignored) {
               // Kaputte Zeile auslassen.
            }
         }
      } catch (IOException error) {
         Nightfall.LOGGER.warn("Kisten nicht geladen: {}", source, error);
      }
   }

   @Override
   protected void onDisable() {
      this.save();
      this.visible = List.of();
      this.shapes = List.of();
      this.shapeKey = 0L;
      this.groups = List.of();
      this.ticks = 0;
   }

   @Override
   public void onWorldLeave() {
      this.save();
      this.chunks.clear();
      this.loaded.clear();
      this.visible = List.of();
      this.shapes = List.of();
      this.shapeKey = 0L;
      this.groups = List.of();
      this.world = "";
      this.ticks = 0;
   }

   /** Fuer den Spieltest: gezeigte Boxen, davon aus nicht geladenen Chunks. */
   public int[] counts() {
      return new int[]{this.visible.size(), (int)this.visible.stream().filter(shown -> !shown.loaded()).count()};
   }

   // ------------------------------------------------------------------ Zeichnen in der Welt

   private int colorOf(Entry entry) {
      return this.typeColors.get() ? entry.rgb() : this.color.rgb() & 0xFFFFFF;
   }

   private double alphaOf(boolean loaded, double distance) {
      double alpha = this.opacity.get() * (loaded ? 1.0 : 0.5);
      if (this.distanceFade.get()) {
         double start = this.fadeStart.get();
         alpha *= Math.max(0.0, Math.min(1.0, 1.0 - (distance / this.reach() - start) / Math.max(0.01, 1.0 - start)));
      }
      return alpha;
   }

   private void renderWorld(WorldRenderContext context) {
      if (!this.isEnabled() || !this.style.is("3D") || this.shapes.isEmpty()) return;
      WorldFx fx = WorldFx.begin(context, true);
      if (fx == null) return;
      Vector3f forward = new Vector3f(fx.up).cross(fx.right);
      double fill = this.innerStyle.is("Aus") || this.look.is("Nur Linien") ? 0.0 : this.innerOpacity.get() * (this.innerStyle.is("Voll") ? 1.6 : 1.0);
      if (this.look.is("Ecken")) fill *= 0.6;
      EspShape.Look looks = new EspShape.Look(this.look.is("Ecken"), this.innerStyle.is("Leuchten"), Math.min(1.0, fill), this.thickness.get() * 0.34);
      for (Shape shape : this.shapes) {
         class_238 b = shape.form().bounds;
         double dx = middle(b.field_1323, b.field_1320) - fx.camX, dy = middle(b.field_1322, b.field_1325) - fx.camY, dz = middle(b.field_1321, b.field_1324) - fx.camZ;
         double size = Math.max(b.field_1320 - b.field_1323, Math.max(b.field_1325 - b.field_1322, b.field_1324 - b.field_1321));
         // Hinter der Kamera gibt es nichts zu zeichnen.
         if (dx * forward.x + dy * forward.y + dz * forward.z < -1.0 - size) continue;
         double distance = shape.form().distance(fx), alpha = this.alphaOf(shape.loaded(), distance);
         if (alpha > 0.01) shape.form().draw(fx, shape.rgb(), alpha, looks, distance);
      }
   }

   /** Fasst Lager zusammen, die Flaeche an Flaeche stehen. */
   private List<Shape> merge(List<Shown> found) {
      long key = found.size() * 31L + (this.together.get() ? 7 : 0) + (this.mixed.get() ? 13 : 0) + (this.typeColors.get() ? 0 : this.color.rgb());
      for (Shown shown : found) key += (shown.entry().pos() * 0x9E3779B97F4A7C15L ^ shown.entry().box().hashCode() * 31L ^ shown.entry().rgb()) * (shown.loaded() ? 3 : 5);
      if (key != this.shapeKey) {
         this.shapeKey = key;
         this.merged = new ArrayList<>();
         Map<Long, Shown> cells = new HashMap<>();
         if (this.together.get()) for (Shown shown : found) for (long cell : cellsOf(shown.entry())) cells.put(cell, shown);
         Set<Shown> done = new HashSet<>();
         for (Shown first : found) {
            if (!done.add(first)) continue;
            List<class_238> boxes = new ArrayList<>();
            Group group = new Group();
            group.id = Long.MAX_VALUE;
            group.loaded = first.loaded();
            Map<Integer, Integer> colors = new HashMap<>();
            ArrayDeque<Shown> queue = new ArrayDeque<>(List.of(first));
            while (!queue.isEmpty()) {
               Shown shown = queue.poll();
               boxes.add(shown.entry().box());
               group.boxes.add(shown.entry().box());
               group.counts.merge(shown.entry().kind(), shown.entry().large() ? 2 : 1, Integer::sum);
               group.id = Math.min(group.id, shown.entry().pos());
               colors.merge(this.colorOf(shown.entry()), 1, Integer::sum);
               if (!this.together.get() || boxes.size() > 400) continue;
               for (long cell : cellsOf(shown.entry())) for (class_2350 side : class_2350.values()) {
                  Shown next = cells.get(class_2338.method_10092(cell).method_10093(side).method_10063());
                  if (next == null || next.loaded() != first.loaded() || !this.mixed.get() && (next.entry().kind() != first.entry().kind() || next.entry().rgb() != first.entry().rgb())) continue;
                  if (done.add(next)) queue.add(next);
               }
            }
            int rgb = colors.entrySet().stream().max(Map.Entry.comparingByValue()).get().getKey();
            EspShape form = EspShape.union(boxes);
            group.bounds = form.bounds;
            this.merged.add(new Shape(form, rgb, first.loaded(), group));
         }
      }
      // Von hinten nach vorne, damit nahe Boxen ueber fernen liegen.
      double x = mc.field_1724.method_23317(), y = mc.field_1724.method_23318(), z = mc.field_1724.method_23321();
      List<Shape> sorted = new ArrayList<>(this.merged);
      sorted.sort(Comparator.comparingDouble((Shape shape) -> shape.form().bounds.method_1005().method_1028(x, y, z)).reversed());
      return sorted;
   }

   private static List<Long> cellsOf(Entry entry) {
      if (!entry.large()) return List.of(entry.pos());
      class_238 b = entry.box();
      List<Long> cells = new ArrayList<>();
      for (int x = (int)Math.floor(b.field_1323 + 0.01); x <= (int)Math.floor(b.field_1320 - 0.01); x++)
         for (int z = (int)Math.floor(b.field_1321 + 0.01); z <= (int)Math.floor(b.field_1324 - 0.01); z++)
            cells.add(new class_2338(x, (int)Math.floor(b.field_1322 + 0.01), z).method_10063());
      return cells;
   }

   /** Fuer den Spieltest: verbundene Formen und ihre Kanten. */
   public String shapeInfo() {
      StringBuilder text = new StringBuilder();
      for (Shape shape : this.shapes) text.append(shape.form().faceCount()).append('/').append(shape.form().edgeCount()).append(' ');
      return this.shapes.size() + " Formen (Flaechen/Kanten: " + text.toString().trim() + ")";
   }

   // ------------------------------------------------------------------ Schilder und Tracer

   @Override
   public void renderHud(class_332 ctx) {
      if (mc.field_1687 == null || mc.field_1724 == null || !Projection.valid()) return;
      boolean flat = this.style.is("2D");
      if (flat || this.tracers.get()) {
         int limit = this.maxObjects.getInt();
         for (int i = Math.max(0, this.visible.size() - limit); i < this.visible.size(); i++) {
            Shown shown = this.visible.get(i);
            class_238 box = shown.entry().box();
            int rgb = this.colorOf(shown.entry());
            if (flat) this.drawTarget(ctx, box, null, rgb);
            else this.tracerTo(ctx, box, 0.0, 0.0, 0.0, WorldFx.argb(rgb, this.alphaOf(shown.loaded(), shown.distance())), 1.0);
         }
      }
      if (this.signs.is("Aus")) return;
      // Nur ein Schild: das der Box, auf die das Crosshair am genauesten zeigt. Geht auch weit weg und durch Waende.
      Group aimed = null;
      double best = Double.MAX_VALUE;
      boolean single = !this.signs.is("Immer");
      List<Group> candidates = single ? new ArrayList<>() : this.groups;
      // Beim Anschauen zaehlt genau die eine verbundene Box, nicht alles, was in der Naehe steht.
      if (single) for (Shape shape : this.shapes) candidates.add(shape.group());
      for (Group group : candidates) {
         if (EspShape.lookedAt(group.bounds) < 0.0) continue;
         for (class_238 box : group.boxes) {
            double off = EspShape.lookedAt(box);
            if (off < 0.0 || off >= best) continue;
            best = off;
            aimed = group;
         }
      }
      if (aimed != null && !this.signs.is("Immer")) {
         this.taken.clear();
         this.drawSign(ctx, aimed, true);
         return;
      }
      // Nahe zuerst: sie behalten ihren Platz, fernere ruecken darueber.
      this.taken.clear();
      if (this.levels.size() > 2000) this.levels.clear();
      for (int i = 0; i < Math.min(24, this.groups.size()); i++) {
         Group group = this.groups.get(i);
         boolean looking = group == aimed;
         if (looking || this.signs.is("Immer")) this.drawSign(ctx, group, looking);
      }
   }

   private void drawSign(class_332 ctx, Group group, boolean looking) {
      class_238 b = group.bounds;
      double x = middle(b.field_1323, b.field_1320), z = middle(b.field_1321, b.field_1324);
      if (!Projection.project(x, b.field_1325 + 0.3, z, this.point)) return;
      if (this.point[0] < -80 || this.point[0] > Projection.width() + 80 || this.point[1] < -20 || this.point[1] > Projection.height() + 40) return;
      double distance = Math.sqrt(Math.pow(x - Projection.eyeX(), 2) + Math.pow(middle(b.field_1322, b.field_1325) - Projection.eyeY(), 2) + Math.pow(z - Projection.eyeZ(), 2));
      String far = this.distance.get() ? Math.round(distance) + " m" : "";
      float scale = looking ? 1.0F : (float)Math.max(0.6, Math.min(0.95, 1.05 - distance / 150.0));
      int width = 6;
      for (Map.Entry<Kind, Integer> count : group.counts.entrySet()) width += 14 + mc.field_1772.method_1727(text(count, looking)) + 6;
      if (!this.names.get()) width = 6;
      if (!far.isEmpty()) width += mc.field_1772.method_1727(far) + 4;
      if (width <= 6) return;
      // Platz suchen, auf dem noch kein anderes Schild steht.
      float half = width * scale / 2.0F + 2.0F, tall = 18.0F * scale;
      int before = this.levels.getOrDefault(group.id, 0), level = before;
      for (int lower = 0; lower < before; lower++) {
         if (this.fits(half + 6.0F, tall + 2.0F, lower)) {
            level = lower;
            break;
         }
      }
      while (level < 6 && !this.fits(half, tall, level)) level++;
      if (level == 6) return;
      this.levels.put(group.id, level);
      double signY = this.point[1] - level * tall;
      this.taken.add(new float[]{(float)this.point[0] - half, (float)signY - tall, (float)this.point[0] + half, (float)signY});
      int accent = this.typeColors.get() ? group.counts.entrySet().stream().max(Map.Entry.comparingByValue()).get().getKey().rgb : this.color.rgb() & 0xFFFFFF;
      int solid = group.loaded ? 0xD0 : 0x80;
      Matrix3x2fStack m = ctx.method_51448();
      double pixel = Math.max(1, mc.method_22683().method_4495());
      m.pushMatrix();
      try {
         m.translate((float)(Math.round(this.point[0] * pixel) / pixel), (float)(Math.round(signY * pixel) / pixel));
         m.scale(scale, scale);
         float left = -width / 2.0F;
         // Abgerundetes Schild mit farbigem Streifen.
         Draw.rect(ctx, left + 1, -17, left + width - 1, 0, solid << 24 | 0x12121A);
         Draw.rect(ctx, left, -16, left + 1, -1, solid << 24 | 0x12121A);
         Draw.rect(ctx, left + width - 1, -16, left + width, -1, solid << 24 | 0x12121A);
         Draw.rect(ctx, left + 2, -1.5, left + width - 2, 0, (group.loaded ? 0xFF : 0x90) << 24 | accent);
         m.translate(left + 4, -15.0F);
         int at = 0;
         if (this.names.get()) {
            for (Map.Entry<Kind, Integer> count : group.counts.entrySet()) {
               MenuTheme.drawItem(ctx, count.getKey().item, at, 0, 12);
               String label = text(count, looking);
               ctx.method_51433(mc.field_1772, label, at + 14, 3, group.loaded ? 0xFFFFFFFF : 0xFFB8B8C4, true);
               at += 14 + mc.field_1772.method_1727(label) + 6;
            }
         }
         if (!far.isEmpty()) ctx.method_51433(mc.field_1772, far, at, 3, 0xFFA9A9B8, true);
      } finally {
         m.popMatrix();
      }
   }

   private boolean fits(float half, float tall, int level) {
      double x = this.point[0], bottom = this.point[1] - level * tall;
      for (float[] other : this.taken) {
         if (x + half > other[0] && x - half < other[2] && bottom > other[1] && bottom - tall < other[3]) return false;
      }
      return true;
   }

   private static String text(Map.Entry<Kind, Integer> count, boolean looking) {
      return looking ? Lang.t(count.getKey().label) + " x" + count.getValue() : String.valueOf(count.getValue());
   }
}
