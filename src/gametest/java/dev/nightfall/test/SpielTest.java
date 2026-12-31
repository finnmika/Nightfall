package dev.nightfall.test;

import dev.nightfall.gui.NightfallGuiScreen;
import dev.nightfall.module.Module;
import dev.nightfall.module.ModuleManager;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.ModeSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.module.setting.Setting;
import dev.nightfall.modules.*;
import dev.nightfall.scanner.ChunkResult;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.class_310;
import net.minecraft.class_5498;

/** Startet ein echtes Spiel, schaltet alle Module einmal ein und macht Bilder der neuen Effekte. */
public final class SpielTest implements FabricClientGameTest {
   private ClientGameTestContext game;

   @Override
   public void runTest(ClientGameTestContext context) {
      this.game = context;
      try (TestSingleplayerContext world = context.worldBuilder().create()) {
         world.getClientWorld().waitForChunksRender();
         String[] commands = {"time set midnight", "gamerule doDaylightCycle false", "gamerule advance_time false", "tp @a 8.5 ~ 8.5 0 8",
            "summon minecraft:zombie 9.5 -60 13.5 {NoAI:1b}", "summon minecraft:cow 6.0 -60 13.0 {NoAI:1b}",
            "fill 3 -60 15 3 -59 16 minecraft:ancient_debris", "setblock 13 -60 15 minecraft:ancient_debris"};
         for (String command : commands) {
            try { world.getServer().runCommand(command); } catch (Throwable error) { say("Befehl ging nicht: " + command); }
         }
         context.waitTicks(20);
         context.runOnClient(mc -> mc.method_1507(null));

         // 1. Jedes Modul einzeln einschalten und laufen lassen.
         List<Module> modules = List.copyOf(ModuleManager.all());
         for (Module module : modules) {
            if (module instanceof SafeMode || module instanceof AutoReconnect) continue;
            int before = ModuleManager.errorCount;
            context.runOnClient(mc -> module.setEnabled(true));
            context.waitTicks(4);
            boolean on = module.isEnabled();
            context.runOnClient(mc -> module.setEnabled(false));
            if (ModuleManager.errorCount != before) say("FEHLER in Modul " + module.getName());
            else if (!on) say("schaltet sich selbst aus: " + module.getName());
         }
         say("Module getestet: " + modules.size());
         context.runOnClient(mc -> mc.method_1507(null));

         // 2. Bilder der neuen Effekte.
         enable(SkyVisuals.class);
         set(SkyVisuals.class, "Himmel", "Planet");
         look(180.0F, -22.0F);
         shot("himmel-planet");
         set(SkyVisuals.class, "Himmel", "Galaxie");
         shot("himmel-galaxie");
         set(SkyVisuals.class, "Himmel", "Synthwave");
         look(180.0F, -5.0F);
         shot("himmel-synthwave");
         set(SkyVisuals.class, "Himmel", "Aurora");

         look(0.0F, 15.0F);
         enable(Hitbox.class);
         enable(AncientDepri.class);
         context.waitTicks(20);
         shot("hitbox-debris");
         disable(Hitbox.class);
         disable(AncientDepri.class);

         enable(GhostSkin.class);
         view(class_5498.field_26666);
         look(20.0F, 10.0F);
         context.waitTicks(30);
         shot("geist");
         set(GhostSkin.class, "Geist-Stil", "Skelett");
         context.waitTicks(10);
         shot("skelett");
         disable(GhostSkin.class);

         enable(PlayerAura.class);
         context.waitTicks(30);
         shot("aura-partikel");
         disable(PlayerAura.class);

         view(class_5498.field_26665);
         look(0.0F, 45.0F);
         enable(JumpCircles.class);
         context.waitTicks(10);
         context.runOnClient(mc -> mc.field_1724.method_6043());
         context.waitFor(mc -> !mc.field_1724.method_24828(), 40);
         context.waitFor(mc -> mc.field_1724.method_24828(), 100);
         context.waitTicks(5);
         shot("bloecke-angehoben");
         disable(JumpCircles.class);

         enable(Atmosphere.class);
         look(0.0F, 5.0F);
         context.waitTicks(80);
         shot("atmosphaere");
         disable(Atmosphere.class);

         enable(BaseFinder.class);
         enable(ChunkEsp.class);
         context.runOnClient(SpielTest::markChunks);
         look(0.0F, 25.0F);
         context.waitTicks(10);
         context.runOnClient(SpielTest::markChunks);
         context.waitTicks(2);
         shot("chunk-raender");
         disable(ChunkEsp.class);
         disable(BaseFinder.class);

         // 3. Freecam und Windcharge-Ablauf.
         enable(FreecamController.class);
         context.waitTicks(3);
         shot("freecam");
         disable(FreecamController.class);
         context.runOnClient(mc -> mc.method_1507(new NightfallGuiScreen()));
         context.waitTicks(20);
         shot("menue");
         context.runOnClient(mc -> mc.method_1507(null));
         say("Fehlerzaehler am Ende: " + ModuleManager.errorCount);
      }
   }

