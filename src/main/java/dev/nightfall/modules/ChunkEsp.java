package dev.nightfall.modules;

import dev.nightfall.module.Category;
import dev.nightfall.module.Module;
import dev.nightfall.module.ModuleManager;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.ColorSetting;
import dev.nightfall.module.setting.ModeSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.scanner.ChunkFavorites;
import dev.nightfall.scanner.ChunkResult;
import dev.nightfall.util.Draw;
import dev.nightfall.util.Lang;
import dev.nightfall.util.Projection;
import dev.nightfall.util.Storage;
import dev.nightfall.util.Theme;
import dev.nightfall.util.WorldFx;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.class_2818;
import net.minecraft.class_2902;
import net.minecraft.class_332;

public final class ChunkEsp extends Module {
   private final BoolSetting hugo = this.add(new BoolSetting("Hugo-Modus (Fake-Basen ausblenden)", true));
   private final ModeSetting style = this.add(new ModeSetting("Marker-Design", "Ring", "Ring", "Pulse", "Beacon", "Box", "Filled", "Wave"));
   private static ChunkEsp instance;
   private static boolean registered;
   private final BoolSetting marker = this.add(new BoolSetting("Alte Kreis-Marker anzeigen", false));
   private final BoolSetting outline = this.add(new BoolSetting("Chunk-Ränder leuchten", true));
   private final ModeSetting outlineHeight = this.add(new ModeSetting("Ränder-Höhe", "Automatisch", "Automatisch", "Am Boden", "Meine Höhe", "Welt-Unterkante"));
   private final NumberSetting outlineRise = this.add(new NumberSetting("Glow-Höhe (Blöcke)", 5.0, 0.0, 64.0, 0.25));
   private final BoolSetting outlineThrough = this.add(new BoolSetting("Durch Wände sichtbar", true));
   private final NumberSetting outlinePillar = this.add(new NumberSetting("Ecksäulen-Höhe (Blöcke)", 14.0, 0.0, 128.0, 1.0));
   private final NumberSetting outlineFloor = this.add(new NumberSetting("Chunk-Fläche füllen", 0.10, 0.0, 1.0, 0.02));
   private final NumberSetting outlineSpread = this.add(new NumberSetting("Glow auf dem Boden (Blöcke)", 1.6, 0.0, 16.0, 0.1));
   private final NumberSetting outlinePulse = this.add(new NumberSetting("Glow-Bewegung", 0.35, 0.0, 1.0, 0.05));
   private final BoolSetting outlineMerge = this.add(new BoolSetting("Nachbar-Chunks verbinden", true));
   private final BoolSetting showFake = this.add(new BoolSetting("Im Hugo-Modus: Fakes in eigener Farbe", false));
   private final ColorSetting fakeColor = this.add(new ColorSetting("Fake-Basen-Farbe", 0xFF9A3D));
   private final NumberSetting boundaryGlowOpacity = this.add(new NumberSetting("Grenz-Glow-Deckkraft", 0.85, 0.1, 1.0, 0.05));
   private final NumberSetting boundaryGlowWidth = this.add(new NumberSetting("Grenz-Glow-Stärke", 3.0, 1.0, 20.0, 1.0));
   private final NumberSetting range = this.add(new NumberSetting("Reichweite (Chunks)", 16.0, 2.0, 64.0, 1.0));
   private final NumberSetting markerSize = this.add(new NumberSetting("Marker-Groesse", 8.0, 2.0, 40.0, 1.0));
   private final NumberSetting opacity = this.add(new NumberSetting("Deckkraft", 0.88, 0.2, 1.0, 0.05));
   private final ModeSetting labelStyle = this.add(new ModeSetting("Label-Design", "Panel", "Panel", "Minimal", "Text", "Aus"));
   private final NumberSetting labelPadding = this.add(new NumberSetting("Label-Abstand", 6.0, 0.0, 40.0, 1.0));
   private final NumberSetting labelOpacity = this.add(new NumberSetting("Label-Deckkraft", 0.82, 0.1, 1.0, 0.05));
   private final NumberSetting lineWidth = this.add(new NumberSetting("Linienstärke", 1.0, 1.0, 10.0, 1.0));
   private final NumberSetting fillOpacity = this.add(new NumberSetting("Flächen-Deckkraft", 0.16, 0.0, 1.0, 0.05));
   private final BoolSetting showCount = this.add(new BoolSetting("Chunk-Anzahl anzeigen", true));
   private final BoolSetting showStatus = this.add(new BoolSetting("Status anzeigen", true));
   private final BoolSetting showCenter = this.add(new BoolSetting("Marker-Mittelpunkt", true));
   private final BoolSetting showTicks = this.add(new BoolSetting("Radar-Markierungen", true));
   private final NumberSetting pulseSpeed = this.add(new NumberSetting("Puls-Geschwindigkeit", 1.0, 0.0, 10.0, 0.1));
   private final ColorSetting susColor = this.add(new ColorSetting("SUS-Farbe", -6588939));
   private final ColorSetting activityColor = this.add(new ColorSetting("Spieler-Aktivität-Farbe", 0x3DB8FF));
   private final ColorSetting goneColor = this.add(new ColorSetting("SUS-WEG-Farbe", -12351783));
   private final ColorSetting favoriteColor = this.add(new ColorSetting("Favoriten-Farbe", -14246));
   private final BoolSetting showScore = this.add(new BoolSetting("Score anzeigen", true));
   private final BoolSetting showGone = this.add(new BoolSetting("SUS WEG anzeigen", true));
   private final BoolSetting showFavorites = this.add(new BoolSetting("Favoriten hervorheben", true));
   private final BoolSetting fadeDistance = this.add(new BoolSetting("Distanz-Fade", true));
   private final NumberSetting maxRegions = this.add(new NumberSetting("Max. Marker", 48.0, 4.0, 600.0, 4.0));

