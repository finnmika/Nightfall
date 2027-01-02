package dev.nightfall.modules;

import dev.nightfall.module.Category;
import dev.nightfall.module.FxSettings;
import dev.nightfall.module.Module;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.ColorSetting;
import dev.nightfall.module.setting.ModeSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.util.Theme;
import dev.nightfall.util.WorldFx;
import java.awt.Color;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.class_12249;
import net.minecraft.class_1657;
import net.minecraft.class_2338;
import net.minecraft.class_2394;
import net.minecraft.class_2398;
import net.minecraft.class_243;
import net.minecraft.class_4184;
import net.minecraft.class_4587;
import net.minecraft.class_4588;
import net.minecraft.class_4608;
import net.minecraft.class_2680;
import net.minecraft.class_761;
import org.joml.Matrix4f;

/**
 * JumpCircles: Beim Aufkommen (Landen) schlägt eine Aufprall-Animation um deine Füße ein:
 * Ein Ring aus drehenden Blöcken bricht ripple-artig aus dem Boden, schießt mit Überschwung nach
 * außen, springt wellenförmig hoch und runter und sinkt wieder weg. Dazu fliegen Trümmer-Würfel
 * in Bögen weg, und Schockwellen laufen über den Boden. Je höher der Fall, desto stärker der Aufprall.
 *
 * Alles in einer Datei: Modul, Landeerkennung und Renderer. Der Renderer registriert sich beim
 * Erzeugen des Moduls selbst (einmalig) für WorldRenderEvents.AFTER_ENTITIES; in Nightfall.java und
 * ModuleManager.java ist nichts weiter nötig (JumpCircles ist dort schon registriert).
 */
public final class JumpCircles extends Module {
   private static final int MAX_RINGS = 12;
   private static final double TWO_PI = Math.PI * 2.0;

   // Flächen eines Würfels als (sx, y, sz)-Ecken (0 = -half, 1 = +half), gleiche Windung wie HatsRenderer.
   private static final int[][] FACES = {
      {0, 0, 0, 0, 0, 1, 0, 1, 1, 0, 1, 0}, // -X
      {1, 0, 1, 1, 0, 0, 1, 1, 0, 1, 1, 1}, // +X
      {0, 0, 0, 1, 0, 0, 1, 0, 1, 0, 0, 1}, // unten
      {0, 1, 1, 1, 1, 1, 1, 1, 0, 0, 1, 0}, // oben
      {0, 0, 0, 0, 1, 0, 1, 1, 0, 1, 0, 0}, // -Z
      {1, 0, 1, 1, 1, 1, 0, 1, 1, 0, 0, 1}  // +Z
   };
   private static final float[] SHADE = {0.75F, 0.75F, 0.55F, 1.0F, 0.85F, 0.85F};

   private static JumpCircles instance;
   private static boolean rendererRegistered;

   private final NumberSetting radius = this.add(new NumberSetting("Radius", 0.8, 0.1, 12.0, 0.1));
   private final NumberSetting blocks = this.add(new NumberSetting("Blöcke", 16.0, 3.0, 150.0, 1.0));
   private final NumberSetting blockSize = this.add(new NumberSetting("Blockgröße", 0.12, 0.02, 1.5, 0.01));
   private final NumberSetting amplitude = this.add(new NumberSetting("Wellenhöhe", 0.5, 0.0, 6.0, 0.05));
   private final NumberSetting waves = this.add(new NumberSetting("Wellen", 2.0, 1.0, 12.0, 1.0));
   private final NumberSetting layers = this.add(new NumberSetting("Ringe", 2.0, 1.0, 10.0, 1.0));
   private final NumberSetting duration = this.add(new NumberSetting("Dauer (Sek.)", 1.6, 0.2, 10.0, 0.1));
   private final ModeSetting colorMode = this.add(new ModeSetting("Farbmodus", "Verlauf", "Verlauf", "Einfarbig", "Regenbogen"));
   private final ColorSetting color = this.add(new ColorSetting("Farbe", 11955455));
   private final ColorSetting color2 = this.add(new ColorSetting("Farbe 2", 3530960));
   private final BoolSetting debris = this.add(new BoolSetting("Trümmer", true));
   private final BoolSetting groundRing = this.add(new BoolSetting("Bodenring + Schockwelle", true));
   private final BoolSetting fallScaling = this.add(new BoolSetting("Fallhöhe skaliert", true));
   private final ModeSetting particles = this.add(new ModeSetting("Landungs-Partikel", "Eigene", "Eigene", "Aus", "Cloud", "Enchant", "Soul", "Flamme", "Herzen"));

