package dev.nightfall.modules;

import dev.nightfall.module.ModuleManager;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.ColorSetting;
import dev.nightfall.module.setting.ModeSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.util.Lang;
import dev.nightfall.util.Projection;
import dev.nightfall.util.CombatUtil;
import dev.nightfall.util.Draw;
import dev.nightfall.util.EspShape;
import dev.nightfall.util.Theme;
import dev.nightfall.util.WorldFx;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.class_1304;
import net.minecraft.class_1309;
import net.minecraft.class_1799;
import net.minecraft.class_238;
import net.minecraft.class_332;
import org.joml.Matrix3x2fStack;
import net.minecraft.class_1297;
import net.minecraft.class_1657;
import net.minecraft.class_243;
import net.minecraft.class_4184;

import java.awt.Color;

/**
 * Player ESP: draws player tracers and information on nameplates, plus the
 * native Minecraft glowing outline. All effects are client-side only.
 */
public final class PlayerEsp extends EntityScanEsp {
   public final BoolSetting showHealth = this.add(new BoolSetting("Leben", true));
   public final BoolSetting showArmor = this.add(new BoolSetting("Ruestung", true));
   public final BoolSetting showPing = this.add(new BoolSetting("Ping", true));
   public final BoolSetting showDistance = this.add(new BoolSetting("Distanz im Namensschild", true));
   public final BoolSetting showHeldItem = this.add(new BoolSetting("Item in Hand", false));
   public final BoolSetting onlyInFront = this.add(new BoolSetting("Nur vor mir", true));

   public final BoolSetting glowOutline = this.add(new BoolSetting("Glow-Umrandung", true));
   public final BoolSetting throughWalls = this.add(new BoolSetting("Durch Waende", true));
   public final BoolSetting rainbow = this.add(new BoolSetting("Regenbogen", false));
   public final NumberSetting rainbowSpeed = this.add(new NumberSetting("Regenbogen-Tempo", 5.0, 1.0, 50.0, 1.0));
   public final NumberSetting glowRange = this.add(new NumberSetting("Glow-Reichweite (0 = unbegrenzt)", 0.0, 0.0, 1024.0, 8.0));
   public final ColorSetting glowColor = this.add(new ColorSetting("Glow-Farbe", 0xFF0050));

   private final BoolSetting glassBox = this.add(new BoolSetting("Glas-Box wie beim StorageESP", true));
   private final ModeSetting glassLook = this.add(new ModeSetting("Glas-Aussehen", "Glas", "Glas", "Ecken", "Nur Linien"));
   private final NumberSetting glassFill = this.add(new NumberSetting("Glas-Füllung", 0.22, 0.0, 1.0, 0.05));
   private final ModeSetting sign = this.add(new ModeSetting("Info-Schild", "Nur beim Anschauen", "Nur beim Anschauen", "Immer", "Aus"));
   private final double[] point = new double[2];
   /** Nur fuer den Spieltest: dort gibt es keine anderen Spieler. */
   public boolean mobsToo;

   public PlayerEsp() {
      super("Player ESP", "Spieler mit Tracern, Glow-Umrandung und Informationen anzeigen.", 256, 1024, 0xFF0050, 1);
      this.tracers.set(true);
      WorldFx.register("Player ESP", this::drawBoxes);
   }

   @Override
   protected int colorForEntity(class_1297 entity) {
      return entity instanceof class_1657 player && CombatUtil.isFriend(player) ? 0x55FF55 : super.colorForEntity(entity);
   }

   @Override
   protected boolean accept(class_1297 entity) {
      if (this.mobsToo && entity instanceof class_1309) return entity != mc.field_1724;
      return entity instanceof class_1657 && entity != mc.field_1724 && !entity.method_7325();
   }

   private boolean glass() {
      return this.glassBox.get() && this.style.is("3D");
   }

   /** Die Box kommt dann aus der Welt, hier bleibt nur der Tracer. */
   @Override
   protected void drawTarget(class_332 ctx, class_238 box, String label, int rgb) {
      if (!this.glass()) super.drawTarget(ctx, box, label, rgb);
      else if (this.tracers.get()) this.tracerTo(ctx, box, 0.0, 0.0, 0.0, this.argb(rgb), 1.0);
   }

