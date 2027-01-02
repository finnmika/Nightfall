package dev.nightfall.modules;

import dev.nightfall.module.Category;
import dev.nightfall.module.Module;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.ColorSetting;
import dev.nightfall.module.setting.ModeSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.util.BlockScanner;
import dev.nightfall.util.Draw;
import dev.nightfall.util.Esp2DRenderer;
import dev.nightfall.util.Lang;
import dev.nightfall.util.Projection;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.class_2246;
import net.minecraft.class_2338;
import net.minecraft.class_238;
import net.minecraft.class_332;

/** Zeigt zusammenhaengende Adern aus Ancient Debris, die der Server an den Client geschickt hat. */
public final class AncientDepri extends Module {
   private final NumberSetting range = this.add(new NumberSetting("Reichweite", 48.0, 8.0, 256.0, 4.0));
   private final ModeSetting display = this.add(new ModeSetting("Darstellung", "3D", "3D", "2D", "Aus"));
   private final ModeSetting frame = this.add(new ModeSetting("Rahmen um", "Jeden Block", "Jeden Block", "Ganze Ader"));
   private final BoolSetting diagonal = this.add(new BoolSetting("Schräge Nachbarn zählen zur Ader", true));
   private final NumberSetting minSize = this.add(new NumberSetting("Kleinste Ader", 1.0, 1.0, 8.0, 1.0));
   private final NumberSetting maxSize = this.add(new NumberSetting("Größte Ader", 8.0, 1.0, 64.0, 1.0));
   private final NumberSetting width = this.add(new NumberSetting("Linien-Dicke", 2.0, 1.0, 8.0, 1.0));
   private final NumberSetting fill = this.add(new NumberSetting("Flächen-Deckkraft", 0.18, 0.0, 1.0, 0.02));
   private final ColorSetting color = this.add(new ColorSetting("Farbe", 0xFF9A35));
   private final BoolSetting label = this.add(new BoolSetting("Anzahl und Entfernung", true));
   private final BoolSetting tracer = this.add(new BoolSetting("Tracer", false));
   private final List<Vein> found = new ArrayList<>();
   private final List<Vein> pending = new ArrayList<>();
   private final Set<class_2338> visited = new HashSet<>();
   private final BlockScanner scanner = new BlockScanner();
   private final double[] point = new double[2];
   private boolean completedOnce;
   private int timer;

   public AncientDepri() {
      super("Ancient Debris ESP", "Zeigt ganze Ancient-Debris-Adern mit Anzahl und Entfernung. Zeigt nur, was der Server wirklich an dich schickt.", Category.VISUALS);
   }

   private Vein scanVein(class_2338 start) {
      ArrayDeque<class_2338> queue = new ArrayDeque<>();
      Set<class_2338> vein = new HashSet<>();
      queue.add(start);
      vein.add(start);
      double x0 = start.method_10263(), y0 = start.method_10264(), z0 = start.method_10260(), x1 = x0, y1 = y0, z1 = z0;
      while (!queue.isEmpty() && vein.size() <= 256) {
         class_2338 current = queue.removeFirst();
         x0 = Math.min(x0, current.method_10263()); y0 = Math.min(y0, current.method_10264()); z0 = Math.min(z0, current.method_10260());
         x1 = Math.max(x1, current.method_10263()); y1 = Math.max(y1, current.method_10264()); z1 = Math.max(z1, current.method_10260());
         for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
               for (int dz = -1; dz <= 1; dz++) {
                  int steps = Math.abs(dx) + Math.abs(dy) + Math.abs(dz);
                  if (steps == 0 || steps > 1 && !this.diagonal.get()) continue;
                  class_2338 next = current.method_10069(dx, dy, dz);
                  if (!vein.contains(next) && mc.field_1687.method_8320(next).method_27852(class_2246.field_22109)) {
                     vein.add(next);
                     queue.addLast(next);
                  }
               }
            }
         }
      }
      this.visited.addAll(vein);
      List<class_238> blocks = new ArrayList<>();
      for (class_2338 pos : vein) blocks.add(new class_238(pos));
      return new Vein(new class_238(x0, y0, z0, x1 + 1.0, y1 + 1.0, z1 + 1.0), blocks);
   }

   @Override
   public void onTick() {
      if (mc.field_1724 == null || mc.field_1687 == null) return;
      if (!this.scanner.isRunning()) {
         if (this.timer-- > 0) return;
         this.timer = 10;
         this.pending.clear();
         this.visited.clear();
         this.scanner.beginSphere(mc.field_1724.method_24515(), this.range.getInt(), block -> block == class_2246.field_22109, (pos, block) -> {
            if (!this.visited.contains(pos)) {
               Vein vein = this.scanVein(pos);
               if (vein.blocks.size() >= this.minSize.getInt() && vein.blocks.size() <= this.maxSize.getInt()) this.pending.add(vein);
            }
            return this.pending.size() < 2000;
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
      if (!Projection.valid() || this.display.is("Aus")) return;
      int line = 0xFF000000 | this.color.rgb();
      int inner = (int)Math.round(this.fill.get() * 255.0) << 24 | this.color.rgb() & 0xFFFFFF;
      for (Vein vein : this.found) {
         List<class_238> boxes = this.frame.is("Ganze Ader") ? List.of(vein.bounds) : vein.blocks;
         for (class_238 box : boxes) {
            if (this.fill.get() > 0.0 && this.display.is("3D")) Draw.fillProjectedBounds(ctx, box, inner);
            if (this.display.is("2D")) Esp2DRenderer.draw(ctx, box, line, this.width.getInt(), 35, true);
            else Draw.box(ctx, box, line, this.width.getInt(), true);
         }
         double x = (vein.bounds.field_1323 + vein.bounds.field_1320) * 0.5, y = (vein.bounds.field_1322 + vein.bounds.field_1325) * 0.5,
            z = (vein.bounds.field_1321 + vein.bounds.field_1324) * 0.5;
         if (this.tracer.get()) EspBase.drawHeightAwareTracer(ctx, x, y, z, line, 1, false, Projection.height() / 2.0F);
         if (this.label.get() && Projection.project(x, vein.bounds.field_1325 + 0.35, z, this.point)) {
            double dx = x - Projection.eyeX(), dy = y - Projection.eyeY(), dz = z - Projection.eyeZ();
            Draw.centeredText(ctx, mc.field_1772, vein.blocks.size() + Lang.t("x Debris · ") + Math.round(Math.sqrt(dx * dx + dy * dy + dz * dz)) + " m",
               (float)this.point[0], (float)this.point[1] - 8.0F, line);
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
   }

   private record Vein(class_238 bounds, List<class_238> blocks) {
   }
}
