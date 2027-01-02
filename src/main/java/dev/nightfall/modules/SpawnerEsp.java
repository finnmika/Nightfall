package dev.nightfall.modules;

import dev.nightfall.module.ModuleManager;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.ModeSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.util.EspShape;
import dev.nightfall.util.InfoSign;
import dev.nightfall.util.Lang;
import dev.nightfall.util.Projection;
import dev.nightfall.util.WorldFx;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.class_1297;
import net.minecraft.class_2248;
import net.minecraft.class_2338;
import net.minecraft.class_2350;
import net.minecraft.class_2378;
import net.minecraft.class_238;
import net.minecraft.class_2586;
import net.minecraft.class_2636;
import net.minecraft.class_2818;
import net.minecraft.class_332;
import net.minecraft.class_7923;

/**
 * Zeigt Spawner als Glasbox, die fest am Block sitzt, mit einem leuchtenden Kern. Stehen mehrere nebeneinander, werden sie
 * eine Box. Das Schild verraet, welches Monster herauskommt.
 */
public class SpawnerEsp extends EspBase {
   /** Ein Monster und sein Spawn-Ei als Bild dafuer. */
   private record Mob(String name, String egg) {
   }

   private record Nest(EspShape form, List<class_238> boxes, List<EspShape> cores, Map<Mob, Integer> mobs) {
      private int size() {
         return this.boxes.size();
      }
   }

   private final ModeSetting look = this.add(new ModeSetting("3D-Aussehen", "Glas", "Glas", "Ecken", "Nur Linien"));
   private final NumberSetting innerOpacity = this.add(new NumberSetting("Innen-Deckkraft", 0.24, 0.0, 1.0, 0.05));
   private final BoolSetting core = this.add(new BoolSetting("Kern in der Mitte", true));
   private final ModeSetting signs = this.add(new ModeSetting("Info-Schild", "Nur beim Anschauen", "Nur beim Anschauen", "Immer", "Aus"));
   private final BoolSetting hideStructureSpawners = this.add(new BoolSetting("Struktur-Spawner ausblenden", false));
   private final BoolSetting hideDungeonSpawners = this.add(new BoolSetting("Dungeon-Spawner ausblenden", false));
   private final BoolSetting ignoreChunkCorners = this.add(new BoolSetting("Spawner in Chunk-Ecken ignorieren", true));
   private final NumberSetting cornerMargin = this.add(new NumberSetting("Ecken-Abstand", 2.0, 1.0, 4.0, 1.0));
   private final Map<class_2338, Boolean> filterCache = new HashMap<>();
   private int filterCacheTimer;
   private List<Nest> nests = List.of();
   private int wait;

   public SpawnerEsp() {
      super("Spawner ESP", "Markiert Spawner und kann typische Struktur- bzw. Dungeon-Spawner ausblenden.", 128, 512, 15485081);
      WorldFx.register("Spawner ESP", this::renderWorld);
   }

   private boolean accept(class_2586 be) {
      if (!(be instanceof class_2636)) return false;
      if (this.ignoreChunkCorners.get() && isChunkCorner(be.method_11016())) return false;
      if (!this.hideStructureSpawners.get() && !this.hideDungeonSpawners.get()) return true;

      class_2338 pos = be.method_11016().method_10062();
      Boolean cached = this.filterCache.get(pos);
      if (cached != null) return cached;

      boolean hide = this.hideDungeonSpawners.get() && isDungeonRoom(pos)
         || this.hideStructureSpawners.get() && isStructureRoom(pos);
      this.filterCache.put(pos, !hide);
      return !hide;
   }

   private boolean isChunkCorner(class_2338 pos) {
      int margin = this.cornerMargin.getInt();
      int x = pos.method_10263() & 15;
      int z = pos.method_10260() & 15;
      boolean nearWest = x < margin;
      boolean nearEast = x >= 16 - margin;
      boolean nearNorth = z < margin;
      boolean nearSouth = z >= 16 - margin;
      return nearWest && nearNorth || nearWest && nearSouth || nearEast && nearNorth || nearEast && nearSouth;
   }

   private boolean isDungeonRoom(class_2338 center) {
      int cobble = 0;
      int mossy = 0;
      boolean chest = false;
      for (int x = -6; x <= 6; x++) {
         for (int y = -4; y <= 4; y++) {
            for (int z = -6; z <= 6; z++) {
               class_2338 p = center.method_10069(x, y, z);
               String id = blockId(p);
               if (id.equals("minecraft:cobblestone")) cobble++;
               else if (id.equals("minecraft:mossy_cobblestone")) mossy++;
               else if (id.equals("minecraft:chest") || id.equals("minecraft:trapped_chest")) chest = true;
            }
         }
      }
      return chest && cobble + mossy >= 18 && mossy >= 3;
   }

