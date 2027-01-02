package dev.nightfall.modules;

import dev.nightfall.util.BlockScanner;
import dev.nightfall.module.Category;
import dev.nightfall.module.Module;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.ColorSetting;
import dev.nightfall.module.setting.ModeSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.util.Draw;
import dev.nightfall.util.Lang;
import dev.nightfall.util.Projection;
import dev.nightfall.util.Theme;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import net.minecraft.class_1944;
import net.minecraft.class_2248;
import net.minecraft.class_2338;
import net.minecraft.class_238;
import net.minecraft.class_332;
import net.minecraft.class_7923;

/** Marks player-placeable light sources and invisible light blocks through walls. */
public final class LightEsp extends Module {
   private final NumberSetting range = this.add(new NumberSetting("Reichweite", 32.0, 4.0, 128.0, 4.0));
   private final NumberSetting height = this.add(new NumberSetting("Hoehenbereich", 24.0, 4.0, 128.0, 4.0));
   private final NumberSetting scanInterval = this.add(new NumberSetting("Scan-Intervall", 20.0, 1.0, 100.0, 1.0));
   private final NumberSetting maxResults = this.add(new NumberSetting("Max. Markierungen", 1500.0, 50.0, 8000.0, 50.0));
   private final NumberSetting lineWidth = this.add(new NumberSetting("Linienstaerke", 2.5, 1.0, 10.0, 0.5));
   private final ModeSetting values = this.add(new ModeSetting("Lichtwerte", "Am Boden", "Am Boden", "Überall wo Licht ist", "Nur an Lichtquellen", "Aus"));
   private final NumberSetting valueRange = this.add(new NumberSetting("Lichtwerte-Reichweite", 12.0, 3.0, 32.0, 1.0));
   private final NumberSetting valueHeight = this.add(new NumberSetting("Lichtwerte-Höhe", 6.0, 1.0, 24.0, 1.0));
   private final NumberSetting valueSize = this.add(new NumberSetting("Lichtwerte-Größe", 1.0, 0.5, 2.5, 0.1));
   private final BoolSetting withSky = this.add(new BoolSetting("Himmelslicht mitzählen", false));
   private final BoolSetting hideZero = this.add(new BoolSetting("Nullen ausblenden", false));
   private final ColorSetting lightBlockColor = this.add(new ColorSetting("Lichtblock-Farbe", 0xFF00FF));
   private final ColorSetting otherLightColor = this.add(new ColorSetting("Lichtquellen-Farbe", 0xFFDD33));
   private final List<class_238> lightBlocks = new ArrayList<>();
   private final List<Integer> colors = new ArrayList<>();
   private final BlockScanner scanner = new BlockScanner();
   private final List<class_238> pending = new ArrayList<>();
   private final List<Integer> pendingColors = new ArrayList<>();
   private boolean completedOnce;
   private int timer;
   private record Value(double x, double y, double z, int light) {
   }
   private List<Value> numbers = List.of();
   private int valueTimer;
   private final double[] point = new double[2];

   public LightEsp() {
      super("Light ESP", "Zeigt Lichtwerte durch Blöcke und markiert Lichtquellen und unsichtbare Lichtblöcke. Rot heißt: hier spawnen Monster.", Category.VISUALS);
   }

   private boolean isPlaceableLight(String id) {
      int separator = id.indexOf(':');
      String name = separator >= 0 ? id.substring(separator + 1) : id;
      return name.equals("light")
         || name.endsWith("torch")
         || name.endsWith("lantern")
         || name.endsWith("candle")
         || name.endsWith("campfire")
         || name.endsWith("froglight")
         || name.endsWith("copper_bulb")
         || name.equals("glowstone")
         || name.equals("shroomlight")
         || name.equals("end_rod")
         || name.equals("redstone_lamp")
         || name.equals("beacon");
   }

   @Override
   public void onTick() {
      if (mc.field_1724 == null || mc.field_1687 == null) {
         this.resetScan();
         return;
      }
      if (--this.valueTimer <= 0) {
         this.valueTimer = 8;
         this.readValues();
      }
      if (!this.scanner.isRunning()) {
         if (this.timer-- > 0) return;
         this.timer = this.scanInterval.getInt();
         this.pending.clear();
         this.pendingColors.clear();
         class_2338 center = mc.field_1724.method_24515();
         int r = this.range.getInt();
         int max = this.maxResults.getInt();
         this.scanner.begin(center, r, this.height.getInt(), block -> this.isPlaceableLight(blockId(block)), (pos, block) -> {
            int dx = pos.method_10263() - center.method_10263();
            int dz = pos.method_10260() - center.method_10260();
            if (dx * dx + dz * dz <= r * r) {
               this.pending.add(new class_238(pos));
               this.pendingColors.add(blockId(block).endsWith(":light") ? this.lightBlockColor.rgb() : this.otherLightColor.rgb());
            }
            return this.pending.size() < max;
         });
      }
      boolean finished = this.scanner.step();
      if (finished || !this.completedOnce) {
         this.clearResults();
         this.lightBlocks.addAll(this.pending);
         this.colors.addAll(this.pendingColors);
      }
      if (finished) this.completedOnce = true;
   }

   private int lightAt(class_2338 pos) {
      int light = mc.field_1687.method_8314(class_1944.field_9282, pos);
      return this.withSky.get() ? Math.max(light, mc.field_1687.method_8314(class_1944.field_9284, pos)) : light;
   }