   private final Map<Long, List<double[]>> edges = new HashMap<>();
   private long edgesBuilt;
   private boolean onGround;
   private List<Region> cachedRegions = List.of();
   private long lastRegionBuildNanos;
   private int cachedPlayerChunkX = Integer.MIN_VALUE;
   private int cachedPlayerChunkZ = Integer.MIN_VALUE;
   private int cachedMarkCount = -1;

   public ChunkEsp() {
      super("Chunk ESP", "Lässt die Ränder der Chunks leuchten, die der BaseFinder markiert hat, am Boden entlang und mit eigenen Farben, dazu Radar-Marker.", Category.VISUALS);
      instance = this;
      if (!registered) {
         registered = true;
         WorldFx.register("Chunk ESP", ChunkEsp::renderWorld);
      }
   }

   private static long key(int cx, int cz) {
      return (long)cx << 32 ^ cz & 4294967295L;
   }

   private List<Region> collectRegions(Collection<ChunkResult> source, BaseFinder finder, int pcx, int pcz, int maxRange) {
      Map<Long, ChunkResult> candidates = new HashMap<>();
      for (ChunkResult result : source) {
         if (this.hugo.get() && finder.isFakeChunk(result.cx, result.cz)) continue;
         if (result.status == ChunkResult.Status.GONE && !this.showGone.get()) continue;
         int dx = result.cx - pcx;
         int dz = result.cz - pcz;
         if (dx * dx + dz * dz <= maxRange * maxRange) {
            candidates.put(key(result.cx, result.cz), result);
         }
      }

      List<ChunkResult> ordered = new ArrayList<>(candidates.values());
      ordered.sort(Comparator.comparingInt((ChunkResult r) -> r.cz).thenComparingInt(r -> r.cx));
      Set<Long> visited = new HashSet<>();
      List<Region> regions = new ArrayList<>();

      for (ChunkResult seed : ordered) {
         if (visited.contains(key(seed.cx, seed.cz))) continue;
         List<ChunkResult> group = new ArrayList<>();
         List<ChunkResult> queue = new ArrayList<>();
         queue.add(seed);
         visited.add(key(seed.cx, seed.cz));

         // Flood-fill adjacent chunks with the same status into one readable marker.
         // Process every queued chunk; never mark an unqueued chunk as visited at the 64-item cap.
         for (int i = 0; i < queue.size(); i++) {
            ChunkResult current = queue.get(i);
            group.add(current);
            for (int ox = -1; ox <= 1; ox++) {
               for (int oz = -1; oz <= 1; oz++) {
                  if (Math.abs(ox) + Math.abs(oz) != 1) continue;
                  long nextKey = key(current.cx + ox, current.cz + oz);
                  ChunkResult next = candidates.get(nextKey);
                  if (next != null && next.status == seed.status
                     && queue.size() < 64 && visited.add(nextKey)) {
                     queue.add(next);
                  }
               }
            }
         }

         double centerX = 0.0;
         double centerZ = 0.0;
         double score = 0.0;
         boolean favorite = false;
         for (ChunkResult part : group) {
            centerX += part.cx + 0.5;
            centerZ += part.cz + 0.5;
            score = Math.max(score, part.score);
            favorite |= ChunkFavorites.isFavorite(part.cx, part.cz);
         }
         regions.add(new Region(centerX / group.size(), centerZ / group.size(), group.size(),
            score, favorite, seed.status, List.copyOf(group)));
      }

      regions.sort(Comparator
         .comparing((Region r) -> !(r.favorite && this.showFavorites.get()))
         .thenComparingDouble(r -> distanceSquared(r, pcx, pcz))
         .thenComparing((a, b) -> Double.compare(b.score, a.score)));
      return regions;
   }