   // --- Angehobene Bloecke unter dem Spieler
   private final BoolSetting ringBlocks = this.add(new BoolSetting("Ring aus kleinen Würfeln", true));
   private final ModeSetting liftMode = this.add(new ModeSetting("Blöcke anheben", "Landen + Stehen", "Aus", "Landen", "Stehen", "Landen + Stehen"));
   private final BoolSetting liftJump = this.add(new BoolSetting("Auch beim Abspringen", true));
   private final NumberSetting liftRadius = this.add(new NumberSetting("Anheben im Umkreis", 2.2, 0.0, 12.0, 0.1));
   private final NumberSetting liftHeight = this.add(new NumberSetting("Hubhöhe beim Landen", 0.45, 0.02, 4.0, 0.01));
   private final NumberSetting standHeight = this.add(new NumberSetting("Hubhöhe beim Stehen", 0.10, 0.0, 1.0, 0.01));
   private final NumberSetting liftTime = this.add(new NumberSetting("Hubdauer (Sek.)", 0.65, 0.1, 5.0, 0.05));
   private final NumberSetting liftDelay = this.add(new NumberSetting("Wellen-Verzögerung (Sek. pro Block)", 0.07, 0.0, 1.0, 0.01));
   private final BoolSetting liftReal = this.add(new BoolSetting("Echte Blöcke zeigen", true));
   private final ColorSetting glowColor = this.add(new ColorSetting("Block-Glow Farbe", 0x9B5CFF));
   private final ColorSetting glowColor2 = this.add(new ColorSetting("Block-Glow Farbe außen", 0x2BE3D0));
   private final BoolSetting glowRainbow = this.add(new BoolSetting("Block-Glow Regenbogen", false));
   private final NumberSetting glowStrength = this.add(new NumberSetting("Glow-Stärke", 0.8, 0.0, 1.0, 0.05));
   private final NumberSetting glowEdge = this.add(new NumberSetting("Glow-Kantendicke", 0.035, 0.0, 0.3, 0.005));
   private final NumberSetting glowWidth = this.add(new NumberSetting("Glow-Breite", 0.45, 0.0, 3.0, 0.05));
   private final NumberSetting glowHeight = this.add(new NumberSetting("Glow-Höhe", 0.6, 0.0, 6.0, 0.05));
   private final NumberSetting glowFill = this.add(new NumberSetting("Glow-Fläche", 0.25, 0.0, 1.0, 0.05));
   private final FxSettings fx = new FxSettings(this, "Eigene", "Raute", 0x9B5CFF, 0x2BE3D0, 0.08, 0.9, 2.5);
   private final Map<class_2338, Lift> lifts = new HashMap<>();
   private long lastLiftFrame;

   private static final class Lift {
      double stand;
      boolean standing;
      long start;
      double delay;
      double power;
      double distance;
   }

   private final List<Ring> rings = new ArrayList<>();
   private boolean wasOnGround = true;
   private int airTicks;
   private double peakY;

   /** Ein ausgelöster Aufprall: Position, Startzeit, Stärke (aus der Fallhöhe) und Trümmer-Daten. */
   private static final class Ring {
      final double x;
      final double y;
      final double z;
      final long startNanos;
      final double scale;
      final int debrisCount;
      final float[] dAngle;
      final float[] dSpeed;
      final float[] dVy;
      final float[] dSize;
      final float[] dSpin;

      Ring(double x, double y, double z, long startNanos, double scale) {
         this.x = x;
         this.y = y;
         this.z = z;
         this.startNanos = startNanos;
         this.scale = scale;
         this.debrisCount = 12 + (int)(scale * 8.0);
         this.dAngle = new float[this.debrisCount];
         this.dSpeed = new float[this.debrisCount];
         this.dVy = new float[this.debrisCount];
         this.dSize = new float[this.debrisCount];
         this.dSpin = new float[this.debrisCount];
         Random random = new Random(startNanos);
         for (int i = 0; i < this.debrisCount; i++) {
            this.dAngle[i] = (float)(random.nextDouble() * TWO_PI);
            this.dSpeed[i] = (float)((0.9 + random.nextDouble() * 1.6) * scale);
            this.dVy[i] = (float)((2.0 + random.nextDouble() * 2.2) * (0.8 + 0.3 * scale));
            this.dSize[i] = 0.025F + random.nextFloat() * 0.04F;
            this.dSpin[i] = (random.nextFloat() - 0.5F) * 14.0F;
         }
      }
   }

