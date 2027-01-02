package dev.nightfall.modules;

import dev.nightfall.module.Category;
import dev.nightfall.module.Module;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.ColorSetting;
import dev.nightfall.module.setting.ModeSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.util.BlockScanner;
import dev.nightfall.util.EspShape;
import dev.nightfall.util.InfoSign;
import dev.nightfall.util.Lang;
import dev.nightfall.util.Projection;
import dev.nightfall.util.WorldFx;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.class_2248;
import net.minecraft.class_2338;
import net.minecraft.class_238;
import net.minecraft.class_265;
import net.minecraft.class_332;
import net.minecraft.class_7923;

/** Zeigt ausgewachsene Amethyst-Cluster. Knospen wachsen nur, solange jemand den Chunk geladen hat: viele ausgewachsene heissen, hier war lange wer. */
public final class ClusterEsp extends Module {
   private record Bud(class_2338 pos, boolean grown) {
   }

   private record Geode(List<EspShape> shapes, class_238 bounds, int grown, int all) {
      /** Frisch erzeugt ist nur etwa jede vierte Knospe ausgewachsen. */
      private boolean longLoaded() {
         return this.grown >= 5 && this.grown >= this.all * 0.6;
      }
   }

   private final NumberSetting range = this.add(new NumberSetting("Reichweite", 96.0, 16.0, 256.0, 16.0));
   private final NumberSetting height = this.add(new NumberSetting("Höhenbereich", 96.0, 8.0, 384.0, 8.0));
   private final BoolSetting onlyLoaded = this.add(new BoolSetting("Nur Geoden, die lange geladen waren", false));
   private final ModeSetting sign = this.add(new ModeSetting("Info-Schild", "Immer", "Immer", "Nur beim Anschauen", "Aus"));
   private final NumberSetting fill = this.add(new NumberSetting("Füllung", 0.25, 0.0, 1.0, 0.05));
   private final ColorSetting color = this.add(new ColorSetting("Farbe", 0xB07CFF));
   private final ColorSetting loadedColor = this.add(new ColorSetting("Farbe lange geladen", 0xFF5AD1));
   private final BlockScanner scanner = new BlockScanner();
   private final List<Bud> pending = new ArrayList<>();
   private List<Geode> geodes = List.of();
   private int wait;

   public ClusterEsp() {
      super("Cluster ESP", "Zeigt komplett ausgewachsene Amethyst-Cluster durch Blöcke und welche Geoden lange geladen waren.", Category.VISUALS);
      WorldFx.register("Cluster ESP", this::renderWorld);
   }

   private static String id(class_2248 block) {
      return class_7923.field_41175.method_10221(block).method_12832();
   }

   @Override
   public void onTick() {
      if (mc.field_1724 == null || mc.field_1687 == null) return;
      if (!this.scanner.isRunning()) {
         if (this.wait-- > 0) return;
         this.wait = 30;
         this.pending.clear();
         this.scanner.begin(mc.field_1724.method_24515(), this.range.getInt(), this.height.getInt(),
            block -> id(block).equals("amethyst_cluster") || id(block).endsWith("_amethyst_bud"), (pos, block) -> {
               this.pending.add(new Bud(pos, id(block).equals("amethyst_cluster")));
               return this.pending.size() < 4000;
            });
      }
      if (this.scanner.step()) this.geodes = this.group(new ArrayList<>(this.pending));
   }