   private static double distanceSquared(Region region, int pcx, int pcz) {
      double dx = region.chunkX - pcx - 0.5;
      double dz = region.chunkZ - pcz - 0.5;
      return dx * dx + dz * dz;
   }

   private static int alpha(int color, double factor) {
      int a = (int)Math.max(0.0, Math.min(255.0, 255.0 * factor));
      return Theme.withAlpha(color, a);
   }

   private static void ring(class_332 ctx, float cx, float cy, float radius, int color, int thickness) {
      final int segments = 20;
      float previousX = cx + radius;
      float previousY = cy;
      for (int i = 1; i <= segments; i++) {
         double angle = Math.PI * 2.0 * i / segments;
         float nextX = cx + (float)Math.cos(angle) * radius;
         float nextY = cy + (float)Math.sin(angle) * radius;
         Draw.line(ctx, previousX, previousY, nextX, nextY, color, thickness, true);
         previousX = nextX;
         previousY = nextY;
      }
   }

   // ---------------------------------------------------------------- Leuchtende Chunk-Raender in der Welt

   /** Bodenhoehe entlang einer Chunk-Kante, zu Stuecken gleicher Hoehe zusammengefasst: {von, bis, y}. */
   private List<double[]> edgeRuns(int cx, int cz, int side, double feet) {
      List<double[]> runs = new ArrayList<>();
      class_2818 chunk = mc.field_1687.method_2935().method_21730(cx, cz);
      boolean follow = this.onGround && chunk != null;
      if (!follow) {
         runs.add(new double[]{0.0, 16.0, this.outlineHeight.is("Welt-Unterkante") ? mc.field_1687.method_31607() : feet});
         return runs;
      }
      for (int i = 0; i < 16; i++) {
         int lx = side == 0 ? i : side == 1 ? 15 : side == 2 ? i : 0;
         int lz = side == 0 ? 0 : side == 1 ? i : side == 2 ? 15 : i;
         double y = chunk.method_12005(class_2902.class_2903.field_13202, lx, lz) + 1.0;
         double[] last = runs.isEmpty() ? null : runs.get(runs.size() - 1);
         if (last != null && last[2] == y) last[1] = i + 1.0;
         else runs.add(new double[]{i, i + 1.0, y});
      }
      return runs;
   }

   private boolean underground() {
      class_2818 chunk = mc.field_1687.method_2935().method_21730(mc.field_1724.method_31477() >> 4, mc.field_1724.method_31479() >> 4);
      return chunk != null && chunk.method_12005(class_2902.class_2903.field_13202, mc.field_1724.method_31477() & 15, mc.field_1724.method_31479() & 15)
         > mc.field_1724.method_23318() + 4.0;
   }

   private static void renderWorld(WorldRenderContext context) {
      ChunkEsp m = instance;
      if (m == null || !m.isEnabled() || !m.outline.get()) return;
      WorldFx fx = WorldFx.begin(context, m.outlineThrough.get());
      if (fx == null) return;
      m.drawOutlines(fx);
   }