   public JumpCircles() {
      super("Jump Circles", "Hebt die Blöcke unter dir mit farbigem Glow an, dazu Ring, Trümmer und Schockwelle beim Landen (nur du siehst es).", Category.VISUALS);
      instance = this;
      if (!rendererRegistered) {
         rendererRegistered = true;
         WorldFx.register("Jump Circles", JumpCircles::renderWorld);
      }
   }

   // ------------------------------------------------------------------ Lifecycle

   @Override
   protected void onEnable() {
      this.reset();
   }

   @Override
   protected void onDisable() {
      this.reset();
   }

   @Override
   public void onWorldLeave() {
      this.reset();
   }

   private void reset() {
      this.rings.clear();
      this.lifts.clear();
      this.wasOnGround = true;
      this.airTicks = 0;
      this.peakY = 0.0;
   }

   // ------------------------------------------------------------------ Landeerkennung

   @Override
   public void onTick() {
      class_1657 player = mc.field_1724;
      if (player == null || mc.field_1687 == null) {
         this.reset();
         return;
      }

      long now = System.nanoTime();
      long lifetime = (long)(this.duration.get() * 1.0E9);
      this.rings.removeIf(ring -> now - ring.startNanos > lifetime);

      boolean onGround = player.method_24828();
      double y = player.method_23318();
      this.updateStanding(player, onGround);
      if (this.liftJump.get() && this.wasOnGround && !onGround && player.method_18798().field_1351 > 0.05) this.liftAround(player.method_23317(), y, player.method_23321(), 0.6);

      if (!onGround) {
         if (this.wasOnGround) {
            this.peakY = y;
            this.airTicks = 0;
         } else {
            this.peakY = Math.max(this.peakY, y);
            this.airTicks++;
         }
      } else if (!this.wasOnGround && this.airTicks >= 3) {
         // Aufkommen: kurze Hüpfer (Stufen, Treppen) ignorieren.
         double drop = Math.max(0.0, this.peakY - y);
         double scale = this.fallScaling.get() ? Math.max(0.75, Math.min(1.7, 0.75 + drop * 0.2)) : 1.0;
         this.spawn(player.method_23317(), y, player.method_23321(), scale);
         this.airTicks = 0;
      }

      this.wasOnGround = onGround;
   }

   private void spawn(double x, double y, double z, double scale) {
      if (this.rings.size() >= MAX_RINGS) {
         this.rings.remove(0);
      }
      this.rings.add(new Ring(x, y, z, System.nanoTime(), scale));
      if (this.liftMode.get().startsWith("Landen")) this.liftAround(x, y, z, scale);
      this.spawnParticles(x, y, z, scale);
   }

   private void spawnParticles(double x, double y, double z, double scale) {
      String mode = this.particles.get();
      if ("Aus".equals(mode)) {
         return;
      }
      if ("Eigene".equals(mode)) {
         int n = (int)(28 * scale);
         for (int i = 0; i < n; i++) {
            double angle = TWO_PI * i / n, force = (1.6 + Math.random() * 1.4) * scale;
            this.fx.spawn(x + Math.cos(angle) * 0.35, y + 0.08, z + Math.sin(angle) * 0.35, Math.cos(angle) * force, 1.2 + Math.random() * 1.8, Math.sin(angle) * force, i / (double)n, 1.0);
         }
         return;
      }

      class_2394 particle = switch (mode) {
         case "Enchant" -> class_2398.field_11215;
         case "Soul" -> class_2398.field_23114;
         case "Flamme" -> class_2398.field_11240;
         case "Herzen" -> class_2398.field_11201;
         default -> class_2398.field_11204;
      };

      for (int i = 0; i < 18; i++) {
         double angle = TWO_PI * i / 18.0;
         double r = this.radius.get() * scale;
         mc.field_1713.method_3056(particle, x + Math.cos(angle) * r, y + 0.08, z + Math.sin(angle) * r, Math.cos(angle) * 0.025, 0.025, Math.sin(angle) * 0.025);
      }
   }

   // ------------------------------------------------------------------ Angehobene Blöcke

   private static boolean solid(class_2338 pos) {
      return !mc.field_1687.method_8320(pos).method_26220(mc.field_1687, pos).method_1110();
   }

   /** Oberster fester Block in dieser Spalte, hoechstens zwei Bloecke unter oder einen ueber den Fuessen. */
   private static class_2338 surface(int x, double feet, int z) {
      int base = (int)Math.floor(feet - 0.01);
      for (int dy = 1; dy >= -2; dy--) {
         class_2338 pos = new class_2338(x, base + dy, z);
         if (solid(pos) && !solid(pos.method_10084())) return pos;
      }
      return null;
   }

