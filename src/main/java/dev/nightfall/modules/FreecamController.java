package dev.nightfall.modules;

import dev.nightfall.module.Category;
import dev.nightfall.module.Module;
import dev.nightfall.module.ModuleManager;
import dev.nightfall.util.Lang;
import net.minecraft.class_1299;
import net.minecraft.class_1531;
import net.minecraft.class_243;
import net.minecraft.class_332;
import net.minecraft.class_310;
import net.minecraft.class_315;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.class_304;
import net.minecraft.class_3532;
import net.minecraft.class_638;
import org.lwjgl.glfw.GLFW;

public final class FreecamController extends Module {
   private static final int BODY_KEY = GLFW.GLFW_KEY_LEFT_ALT;

   private static boolean active;
   private static class_1531 cam;
   private static class_638 camWorld;
   private static double camX, camY, camZ;
   private static double previousCamX, previousCamY, previousCamZ;
   private static float previousCamYaw, previousCamPitch;
   private static double velX, velY, velZ;
   private static double eyeOffset;

   private float savedYaw;
   private float savedPitch;

   private double lastMouseX;
   private double lastMouseY;
   private boolean mouseInitialized;
   private final double[] cursorX = new double[1];
   private final double[] cursorY = new double[1];

   private final dev.nightfall.module.setting.NumberSetting speed =
      this.add(new dev.nightfall.module.setting.NumberSetting("Geschwindigkeit", 0.6, 0.05, 30.0, 0.05));
   private final dev.nightfall.module.setting.BoolSetting stopOnDamage =
      this.add(new dev.nightfall.module.setting.BoolSetting("Stopp bei Schaden", true));
   private final dev.nightfall.module.setting.BoolSetting hud =
      this.add(new dev.nightfall.module.setting.BoolSetting("Freecam-Anzeige", true));
   private final dev.nightfall.module.setting.NumberSetting sensitivity =
      this.add(new dev.nightfall.module.setting.NumberSetting("Kamera-Sensitivitaet", 0.15, 0.01, 2.0, 0.01));
   private final dev.nightfall.module.setting.NumberSetting turbo =
      this.add(new dev.nightfall.module.setting.NumberSetting("Turbo mit Sprint-Taste (x)", 2.0, 1.0, 20.0, 0.5));
   private final dev.nightfall.module.setting.BoolSetting invertMouseX =
      this.add(new dev.nightfall.module.setting.BoolSetting("Maus X-Achse umkehren", false));
   private final dev.nightfall.module.setting.BoolSetting invertMouseY =
      this.add(new dev.nightfall.module.setting.BoolSetting("Maus Y-Achse umkehren", false));

   public FreecamController() {
      super("Freecam", "Löst die Kamera vom Spieler. Bewegungstasten steuern die Kamera, Maustasten benutzt weiter der Spieler.", Category.VISUALS);
   }

   public static boolean isActive() {
      return active;
   }

   /** Solange die Kamera noch im eigenen Kopf steckt, wird der Koerper nicht gezeichnet. */
   public static boolean showsBody() {
      if (!active || class_310.method_1551().field_1724 == null) return active;
      class_243 eye = class_310.method_1551().field_1724.method_33571();
      double dx = camX - eye.field_1352, dy = camY - eye.field_1351, dz = camZ - eye.field_1350;
      return dx * dx + dy * dy + dz * dz > 0.64;
   }

   public static class_243 cameraPosition() {
      return cam == null ? class_243.field_1353 : new class_243(camX, camY, camZ);
   }

   public static float cameraYaw() {
      return cam == null ? 0.0F : cam.method_36454();
   }

   public static float cameraPitch() {
      return cam == null ? 0.0F : cam.method_36455();
   }

   public static class_243 interpolatedPosition(float tickDelta) {
      if (cam == null) return class_243.field_1353;
      float t = Math.max(0.0F, Math.min(1.0F, tickDelta));
      return new class_243(
         previousCamX + (camX - previousCamX) * t,
         previousCamY + (camY - previousCamY) * t,
         previousCamZ + (camZ - previousCamZ) * t
      );
   }

