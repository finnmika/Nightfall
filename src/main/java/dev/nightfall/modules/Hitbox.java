package dev.nightfall.modules;

import dev.nightfall.module.Category;
import dev.nightfall.module.Module;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.ColorSetting;
import dev.nightfall.module.setting.ModeSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.util.Draw;
import dev.nightfall.util.Projection;
import dev.nightfall.util.WorldFx;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.class_1297;
import net.minecraft.class_1309;
import net.minecraft.class_1657;
import net.minecraft.class_238;
import net.minecraft.class_243;
import net.minecraft.class_310;
import net.minecraft.class_332;

public class Hitbox extends Module {
   private static Hitbox instance;
   private static boolean registered;
   private final NumberSetting expansion = this.add(new NumberSetting("Hitbox-Erweiterung", 0.0, 0.0, 2.0, 0.05));
   private final NumberSetting range = this.add(new NumberSetting("Reichweite", 3.0, 1.0, 6.0, 0.1));
   private final ModeSetting display = this.add(new ModeSetting("Hitbox anzeigen", "Vanilla", "Vanilla", "Durch Wände", "Aus"));
   private final NumberSetting displayRange = this.add(new NumberSetting("Anzeige-Reichweite", 96.0, 4.0, 512.0, 4.0));
   private final ColorSetting lineColor = this.add(new ColorSetting("Rahmenfarbe", 0xFFFFFF));
   private final NumberSetting lineWidth = this.add(new NumberSetting("Rahmen-Dicke", 1.0, 0.5, 6.0, 0.25));
   private final BoolSetting players = this.add(new BoolSetting("Spieler anzeigen", true));
   private final BoolSetting mobs = this.add(new BoolSetting("Mobs anzeigen", true));
   private final BoolSetting others = this.add(new BoolSetting("Items und anderes anzeigen", false));
   private final BoolSetting eyeLine = this.add(new BoolSetting("Augenhöhe und Blickrichtung", false));
   private final BoolSetting realBox = this.add(new BoolSetting("Echte Hitbox zusätzlich", false));

   public Hitbox() {
      super("Hitbox", "Zeigt Hitboxen mit dem normalen weißen Minecraft-Rahmen auf jedem Server und kann die Ziel-Hitbox vergrößern.", Category.COMBAT);
      instance = this;
      if (!registered) {
         registered = true;
         WorldFx.register("Hitbox", Hitbox::renderWorld);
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
   private static class_238 boxAt(class_1297 entity, float delta) {
      double ox = (entity.field_6038 - entity.method_23317()) * (1.0 - delta);
      double oy = (entity.field_5971 - entity.method_23318()) * (1.0 - delta);
      double oz = (entity.field_5989 - entity.method_23321()) * (1.0 - delta);
      class_238 b = entity.method_5829();
      return new class_238(b.field_1323 + ox, b.field_1322 + oy, b.field_1321 + oz, b.field_1320 + ox, b.field_1325 + oy, b.field_1324 + oz);
   }

   private static void renderWorld(WorldRenderContext context) {
      Hitbox m = instance;
      if (m == null || !m.isEnabled() || !m.display.is("Vanilla")) return;
      WorldFx fx = WorldFx.begin(context);
      if (fx == null) return;
      float delta = class_310.method_1551().method_61966().method_60637(false);
      double limit = m.displayRange.get() * m.displayRange.get();
      int color = 0xFF000000 | m.lineColor.rgb();
      double width = m.lineWidth.get();
      for (class_1297 entity : mc.field_1687.method_18112()) {
         if (!m.shows(entity) || entity.method_5649(fx.camX, fx.camY, fx.camZ) > limit) continue;
         class_238 box = boxAt(entity, delta);
         double grow = m.allows(entity) ? m.getExpansion() : 0.0;
         fx.box(grow > 0.0 ? box.method_1014(grow) : box, width, color);
         if (grow > 0.0 && m.realBox.get()) fx.box(box, width, WorldFx.fade(color, 0.45));
         if (m.eyeLine.get() && entity instanceof class_1309) {
            double y = box.field_1322 + (entity.method_23320() - entity.method_23318());
            fx.box(new class_238(box.field_1323, y - 0.01, box.field_1321, box.field_1320, y + 0.01, box.field_1324), width, 0xFFFF0000);
            class_243 look = entity.method_5828(delta);
            double x = (box.field_1323 + box.field_1320) * 0.5, z = (box.field_1321 + box.field_1324) * 0.5;
            fx.screenLine(x, y, z, x + look.field_1352 * 2.0, y + look.field_1351 * 2.0, z + look.field_1350 * 2.0, width, 0xFF0000FF);
         }
      }
   }

   @Override
   public void renderHud(class_332 ctx) {
      if (!this.display.is("Durch Wände") || mc.field_1724 == null || mc.field_1687 == null || !Projection.valid()) return;
      double limit = this.displayRange.get() * this.displayRange.get();
      int color = 0xFF000000 | this.lineColor.rgb();
      for (class_1297 entity : mc.field_1687.method_18112()) {
         if (!this.shows(entity) || entity.method_5649(Projection.eyeX(), Projection.eyeY(), Projection.eyeZ()) > limit) continue;
         class_238 box = boxAt(entity, Projection.tickDelta());
         double grow = this.allows(entity) ? this.getExpansion() : 0.0;
         Draw.box(ctx, grow > 0.0 ? box.method_1014(grow) : box, color, Math.max(1, this.lineWidth.getInt()), true, true);
      }
   }
}