   private void updateStanding(class_1657 player, boolean onGround) {
      for (Lift lift : this.lifts.values()) lift.standing = false;
      if (!onGround || !this.liftMode.get().endsWith("Stehen")) return;
      double half = 0.29;
      for (int i = 0; i < 4; i++) {
         class_2338 pos = surface((int)Math.floor(player.method_23317() + (i % 2 == 0 ? -half : half)), player.method_23318(),
            (int)Math.floor(player.method_23321() + (i < 2 ? -half : half)));
         if (pos != null) this.lifts.computeIfAbsent(pos, key -> new Lift()).standing = true;
      }
   }

   private void liftAround(double x, double y, double z, double power) {
      double radius = this.liftRadius.get();
      int r = (int)Math.ceil(radius);
      int cx = (int)Math.floor(x), cz = (int)Math.floor(z);
      long now = System.nanoTime();
      for (int dx = -r; dx <= r; dx++) {
         for (int dz = -r; dz <= r; dz++) {
            // Abstand zum Rand des Blocks: der Block unter den Fuessen hat immer 0.
            double ex = Math.max(0.0, Math.abs(cx + dx + 0.5 - x) - 0.5), ez = Math.max(0.0, Math.abs(cz + dz + 0.5 - z) - 0.5);
            double distance = Math.sqrt(ex * ex + ez * ez);
            if (distance > radius) continue;
            class_2338 pos = surface(cx + dx, y, cz + dz);
            if (pos == null) continue;
            Lift lift = this.lifts.computeIfAbsent(pos, key -> new Lift());
            lift.start = now;
            lift.distance = distance;
            lift.delay = distance * this.liftDelay.get();
            lift.power = power * (1.0 - 0.75 * distance / (radius + 0.6));
         }
      }
   }

   /** Anzahl gerade angehobener Bloecke, fuer den Spieltest. */
   public int liftedBlocks() {
      return this.lifts.size();
   }

   private int glowColor(double mix) {
      if (this.glowRainbow.get()) return Color.HSBtoRGB((float)(System.nanoTime() / 5.0E9 % 1.0 + mix * 0.4), 0.8F, 1.0F) & 0xFFFFFF;
      return Theme.lerp(this.glowColor.rgb(), this.glowColor2.rgb(), (float)mix) & 0xFFFFFF;
   }