   /** Was hoechstens vier Bloecke auseinander ist, gehoert zur selben Geode. */
   private List<Geode> group(List<Bud> buds) {
      List<Geode> found = new ArrayList<>();
      while (!buds.isEmpty()) {
         ArrayDeque<Bud> queue = new ArrayDeque<>(List.of(buds.remove(buds.size() - 1)));
         List<EspShape> shapes = new ArrayList<>();
         class_238 bounds = null;
         int grown = 0, all = 0;
         while (!queue.isEmpty()) {
            Bud bud = queue.poll();
            all++;
            class_2338 at = bud.pos();
            if (bud.grown()) {
               grown++;
               class_265 shape = mc.field_1687.method_8320(at).method_26218(mc.field_1687, at);
               class_238 box = shape.method_1110() ? new class_238(at) : shape.method_1107().method_996(at);
               shapes.add(EspShape.box(box.method_1014(0.01)));
               bounds = bounds == null ? box : bounds.method_991(box);
            }
            for (int i = buds.size() - 1; i >= 0; i--) {
               class_2338 other = buds.get(i).pos();
               if (Math.abs(other.method_10263() - at.method_10263()) <= 4 && Math.abs(other.method_10264() - at.method_10264()) <= 4 && Math.abs(other.method_10260() - at.method_10260()) <= 4) queue.add(buds.remove(i));
            }
         }
         if (grown == 0) continue;
         Geode geode = new Geode(shapes, bounds, grown, all);
         if (!this.onlyLoaded.get() || geode.longLoaded()) found.add(geode);
      }
      return found;
   }

   private void renderWorld(WorldRenderContext context) {
      if (!this.isEnabled() || this.geodes.isEmpty()) return;
      WorldFx fx = WorldFx.begin(context, true);
      if (fx == null) return;
      EspShape.Look look = new EspShape.Look(false, true, this.fill.get(), 0.9);
      for (Geode geode : this.geodes) {
         int rgb = geode.longLoaded() ? this.loadedColor.rgb() : this.color.rgb();
         for (EspShape shape : geode.shapes()) shape.draw(fx, rgb & 0xFFFFFF, 1.0, look, shape.distance(fx));
      }
   }

   @Override
   public void renderHud(class_332 ctx) {
      if (this.sign.is("Aus") || mc.field_1724 == null || !Projection.valid()) return;
      for (Geode geode : this.geodes) {
         boolean aimed = EspShape.lookedAt(geode.bounds()) >= 0.0;
         if (aimed || this.sign.is("Immer")) this.drawSign(ctx, geode, aimed);
      }
   }

   /** Ein echter Cluster und daneben, wie viele hier komplett ausgewachsen sind. Beim Anschauen steht der Rest dabei. */
   private void drawSign(class_332 ctx, Geode geode, boolean aimed) {
      class_238 b = geode.bounds();
      double x = (b.field_1323 + b.field_1320) * 0.5, y = b.field_1325 + 0.6, z = (b.field_1321 + b.field_1324) * 0.5;
      double distance = Math.sqrt(Math.pow(x - Projection.eyeX(), 2) + Math.pow(y - Projection.eyeY(), 2) + Math.pow(z - Projection.eyeZ(), 2));
      int accent = (geode.longLoaded() ? this.loadedColor.rgb() : this.color.rgb()) & 0xFFFFFF;
      List<InfoSign.Part> parts = new ArrayList<>();
      parts.add(InfoSign.Part.of("amethyst_cluster", String.valueOf(geode.grown())));
      if (aimed) {
         if (geode.all() > geode.grown()) parts.add(InfoSign.Part.note("+ " + (geode.all() - geode.grown()) + Lang.t(" wachsen noch"), 0xC9C9D6));
         if (geode.longLoaded()) parts.add(InfoSign.Part.note(Lang.t("war lange geladen"), accent));
         parts.add(InfoSign.Part.note(Math.round(distance) + " m", 0xA9A9B8));
      }
      InfoSign.draw(ctx, x, y, z, parts, accent, (float)Math.max(0.75, Math.min(1.15, 1.25 - distance / 140.0)), 16);
   }

   @Override
   protected void onDisable() {
      this.scanner.stop();
      this.pending.clear();
      this.geodes = List.of();
      this.wait = 0;
   }

   @Override
   public void onWorldLeave() {
      this.onDisable();
   }

   /** Fuer den Spieltest. */
   public String info() {
      StringBuilder text = new StringBuilder();
      for (Geode g : this.geodes) text.append(g.grown()).append(Lang.t(" von ")).append(g.all()).append(g.longLoaded() ? Lang.t(" lange geladen; ") : "; ");
      return this.geodes.size() + Lang.t(" Geoden: ") + text;
   }
}