   private boolean isStructureRoom(class_2338 center) {
      int stronghold = 0;
      int fortress = 0;
      int mineshaft = 0;
      int bastion = 0;
      for (int x = -8; x <= 8; x++) {
         for (int y = -5; y <= 5; y++) {
            for (int z = -8; z <= 8; z++) {
               String id = blockId(center.method_10069(x, y, z));
               if (id.equals("minecraft:stone_bricks") || id.equals("minecraft:cracked_stone_bricks")
                  || id.equals("minecraft:mossy_stone_bricks") || id.equals("minecraft:infested_stone_bricks")) stronghold++;
               if (id.equals("minecraft:nether_bricks") || id.equals("minecraft:red_nether_bricks")
                  || id.equals("minecraft:nether_brick_fence")) fortress++;
               if (id.equals("minecraft:rail") || id.equals("minecraft:powered_rail")
                  || id.equals("minecraft:detector_rail") || id.equals("minecraft:activator_rail")
                  || id.equals("minecraft:cobweb")) mineshaft++;
               if (id.equals("minecraft:polished_blackstone_bricks") || id.equals("minecraft:blackstone")
                  || id.equals("minecraft:gilded_blackstone")) bastion++;
            }
         }
      }
      return stronghold >= 20 || fortress >= 12 || mineshaft >= 3 || bastion >= 20;
   }

   private String blockId(class_2338 pos) {
      class_2248 block = mc.field_1687.method_8320(pos).method_26204();
      return ((class_2378<class_2248>) class_7923.field_41175).method_10221(block).toString();
   }

   private static Mob mob(class_2636 spawner) {
      class_1297 shown = spawner.method_11390().method_8283(mc.field_1687, spawner.method_11016());
      // Leere Spawner, zum Beispiel selbst hingestellte, haben noch kein Monster.
      if (shown == null) return new Mob(Lang.t("Leerer Spawner"), "spawner");
      var type = shown.method_5864();
      String egg = class_7923.field_41177.method_10221(type).method_12832() + "_spawn_egg";
      boolean known = class_7923.field_41178.method_10250(net.minecraft.class_2960.method_12829("minecraft:" + egg));
      return new Mob(type.method_5897().getString(), known ? egg : "spawner");
   }

   private void scan() {
      BaseFinder finder = ModuleManager.get(BaseFinder.class);
      double px = mc.field_1724.method_23317(), py = mc.field_1724.method_23318(), pz = mc.field_1724.method_23321(), reach = this.range.get();
      int cx = (int)Math.floor(px) >> 4, cz = (int)Math.floor(pz) >> 4, wide = ((int)reach >> 4) + 1;
      Map<class_2338, class_2636> found = new LinkedHashMap<>();
      for (int dz = -wide; dz <= wide; dz++) for (int dx = -wide; dx <= wide; dx++) {
         class_2818 chunk = mc.field_1687.method_2935().method_21730(cx + dx, cz + dz);
         if (chunk == null || finder != null && finder.isFakeChunk(cx + dx, cz + dz)) continue;
         for (class_2586 be : chunk.method_12214().values())
            if (this.accept(be) && be.method_11016().method_40081(px, py, pz) <= reach * reach) found.put(be.method_11016().method_10062(), (class_2636)be);
      }
      List<Nest> all = new ArrayList<>();
      while (!found.isEmpty()) {
         // Was Flaeche an Flaeche steht, wird eine Box.
         ArrayDeque<class_2338> queue = new ArrayDeque<>(List.of(found.keySet().iterator().next()));
         List<class_238> boxes = new ArrayList<>();
         List<EspShape> cores = new ArrayList<>();
         Map<Mob, Integer> mobs = new LinkedHashMap<>();
         while (!queue.isEmpty()) {
            class_2338 pos = queue.poll();
            class_2636 spawner = found.remove(pos);
            if (spawner == null) continue;
            boxes.add(new class_238(pos).method_1014(0.004));
            cores.add(EspShape.box(new class_238(pos).method_1014(-0.34)));
            mobs.merge(mob(spawner), 1, Integer::sum);
            for (class_2350 side : class_2350.values()) if (found.containsKey(pos.method_10093(side))) queue.add(pos.method_10093(side));
         }
         all.add(new Nest(EspShape.union(boxes), boxes, cores, mobs));
      }
      // Von hinten nach vorne, damit nahe Boxen ueber fernen liegen.
      all.sort(Comparator.comparingDouble((Nest nest) -> nest.form().bounds.method_1005().method_1028(px, py, pz)).reversed());
      int most = this.maxObjects.getInt();
      this.nests = all.size() > most ? new ArrayList<>(all.subList(all.size() - most, all.size())) : all;
   }