   private void renderLifts(WorldRenderContext context) {
      long now = System.nanoTime();
      double dt = Math.min(0.1, Math.max(0.0, (now - this.lastLiftFrame) / 1.0E9));
      this.lastLiftFrame = now;
      if (this.lifts.isEmpty() || context.matrices() == null || context.consumers() == null || mc.field_1687 == null) return;
      class_4184 camera = mc.field_1773.method_19418();
      if (camera == null) return;
      class_243 eye = camera.method_71156();
      double time = this.liftTime.get(), radius = this.liftRadius.get() + 0.6;
      Map<class_2338, double[]> visible = new HashMap<>();
      for (Iterator<Map.Entry<class_2338, Lift>> it = this.lifts.entrySet().iterator(); it.hasNext();) {
         Map.Entry<class_2338, Lift> entry = it.next();
         Lift lift = entry.getValue();
         // Abgebaut, gesprengt oder nicht mehr geladen: ohne Block gibt es nichts anzuheben.
         if (!solid(entry.getKey())) {
            it.remove();
            continue;
         }
         lift.stand += ((lift.standing ? 1.0 : 0.0) - lift.stand) * (1.0 - Math.exp(-10.0 * dt));
         double t = lift.start == 0L ? 1.0 : ((now - lift.start) / 1.0E9 - lift.delay) / time;
         double hump = t <= 0.0 || t >= 1.0 ? 0.0 : Math.sin(Math.PI * Math.pow(t, 0.75)) * lift.power;
         if (t >= 1.0 && !lift.standing && lift.stand < 0.01) {
            it.remove();
            continue;
         }
         double up = hump * this.liftHeight.get() + lift.stand * this.standHeight.get();
         double shine = Math.min(1.0, Math.max(hump, lift.stand));
         if (shine > 0.01) visible.put(entry.getKey(), new double[]{up, shine, Math.min(1.0, lift.distance / radius)});
      }
      if (visible.isEmpty()) return;

      // Zuerst die echten Bloecke, danach der Glow: beide benutzen verschiedene Zeichen-Ebenen.
      if (this.liftReal.get()) {
         class_4587 matrices = context.matrices();
         for (Map.Entry<class_2338, double[]> entry : visible.entrySet()) {
            class_2338 pos = entry.getKey();
            class_2680 state = mc.field_1687.method_8320(pos);
            if (state.method_26215()) continue;
            matrices.method_22903();
            try {
               matrices.method_22904(pos.method_10263() + 0.5 - eye.field_1352, pos.method_10264() + 0.5 + entry.getValue()[0] - eye.field_1351, pos.method_10260() + 0.5 - eye.field_1350);
               matrices.method_22905(1.003F, 1.003F, 1.003F);
               matrices.method_22904(-0.5, -0.5, -0.5);
               mc.method_1541().method_3353(state, matrices, context.consumers(), class_761.method_23794(mc.field_1687, pos.method_10084()), class_4608.field_21444);
            } finally {
               matrices.method_22909();
            }
         }
      }
      WorldFx fx = WorldFx.begin(context);
      if (fx == null || this.glowStrength.get() <= 0.0) return;
      double strength = this.glowStrength.get(), edge = this.glowEdge.get(), wide = this.glowWidth.get(), high = this.glowHeight.get();
      for (Map.Entry<class_2338, double[]> entry : visible.entrySet()) {
         class_2338 pos = entry.getKey();
         double[] v = entry.getValue();
         double x = pos.method_10263(), z = pos.method_10260();
         double top = pos.method_10264() + mc.field_1687.method_8320(pos).method_26220(mc.field_1687, pos).method_1107().field_1325 + v[0] + 0.006;
         double base = pos.method_10264() + 1.0 + 0.012;
         int rgb = this.glowColor(v[2]);
         double shine = v[1] * strength;
         int line = WorldFx.argb(Theme.lerp(rgb, 0xFFFFFF, 0.45F), shine), soft = WorldFx.argb(rgb, shine * 0.55), none = rgb;
         int fill = WorldFx.argb(rgb, shine * this.glowFill.get());
         if (this.glowFill.get() > 0.0) fx.floor(x, z, x + 1.0, z + 1.0, top, fill, fill, fill, fill);
         for (int side = 0; side < 4; side++) {
            double nx = side == 0 ? 1.0 : side == 1 ? -1.0 : 0.0, nz = side == 2 ? 1.0 : side == 3 ? -1.0 : 0.0;
            // Zwischen zwei gleich hohen Nachbarn keine Kante: so leuchtet die Gruppe als eine Form.
            double[] neighbour = visible.get(new class_2338(pos.method_10263() + (int)nx, pos.method_10264(), pos.method_10260() + (int)nz));
            if (neighbour != null && neighbour[0] > v[0] - 0.03) continue;
            double cx = x + 0.5 + nx * 0.5, cz = z + 0.5 + nz * 0.5, tx = nz * 0.5, tz = nx * 0.5;
            double x0 = cx - tx, z0 = cz - tz, x1 = cx + tx, z1 = cz + tz;
            if (edge > 0.0) fx.line(x0, top, z0, x1, top, z1, edge, line, line);
            if (high > 0.0) fx.wall(x0, z0, x1, z1, top, top + high * v[1], soft, none);
            fx.wall(x0 + nx * 0.004, z0 + nz * 0.004, x1 + nx * 0.004, z1 + nz * 0.004, top - Math.max(0.15, v[0]), top, none, soft);
            if (wide > 0.0) {
               double ox = nx * wide, oz = nz * wide;
               fx.quad(x0, base, z0, soft, x1, base, z1, soft, x1 + ox, base, z1 + oz, none, x0 + ox, base, z0 + oz, none);
               fx.quad(x0 + ox, base, z0 + oz, none, x1 + ox, base, z1 + oz, none, x1, base, z1, soft, x0, base, z0, soft);
            }
         }
      }
   }

   // ------------------------------------------------------------------ Rendering

   private static double easeOutBack(double x) {
      double c1 = 1.70158;
      double c3 = c1 + 1.0;
      double t = x - 1.0;
      return 1.0 + c3 * t * t * t + c1 * t * t;
   }

   private int blockColor(int index, int count, double angle, long now) {
      String mode = this.colorMode.get();
      if ("Regenbogen".equals(mode)) {
         float hue = (float)(((double)index / count + now * 2.5E-10) % 1.0);
         return Color.HSBtoRGB(hue, 0.75F, 1.0F) & 0xFFFFFF;
      }
      if ("Einfarbig".equals(mode)) {
         return this.color.rgb();
      }
      float mix = (float)(0.5 + 0.5 * Math.sin(angle * 2.0));
      return Theme.lerp(this.color.rgb(), this.color2.rgb(), mix);
   }