   private void drawBoxes(WorldRenderContext context) {
      if (!this.isEnabled() || !this.glass() || mc.field_1687 == null) return;
      WorldFx fx = WorldFx.begin(context, true);
      if (fx == null) return;
      float delta = mc.method_61966().method_60637(false);
      double limit = this.range.get() * this.range.get();
      EspShape.Look look = new EspShape.Look(this.glassLook.is("Ecken"), true, this.glassLook.is("Nur Linien") ? 0.0 : this.glassFill.get() * (this.glassLook.is("Ecken") ? 0.6 : 1.0), 1.36);
      List<class_1297> shown = new ArrayList<>();
      for (class_1297 entity : mc.field_1687.method_18112())
         if (this.accept(entity) && entity.method_5649(fx.camX, fx.camY, fx.camZ) <= limit && (!this.visibleOnly.get() || Projection.canSeeFromCamera(mc, entity))) shown.add(entity);
      double x = fx.camX, y = fx.camY, z = fx.camZ;
      shown.sort(Comparator.comparingDouble((class_1297 e) -> e.method_5649(x, y, z)).reversed());
      for (class_1297 entity : shown) {
         EspShape shape = EspShape.box(Hitbox.boxAt(entity, delta).method_1014(0.02));
         shape.draw(fx, this.colorForEntity(entity), this.opacity.get(), look, shape.distance(fx));
      }
   }

   @Override
   public void renderHud(class_332 ctx) {
      super.renderHud(ctx);
      if (this.sign.is("Aus") || mc.field_1687 == null || mc.field_1724 == null || !Projection.valid()) return;
      class_1309 aimed = null;
      double best = Double.MAX_VALUE, limit = this.range.get() * this.range.get();
      for (class_1297 entity : mc.field_1687.method_18112()) {
         if (!(entity instanceof class_1309 living) || !this.accept(entity) || entity.method_5649(Projection.eyeX(), Projection.eyeY(), Projection.eyeZ()) > limit) continue;
         if (this.sign.is("Immer")) {
            this.drawSign(ctx, living);
            continue;
         }
         double off = EspShape.lookedAt(Hitbox.boxAt(entity, Projection.tickDelta()));
         if (off < 0.0 || off >= best) continue;
         best = off;
         aimed = living;
      }
      if (aimed != null) this.drawSign(ctx, aimed);
   }