   public static float interpolatedYaw(float tickDelta) {
      if (cam == null) return 0.0F;
      float t = Math.max(0.0F, Math.min(1.0F, tickDelta));
      return previousCamYaw + class_3532.method_15393(cam.method_36454() - previousCamYaw) * t;
   }

   public static float interpolatedPitch(float tickDelta) {
      if (cam == null) return 0.0F;
      float t = Math.max(0.0F, Math.min(1.0F, tickDelta));
      return previousCamPitch + (cam.method_36455() - previousCamPitch) * t;
   }

   @Override
   protected void onEnable() {
      enableFreecam();
   }

   private void enableFreecam() {
      class_310 mc = class_310.method_1551();
      if (mc.field_1724 == null || mc.field_1687 == null) return;

      try {
         ModuleManager.get(FreeLook.class).setEnabled(false);
      } catch (Throwable ignored) {
      }

      savedYaw = mc.field_1724.method_36454();
      savedPitch = mc.field_1724.method_36455();

      camWorld = mc.field_1687;
      cam = new class_1531(class_1299.field_6131, camWorld);

      camX = mc.field_1724.method_23317();
      camY = mc.field_1724.method_33571().field_1351;
      camZ = mc.field_1724.method_23321();
      velX = velY = velZ = 0.0;

      float yaw = savedYaw;
      float pitch = savedPitch;
      cam.method_36456(yaw);
      cam.method_36457(pitch);

      eyeOffset = cam.method_5751() - cam.method_23318();
      previousCamX = camX;
      previousCamY = camY;
      previousCamZ = camZ;
      previousCamYaw = yaw;
      previousCamPitch = pitch;
      cam.method_5814(camX, camY - eyeOffset, camZ);

      active = true;
   }

   @Override
   protected void onDisable() {
      disableFreecam();
   }

   public void disableFreecam() {
      class_310 mc = class_310.method_1551();
      active = false;
      mouseInitialized = false;
      class_304.method_1424();
      velX = velY = velZ = 0.0;
      cam = null;
      camWorld = null;

   }

   /** Diese Tasten gehoeren waehrend der Freecam der Kamera und nicht dem Spieler. */
   public static boolean isMovementKey(class_304 key) {
      class_315 o = class_310.method_1551().field_1690;
      return o != null && (key == o.field_1894 || key == o.field_1881 || key == o.field_1913 || key == o.field_1849
         || key == o.field_1903 || key == o.field_1832 || key == o.field_1867);
   }

   /**
    * Liest die belegte Taste direkt vom Fenster. method_1434 liefert dafuer waehrend der Freecam false,
    * weil FreecamInputMixin damit den echten Spieler stillhaelt.
    */
   private static boolean held(long window, class_304 binding) {
      int code = KeyBindingHelper.getBoundKeyOf(binding).method_1444();
      if (code >= 0 && code < 8) return GLFW.glfwGetMouseButton(window, code) == GLFW.GLFW_PRESS;
      return code >= 32 && GLFW.glfwGetKey(window, code) == GLFW.GLFW_PRESS;
   }