   private static void renderWorld(WorldRenderContext context) {
      JumpCircles m = instance;
      if (m != null && m.isEnabled()) m.renderLifts(context);
      if (m == null || !m.isEnabled() || m.rings.isEmpty() || !m.ringBlocks.get()) {
         return;
      }
      if (mc.field_1687 == null || mc.field_1724 == null || context.matrices() == null || context.consumers() == null) {
         return;
      }

      class_4184 camera = mc.field_1773.method_19418();
      if (camera == null) return;
      class_243 cameraPos = camera.method_71156();
      class_4587 matrices = context.matrices();
      class_4588 fills = context.consumers().method_73477(class_12249.method_76019());

      long now = System.nanoTime();
      double durationSec = m.duration.get();
      double lifetime = durationSec * 1.0E9;
      int layerCount = m.layers.getInt();
      double amp = m.amplitude.get();
      int baseBlocks = m.blocks.getInt();
      int waveCount = m.waves.getInt();
      double baseRadius = m.radius.get();
      double blockSize = m.blockSize.get();
      boolean ground = m.groundRing.get();
      boolean debris = m.debris.get();
      int primary = m.color.rgb();

      matrices.method_22903();
      matrices.method_22904(-cameraPos.field_1352, -cameraPos.field_1351, -cameraPos.field_1350);
      Matrix4f matrix = matrices.method_23760().method_23761();
      try {
         for (Ring ring : m.rings) {
            double age = (now - ring.startNanos) / lifetime;
            if (age < 0.0 || age >= 1.0) {
               continue;
            }

            for (int layer = 0; layer < layerCount; layer++) {
               double delay = layer * 0.10;
               double la = (age - delay) / (1.0 - delay);
               if (la <= 0.0 || la >= 1.0) {
                  continue;
               }

               double out = easeOutBack(Math.min(1.0, la * 1.5));
               double ringRadius = baseRadius * ring.scale * (1.0 + 0.6 * layer) * (0.15 + 0.85 * out);
               int n = baseBlocks + layer * 6;
               float alpha = (float)(0.95 * Math.min(1.0, (1.0 - la) * 3.0));
               double dir = layer % 2 == 0 ? 1.0 : -1.0;
               double spin = la * 1.4 * dir;
               double phase = la * durationSec * TWO_PI * 0.9;

               if (ground) {
                  drawBand(matrix, fills, ring.x, ring.y + 0.02, ring.z, ringRadius, 0.035 * (1.0 - la) + 0.01, primary, alpha * 0.8F);
                  if (layer == 0) {
                     // Schockwelle: dünner heller Ring, läuft schnell nach außen und wird dabei schmaler.
                     double shock = baseRadius * ring.scale * (0.5 + 1.8 * (1.0 - Math.pow(1.0 - la, 2.0)));
                     drawBand(matrix, fills, ring.x, ring.y + 0.025, ring.z, shock, 0.03 * (1.0 - la) + 0.003, Theme.lerp(primary, 0xFFFFFF, 0.55F), alpha);
                     drawImpactRunes(fills, matrix, ring.x, ring.y + 0.034, ring.z, ringRadius, la, primary, alpha);
                  }
               }

               for (int i = 0; i < n; i++) {
                  double angle = TWO_PI * i / n + spin;
                  // Ripple: die Blöcke brechen nacheinander rund um den Ring aus dem Boden.
                  double stagger = 0.20 * i / n;
                  double bt = Math.max(0.0, Math.min(1.0, (la - stagger) / 0.75));
                  if (bt <= 0.0) {
                     continue;
                  }

                  double bounce = 4.0 * bt * (1.0 - bt);
                  double wave = 0.5 + 0.5 * Math.sin(phase - angle * waveCount);
                  double lift = amp * ring.scale * bounce * (0.55 + 0.45 * wave);
                  double half = blockSize * Math.min(1.0, Math.min(bt * 6.0, (1.0 - la) * 4.0));
                  if (half <= 0.002) {
                     continue;
                  }

                  double x = ring.x + Math.cos(angle) * ringRadius;
                  double z = ring.z + Math.sin(angle) * ringRadius;
                  double y = ring.y + half + lift;
                  double yaw = i * 0.7 + la * 5.0 * dir;

                  int rgb = m.blockColor(i, n, angle, now);
                  // Je höher der Block gerade ist, desto heller leuchtet er.
                  float glow = (float)Math.min(1.0, lift / (amp * ring.scale + 1.0E-6)) * 0.35F;
                  rgb = Theme.lerp(rgb, 0xFFFFFF, glow);
                  drawBlock(fills, matrix, x, y, z, half, yaw, rgb, alpha);
               }
            }

            if (debris) {
               double t = age * durationSec;
               float alpha = (float)(0.95 * Math.min(1.0, (1.0 - age) * 3.0));
               double shrink = Math.min(1.0, (1.0 - age) * 3.0);
               for (int i = 0; i < ring.debrisCount; i++) {
                  double hr = ring.dSpeed[i] * t * (1.0 - 0.25 * t);
                  double dy = ring.dVy[i] * t - 4.9 * t * t;
                  if (dy < 0.0) {
                     continue;
                  }
                  double x = ring.x + Math.cos(ring.dAngle[i]) * (0.15 + hr);
                  double z = ring.z + Math.sin(ring.dAngle[i]) * (0.15 + hr);
                  double half = ring.dSize[i] * shrink;
                  int rgb = Theme.lerp(m.blockColor(i, ring.debrisCount, ring.dAngle[i], now), 0xFFFFFF, 0.3F);
                  double previousT = Math.max(0.0, t - 0.075);
                  double previousRadius = ring.dSpeed[i] * previousT * (1.0 - 0.25 * previousT);
                  double previousY = ring.dVy[i] * previousT - 4.9 * previousT * previousT;
                  if (previousY >= 0.0 && alpha > 0.02F) {
                     double tx = ring.x + Math.cos(ring.dAngle[i]) * (0.15 + previousRadius);
                     double tz = ring.z + Math.sin(ring.dAngle[i]) * (0.15 + previousRadius);
                     double ty = ring.y + 0.05 + previousY;
                     drawDebrisTrail(fills, matrix, tx, ty, tz, x, ring.y + 0.05 + dy, z,
                        ring.dAngle[i], half, rgb, alpha * 0.28F);
                  }
                  drawBlock(fills, matrix, x, ring.y + 0.05 + dy, z, half, ring.dSpin[i] * t, rgb, alpha);
               }
            }
         }
      } finally {
         matrices.method_22909();
      }
   }