   private static void markChunks(class_310 mc) {
      try {
         BaseFinder finder = ModuleManager.get(BaseFinder.class);
         for (Field field : BaseFinder.class.getDeclaredFields()) {
            if (!Map.class.isAssignableFrom(field.getType()) || !field.getGenericType().getTypeName().contains("ChunkResult")) continue;
            field.setAccessible(true);
            @SuppressWarnings("unchecked") Map<Object, Object> map = (Map<Object, Object>)field.get(finder);
            for (int[] c : new int[][]{{0, 1}, {1, 1}, {-1, 2}}) {
               ChunkResult result = new ChunkResult(c[0], c[1]);
               result.status = c[0] == -1 ? ChunkResult.Status.GONE : ChunkResult.Status.SUS;
               result.score = 20.0;
               map.put((long)c[0] << 32 ^ c[1] & 4294967295L, result);
            }
         }
      } catch (ReflectiveOperationException error) {
         say("Chunks nicht markiert: " + error);
      }
   }

   private static void say(String text) {
      System.out.println("NFTEST " + text);
   }

   private void enable(Class<? extends Module> type) {
      this.game.runOnClient(mc -> ModuleManager.get(type).setEnabled(true));
   }

   private void disable(Class<? extends Module> type) {
      if (!ModuleManager.get(type).isEnabled()) say("WAR SCHON AUS: " + type.getSimpleName());
      this.game.runOnClient(mc -> ModuleManager.get(type).setEnabled(false));
      this.game.waitTicks(5);
   }

   private void set(Class<? extends Module> type, String name, Object value) {
      this.game.runOnClient(mc -> {
         for (Setting<?> setting : ModuleManager.get(type).getSettings()) {
            if (!setting.getName().equals(name)) continue;
            if (setting instanceof ModeSetting mode) mode.set((String)value);
            if (setting instanceof NumberSetting number) number.set(((Number)value).doubleValue());
            if (setting instanceof BoolSetting bool && !bool.get().equals(value)) bool.toggle();
         }
      });
   }

   private void look(float yaw, float pitch) {
      this.game.runOnClient(mc -> {
         mc.field_1724.method_36456(yaw);
         mc.field_1724.method_36457(pitch);
      });
      this.game.waitTicks(3);
   }

   private void view(class_5498 perspective) {
      this.game.runOnClient(mc -> mc.field_1690.method_31043(perspective));
   }

   private void shot(String name) {
      this.game.waitTicks(4);
      try {
         Path file = this.game.takeScreenshot(name);
         BufferedImage big = ImageIO.read(file.toFile());
         BufferedImage small = new BufferedImage(640, 640 * big.getHeight() / big.getWidth(), BufferedImage.TYPE_INT_RGB);
         Graphics2D g = small.createGraphics();
         g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
         g.drawImage(big, 0, 0, small.getWidth(), small.getHeight(), null);
         g.dispose();
         ByteArrayOutputStream bytes = new ByteArrayOutputStream();
         ImageWriter writer = ImageIO.getImageWritersByFormatName("jpg").next();
         ImageWriteParam param = writer.getDefaultWriteParam();
         param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
         param.setCompressionQuality(0.7F);
         writer.setOutput(ImageIO.createImageOutputStream(bytes));
         writer.write(null, new IIOImage(small, null, null), param);
         writer.dispose();
         String text = Base64.getEncoder().encodeToString(bytes.toByteArray());
         for (int i = 0; i < text.length(); i += 3000) System.out.println("NFBILD " + name + " " + text.substring(i, Math.min(text.length(), i + 3000)));
      } catch (Exception error) {
         say("Bild " + name + " fehlgeschlagen: " + error);
      }
   }
}