   /** Name, Leben, Ruestungspunkte, Ping und Abstand, darunter Ruestung und was er in den Haenden hat. */
   private void drawSign(class_332 ctx, class_1309 who) {
      class_238 b = Hitbox.boxAt(who, Projection.tickDelta());
      double x = (b.field_1323 + b.field_1320) * 0.5, z = (b.field_1321 + b.field_1324) * 0.5;
      if (!Projection.project(x, b.field_1325 + 0.65, z, this.point)) return;
      float health = who.method_6032(), absorb = who.method_6067(), most = Math.max(1.0F, who.method_6063());
      String name = who.method_5477().getString(), life = String.format(java.util.Locale.ROOT, "%.0f", health) + (absorb > 0.0F ? "+" + Math.round(absorb) : "") + Lang.t(" HP");
      StringBuilder more = new StringBuilder();
      if (who.method_6096() > 0) more.append(who.method_6096()).append(Lang.t(" Rüstung  "));
      if (mc.method_1562() != null) {
         net.minecraft.class_640 entry = mc.method_1562().method_2871(who.method_5667());
         if (entry != null) more.append(entry.method_2959()).append(" ms  ");
      }
      more.append(Math.round(Math.sqrt(who.method_5649(Projection.eyeX(), Projection.eyeY(), Projection.eyeZ())))).append(" m");
      List<class_1799> items = new ArrayList<>();
      for (class_1304 slot : new class_1304[]{class_1304.field_6169, class_1304.field_6174, class_1304.field_6172, class_1304.field_6166, class_1304.field_6173, class_1304.field_6171})
         if (!who.method_6118(slot).method_7960()) items.add(who.method_6118(slot));
      int top = mc.field_1772.method_1727(name) + 8 + mc.field_1772.method_1727(life), width = Math.max(Math.max(top, mc.field_1772.method_1727(more.toString())), items.size() * 18 - 2) + 10;
      int tall = 24 + (items.isEmpty() ? 0 : 18);
      int accent = this.colorForEntity(who) & 0xFFFFFF;
      float part = Math.max(0.0F, Math.min(1.0F, health / most));
      int bar = part > 0.5F ? Theme.lerp(0xFFD23D, 0x4BE07A, (part - 0.5F) * 2.0F) : Theme.lerp(0xFF4B4B, 0xFFD23D, part * 2.0F);
      Matrix3x2fStack m = ctx.method_51448();
      double pixel = Math.max(1, mc.method_22683().method_4495());
      m.pushMatrix();
      try {
         m.translate((float)(Math.round(this.point[0] * pixel) / pixel), (float)(Math.round(Math.max(tall + 4.0, this.point[1]) * pixel) / pixel));
         float left = -width / 2.0F;
         Draw.rect(ctx, left + 1, -tall, left + width - 1, 0, 0xD012121A);
         Draw.rect(ctx, left, -tall + 1, left + 1, -1, 0xD012121A);
         Draw.rect(ctx, left + width - 1, -tall + 1, left + width, -1, 0xD012121A);
         // Lebensbalken statt Farbstreifen.
         Draw.rect(ctx, left + 2, -2, left + width - 2, 0, 0x60000000 | accent);
         Draw.rect(ctx, left + 2, -2, left + 2 + (width - 4) * part, 0, 0xFF000000 | bar);
         m.translate(left + 5, -tall + 3.0F);
         ctx.method_51433(mc.field_1772, name, 0, 0, 0xFF000000 | accent, true);
         ctx.method_51433(mc.field_1772, life, width - 10 - mc.field_1772.method_1727(life), 0, 0xFF000000 | bar, true);
         ctx.method_51433(mc.field_1772, more.toString(), 0, 10, 0xFFA9A9B8, true);
         for (int i = 0; i < items.size(); i++) {
            ctx.method_51427(items.get(i), i * 18, 20);
            if (items.get(i).method_7947() > 1) ctx.method_51433(mc.field_1772, String.valueOf(items.get(i).method_7947()), i * 18 + 9, 29, 0xFFFFFFFF, true);
         }
      } finally {
         m.popMatrix();
      }
   }

   public boolean shouldGlow(class_1297 entity) {
      if (!this.isEnabled() || !this.glowOutline.get() || mc.field_1724 == null || mc.field_1687 == null
         || entity == null || entity == mc.field_1724 || !(entity instanceof class_1657) || entity.method_7325()) {
         return false;
      }

      BaseFinder baseFinder = ModuleManager.get(BaseFinder.class);
      if (baseFinder.isFakeChunk(entity.method_31477() >> 4, entity.method_31479() >> 4)) {
         return false;
      }

      class_4184 camera = mc.field_1773.method_19418();
      class_243 cameraPos = camera != null && camera.method_19332()
         ? camera.method_71156()
         : mc.field_1724.method_33571();

      double maxDistance = this.glowRange.get();
      if (maxDistance > 0.0
         && entity.method_5649(cameraPos.field_1352, cameraPos.field_1351, cameraPos.field_1350) > maxDistance * maxDistance) {
         return false;
      }

      return this.throughWalls.get() || Projection.canSeeFromCamera(mc, entity);
   }

   public int outlineRgb() {
      if (this.rainbow.get()) {
         float cycleMs = 12000.0f / Math.max(1, this.rainbowSpeed.getInt());
         float hue = (System.currentTimeMillis() % (long) cycleMs) / cycleMs;
         return Color.HSBtoRGB(hue, 1.0f, 1.0f) & 0xFFFFFF;
      }
      return this.glowColor.rgb();
   }

   public static boolean shouldGlowLocal(class_1297 entity) {
      try {
         return ModuleManager.get(PlayerEsp.class).shouldGlow(entity);
      } catch (Throwable ignored) {
         return false;
      }
   }

   public static int colorFor(class_1297 entity, int fallback) {
      try {
         if (entity instanceof class_1657 player && CombatUtil.isFriend(player)) return 0x55FF55;
         PlayerEsp esp = ModuleManager.get(PlayerEsp.class);
         return esp.shouldGlow(entity) ? esp.outlineRgb() : fallback;
      } catch (Throwable ignored) {
         return fallback;
      }
   }
}