   /** Feine, mit dem Hauptring mitlaufende Markierungen im Stil eines kalibrierten Runenkreises. */
   private static void drawImpactRunes(class_4588 out, Matrix4f matrix, double cx, double cy, double cz,
                                       double radius, double progress, int rgb, float alpha) {
      double fade = Math.pow(1.0 - progress, 0.9);
      for (int i = 0; i < 24; i++) {
         double angle = TWO_PI * i / 24.0 + progress * (i % 2 == 0 ? 0.08 : -0.08);
         double inner = radius + (i % 3 == 0 ? -0.13 : -0.09);
         double outer = radius + (i % 3 == 0 ? 0.14 : 0.08);
         double width = (i % 3 == 0 ? 0.013 : 0.008) * fade;
         double ca = Math.cos(angle), sa = Math.sin(angle);
         float r = (rgb >> 16 & 255) / 255.0F;
         float g = (rgb >> 8 & 255) / 255.0F;
         float b = (rgb & 255) / 255.0F;
         float a = alpha * (float)(0.34 * fade);
         double ix = cx + ca * inner, iz = cz + sa * inner;
         double ox = cx + ca * outer, oz = cz + sa * outer;
         double nx = -sa * width, nz = ca * width;
         vertex(out, matrix, r, g, b, a, (float)(ix - nx), (float)cy, (float)(iz - nz));
         vertex(out, matrix, r, g, b, a, (float)(ox - nx), (float)cy, (float)(oz - nz));
         vertex(out, matrix, r, g, b, a, (float)(ox + nx), (float)cy, (float)(oz + nz));
         vertex(out, matrix, r, g, b, a, (float)(ix + nx), (float)cy, (float)(iz + nz));
         if (i % 3 == 0) {
            drawBlock(out, matrix, cx + ca * (outer + 0.035), cy + 0.012, cz + sa * (outer + 0.035),
               0.018 * fade, angle + Math.PI / 4.0, Theme.lerp(rgb, 0xFFFFFF, 0.55F), a * 0.9F);
         }
      }
   }

   private static void drawDebrisTrail(class_4588 out, Matrix4f matrix,
                                       double x0, double y0, double z0, double x1, double y1, double z1,
                                       double angle, double half, int rgb, float alpha) {
      double sideX = -Math.sin(angle) * Math.max(0.006, half * 0.55);
      double sideZ = Math.cos(angle) * Math.max(0.006, half * 0.55);
      float r = (rgb >> 16 & 255) / 255.0F;
      float g = (rgb >> 8 & 255) / 255.0F;
      float b = (rgb & 255) / 255.0F;
      vertex(out, matrix, r, g, b, alpha * 0.12F, (float)(x0 + sideX), (float)y0, (float)(z0 + sideZ));
      vertex(out, matrix, r, g, b, alpha * 0.12F, (float)(x0 - sideX), (float)y0, (float)(z0 - sideZ));
      vertex(out, matrix, r, g, b, alpha, (float)(x1 - sideX * 0.20), (float)(y1 - 0.008), (float)(z1 - sideZ * 0.20));
      vertex(out, matrix, r, g, b, alpha, (float)(x1 + sideX * 0.20), (float)(y1 - 0.008), (float)(z1 + sideZ * 0.20));
   }