   @Override
   public void onTick() {
      if (!active) {
         enableFreecam();
         return;
      }

      class_310 mc = class_310.method_1551();
      if (mc.field_1724 == null || mc.field_1687 == null || cam == null || mc.field_1687 != camWorld) {
         active = false;
         cam = null;
         camWorld = null;
         return;
      }

      if (stopOnDamage.get() && mc.field_1724.field_6235 > 0) {
         setEnabled(false);
         return;
      }


      // The camera entity is only a client-side render proxy. It never controls
      // the real player's collision box, so camera movement remains noclip.
      previousCamX = camX;
      previousCamY = camY;
      previousCamZ = camZ;
      previousCamYaw = cam.method_36454();
      previousCamPitch = cam.method_36455();

      long window = mc.method_22683().method_4490();
      GLFW.glfwGetCursorPos(window, cursorX, cursorY);

      if (mouseInitialized && mc.field_1755 == null) {
         double dx = Math.max(-250.0, Math.min(250.0, cursorX[0] - lastMouseX));
         double dy = Math.max(-250.0, Math.min(250.0, cursorY[0] - lastMouseY));

         float horizontal = (float)(invertMouseX.get() ? -dx : dx);
         float vertical = (float)(invertMouseY.get() ? -dy : dy);
         float mouseSensitivity = sensitivity.get().floatValue();
         float yaw = cam.method_36454() + horizontal * mouseSensitivity;
         float pitch = Math.max(-90.0F, Math.min(90.0F,
            cam.method_36455() + vertical * mouseSensitivity));
         cam.method_36456(yaw);
         cam.method_36457(pitch);
      }

      lastMouseX = cursorX[0];
      lastMouseY = cursorY[0];
      mouseInitialized = true;

      boolean forward = held(window, mc.field_1690.field_1894);
      boolean back = held(window, mc.field_1690.field_1881);
      boolean left = held(window, mc.field_1690.field_1913);
      boolean right = held(window, mc.field_1690.field_1849);
      boolean up = held(window, mc.field_1690.field_1903);
      boolean down = held(window, mc.field_1690.field_1832);
      boolean fast = held(window, mc.field_1690.field_1867);

      class_243 move = class_243.field_1353;
      if (mc.field_1755 == null) {
         double yawR = Math.toRadians(cam.method_36454());

         class_243 forwardVec = new class_243(-Math.sin(yawR), 0.0, Math.cos(yawR));
         // Blick nach Sueden (Yaw 0): rechts ist Westen, also -X.
         class_243 rightVec = new class_243(-Math.cos(yawR), 0.0, -Math.sin(yawR));

         if (forward) move = move.method_1019(forwardVec);
         if (back) move = move.method_1020(forwardVec);
         if (right) move = move.method_1019(rightVec);
         if (left) move = move.method_1020(rightVec);
         if (up) move = move.method_1031(0.0, 1.0, 0.0);
         if (down) move = move.method_1031(0.0, -1.0, 0.0);
      }

      double speedValue = speed.get() * (fast ? turbo.get() : 1.0);
      class_243 step = move.method_1027() > 1.0E-4
         ? move.method_1029().method_1021(speedValue)
         : class_243.field_1353;

      velX = step.field_1352;
      velY = step.field_1351;
      velZ = step.field_1350;
      camX += velX;
      camY += velY;
      camZ += velZ;
      cam.method_5814(camX, camY - eyeOffset, camZ);

      // The real player keeps receiving the normal Minecraft tick here.
      // Do not teleport, zero velocity, or overwrite player rotation.
   }

   @Override
   public void onWorldLeave() {
      active = false;
      mouseInitialized = false;
      cam = null;
      camWorld = null;
      velX = velY = velZ = 0.0;
   }

   @Override
   public void renderHud(class_332 context) {
      if (!isEnabled() || !hud.get() || !active || mc.field_1724 == null) return;

      String title = Lang.t("FREECAM");
      String info = String.format(Lang.t("X %.1f   Y %.1f   Z %.1f   |   Tempo %.2f"), camX, camY, camZ, speed.get());

      int width = Math.max(mc.field_1772.method_1727(title), mc.field_1772.method_1727(info)) + 24;
      int center = context.method_51421() / 2;
      int left = center - width / 2;
      int right = center + width / 2;

      context.method_25294(left, 4, right, 40, 0x90000000);
      context.method_25294(left, 4, right, 5, 0xFF39FFB6);
      context.method_25294(left, 39, right, 40, 0xFF39FFB6);
      context.method_51433(mc.field_1772, title, center - mc.field_1772.method_1727(title) / 2, 9, 0xFF39FFB6, true);
      context.method_51433(mc.field_1772, info, center - mc.field_1772.method_1727(info) / 2, 21, 0xFFFFFFFF, true);
   }
}
