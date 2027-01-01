package dev.nightfall.modules;

import dev.nightfall.module.Category;
import dev.nightfall.module.Module;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.ModeSetting;
import dev.nightfall.module.setting.NumberSetting;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.class_746;

/**
 * Haelt das eigene Bild ruhig, waehrend Module zielen. Reine Anzeige: Der Spieler selbst dreht sich unveraendert,
 * nur die Kamera bekommt einen Versatz, der weich gegen null laeuft. Beim Setzen ist sie genau vor dem Klick am Ziel. Mausbewegungen kommen weiter sofort an.
 */
public final class CalmCamera extends Module {
   private static CalmCamera instance;
   private final ModeSetting mode = this.add(new ModeSetting("Kamera", "Weich mitdrehen", "Weich mitdrehen", "Stehen bleiben", "Normal"));
   private final NumberSetting softness = this.add(new NumberSetting("Dauer eines Schwenks (ms)", 110.0, 20.0, 600.0, 10.0));
   private final BoolSetting calmHand = this.add(new BoolSetting("Hand beim Wechsel nicht absenken", false));
   private float startYaw;
   private float startPitch;
   private boolean started;
   private float offsetYaw;
   private float offsetPitch;
   private int sinceTurn = 100;
   private int sinceSelect = 100;
   private int sinceExact = 100;
   private int sinceAim = 100;
   private boolean releaseNow;
   /** So viele Ticks bleiben, bis der Block gesetzt wird. */
   private int ticksLeft;
   private boolean moving;
   private final Path yawPath = new Path();
   private final Path pitchPath = new Path();

   public CalmCamera() {
      super("Ruhige Kamera", "Dein Bild springt nicht mehr, wenn Module zielen oder Items wechseln. Ändert nur deine Anzeige.", Category.VISUALS);
      if (instance == null) ClientTickEvents.START_CLIENT_TICK.register(client -> {
         if (instance != null) instance.beforeTick();
      });
      instance = this;
   }

   private void beforeTick() {
      class_746 me = mc.field_1724;
      this.started = me != null && this.running() && !me.method_5765() && !FreecamController.isActive() && !FreeLook.isActive();
      if (!this.started) {
         this.clear();
         return;
      }
      this.sinceAim++;
      if (SilentAim.on() && this.moving && (this.releaseNow || this.sinceTurn >= SilentAim.releaseTicks() && this.sinceAim >= SilentAim.releaseTicks()) && !TapCombo.anyRunning()) this.turnBack(me);
      this.releaseNow = false;
      this.startYaw = me.method_36454();
      this.startPitch = me.method_36455();
      this.sinceTurn++;
      this.sinceSelect++;
      this.sinceExact++;
   }

   /** Nach allen Modulen: Was sich in diesem Tick gedreht hat, kam nicht von der Maus. */
   public static void afterTick() {
      CalmCamera c = instance;
      if (c == null || !c.started) return;
      c.started = false;
      class_746 me = mc.field_1724;
      if (me == null || c.mode.is("Normal") && !SilentAim.on()) return;
      if (FreecamController.isActive() || FreeLook.isActive()) {
         c.clear();
         return;
      }
      float yaw = me.method_36454() - c.startYaw, pitch = me.method_36455() - c.startPitch;
      boolean exact = c.sinceExact == 0;
      double time = Math.max(25.0, c.ticksLeft * 50.0 - 8.0);
      if (Math.abs(yaw) < 0.01F && Math.abs(pitch) < 0.01F) {
         // Blick steht schon richtig, aber das Bild waere zu spaet da.
         if (exact && c.moving && c.yawPath.length - (System.nanoTime() - c.yawPath.start) / 1.0E6 > time) c.plan(c.offsetYaw, c.offsetPitch, time);
         return;
      }
      c.sinceTurn = 0;
      c.offsetYaw = wrap(c.offsetYaw - yaw);
      c.offsetPitch -= pitch;
      // Kleine Schwenks sind kuerzer als grosse. Vor dem Setzen zaehlt nur, dass das Bild rechtzeitig da ist.
      double angle = Math.hypot(c.offsetYaw, c.offsetPitch);
      double usual = c.softness.get() * (0.65 + 0.35 * Math.min(2.5, angle / 45.0));
      c.plan(c.offsetYaw, c.offsetPitch, exact ? Math.min(time, Math.max(usual, 60.0)) : usual);
      // Die Hand schwingt sonst der Drehung hinterher.
      me.field_3932 += yaw;
      me.field_3931 += yaw;
      me.field_3916 += pitch;
      me.field_3914 += pitch;
   }

   /** Wohin das Bild schaut, auch wenn der Spieler gerade woanders hinschaut. */
   static net.minecraft.class_243 view() {
      class_746 me = mc.field_1724;
      boolean own = active();
      return net.minecraft.class_243.method_1030(own ? pitch(me.method_36455()) : me.method_36455(), me.method_36454() + (own ? yaw() : 0.0F));
   }

   /** Fertig gezielt: im naechsten Tick schon zurueckdrehen. */
   static void release() {
      if (instance != null) instance.releaseNow = true;
   }

   private boolean running() {
      return this.isEnabled() || SilentAim.on();
   }