   /** Liest die Werte rund um mich. Am Boden heisst: dort, wo etwas stehen oder spawnen kann. */
   private void readValues() {
      if (this.values.is("Aus")) {
         this.numbers = List.of();
         return;
      }
      List<Value> found = new ArrayList<>();
      if (this.values.is("Nur an Lichtquellen")) {
         for (class_238 box : this.lightBlocks) {
            class_2338 pos = class_2338.method_49637(box.field_1323 + 0.5, box.field_1322 + 0.5, box.field_1321 + 0.5);
            int light = mc.field_1687.method_8320(pos).method_26213();
            if (light > 0) found.add(new Value(pos.method_10263() + 0.5, pos.method_10264() + 0.5, pos.method_10260() + 0.5, light));
         }
      } else {
         boolean ground = this.values.is("Am Boden");
         class_2338 center = mc.field_1724.method_24515();
         int r = this.valueRange.getInt(), h = this.valueHeight.getInt();
         for (int y = -h; y <= h; y++) for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            if (x * x + z * z > r * r) continue;
            class_2338 pos = center.method_10069(x, y, z);
            if (!mc.field_1687.method_8320(pos).method_26220(mc.field_1687, pos).method_1110()) continue;
            if (ground && mc.field_1687.method_8320(pos.method_10074()).method_26220(mc.field_1687, pos.method_10074()).method_1110()) continue;
            int light = this.lightAt(pos);
            if (light == 0 && (!ground || this.hideZero.get())) continue;
            found.add(new Value(pos.method_10263() + 0.5, pos.method_10264() + (ground ? 0.15 : 0.5), pos.method_10260() + 0.5, light));
         }
      }
      // Die naechsten zuerst behalten, gezeichnet wird von hinten nach vorne.
      double px = mc.field_1724.method_23317(), py = mc.field_1724.method_23318(), pz = mc.field_1724.method_23321();
      found.sort(Comparator.comparingDouble(v -> (v.x - px) * (v.x - px) + (v.y - py) * (v.y - py) + (v.z - pz) * (v.z - pz)));
      if (found.size() > 900) found = new ArrayList<>(found.subList(0, 900));
      Collections.reverse(found);
      this.numbers = found;
   }

   /** Rot: Monster koennen spawnen. Gelb: schwach. Gruen: hell. */
   private static int colorOf(int light) {
      return light == 0 ? 0xFF4B4B : light < 8 ? Theme.lerp(0xFF9A3D, 0xFFE14B, (light - 1) / 6.0F) : Theme.lerp(0xB8F04B, 0x4BE07A, (light - 8) / 7.0F);
   }

   private void drawValues(class_332 ctx) {
      var m = ctx.method_51448();
      for (Value v : this.numbers) {
         if (!Projection.project(v.x, v.y, v.z, this.point)) continue;
         if (this.point[0] < -10 || this.point[1] < -10 || this.point[0] > Projection.width() + 10 || this.point[1] > Projection.height() + 10) continue;
         double distance = Math.sqrt(Math.pow(v.x - Projection.eyeX(), 2) + Math.pow(v.y - Projection.eyeY(), 2) + Math.pow(v.z - Projection.eyeZ(), 2));
         float scale = (float)(Math.max(0.5, Math.min(2.2, 6.0 / Math.max(0.5, distance))) * this.valueSize.get());
         int alpha = (int)(255 * Math.max(0.35, Math.min(1.0, 1.25 - distance / Math.max(6.0, this.valueRange.get() * 1.4))));
         String text = String.valueOf(v.light);
         m.pushMatrix();
         try {
            m.translate((float)this.point[0], (float)this.point[1]);
            m.scale(scale, scale);
            ctx.method_51433(mc.field_1772, text, -mc.field_1772.method_1727(text) / 2, -4, alpha << 24 | colorOf(v.light), true);
         } finally {
            m.popMatrix();
         }
      }
   }

   /** Fuer den Spieltest. */
   public String valueInfo() {
      int low = 99, high = -1;
      for (Value v : this.numbers) {
         low = Math.min(low, v.light);
         high = Math.max(high, v.light);
      }
      return this.numbers.size() + Lang.t(" Lichtwerte von ") + low + Lang.t(" bis ") + high;
   }

   private static String blockId(class_2248 block) {
      return class_7923.field_41175.method_10221(block).toString();
   }

   @Override
   public void renderHud(class_332 ctx) {
      if (!Projection.valid()) return;
      int thickness = this.lineWidth.getInt();
      for (int i = 0; i < this.lightBlocks.size(); i++) {
         int argb = 0xFF000000 | this.colors.get(i);
         Draw.box(ctx, this.lightBlocks.get(i), argb, thickness, true, true);
      }
      this.drawValues(ctx);
   }

   private void clearResults() {
      this.lightBlocks.clear();
      this.colors.clear();
   }

   @Override
   protected void onDisable() {
      this.resetScan();
   }

   @Override
   public void onWorldLeave() {
      this.resetScan();
   }

   private void resetScan() {
      this.scanner.stop();
      this.numbers = List.of();
      this.valueTimer = 0;
      this.pending.clear();
      this.completedOnce = false;
      this.timer = 0;
      this.pendingColors.clear();
      this.clearResults();
   }
}
