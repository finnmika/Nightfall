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
 * nur die Kamera bekommt einen Versatz, der weich gegen null laeuft. Mausbewegungen kommen weiter sofort an.
 */
public final class CalmCamera extends Module {
   private static CalmCamera instance;
   private final ModeSetting mode = this.add(new ModeSetting("Kamera", "Weich mitdrehen", "Weich mitdrehen", "Stehen bleiben", "Normal"));
   private final NumberSetting softness = this.add(new NumberSetting("Weichheit (ms)", 120.0, 20.0, 600.0, 10.0));
   private final BoolSetting calmHand = this.add(new BoolSetting("Hand beim Wechsel nicht absenken", false));
   private float startYaw;
   private float startPitch;
   private boolean started;
   private float offsetYaw;
   private float offsetPitch;
   private int sinceTurn = 100;
   private int sinceSelect = 100;
   private int sinceExact = 100;
   private long lastFrame;

   public CalmCamera() {
      super("Ruhige Kamera", "Dein Bild springt nicht mehr, wenn Module zielen oder Items wechseln. Ändert nur deine Anzeige.", Category.VISUALS);
      if (instance == null) ClientTickEvents.START_CLIENT_TICK.register(client -> {
         if (instance != null) instance.beforeTick();
      });
      instance = this;
   }

   private void beforeTick() {
      class_746 me = mc.field_1724;
      this.started = me != null && this.isEnabled() && !me.method_5765() && !FreecamController.isActive() && !FreeLook.isActive();
      if (!this.started) {
         this.clear();
         return;
      }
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
      if (me == null || c.mode.is("Normal")) return;
      if (FreecamController.isActive() || FreeLook.isActive()) {
         c.clear();
         return;
      }
      float yaw = me.method_36454() - c.startYaw, pitch = me.method_36455() - c.startPitch;
      if (Math.abs(yaw) < 0.01F && Math.abs(pitch) < 0.01F) return;
      c.sinceTurn = 0;
      c.offsetYaw = wrap(c.offsetYaw - yaw);
      c.offsetPitch -= pitch;
      // Die Hand schwingt sonst der Drehung hinterher.
      me.field_3932 += yaw;
      me.field_3931 += yaw;
      me.field_3916 += pitch;
      me.field_3914 += pitch;
   }

   private void clear() {
      this.offsetYaw = 0.0F;
      this.offsetPitch = 0.0F;
   }

   private static float wrap(float angle) {
      return angle - 360.0F * Math.round(angle / 360.0F);
   }

   /** Pro Bild einmal, bevor yaw() und pitch() gelesen werden. */
   public static void frame() {
      CalmCamera c = instance;
      if (c == null || !c.isEnabled()) return;
      long now = System.nanoTime();
      double passed = Math.min(100.0, (now - c.lastFrame) / 1.0E6);
      c.lastFrame = now;
      if (c.offsetYaw == 0.0F && c.offsetPitch == 0.0F) return;
      boolean exact = c.sinceExact < 3;
      boolean hold = c.mode.is("Stehen bleiben") && c.sinceTurn < 8 && !exact;
      if (!hold) {
         float left = (float)Math.exp(-passed / (exact ? Math.min(20.0, c.softness.get()) : c.softness.get()));
         c.offsetYaw *= left;
         c.offsetPitch *= left;
         if (Math.abs(c.offsetYaw) < 0.02F && Math.abs(c.offsetPitch) < 0.02F) c.clear();
      }
   }

   public static boolean active() {
      CalmCamera c = instance;
      return c != null && c.isEnabled() && (c.offsetYaw != 0.0F || c.offsetPitch != 0.0F) && mc.method_1560() == mc.field_1724;
   }

   public static float yaw() {
      return instance.offsetYaw;
   }

   public static float pitch(float real) {
      return Math.max(-90.0F, Math.min(90.0F, real + instance.offsetPitch));
   }

   /** Gleich wird ein Block gesetzt: Die Kamera soll bis dahin genau auf ihn zeigen. */
   public static void exact() {
      if (instance != null) instance.sinceExact = 0;
   }

   /** Ein Modul hat gerade den Slot gewechselt. */
   public static void selected() {
      if (instance != null) instance.sinceSelect = 0;
   }

   public static boolean handCalm() {
      CalmCamera c = instance;
      return c != null && c.isEnabled() && c.calmHand.get() && c.sinceSelect < 10;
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