   /** Silent Aim ist fertig: Der Spieler schaut wieder genau dorthin, wo das Bild die ganze Zeit hingeschaut hat. */
   private void turnBack(class_746 me) {
      float yaw = this.offsetYaw, pitch = Math.max(-90.0F, Math.min(90.0F, me.method_36455() + this.offsetPitch)) - me.method_36455();
      me.method_36456(me.method_36454() + yaw);
      me.method_36457(me.method_36455() + pitch);
      me.field_5982 += yaw;
      me.field_6004 += pitch;
      me.field_3932 += yaw;
      me.field_3931 += yaw;
      me.field_3916 += pitch;
      me.field_3914 += pitch;
      this.clear();
   }

   private void clear() {
      this.moving = false;
      this.offsetYaw = 0.0F;
      this.offsetPitch = 0.0F;
   }

   private static float wrap(float angle) {
      return angle - 360.0F * Math.round(angle / 360.0F);
   }

   /** Pro Bild einmal, bevor yaw() und pitch() gelesen werden. */
   public static void frame() {
      CalmCamera c = instance;
      if (c == null || !c.running() || !c.moving) return;
      long now = System.nanoTime();
      if (SilentAim.on() || c.mode.is("Stehen bleiben") && c.sinceTurn < 8 && c.sinceExact >= 3) {
         // Bild steht, die Bewegung faengt erst danach an.
         c.yawPath.begin(c.offsetYaw, 0.0, c.softness.get(), now);
         c.pitchPath.begin(c.offsetPitch, 0.0, c.softness.get(), now);
         return;
      }
      c.offsetYaw = (float)c.yawPath.at(now);
      c.offsetPitch = (float)c.pitchPath.at(now);
      if (c.yawPath.done(now) && c.pitchPath.done(now)) c.clear();
   }

   /** Plant den Schwenk neu, ohne dass die laufende Bewegung ruckt. */
   private void plan(double yaw, double pitch, double milliseconds) {
      long now = System.nanoTime();
      double yawSpeed = this.moving ? this.yawPath.speed(now) : 0.0, pitchSpeed = this.moving ? this.pitchPath.speed(now) : 0.0;
      this.yawPath.begin(yaw, yawSpeed, milliseconds, now);
      // Hoch und runter ist etwas frueher fertig: Der Blick laeuft in einem leichten Bogen statt auf einer Schnur.
      this.pitchPath.begin(pitch, pitchSpeed, Math.max(20.0, milliseconds * 0.85), now);
      this.moving = true;
   }

   /** Laeuft sanft an, bremst sanft ab und ist nach genau length Millisekunden bei null. */
   private static final class Path {
      private double from;
      private double speed;
      private double length = 1.0;
      private long start;

      private void begin(double from, double speed, double length, long now) {
         this.from = from;
         // Mit viel Restschwung wuerde die Kurve ueber das Ziel hinausschiessen.
         double most = Math.abs(from) * 2.5 / length;
         this.speed = Math.max(-most, Math.min(most, speed));
         this.length = length;
         this.start = now;
      }

      private double part(long now) {
         return Math.max(0.0, Math.min(1.0, (now - this.start) / 1.0E6 / this.length));
      }

      private double at(long now) {
         double s = this.part(now), s3 = s * s * s;
         return this.from * (1.0 - s3 * (10.0 - 15.0 * s + 6.0 * s * s)) + this.speed * this.length * (s - s3 * (6.0 - 8.0 * s + 3.0 * s * s));
      }

      /** Grad pro Millisekunde. */
      private double speed(long now) {
         double s = this.part(now), s2 = s * s;
         return this.from * -30.0 * s2 * (1.0 - s) * (1.0 - s) / this.length + this.speed * (1.0 - s2 * (18.0 - 32.0 * s + 15.0 * s2));
      }

      private boolean done(long now) {
         return this.part(now) >= 1.0;
      }
   }

   public static boolean active() {
      CalmCamera c = instance;
      return c != null && c.running() && (c.offsetYaw != 0.0F || c.offsetPitch != 0.0F) && mc.method_1560() == mc.field_1724;
   }

   public static float yaw() {
      return instance.offsetYaw;
   }

   public static float pitch(float real) {
      return Math.max(-90.0F, Math.min(90.0F, real + instance.offsetPitch));
   }

   /** Gleich wird ein Block gesetzt: Die Kamera soll bis dahin genau auf ihn zeigen. */
   public static void exact(int ticksLeft) {
      if (instance == null) return;
      instance.sinceExact = 0;
      instance.ticksLeft = ticksLeft;
   }

   /** Ein Modul schaut gerade irgendwo hin, auch wenn es sich dafuer nicht drehen musste. */
   public static void aiming() {
      if (instance != null) instance.sinceAim = 0;
   }

   /** Ein Modul hat gerade den Slot gewechselt. */
   public static void selected() {
      if (instance != null) instance.sinceSelect = 0;
   }

   public static boolean handCalm() {
      CalmCamera c = instance;
      return c != null && (c.isEnabled() && c.calmHand.get() || SilentAim.calmHand()) && c.sinceSelect < 10;
   }

   @Override
   protected void onDisable() {
      this.clear();
   }

   @Override
   public void onWorldLeave() {
      this.clear();
   }
}