   private void drawOutlines(WorldFx fx) {
      BaseFinder finder = ModuleManager.get(BaseFinder.class);
      int pcx = mc.field_1724.method_31477() >> 4, pcz = mc.field_1724.method_31479() >> 4, limit = this.range.getInt();
      Map<Long, Integer> marked = new HashMap<>();
      List<int[]> chunks = new ArrayList<>();
      if (!finder.isEnabled()) return;
      for (ChunkResult result : finder.results()) {
         if (marked.containsKey(key(result.cx, result.cz))) continue;
         int dx = result.cx - pcx, dz = result.cz - pcz;
         if (dx * dx + dz * dz > limit * limit) continue;
         boolean fake = this.hugo.get() && result.status != ChunkResult.Status.CLEAN && finder.isFakeChunk(result.cx, result.cz);
         int color;
         if (fake) {
            if (!this.showFake.get()) continue;
            color = this.fakeColor.rgb();
         } else if (result.status == ChunkResult.Status.SUS) {
            color = this.showFavorites.get() && ChunkFavorites.isFavorite(result.cx, result.cz) ? this.favoriteColor.rgb() : result.activity ? this.activityColor.rgb() : this.susColor.rgb();
         } else if (result.status == ChunkResult.Status.GONE && this.showGone.get()) {
            color = this.goneColor.rgb();
         } else {
            continue;
         }
         marked.put(key(result.cx, result.cz), color & 0xFFFFFF);
         chunks.add(new int[]{result.cx, result.cz, dx * dx + dz * dz});
      }
      chunks.sort(Comparator.comparingInt(c -> c[2]));

      long now = System.nanoTime();
      // Unter der Erde und im Nether waere die Oberflaeche nicht zu sehen: dann auf Hoehe des Spielers zeichnen.
      boolean ground = !Storage.dim().contains("nether") && (this.outlineHeight.is("Am Boden") || this.outlineHeight.is("Automatisch") && !this.underground());
      if (ground != this.onGround) {
         this.onGround = ground;
         this.edges.clear();
      }
      if (now - this.edgesBuilt > 2_000_000_000L) {
         this.edges.clear();
         this.edgesBuilt = now;
      }
      double feet = Math.floor(mc.field_1724.method_23318()) + 0.02, time = now / 1.0E9 % 100000.0;
      double strength = this.boundaryGlowOpacity.get(), high = this.outlineRise.get(), wide = this.outlineSpread.get();
      double thick = 0.02 * this.boundaryGlowWidth.get();
      int budget = 9000;
      for (int[] chunk : chunks) {
         int rgb = marked.get(key(chunk[0], chunk[1]));
         double distance = Math.sqrt(chunk[2]) / Math.max(1.0, limit);
         double fade = this.fadeDistance.get() ? Math.max(0.25, 1.0 - distance * 0.75) : 1.0;
         if (this.outlineFloor.get() > 0.0 && !ground) {
            int fill = WorldFx.argb(rgb, this.outlineFloor.get() * strength * fade);
            double fy = this.outlineHeight.is("Welt-Unterkante") ? mc.field_1687.method_31607() + 0.02 : feet + 0.01;
            fx.floor(chunk[0] * 16.0, chunk[1] * 16.0, chunk[0] * 16.0 + 16.0, chunk[1] * 16.0 + 16.0, fy, fill, fill, fill, fill);
         }
         for (int side = 0; side < 4; side++) {
            int nx = side == 1 ? 1 : side == 3 ? -1 : 0, nz = side == 0 ? -1 : side == 2 ? 1 : 0;
            // Gleichfarbige Nachbarn verschmelzen zu einer Flaeche mit gemeinsamem Rand.
            Integer neighbour = marked.get(key(chunk[0] + nx, chunk[1] + nz));
            if (this.outlineMerge.get() && neighbour != null && neighbour == rgb) continue;
            long id = key(chunk[0], chunk[1]) * 4L + side;
            List<double[]> runs = !ground ? this.edgeRuns(chunk[0], chunk[1], side, feet) : this.edges.get(id);
            if (runs == null) this.edges.put(id, runs = this.edgeRuns(chunk[0], chunk[1], side, feet));
            double bx = chunk[0] * 16.0, bz = chunk[1] * 16.0;
            double before = Double.NaN;
            double pillar = this.outlinePillar.get();
            if (pillar > 0.0 && !runs.isEmpty()) {
               // Lichtsaeulen an beiden Enden der Kante, nach oben auslaufend.
               for (int end = 0; end < 2; end++) {
                  double px = side == 1 ? bx + 16 : side == 3 ? bx : bx + end * 16, pz = side == 0 ? bz : side == 2 ? bz + 16 : bz + end * 16;
                  double py = runs.get(end == 0 ? 0 : runs.size() - 1)[2];
                  fx.line(px, py, pz, px, py + pillar, pz, thick * 2.0, WorldFx.argb(Theme.lerp(rgb, 0xFFFFFF, 0.5F), strength * fade * 0.8), rgb);
                  fx.line(px, py, pz, px, py + pillar * 0.8, pz, thick * 9.0, WorldFx.argb(rgb, strength * fade * 0.25), rgb);
               }
            }
            for (double[] run : runs) {
               if ((budget -= 7) < 0) return;
               double x0 = side == 1 ? bx + 16 : side == 3 ? bx : bx + run[0], x1 = side == 1 ? bx + 16 : side == 3 ? bx : bx + run[1];
               double z0 = side == 0 ? bz : side == 2 ? bz + 16 : bz + run[0], z1 = side == 0 ? bz : side == 2 ? bz + 16 : bz + run[1];
               double y = run[2] + 0.03;
               double flow = 1.0 - this.outlinePulse.get() * (0.5 + 0.5 * Math.sin(time * 2.0 * this.pulseSpeed.get() + (x0 + z0) * 0.22));
               double shine = strength * fade * flow;
               int core = WorldFx.argb(Theme.lerp(rgb, 0xFFFFFF, 0.5F), Math.min(1.0, shine * 1.1)), soft = WorldFx.argb(rgb, shine * 0.6);
               fx.line(x0, y, z0, x1, y, z1, thick, core, core);
               if (!Double.isNaN(before) && Math.abs(before - y) > 0.01) fx.line(x0, before, z0, x0, y, z0, thick, core, core);
               before = y;
               if (high > 0.0) fx.wall(x0, z0, x1, z1, y, y + high, soft, rgb);
               if (wide > 0.0) {
                  // Lichtschein auf dem Boden, nach innen auslaufend.
                  double ox = -nx * wide, oz = -nz * wide;
                  fx.quad(x0, y, z0, soft, x1, y, z1, soft, x1 + ox, y, z1 + oz, rgb, x0 + ox, y, z0 + oz, rgb);
                  fx.quad(x0 + ox, y, z0 + oz, rgb, x1 + ox, y, z1 + oz, rgb, x1, y, z1, soft, x0, y, z0, soft);
               }
            }
         }
      }
   }