   /** Flaches Band (Ring) auf dem Boden, beide Windungen, damit es von oben und unten sichtbar ist. */
   private static void drawBand(
      Matrix4f matrix, class_4588 consumer, double cx, double cy, double cz, double radius, double halfWidth, int rgb, float alpha
   ) {
      float red = (rgb >> 16 & 0xFF) / 255.0F;
      float green = (rgb >> 8 & 0xFF) / 255.0F;
      float blue = (rgb & 0xFF) / 255.0F;
      double inner = Math.max(0.01, radius - halfWidth);
      double outer = radius + halfWidth;
      int segments = Math.max(24, Math.min(96, (int)(radius * 40.0)));
      float y = (float)cy;

      for (int i = 0; i < segments; i++) {
         double a0 = TWO_PI * i / segments;
         double a1 = TWO_PI * (i + 1) / segments;
         float ix0 = (float)(cx + Math.cos(a0) * inner);
         float iz0 = (float)(cz + Math.sin(a0) * inner);
         float ox0 = (float)(cx + Math.cos(a0) * outer);
         float oz0 = (float)(cz + Math.sin(a0) * outer);
         float ox1 = (float)(cx + Math.cos(a1) * outer);
         float oz1 = (float)(cz + Math.sin(a1) * outer);
         float ix1 = (float)(cx + Math.cos(a1) * inner);
         float iz1 = (float)(cz + Math.sin(a1) * inner);
         vertex(consumer, matrix, red, green, blue, alpha, ix0, y, iz0);
         vertex(consumer, matrix, red, green, blue, alpha, ox0, y, oz0);
         vertex(consumer, matrix, red, green, blue, alpha, ox1, y, oz1);
         vertex(consumer, matrix, red, green, blue, alpha, ix1, y, iz1);
         vertex(consumer, matrix, red, green, blue, alpha, ix1, y, iz1);
         vertex(consumer, matrix, red, green, blue, alpha, ox1, y, oz1);
         vertex(consumer, matrix, red, green, blue, alpha, ox0, y, oz0);
         vertex(consumer, matrix, red, green, blue, alpha, ix0, y, iz0);
      }
   }

   /** Um die Y-Achse gedrehter Würfel mit Flächen-Schattierung (Oberseite hell, Unterseite dunkel). */
   private static void drawBlock(class_4588 consumer, Matrix4f matrix, double cx, double cy, double cz, double half, double yaw, int rgb, float alpha) {
      float red = (rgb >> 16 & 0xFF) / 255.0F;
      float green = (rgb >> 8 & 0xFF) / 255.0F;
      float blue = (rgb & 0xFF) / 255.0F;
      double cs = Math.cos(yaw);
      double sn = Math.sin(yaw);

      double pitch = Math.sin(yaw * 0.71) * 0.52;
      double roll = Math.cos(yaw * 0.63) * 0.46;
      double cp = Math.cos(pitch), sp = Math.sin(pitch);
      double cr = Math.cos(roll), sr = Math.sin(roll);

      for (int f = 0; f < 6; f++) {
         int[] face = FACES[f];
         float shade = SHADE[f];
         for (int v = 0; v < 4; v++) {
            double dx = face[v * 3] == 1 ? half : -half;
            double dy = face[v * 3 + 1] == 1 ? half : -half;
            double dz = face[v * 3 + 2] == 1 ? half : -half;
            double pitchedY = dy * cp - dz * sp;
            double pitchedZ = dy * sp + dz * cp;
            double rolledX = dx * cr - pitchedY * sr;
            double rolledY = dx * sr + pitchedY * cr;
            float px = (float)(cx + rolledX * cs - pitchedZ * sn);
            float py = (float)(cy + rolledY);
            float pz = (float)(cz + rolledX * sn + pitchedZ * cs);
            vertex(consumer, matrix, red * shade, green * shade, blue * shade, alpha, px, py, pz);
         }
      }
   }

   private static void vertex(class_4588 consumer, Matrix4f matrix, float red, float green, float blue, float alpha, float x, float y, float z) {
      consumer.method_22918(matrix, x, y, z).method_22915(red, green, blue, alpha);
   }
}