   @Override
   public void onTick() {
      if (this.filterCacheTimer-- <= 0) {
         this.filterCacheTimer = 20;
         this.filterCache.clear();
      }
      if (mc.field_1687 == null || mc.field_1724 == null || this.wait-- > 0) return;
      this.wait = 10;
      this.scan();
   }

   private double alphaOf(double distance) {
      double alpha = this.opacity.get();
      if (!this.distanceFade.get()) return alpha;
      double start = this.fadeStart.get();
      return alpha * Math.max(0.0, Math.min(1.0, 1.0 - (distance / this.range.get() - start) / Math.max(0.01, 1.0 - start)));
   }

   private void renderWorld(WorldRenderContext context) {
      if (!this.isEnabled() || !this.style.is("3D") || this.nests.isEmpty()) return;
      WorldFx fx = WorldFx.begin(context, true);
      if (fx == null) return;
      int rgb = this.color.rgb() & 0xFFFFFF;
      boolean corners = this.look.is("Ecken");
      double fill = this.look.is("Nur Linien") ? 0.0 : this.innerOpacity.get() * (corners ? 0.6 : 1.0), width = this.thickness.get() * 0.38;
      EspShape.Look outside = new EspShape.Look(corners, true, fill, width);
      // Der Kern atmet langsam. Daran erkennt man einen Spawner auf den ersten Blick.
      double breath = 0.72 + 0.28 * Math.sin(System.nanoTime() / 4.2E8);
      EspShape.Look inside = new EspShape.Look(false, true, Math.min(1.0, 0.45 + this.innerOpacity.get()), width * 0.55);
      for (Nest nest : this.nests) {
         double distance = nest.form().distance(fx), alpha = this.alphaOf(distance);
         if (alpha <= 0.01) continue;
         if (this.core.get() && distance < 64.0) for (EspShape shape : nest.cores()) shape.draw(fx, rgb, alpha * breath, inside, distance);
         nest.form().draw(fx, rgb, alpha, outside, distance);
      }
   }

   @Override
   public void renderHud(class_332 ctx) {
      if (mc.field_1687 == null || mc.field_1724 == null || !Projection.valid()) return;
      boolean flat = this.style.is("2D");
      if (flat || this.tracers.get()) for (Nest nest : this.nests) {
         if (flat) for (class_238 box : nest.boxes()) this.drawTarget(ctx, box, null, this.color.rgb());
         else this.tracerTo(ctx, nest.form().bounds, 0.0, 0.0, 0.0, WorldFx.argb(this.color.rgb() & 0xFFFFFF, this.opacity.get()), 1.0);
      }
      if (this.signs.is("Aus")) return;
      if (this.signs.is("Immer")) {
         for (Nest nest : this.nests) this.drawSign(ctx, nest);
         return;
      }
      Nest aimed = null;
      double best = Double.MAX_VALUE;
      for (Nest nest : this.nests) for (class_238 box : nest.boxes()) {
         double off = EspShape.lookedAt(box);
         if (off < 0.0 || off >= best) continue;
         best = off;
         aimed = nest;
      }
      if (aimed != null) this.drawSign(ctx, aimed);
   }

   private void drawSign(class_332 ctx, Nest nest) {
      class_238 b = nest.form().bounds;
      double x = (b.field_1323 + b.field_1320) * 0.5, y = b.field_1325 + 0.35, z = (b.field_1321 + b.field_1324) * 0.5;
      double distance = Math.sqrt(Math.pow(x - Projection.eyeX(), 2) + Math.pow(y - Projection.eyeY(), 2) + Math.pow(z - Projection.eyeZ(), 2));
      List<InfoSign.Part> parts = new ArrayList<>();
      for (Map.Entry<Mob, Integer> mob : nest.mobs().entrySet())
         parts.add(InfoSign.Part.of(mob.getKey().egg(), (this.names.get() ? mob.getKey().name() : "") + (mob.getValue() > 1 ? " x" + mob.getValue() : "")));
      if (this.distance.get()) parts.add(InfoSign.Part.note(Math.round(distance) + " m", 0xA9A9B8));
      InfoSign.draw(ctx, x, y, z, parts, this.color.rgb() & 0xFFFFFF, (float)Math.max(0.65, Math.min(1.0, 1.1 - distance / 150.0)), 14);
   }

   @Override
   protected void onDisable() {
      this.nests = List.of();
      this.wait = 0;
      this.filterCache.clear();
      this.filterCacheTimer = 0;
   }

   @Override
   public void onWorldLeave() {
      this.onDisable();
   }

   /** Fuer den Spieltest. */
   public String info() {
      StringBuilder text = new StringBuilder();
      for (Nest nest : this.nests) text.append(nest.size()).append(" Spawner mit ").append(nest.form().edgeCount()).append(" Kanten ").append(nest.mobs()).append("; ");
      return this.nests.size() + " Boxen: " + text;
   }
}