   private void drawMarker(class_332 ctx, Region region, long now, double distance, double maxDistance) {
      double fade = this.fadeDistance.get()
         ? Math.max(0.22, Math.min(1.0, 1.0 - Math.max(0.0, distance / maxDistance - 0.45) / 0.55))
         : 1.0;

      int baseColor = region.favorite && this.showFavorites.get()
         ? this.favoriteColor.rgb()
         : region.status == ChunkResult.Status.GONE ? this.goneColor.rgb() : this.susColor.rgb();

      double worldX = region.chunkX * 16.0;
      double worldZ = region.chunkZ * 16.0;
      double worldY = Math.floor(mc.field_1724.method_23318()) + 0.12;
      double[] point = new double[2];
      boolean onScreen = Projection.project(worldX, worldY, worldZ, point);
      if (!onScreen && !Projection.projectToEdge(worldX, worldY, worldZ, point)) return;

      float x = (float)point[0];
      float y = (float)point[1];
      double phase = now / 1_000_000_000.0 * this.pulseSpeed.get();
      float pulse = (float)(0.5 + 0.5 * Math.sin(phase * Math.PI * 2.0));
      float radius = this.markerSize.get().floatValue() + (float)Math.min(5.0, Math.sqrt(region.count) * 1.4);
      int strong = alpha(baseColor, this.opacity.get() * fade);
      int soft = alpha(baseColor, this.opacity.get() * fade * 0.28);

      int thickness = this.lineWidth.getInt();
      if (this.marker.get()) {
         if (this.style.is("Pulse")) {
         float waveRadius = radius + 5.0F + pulse * 8.0F;
         ring(ctx, x, y, waveRadius, alpha(baseColor, this.opacity.get() * fade * (0.18 + pulse * 0.22)), thickness);
      } else if (this.style.is("Wave")) {
         ring(ctx, x, y, radius + 4.0F + pulse * 7.0F,
            alpha(baseColor, this.opacity.get() * fade * (0.22 + pulse * 0.28)), thickness);
         ring(ctx, x, y, radius + 9.0F + pulse * 7.0F,
            alpha(baseColor, this.opacity.get() * fade * 0.16), 1);
      }

      if (this.style.is("Box") || this.style.is("Filled")) {
         float left = x - radius, top = y - radius;
         float right = x + radius, bottom = y + radius;
         if (this.style.is("Filled")) {
            Draw.rect(ctx, left, top, right, bottom, alpha(baseColor, this.fillOpacity.get() * fade));
         }
         Draw.line(ctx, left, top, right, top, strong, thickness, true);
         Draw.line(ctx, right, top, right, bottom, strong, thickness, true);
         Draw.line(ctx, right, bottom, left, bottom, strong, thickness, true);
         Draw.line(ctx, left, bottom, left, top, strong, thickness, true);
      } else {
         ring(ctx, x, y, radius, strong, region.favorite ? thickness + 1 : thickness);
      }

      if (this.showCenter.get()) {
         float pip = Math.max(1.0F, thickness);
         Draw.rect(ctx, x - pip, y - pip, x + pip, y + pip, strong);
      }
      if (this.showTicks.get()) {
         Draw.line(ctx, x - radius - 3.0F, y, x - radius + 1.0F, y, soft, thickness);
         Draw.line(ctx, x + radius - 1.0F, y, x + radius + 3.0F, y, soft, thickness);
         Draw.line(ctx, x, y - radius - 3.0F, x, y - radius + 1.0F, soft, thickness);
         Draw.line(ctx, x, y + radius - 1.0F, x, y + radius + 3.0F, soft, thickness);
      }

      }

      String status = region.status == ChunkResult.Status.GONE ? Lang.t("GONE") : Lang.t("SUS");
      String label = (region.favorite && this.showFavorites.get() ? "★ " : "")
         + (this.showStatus.get() ? status : "")
         + (this.showCount.get() && region.count > 1 ? (this.showStatus.get() ? "  " : "") + region.count + "x" : "")
         + (this.showScore.get() ? "  " + String.format(java.util.Locale.ROOT, "%.1f", region.score) : "");
      if (!label.isEmpty() && !this.labelStyle.is("Aus")) {
         int textWidth = mc.field_1772.method_1727(label);
         int pad = this.labelPadding.getInt();
         int panelWidth = textWidth + pad * 2;
         int panelHeight = 14;
         int labelX = Math.max(3, Math.min(Projection.width() - panelWidth - 3, Math.round(x + radius + 7.0F)));
         int labelY = Math.max(3, Math.min(Projection.height() - panelHeight - 3, Math.round(y - panelHeight * 0.5F)));

         if (this.style.is("Beacon") && onScreen) {
            Draw.line(ctx, x, y - radius - 2.0F, x, labelY + panelHeight,
               alpha(baseColor, this.opacity.get() * fade * 0.55), thickness);
         }
         if (this.labelStyle.is("Panel")) {
            ctx.method_25294(labelX, labelY, labelX + panelWidth, labelY + panelHeight,
               alpha(Theme.HUD_PANEL, this.labelOpacity.get() * fade));
            ctx.method_25294(labelX, labelY, labelX + 2, labelY + panelHeight, strong);
         }
         int textX = labelX + (this.labelStyle.is("Panel") ? pad : 0);
         int textY = labelY + 3;
         ctx.method_51433(mc.field_1772, label, textX, textY, Theme.TEXT, true);
      }
   }

