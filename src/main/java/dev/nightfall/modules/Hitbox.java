package dev.nightfall.modules;

import dev.nightfall.module.Category;
import dev.nightfall.module.Module;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.ColorSetting;
import dev.nightfall.module.setting.ModeSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.util.WorldFx;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.class_1297;
import net.minecraft.class_1309;
import net.minecraft.class_1657;
import net.minecraft.class_238;
import net.minecraft.class_243;
import net.minecraft.class_310;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class Hitbox extends Module {
   private static Hitbox instance;
   private static boolean registered;
   private final NumberSetting expansion = this.add(new NumberSetting("Hitbox-Erweiterung", 0.0, 0.0, 2.0, 0.05));
   private final NumberSetting range = this.add(new NumberSetting("Reichweite", 3.0, 1.0, 6.0, 0.1));
   private final ModeSetting display = this.add(new ModeSetting("Hitbox anzeigen", "Durch Blöcke", "Durch Blöcke", "Nur sichtbar", "Aus"));
   private final NumberSetting displayRange = this.add(new NumberSetting("Anzeige-Reichweite", 96.0, 4.0, 512.0, 4.0));
   private final ColorSetting lineColor = this.add(new ColorSetting("Rahmenfarbe", 0xFFFFFF));
   private final NumberSetting lineWidth = this.add(new NumberSetting("Rahmen-Dicke", 1.0, 0.5, 6.0, 0.25));
   private final NumberSetting filling = this.add(new NumberSetting("Füllung", 0.12, 0.0, 0.6, 0.02));
   private final NumberSetting behind = this.add(new NumberSetting("Helligkeit hinter Blöcken", 0.9, 0.1, 1.0, 0.05));
   private final BoolSetting hurtRed = this.add(new BoolSetting("Bei Treffer rot", true));
   private final BoolSetting players = this.add(new BoolSetting("Spieler anzeigen", true));
   private final BoolSetting mobs = this.add(new BoolSetting("Mobs anzeigen", true));
   private final BoolSetting others = this.add(new BoolSetting("Items und anderes anzeigen", false));
   private final BoolSetting eyeLine = this.add(new BoolSetting("Augenhöhe und Blickrichtung", false));
   private final BoolSetting realBox = this.add(new BoolSetting("Echte Hitbox zusätzlich", false));

   public Hitbox() {
      super("Hitboxes", "Zeigt Hitboxen sauber und durch Blöcke hindurch, fest am Gegner, und kann die Ziel-Hitbox vergrößern.", Category.COMBAT);
      instance = this;
      if (!registered) {
         registered = true;
         WorldFx.register("Hitboxes", Hitbox::renderWorld);
      }
   }

   public double getExpansion() {
      return this.isEnabled() ? this.expansion.get() : 0.0;
   }

   public double getRange() {
      return this.range.get();
   }

   public boolean allows(class_1297 entity) {
      return entity instanceof class_1657 && entity != mc.field_1724;
   }

   public class_238 expandedBox(class_1297 entity) {
      return entity.method_5829().method_1014(this.getExpansion());
   }

   private boolean shows(class_1297 entity) {
      if (entity == mc.field_1724 || entity.method_31481()) return false;
      if (entity instanceof class_1657) return this.players.get() && !entity.method_7325();
      return entity instanceof class_1309 ? this.mobs.get() : this.others.get();
   }

   /** Hitbox an der weich berechneten Position des aktuellen Bildes. */
   static class_238 boxAt(class_1297 entity, float delta) {
      double ox = (entity.field_6038 - entity.method_23317()) * (1.0 - delta);
      double oy = (entity.field_5971 - entity.method_23318()) * (1.0 - delta);
      double oz = (entity.field_5989 - entity.method_23321()) * (1.0 - delta);
      class_238 b = entity.method_5829();
      return new class_238(b.field_1323 + ox, b.field_1322 + oy, b.field_1321 + oz, b.field_1320 + ox, b.field_1325 + oy, b.field_1324 + oz);
   }

   private static void renderWorld(WorldRenderContext context) {
      Hitbox m = instance;
      if (m == null || !m.isEnabled() || m.display.is("Aus")) return;
      WorldFx fx = WorldFx.begin(context);
      if (fx == null) return;
      float delta = class_310.method_1551().method_61966().method_60637(false);
      double limit = m.displayRange.get() * m.displayRange.get();
      List<class_1297> shown = new ArrayList<>();
      for (class_1297 entity : mc.field_1687.method_18112()) if (m.shows(entity) && entity.method_5649(fx.camX, fx.camY, fx.camZ) <= limit) shown.add(entity);
      if (shown.isEmpty()) return;
      // Von hinten nach vorne, damit nahe Hitboxen ueber fernen liegen.
      double cx = fx.camX, cy = fx.camY, cz = fx.camZ;
      shown.sort(Comparator.comparingDouble((class_1297 e) -> e.method_5649(cx, cy, cz)).reversed());
      if (m.display.is("Durch Blöcke")) {
         // Erst die ganze Box durch alles hindurch, danach der freie Teil noch einmal in voller Staerke.
         fx = WorldFx.begin(context, true);
         if (fx == null) return;
         for (class_1297 entity : shown) m.draw(fx, entity, delta, m.behind.get(), m.filling.get());
         fx = WorldFx.begin(context);
         if (fx == null) return;
         for (class_1297 entity : shown) m.draw(fx, entity, delta, 1.0, 0.0);
      } else {
         for (class_1297 entity : shown) m.draw(fx, entity, delta, 1.0, m.filling.get());
      }
   }

   private void draw(WorldFx fx, class_1297 entity, float delta, double alpha, double fill) {
      class_238 box = boxAt(entity, delta);
      boolean hurt = this.hurtRed.get() && entity instanceof class_1309 living && living.field_6235 > 0;
      int rgb = hurt ? 0xFF4040 : this.lineColor.rgb();
      double width = this.lineWidth.get(), grow = this.allows(entity) ? this.getExpansion() : 0.0;
      glass(fx, grow > 0.0 ? box.method_1014(grow) : box, rgb, alpha, fill, width);
      if (grow > 0.0 && this.realBox.get()) glass(fx, box, rgb, alpha * 0.45, 0.0, width);
      if (!this.eyeLine.get() || !(entity instanceof class_1309)) return;
      double y = box.field_1322 + (entity.method_23320() - entity.method_23318());
      int red = WorldFx.argb(0xFF0000, alpha), blue = WorldFx.argb(0x4060FF, alpha);
      fx.screenLine(box.field_1323, y, box.field_1321, box.field_1320, y, box.field_1321, width, red);
      fx.screenLine(box.field_1323, y, box.field_1324, box.field_1320, y, box.field_1324, width, red);
      fx.screenLine(box.field_1323, y, box.field_1321, box.field_1323, y, box.field_1324, width, red);
      fx.screenLine(box.field_1320, y, box.field_1321, box.field_1320, y, box.field_1324, width, red);
      class_243 look = entity.method_5828(delta);
      double x = (box.field_1323 + box.field_1320) * 0.5, z = (box.field_1321 + box.field_1324) * 0.5;
      fx.screenLine(x, y, z, x + look.field_1352 * 2.0, y + look.field_1351 * 2.0, z + look.field_1350 * 2.0, width, blue);
   }

   /** Box mit sauber geschlossenen Ecken, hinteren Kanten etwas schwaecher und leichter Fuellung. */
   static void glass(WorldFx fx, class_238 b, int rgb, double alpha, double fill, double width) {
      double x0 = b.field_1323, y0 = b.field_1322, z0 = b.field_1321, x1 = b.field_1320, y1 = b.field_1325, z1 = b.field_1324;
      boolean west = fx.camX < x0, east = fx.camX > x1, down = fx.camY < y0, up = fx.camY > y1, north = fx.camZ < z0, south = fx.camZ > z1;
      if (fill > 0.0) {
         int low = WorldFx.argb(rgb, alpha * fill), high = WorldFx.argb(rgb, alpha * fill * 0.5);
         if (north) fx.quad(x1, y0, z0, low, x0, y0, z0, low, x0, y1, z0, high, x1, y1, z0, high);
         if (south) fx.quad(x0, y0, z1, low, x1, y0, z1, low, x1, y1, z1, high, x0, y1, z1, high);
         if (west) fx.quad(x0, y0, z0, low, x0, y0, z1, low, x0, y1, z1, high, x0, y1, z0, high);
         if (east) fx.quad(x1, y0, z1, low, x1, y0, z0, low, x1, y1, z0, high, x1, y1, z1, high);
         if (up) fx.quad(x0, y1, z0, high, x0, y1, z1, high, x1, y1, z1, high, x1, y1, z0, high);
         if (down) fx.quad(x0, y0, z0, low, x1, y0, z0, low, x1, y0, z1, low, x0, y0, z1, low);
      }
      width *= 1.7;
      int dark = WorldFx.argb(0x000000, alpha * 0.45);
      boolean inside = !(west || east || down || up || north || south);
      double[] x = {x0, x1}, y = {y0, y1}, z = {z0, z1};
      boolean[] sx = {west, east}, sy = {down, up}, sz = {north, south};
      int front = WorldFx.argb(rgb, alpha), back = WorldFx.argb(rgb, alpha * 0.35);
      // 0: hintere Kanten, 1: dunkler Rand, damit man die Box auf hellem Grund sieht, 2: vordere Kanten.
      for (int pass = 0; pass < 3; pass++) {
         if (pass == 1 && !fx.seeThrough) continue;
         boolean near = pass > 0;
         double thick = pass == 1 ? width * 2.1 : width;
         int ink = pass == 0 ? back : pass == 1 ? dark : front;
         for (int i = 0; i < 2; i++) {
            for (int j = 0; j < 2; j++) {
               boolean a = inside || sy[i] || sz[j], c = inside || sx[i] || sz[j], d = inside || sx[i] || sy[j];
               if (a == near) edge(fx, x0, y[i], z[j], x1, y[i], z[j], thick, ink);
               if (c == near) edge(fx, x[i], y0, z[j], x[i], y1, z[j], thick, ink);
               if (d == near) edge(fx, x[i], y[j], z0, x[i], y[j], z1, thick, ink);
            }
         }
      }
   }

   /** Kante, an beiden Enden um die halbe Dicke verlaengert, damit in den Ecken keine Luecke bleibt. */
   private static void edge(WorldFx fx, double x0, double y0, double z0, double x1, double y1, double z1, double width, int color) {
      double mx = (x0 + x1) * 0.5 - fx.camX, my = (y0 + y1) * 0.5 - fx.camY, mz = (z0 + z1) * 0.5 - fx.camZ;
      double half = Math.max(0.0015, Math.sqrt(mx * mx + my * my + mz * mz) * 0.0022 * width) * 0.5;
      double dx = Math.signum(x1 - x0) * half, dy = Math.signum(y1 - y0) * half, dz = Math.signum(z1 - z0) * half;
      fx.screenLine(x0 - dx, y0 - dy, z0 - dz, x1 + dx, y1 + dy, z1 + dz, width, color);
   }
}