   @Override
   public void renderHud(class_332 ctx) {
      if (mc.field_1724 == null || !Projection.valid()) return;
      BaseFinder finder = ModuleManager.get(BaseFinder.class);
      if (finder == null || !finder.isEnabled()) return;

      int playerChunkX = mc.field_1724.method_31477() >> 4;
      int playerChunkZ = mc.field_1724.method_31479() >> 4;
      long now = System.nanoTime();
      int markCount = finder.marks().size();

      if (now - this.lastRegionBuildNanos >= 100_000_000L
         || playerChunkX != this.cachedPlayerChunkX
         || playerChunkZ != this.cachedPlayerChunkZ
         || markCount != this.cachedMarkCount) {
         this.cachedRegions = this.collectRegions(this.hugo.get() ? finder.marks() : finder.marksWithFakes(), finder, playerChunkX, playerChunkZ, this.range.getInt());
         this.lastRegionBuildNanos = now;
         this.cachedPlayerChunkX = playerChunkX;
         this.cachedPlayerChunkZ = playerChunkZ;
         this.cachedMarkCount = markCount;
      }

      double maxDistance = Math.max(16.0, this.range.get() * 16.0);
      int drawn = 0;
      for (Region region : this.cachedRegions) {
         if (drawn >= this.maxRegions.getInt() || EspBase.drawn >= 2048) break;
         double dx = region.chunkX * 16.0 - mc.field_1724.method_23317();
         double dz = region.chunkZ * 16.0 - mc.field_1724.method_23321();
         double distance = Math.sqrt(dx * dx + dz * dz);
         this.drawMarker(ctx, region, now, distance, maxDistance);
         drawn++;
         EspBase.drawn++;
      }
   }

   private record Region(double chunkX, double chunkZ, int count, double score, boolean favorite, ChunkResult.Status status, List<ChunkResult> chunks) {
   }
}
