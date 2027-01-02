package dev.nightfall.test;

import dev.nightfall.gui.NightfallGuiScreen;
import dev.nightfall.module.Module;
import dev.nightfall.module.ModuleManager;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.ModeSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.module.setting.Setting;
import dev.nightfall.modules.AntiKnockback;
import dev.nightfall.modules.BaseFinder;
import dev.nightfall.modules.BlockESP;
import dev.nightfall.modules.StorageEsp;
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
      if (!TestHilfe.teil("alles")) return;
      this.game = context;
      // Bleibt das Laden der Welt haengen, zeigt das Protokoll, welche Programmteile gerade warten.
      Thread watcher = new Thread(() -> {
         try {
            Thread.sleep(45000L);
         } catch (InterruptedException done) {
            return;
         }
         say("WELT HAENGT, Threads:");
         Thread.getAllStackTraces().forEach((thread, stack) -> {
            if (stack.length == 0 || !(thread.getName().contains("Server") || thread.getName().contains("Worker") || thread.getName().contains("Render") || thread.getName().contains("IO") || thread.getName().contains("Test"))) return;
            say("THREAD " + thread.getName() + " " + thread.getState());
            for (int i = 0; i < Math.min(14, stack.length); i++) say("   " + stack[i]);
         });
      });
      watcher.setDaemon(true);
      watcher.start();
      try (TestSingleplayerContext world = context.worldBuilder().create()) {
         watcher.interrupt();
         world.getClientWorld().waitForChunksRender();
         String[] commands = {"time set midnight", "gamerule doDaylightCycle false", "gamerule advance_time false", "tp @a 8.5 ~ 8.5 0 8",
            "summon minecraft:zombie 9.5 -60 13.5 {NoAI:1b}", "summon minecraft:cow 6.0 -60 13.0 {NoAI:1b}",
            "fill 3 -60 15 3 -59 16 minecraft:ancient_debris", "setblock 13 -60 15 minecraft:ancient_debris",
            "give @a minecraft:wind_charge 16", "give @a minecraft:obsidian 64", "give @a minecraft:cobweb 16"};
         for (String command : commands) {
            try { world.getServer().runCommand(command); } catch (Throwable error) { say("Befehl ging nicht: " + command); }
         }
         context.waitTicks(20);
         context.runOnClient(mc -> mc.method_1507(null));

         // 1. Jedes Modul einzeln einschalten und laufen lassen.
         List<Module> modules = List.copyOf(ModuleManager.all());
         for (Module module : modules) {
            if (module instanceof AutoRtp || module instanceof SafeMode || module instanceof AutoReconnect) continue;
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

         // Windcharge-Sprung: wie hoch geht es wirklich?
         double floor = context.computeOnClient(mc -> mc.field_1724.method_23318());
         context.runOnClient(mc -> dev.nightfall.util.WindLaunch.start(1));
         double top = floor;
         for (int i = 0; i < 40; i++) {
            context.waitTick();
            top = Math.max(top, context.computeOnClient(mc -> mc.field_1724.method_23318()));
         }
         say("Windcharge-Sprung Hoehe: " + (top - floor) + ", Blick danach " + context.computeOnClient(mc -> mc.field_1724.method_36455()));
         context.waitTicks(40);
         server(world, "effect give @a minecraft:instant_health 1 5");

         // ObsidianBox um den Zombie, ich stehe mehrere Bloecke entfernt.
         server(world, "tp @a 9.5 -60 10.5 0 20");
         context.waitTicks(10);
         enable(ObiTrapBot.class);
         context.runOnClient(mc -> {
            for (var entity : mc.field_1687.method_18112()) {
               if (entity instanceof net.minecraft.class_1642) mc.field_1761.method_2918(mc.field_1724, entity);
            }
         });
         for (int i = 0, webs = 0; i < 160; i++) {
            context.waitTick();
            String now = context.computeOnClient(mc -> {
               int n = 0;
               for (int x = 4; x < 15; x++) for (int y = -61; y < -55; y++) for (int z = 9; z < 19; z++)
                  if (mc.field_1687.method_8320(new net.minecraft.class_2338(x, y, z)).method_27852(net.minecraft.class_2246.field_10343)) n++;
               String state = "";
               for (var entity : mc.field_1687.method_18112()) if (entity instanceof net.minecraft.class_1642 zombie)
                  state = String.format(java.util.Locale.ROOT, "Zombie %.2f %.2f %.2f Leben %.1f", zombie.method_23317(), zombie.method_23318(), zombie.method_23321(), zombie.method_6032());
               return n + ";" + state;
            });
            int n = Integer.parseInt(now.split(";")[0]);
            if (n != webs || i == 0 || i == 159) say("  Box Tick " + i + ": Cobwebs " + n + ", " + now.split(";")[1]);
            webs = n;
            if (!ModuleManager.get(ObiTrapBot.class).isEnabled()) { for (String line : java.util.List.copyOf(SETZEN)) say("  Box gesetzt: " + line); SETZEN.clear(); say("  Box fertig nach " + i + " Ticks, " + now.split(";")[1]); break; }
         }
         context.waitTicks(10);
         int[] count = new int[2];
         context.runOnClient(mc -> {
            for (int x = 4; x < 15; x++) for (int y = -61; y < -55; y++) for (int z = 9; z < 19; z++) {
               var block = mc.field_1687.method_8320(new net.minecraft.class_2338(x, y, z)).method_26204();
               if (block == net.minecraft.class_2246.field_10540) count[0]++;
               if (block == net.minecraft.class_2246.field_10343) count[1]++;
            }
         });
         say("ObsidianBox: " + count[0] + " Obsidian, " + count[1] + " Cobwebs");
         look(0.0F, 10.0F);
         view(class_5498.field_26665);
         shot("obsidianbox");
         view(class_5498.field_26664);
         server(world, "fill 5 -60 11 14 -56 14 minecraft:air");
         server(world, "tp @a 8.5 -60 8.5 0 8");

         // ObsidianBox, wenn Stellen nicht erreichbar sind: zu weit weg, dann Gegner auf einem Podest.
         for (int run = 0; run < 11; run++) {
            SETZEN.clear();
            set(ObiTrapBot.class, "Wenn ein Block nicht geht", run == 2 ? "Nur hüpfen" : "Hüpfen und hinlaufen");
            server(world, "kill @e[type=minecraft:zombie]");
            server(world, "fill 5 -60 10 14 -53 16 minecraft:air");
            if (run == 1 || run == 2) server(world, "fill 9 -60 13 9 -59 13 minecraft:bedrock");
            server(world, "summon minecraft:zombie " + (run == 5 ? "10.0 " : "9.5 ") + (run == 1 || run == 2 ? "-58" : "-60") + (run == 5 ? " 14.0" : " 13.5") + " {NoAI:1b}");
            server(world, "tp @a " + new String[]{"9.5 -60 6.5 0 10", "9.5 -60 9.5 0 10", "9.5 -60 9.5 0 10", "6.5 -60 10.5 -45 10", "9.5 -60 12.5 0 10", "9.5 -60 10.5 0 10", "9.5 -60 11.8 0 10", "9.5 -60 12.1 0 10", "8.2 -60 12.2 -45 10", "9.5 -60 11.5 0 10", "9.5 -60 12.3 0 10"}[run]);
            context.waitTicks(10);
            server(world, "clear @a");
            server(world, "give @a minecraft:obsidian 64");
            server(world, "give @a minecraft:cobweb 16");
            context.waitTicks(5);
            context.runOnClient(mc -> { ModuleManager.get(ObiTrapBot.class).jumps = 0; ModuleManager.get(ObiTrapBot.class).steps = 0; });
            enable(ObiTrapBot.class);
            context.runOnClient(mc -> {
               for (var entity : mc.field_1687.method_18112())
                  if (entity instanceof net.minecraft.class_1642) mc.field_1761.method_2918(mc.field_1724, entity);
            });
            int needed = 0;
            while (needed < 300 && ModuleManager.get(ObiTrapBot.class).isEnabled()) { context.waitTick(); needed++; }
            context.waitTicks(5);
            int height = run == 1 || run == 2 ? -58 : -60;
            String result = context.computeOnClient(mc -> {
               int walls = 0;
               for (int[] p : new int[][]{{8, 0, 13}, {10, 0, 13}, {9, 0, 12}, {9, 0, 14}, {8, 1, 13}, {10, 1, 13}, {9, 1, 12}, {9, 1, 14}, {9, 2, 13}})
                  if (mc.field_1687.method_8320(new net.minecraft.class_2338(p[0], height + p[1], p[2])).method_27852(net.minecraft.class_2246.field_10540)) walls++;
               // Offene Flaechen rund um alle Bloecke, in denen der Gegner steht.
               int gaps = 0;
               for (var entity : mc.field_1687.method_18112()) if (entity instanceof net.minecraft.class_1642 zombie) {
                  java.util.Set<net.minecraft.class_2338> in = new java.util.HashSet<>();
                  for (double ox : new double[]{-0.29, 0.29}) for (double oz : new double[]{-0.29, 0.29}) for (int y = 0; y < 2; y++)
                     in.add(net.minecraft.class_2338.method_49637(zombie.method_23317() + ox, height + y, zombie.method_23321() + oz));
                  for (var cell : in) for (var side : net.minecraft.class_2350.values())
                     if (!in.contains(cell.method_10093(side)) && mc.field_1687.method_8320(cell.method_10093(side)).method_26215()) gaps++;
               }
               return gaps + " Luecken, " + walls + " von 9 Waenden, Spieler z " + Math.round(mc.field_1724.method_23321() * 10) / 10.0 + (mc.field_1687.method_8320(mc.field_1724.method_24515().method_10086(2)).method_26215() ? ", ich bin FREI" : ", ich bin MIT DRIN");
            });
            say("  Box " + new String[]{"zu weit weg", "auf Podest", "auf Podest, nur huepfen", "schraeg", "ich direkt daneben", "Gegner auf 4 Bloecken", "Abstand 1.7, ich halb im Wandplatz", "Abstand 1.4, ich im Wandplatz", "schraeg 1.8", "Abstand 2.0", "Abstand 1.2"}[run] + ": " + result + ", " + needed + " Ticks, Spruenge "
               + ModuleManager.get(ObiTrapBot.class).jumps + ", Lauf-Ticks " + ModuleManager.get(ObiTrapBot.class).steps);
            for (String line : java.util.List.copyOf(SETZEN)) say("  Box gesetzt: " + line);
            SETZEN.clear();
            disable(ObiTrapBot.class);
         }
         // Silent Aim: Box, D-Tap und Triple-Tap laufen, das Bild darf sich dabei nicht bewegen.
         enable(dev.nightfall.modules.SilentAim.class);
         for (int run = 0; run < 3; run++) {
            Class<? extends Module> type = run == 0 ? ObiTrapBot.class : run == 1 ? DTap.class : TripleTap.class;
            SETZEN.clear();
            server(world, "gamerule mob_griefing false");
            server(world, "kill @e[type=!minecraft:player]");
            server(world, "fill 2 -60 5 16 -53 20 minecraft:air");
            server(world, "fill 2 -61 5 16 -61 20 minecraft:bedrock");
            server(world, "clear @a");
            server(world, "give @a minecraft:diamond_sword");
            server(world, "give @a minecraft:obsidian 64");
            server(world, "give @a minecraft:end_crystal 64");
            server(world, "give @a minecraft:cobweb 16");
            server(world, "give @a minecraft:netherite_axe");
            server(world, "effect give @a minecraft:resistance 1000 4");
            server(world, "summon minecraft:zombie 9.5 -60 " + (run == 0 ? "13.5 {NoAI:1b}" : "13.0 {Health:1000f,attributes:[{id:\"minecraft:max_health\",base:1000.0},{id:\"minecraft:movement_speed\",base:0.0}]}"));
            server(world, "tp @a 9.5 -60 10.5 0 12");
            context.waitTicks(30);
            enable(type);
            if (run > 0) {
               set(type, "Auch bei Mobs", true);
               set(type, "Höchster Eigenschaden", 40);
            }
            context.runOnClient(mc -> {
               if (type == ObiTrapBot.class) {
                  for (var entity : mc.field_1687.method_18112()) if (entity instanceof net.minecraft.class_1642) mc.field_1761.method_2918(mc.field_1724, entity);
               }
            });
            if (run > 0) context.getInput().pressKey(options -> options.field_1886);
            double[] most = new double[2];
            for (int i = 0; i < 110; i++) {
               context.waitTick();
               context.runOnClient(mc -> {
                  var cam = mc.field_1773.method_19418();
                  double a = Math.abs(net.minecraft.class_3532.method_15393(cam.method_19330())) , b = Math.abs(cam.method_19329() - 12.0F);
                  most[0] = Math.max(most[0], Math.max(a, b));
                  most[1] = Math.max(most[1], Math.max(Math.abs(net.minecraft.class_3532.method_15393(mc.field_1724.method_36454())), Math.abs(mc.field_1724.method_36455() - 12.0F)));
               });
               if (i == 12 && run == 0) shot("silentaim");
            }
            String end = context.computeOnClient(mc -> String.format(java.util.Locale.ROOT, "Spieler schaut am Ende %.2f / %.2f", mc.field_1724.method_36454(), mc.field_1724.method_36455()));
            say(String.format(java.util.Locale.ROOT, "SilentAim %s: Bild hat sich hoechstens %.2f Grad bewegt, Spieler %.1f Grad, %d mal gesetzt, %s", type.getSimpleName(), most[0], most[1], SETZEN.size(), end));
            for (String line : java.util.List.copyOf(SETZEN)) if (!line.contains("Spieler daneben 0.0")) say("  SilentAim ungenau: " + line);
            SETZEN.clear();
            disable(type);
         }
         disable(dev.nightfall.modules.SilentAim.class);
         // Volle Hotbar, Obsidian und Cobwebs liegen nur im Inventar: Client und Server muessen danach dasselbe sehen.
         for (int run = 0; run < 2; run++) {
            server(world, "kill @e[type=!minecraft:player]");
            server(world, "fill 2 -60 5 16 -53 20 minecraft:air");
            server(world, "fill 2 -61 5 16 -61 20 minecraft:stone");
            server(world, "clear @a");
            String[] bar = run == 0 ? new String[]{"diamond_sword", "dirt", "dirt", "dirt", "dirt", "dirt", "dirt", "dirt", "dirt"}
               : new String[]{"diamond_sword", "netherite_axe", "ender_pearl", "golden_apple", "end_crystal", "mace", "shield", "totem_of_undying", "bow"};
            for (int k = 0; k < 9; k++) server(world, "item replace entity @a hotbar." + k + " with minecraft:" + bar[k]);
            server(world, "item replace entity @a inventory.3 with minecraft:obsidian 64");
            server(world, "item replace entity @a inventory.7 with minecraft:cobweb 64");
            server(world, "summon minecraft:zombie 9.5 -60 13.5 {NoAI:1b}");
            server(world, "tp @a 9.5 -60 10.5 0 10");
            context.waitTicks(20);
            enable(ObiTrapBot.class);
            context.runOnClient(mc -> { for (var entity : mc.field_1687.method_18112()) if (entity instanceof net.minecraft.class_1642) mc.field_1761.method_2918(mc.field_1724, entity); });
            int used = 0;
            while (used < 250 && ModuleManager.get(ObiTrapBot.class).isEnabled()) { context.waitTick(); used++; }
            context.waitTicks(10);
            String mine = context.computeOnClient(mc -> sees(mc.field_1687, mc.field_1724));
            String[] theirs = {""};
            world.getServer().runOnServer(server -> theirs[0] = sees(server.method_30002(), (net.minecraft.class_1657)server.method_3760().method_14571().get(0)));
            say("Ghost-Test " + (run == 0 ? "Hotbar voll Erde" : "Hotbar voll Kampf-Items") + ": " + (mine.equals(theirs[0]) ? "Client und Server GLEICH" : "VERSCHIEDEN, Server: " + theirs[0]) + ", " + used + " Ticks, " + mine);
            disable(ObiTrapBot.class);
         }

         // D-Tap und Triple-Tap auf einen Gegner, der in zwei Cobwebs uebereinander haengt.
         for (int run = 0; run < 6; run++) {
            Class<? extends Module> type = run % 2 == 0 ? DTap.class : TripleTap.class;
            server(world, "kill @e[type=!minecraft:player]");
            server(world, "fill 2 -60 5 16 -53 20 minecraft:air");
            server(world, "fill 2 -61 5 16 -61 20 minecraft:bedrock");
            server(world, "clear @a");
            server(world, "give @a minecraft:diamond_sword");
            server(world, "give @a minecraft:obsidian 64");
            server(world, "give @a minecraft:end_crystal 64");
            server(world, "give @a minecraft:netherite_axe");
            server(world, "effect give @a minecraft:resistance 1000 4");
            server(world, "fill 9 -60 13 9 -59 13 minecraft:cobweb");
            // Oben im Turm, mit den Fuessen im unteren, oder oben drauf.
            server(world, "summon minecraft:zombie 9.5 " + (run < 2 ? "-58.9" : run < 4 ? "-60" : "-58.2") + " 13.5 {Health:1000f,attributes:[{id:\"minecraft:max_health\",base:1000.0},{id:\"minecraft:movement_speed\",base:0.0}]}");
            server(world, "tp @a 9.5 -60 11.0 0 " + (run < 2 ? "0" : run < 4 ? "15" : "-8"));
            context.waitTicks(25);
            enable(type);
            set(type, "Auch bei Mobs", true);
            set(type, "Höchster Eigenschaden", 40);
            float before = ghostHealth();
            String aimed = context.computeOnClient(mc -> mc.field_1765.method_17783() + "");
            context.getInput().pressKey(options -> options.field_1886);
            context.waitTicks(3);
            String progress = run % 2 == 0 ? ModuleManager.get(DTap.class).progress() : ModuleManager.get(TripleTap.class).progress();
            int needed = 3;
            String far = "";
            for (; needed < 170; needed++) {
               String now = run % 2 == 0 ? ModuleManager.get(DTap.class).progress() : ModuleManager.get(TripleTap.class).progress();
               if (now.equals("fertig")) break;
               far = now;
               context.waitTick();
            }
            say("Im Cobweb " + type.getSimpleName() + (run < 2 ? " oben drin" : run < 4 ? " unten drin" : " oben drauf") + ": Crosshair " + aimed + ", Start " + progress + ", kam bis " + far + ", " + needed + " Ticks, Leben " + before + " -> " + ghostHealth());
            disable(type);
         }
         server(world, "fill 2 -60 5 16 -53 20 minecraft:air");

         // Klick, waehrend ich auf den Boden schaue oder dem Gegner den Ruecken zudrehe.
         String[][] clicks = {{"aus, Blick auf den Boden", "0 85", "12.9"}, {"an, Blick auf den Boden", "0 85", "12.9"}, {"an, Ruecken zum Gegner", "180 10", "12.9"}, {"an, im Sprung zur Seite geschaut", "90 60", "12.9"}, {"an, Gegner 5 Bloecke weg", "0 85", "15.8"}};
         for (int run = 0; run < clicks.length; run++) {
            server(world, "kill @e[type=!minecraft:player]");
            server(world, "clear @a");
            server(world, "give @a minecraft:diamond_sword");
            server(world, "summon minecraft:zombie 9.5 -60 " + clicks[run][2] + " {NoAI:1b,Health:1000f,attributes:[{id:\"minecraft:max_health\",base:1000.0}],equipment:{head:{id:\"minecraft:iron_helmet\"}}}");
            server(world, "tp @a 9.5 -60 10.5 " + clicks[run][1]);
            if (run > 0) enable(dev.nightfall.modules.SilentAim.class);
            context.waitTicks(30);
            float before = ghostHealth();
            if (run == 3) context.getInput().holdKeyFor(options -> options.field_1903, 4);
            float[] start = {context.computeOnClient(mc -> mc.field_1773.method_19418().method_19330()), context.computeOnClient(mc -> mc.field_1773.method_19418().method_19329())};
            context.getInput().pressKey(options -> options.field_1886);
            double[] moved = new double[2];
            for (int i = 0; i < 14; i++) {
               context.runOnClient(mc -> {
                  var cam = mc.field_1773.method_19418();
                  moved[0] = Math.max(moved[0], Math.max(Math.abs(net.minecraft.class_3532.method_15393(cam.method_19330() - start[0])), Math.abs(cam.method_19329() - start[1])));
                  moved[1] = Math.max(moved[1], Math.abs(net.minecraft.class_3532.method_15393(mc.field_1724.method_36454() - start[0])) + Math.abs(mc.field_1724.method_36455() - start[1]));
               });
               context.waitTick();
            }
            String end = context.computeOnClient(mc -> String.format(java.util.Locale.ROOT, "%.1f / %.1f", mc.field_1724.method_36454(), mc.field_1724.method_36455()));
            say(String.format(java.util.Locale.ROOT, "SilentAim Schlag %s: Leben %.1f -> %.1f, Bild bewegt %.2f Grad, Spieler %.1f Grad, am Ende %s", clicks[run][0], before, ghostHealth(), moved[0], moved[1], end));
         }
         disable(dev.nightfall.modules.SilentAim.class);
         server(world, "clear @a");
         server(world, "give @a minecraft:obsidian 64");

         server(world, "kill @e[type=minecraft:zombie]");
         server(world, "fill 5 -60 10 14 -53 16 minecraft:air");
         server(world, "summon minecraft:zombie 9.5 -60 13.5 {NoAI:1b}");
         server(world, "tp @a 8.5 -60 8.5 0 8");
         context.waitTicks(5);

         // Bewegungsgrenze: Fly mit 500 Bloecken pro Sekunde darf hoechstens 9 pro Tick machen.
         enable(Fly.class);
         set(Fly.class, "Speed (b/s)", 500);
         context.getInput().holdKey(options -> options.field_1894);
         double fastest = 0.0, lastZ = context.computeOnClient(mc -> mc.field_1724.method_23321());
         for (int i = 0; i < 8; i++) {
            context.waitTick();
            double z = context.computeOnClient(mc -> mc.field_1724.method_23321());
            fastest = Math.max(fastest, Math.abs(z - lastZ));
            lastZ = z;
         }
         context.getInput().releaseKey(options -> options.field_1894);
         say("Fly 500 b/s mit Server-Grenze: " + fastest + " Bloecke pro Tick");
         disable(Fly.class);
         server(world, "tp @a 8.5 -60 8.5 0 8");
         context.waitTicks(20);

         // KnockDisplacement: Flugrichtung einer Kuh messen. Positiv = nach rechts.
         String[][] cases = {{"aus", "0"}, {"Rechts", "60"}, {"Links", "60"}, {"Rechts", "90"}, {"Links", "120"}, {"Zur Gefahr (Lava, Abgrund)", "60"}};
         server(world, "kill @e[type=minecraft:cow]");
         for (int run = 0; run < cases.length; run++) {
            String[] test = cases[run];
            server(world, "fill 4 -61 -14 13 -61 2 minecraft:stone");
            if (run == 5) server(world, "fill 9 -61 -5 13 -61 2 minecraft:lava");
            server(world, "tp @a 8.5 -60 -9.5 0 12");
            server(world, "summon minecraft:cow 8.5 -60 -5.5 {Health:10f,attributes:[{id:\"minecraft:movement_speed\",base:0.0}]}");
            context.waitTicks(25);
            if (run > 0) {
               enable(KnockDisplacement.class);
               set(KnockDisplacement.class, "Richtung", test[0]);
               set(KnockDisplacement.class, "Winkel (Grad)", Double.parseDouble(test[1]));
            }
            context.getInput().holdKey(options -> options.field_1894);
            context.getInput().holdKey(options -> options.field_1867);
            context.waitFor(mc -> mc.field_1692 instanceof net.minecraft.class_1430 && mc.field_1724.method_5739(mc.field_1692) < 2.6F, 60);
            double[] data = new double[5];
            context.runOnClient(mc -> {
               data[0] = mc.field_1692.method_23317(); data[1] = mc.field_1692.method_23321();
               data[2] = data[0] - mc.field_1724.method_23317(); data[3] = data[1] - mc.field_1724.method_23321();
               data[4] = mc.field_1692.method_5628();
            });
            context.runOnClient(mc -> {
               // Wie ein Mausklick: erst das Ereignis vor dem Schlag, sonst der normale Schlag.
               boolean taken = net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback.EVENT.invoker().onClientPlayerPreAttack(mc, mc.field_1724, 1);
               if (!taken) {
                  mc.field_1761.method_2918(mc.field_1724, mc.field_1692);
                  mc.field_1724.method_6104(net.minecraft.class_1268.field_5808);
               }
            });
            context.waitTicks(4);
            context.getInput().releaseKey(options -> options.field_1894);
            context.getInput().releaseKey(options -> options.field_1867);
            context.waitTicks(6);
            context.runOnClient(mc -> {
               var cow = mc.field_1687.method_8469((int)data[4]);
               if (cow == null) { say("Kuh weg"); return; }
               double fx = cow.method_23317() - data[0], fz = cow.method_23321() - data[1];
               double turn = Math.toDegrees(Math.atan2(-fx, fz) - Math.atan2(-data[2], data[3]));
               turn -= 360.0 * Math.round(turn / 360.0);
               say(String.format(java.util.Locale.ROOT, "Knock %s %s: Flugwinkel %.0f Grad, Weite %.2f, Blick danach %.1f", test[0], test[1], turn, Math.hypot(fx, fz), mc.field_1724.method_36454()));
            });
            if (run > 0) disable(KnockDisplacement.class);
            server(world, "kill @e[type=minecraft:cow]");
            server(world, "kill @e[type=minecraft:item]");
         }
         server(world, "fill 4 -61 -14 13 -61 2 minecraft:grass_block");
         server(world, "summon minecraft:cow 6.0 -60 13.0 {NoAI:1b}");
         server(world, "tp @a 8.5 -60 8.5 0 8");
         context.waitTicks(10);

         // AntiKnockback: Treffer von einem Zombie und eine Explosion, gemessen wird, wie weit und hoch es mich wegschleudert.
         String[][] knocks = {{"aus", "", "0", "0"}, {"0 Prozent", "Verringern", "0", "0"}, {"50 Prozent", "Verringern", "50", "50"}, {"Gegenspringen", "Gegenspringen", "0", "0"},
            {"Explosion aus", "", "0", "0"}, {"Explosion an", "Verringern", "0", "0"}};
         for (int run = 0; run < knocks.length; run++) {
            String[] k = knocks[run];
            disable(AntiKnockback.class);
            server(world, "kill @e[type=!minecraft:player]");
            server(world, "effect give @a minecraft:instant_health 1 5");
            server(world, "tp @a 8.5 -60 8.5 0 8");
            server(world, "summon minecraft:zombie 8.5 -60 10.5 {NoAI:1b}");
            context.waitTicks(25);
            if (!k[1].isEmpty()) {
               enable(AntiKnockback.class);
               set(AntiKnockback.class, "Art", k[1]);
               set(AntiKnockback.class, "Rückstoß zur Seite (%)", Integer.parseInt(k[2]));
               set(AntiKnockback.class, "Rückstoß nach oben (%)", Integer.parseInt(k[3]));
            }
            float hp = context.computeOnClient(mc -> mc.field_1724.method_6032());
            if (run < 4) server(world, "execute as @a run damage @s 1 minecraft:mob_attack by @e[type=minecraft:zombie,limit=1]");
            else server(world, "summon minecraft:wind_charge 8.5 -58.9 9.2 {Motion:[0.0d,-1.0d,0.0d]}");
            double far = 0.0, high = 0.0;
            for (int i = 0; i < 20; i++) {
               context.waitTick();
               double[] at = context.computeOnClient(mc -> new double[]{Math.hypot(mc.field_1724.method_23317() - 8.5, mc.field_1724.method_23321() - 8.5), mc.field_1724.method_23318() + 60.0});
               far = Math.max(far, at[0]);
               high = Math.max(high, at[1]);
            }
            say(String.format(java.util.Locale.ROOT, "Rueckstoss %s: %.2f weit, %.2f hoch, Leben %.1f -> %.1f", k[0], far, high, hp, context.computeOnClient(mc -> mc.field_1724.method_6032())));
         }
         disable(AntiKnockback.class);
         server(world, "kill @e[type=!minecraft:player]");
         server(world, "effect give @a minecraft:instant_health 1 5");
         server(world, "tp @a 8.5 -60 8.5 0 8");
         context.waitTicks(10);

         // Ruhige Kamera: Spieler ruckt per Modul-Drehung um 90 Grad, das Bild soll weich folgen. Erst Ich-Ansicht, dann F5.
         enable(dev.nightfall.modules.CalmCamera.class);
         for (int run = 0; run < 2; run++) {
            view(run == 0 ? class_5498.field_26664 : class_5498.field_26665);
            context.waitTicks(3);
            KAMERA_DREHEN = true;
            StringBuilder line = new StringBuilder();
            for (int i = 0; i < 12; i++) {
               context.waitTick();
               String step = context.computeOnClient(mc -> String.format(java.util.Locale.ROOT, " %.0f/%.0f", mc.field_1724.method_36454(), mc.field_1773.method_19418().method_19330()));
               line.append(step);
            }
            say("Kamera " + (run == 0 ? "Ich-Ansicht" : "F5") + " (Spieler/Kamera je Tick):" + line);
         }
         view(class_5498.field_26664);
         look(0.0F, 8.0F);

         SETZEN.clear();
         // D-Tap und Triple-Tap an einem zaehen Zombie.
         for (int run = 0; run < 18; run++) {
            Class<? extends Module> type = (run < 8 || run > 11) && run % 2 == 0 ? DTap.class : TripleTap.class;
            server(world, "gamerule mob_griefing false");
            server(world, "kill @e[type=!minecraft:player]");
            server(world, "fill 0 -61 -20 20 -61 4 minecraft:bedrock");
            server(world, "fill 0 -60 -20 20 -55 4 minecraft:air");
            server(world, "clear @a");
            server(world, run == 3 ? "give @a minecraft:diamond_sword[enchantments={\"minecraft:knockback\":2}]" : "give @a minecraft:diamond_sword");
            server(world, "give @a minecraft:obsidian 64");
            server(world, "give @a minecraft:end_crystal 64");
            // Lauf 5 ohne Axt, Lauf 7 mit der Axt nur im Inventar.
            if (run == 7) server(world, "item replace entity @a inventory.5 with minecraft:netherite_axe");
            else if (run != 5) server(world, "give @a minecraft:netherite_axe");
            server(world, "effect give @a minecraft:resistance 1000 4");
            server(world, "tp @a 8.5 -60 -9.5 0 12");
            if (run == 12 || run == 13) server(world, "fill 4 -60 -8 13 -60 2 minecraft:bedrock");
            if (run == 14 || run == 15) server(world, "setblock 6 -60 -7 minecraft:obsidian");
            if (run > 15) server(world, "fill 7 -61 -8 7 -61 -6 minecraft:obsidian");
            server(world, "summon minecraft:zombie 8.5 " + (run == 12 || run == 13 ? -59 : -60) + " -7.0 {Health:1000f,attributes:[{id:\"minecraft:max_health\",base:1000.0},{id:\"minecraft:movement_speed\",base:0.0}]}");
            if (run == 4 || run == 5) server(world, "setblock 7 -60 -6 minecraft:obsidian");
            if (run == 6 || run == 7) server(world, "fill 0 -61 -20 20 -61 4 minecraft:obsidian");
            if (run == 2) server(world, "fill 5 -60 -9 7 -56 -3 minecraft:bedrock");
            context.waitTicks(30);
            enable(type);
            enable(dev.nightfall.modules.CalmCamera.class);
            set(type, "Auch bei Mobs", true);
            set(type, "Höchster Eigenschaden", 40);
            boolean weak = run == 2 || run == 3 || run == 10 || run == 11;
            if (run > 11) say(run < 14 ? "  (Gegner und Obsidian eins hoeher als ich)" : run < 16 ? "  (Obsidian liegt 2 Bloecke neben dem Gegner bei 6 -60 -7)" : "  (Obsidian im Boden neben dem Gegner, 7 -61 -8 bis -6)");
            if (run > 7 && run < 12) {
               String[] lifts = {"Niedrig", "Hoch"};
               set(type, "Flughöhe nach dem ersten Kristall", lifts[(run - 8) % 2]);
               say("  (Flughoehe " + lifts[(run - 8) % 2] + ")");
            }
            if (run > 3 && run < 8) say(run < 6 ? "  (Obsidian liegt schon rechts)" : "  (Boden ist komplett Obsidian)");
            say("  -- " + type.getSimpleName() + (weak ? ", Schwert nicht aufgeladen, W gehalten" : ", aufgeladen, steht"));
            if (weak) { context.getInput().holdKey(options -> options.field_1867); context.getInput().holdKey(options -> options.field_1894); context.waitTicks(2); }
            context.runOnClient(mc -> {
               if (weak) mc.field_1724.method_6104(net.minecraft.class_1268.field_5808);
               boolean taken = net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback.EVENT.invoker().onClientPlayerPreAttack(mc, mc.field_1724, 1);
               say("  Combo gestartet: " + taken + ", Ziel " + mc.field_1692);
            });
            String last = "";
            float health = 1000.0F;
            double peak = 0.0;
            view(run == 1 ? class_5498.field_26665 : class_5498.field_26664);
            float[] turn = {0.0F, 0.0F, context.computeOnClient(mc -> mc.field_1724.method_36454()), context.computeOnClient(mc -> mc.field_1773.method_19418().method_19330())};
            for (int i = 0; i < 160; i++) {
               String now = (run < 8 || run > 11) && run % 2 == 0 ? ModuleManager.get(DTap.class).progress() : ModuleManager.get(TripleTap.class).progress();
               float hp = context.computeOnClient(mc -> {
                  for (var entity : mc.field_1687.method_18112()) if (entity instanceof net.minecraft.class_1642 zombie) return zombie.method_6032();
                  return -1.0F;
               });
               String where = context.computeOnClient(mc -> {
                  for (var entity : mc.field_1687.method_18112()) if (entity instanceof net.minecraft.class_1642 zombie)
                     return String.format(java.util.Locale.ROOT, "%.1f %.1f %.1f, Abstand %.1f", zombie.method_23317(), zombie.method_23318(), zombie.method_23321(), dev.nightfall.util.Aim.reachTo(zombie));
                  return "weg";
               });
               if (!now.equals(last) || hp != health) say("  Tick " + i + ": " + now + ", Leben " + hp + ", Zombie " + where);
               last = now;
               health = hp;
               if (i > 2) peak = Math.max(peak, context.computeOnClient(mc -> {
                  for (var entity : mc.field_1687.method_18112()) if (entity instanceof net.minecraft.class_1642 zombie) return zombie.method_23318() + 60.0;
                  return 0.0;
               }));
               context.runOnClient(mc -> {
                  float yaw = mc.field_1724.method_36454(), cam = mc.field_1773.method_19418().method_19330();
                  turn[0] = Math.max(turn[0], Math.abs(yaw - turn[2]));
                  turn[1] = Math.max(turn[1], Math.abs(cam - turn[3]));
                  turn[2] = yaw;
                  turn[3] = cam;
               });
               if (i == 5 && run < 2) shot(run == 0 ? "dtap" : "tripletap");
               if (now.equals("fertig") && i > 2) break;
               context.waitTick();
            }
            if (weak) { context.getInput().releaseKey(options -> options.field_1894); context.getInput().releaseKey(options -> options.field_1867); }
            if (run < 2 || run == 12) for (String line : java.util.List.copyOf(SETZEN)) say("  Gesetzt: " + line);
            SETZEN.clear();
            say("  Schlaege: " + ((run < 8 || run > 11) && run % 2 == 0 ? ModuleManager.get(DTap.class).hits() : ModuleManager.get(TripleTap.class).hits()));
            if (type == TripleTap.class) say("  Luftschlag " + run + ": " + ModuleManager.get(TripleTap.class).airHit());
            for (int i = 0; i < 25; i++) {
               context.waitTick();
               peak = Math.max(peak, context.computeOnClient(mc -> {
                  for (var entity : mc.field_1687.method_18112()) if (entity instanceof net.minecraft.class_1642 zombie) return zombie.method_23318() + 60.0;
                  return 0.0;
               }));
            }
            say("  Hoechster Punkt insgesamt: " + peak);
            say(String.format(java.util.Locale.ROOT, "  Groesster Ruck pro Tick%s: Spieler %.1f Grad, Kamera %.1f Grad, Unterschied am Ende %.2f", run == 1 ? " in F5" : "", turn[0], turn[1],
               context.computeOnClient(mc -> mc.field_1773.method_19418().method_19330() - mc.field_1724.method_36454())));
            view(class_5498.field_26664);
            int[] obsidian = new int[1];
            context.runOnClient(mc -> {
               for (int x = 0; x < 20; x++) for (int y = -61; y < -56; y++) for (int z = -20; z < 4; z++)
                  if (mc.field_1687.method_8320(new net.minecraft.class_2338(x, y, z)).method_27852(net.minecraft.class_2246.field_10540)) { obsidian[0]++; if (y > -61) say("  Obsidian bei " + x + " " + y + " " + z); }
            });
            float end = context.computeOnClient(mc -> {
               for (var entity : mc.field_1687.method_18112()) if (entity instanceof net.minecraft.class_1642 zombie) return zombie.method_6032();
               return -1.0F;
            });
            say("  Obsidian im Inventar uebrig: " + context.computeOnClient(mc -> mc.field_1724.method_31548().method_18861(net.minecraft.class_1802.field_8281)) + " von 64");
            say(type.getSimpleName() + ": Obsidian " + obsidian[0] + ", Stand " + last + ", Leben vor dem letzten Kristall " + health + ", danach " + end);
            disable(type);
         }
         server(world, "kill @e[type=!minecraft:player]");
         server(world, "clear @a");
         server(world, "effect clear @a");
         server(world, "fill 0 -61 -20 20 -61 4 minecraft:grass_block");
         server(world, "fill 0 -60 -20 20 -58 4 minecraft:air");
         server(world, "summon minecraft:cow 6.0 -60 13.0 {NoAI:1b}");
         server(world, "tp @a 8.5 -60 8.5 0 8");
         context.waitTicks(10);

         // FastMine: Ticks fuer einen Erdblock mit und ohne.
         for (int run = 0; run < 3; run++) {
            server(world, "setblock 8 -59 10 minecraft:dirt");
            look(0.0F, 0.0F);
            context.waitTicks(10);
            if (run == 1) enable(FastMine.class);
            if (run == 2) set(FastMine.class, "Abbau-Tempo (x)", 20);
            context.runOnClient(mc -> mc.field_1690.field_1886.method_23481(true));
            context.getInput().holdMouse(0);
            int ticks = context.waitFor(mc -> mc.field_1687.method_8320(new net.minecraft.class_2338(8, -59, 10)).method_26215(), 200);
            context.getInput().releaseMouse(0);
            int returned = 0;
            for (int i = 0; i < 25; i++) {
               context.waitTick();
               if (!context.computeOnClient(mc -> mc.field_1687.method_8320(new net.minecraft.class_2338(8, -59, 10)).method_26215())) returned++;
            }
            boolean gone = context.computeOnClient(mc -> mc.field_1687.method_8320(new net.minecraft.class_2338(8, -59, 10)).method_26215());
            say("Erde abgebaut " + (run == 0 ? "ohne FastMine: " : run == 1 ? "FastMine 1,4x: " : "FastMine 20x mit Server-Grenze: ") + ticks + " Ticks, zurueckgesprungen: " + (returned > 0) + ", weg: " + gone);
         }
         // Ohne Server-Grenze und viel zu schnell: der Server muss ablehnen, das Modul muss auf normal zurueckgehen.
         set(FastMine.class, "Server-Grenze einhalten", false);
         server(world, "fill 8 -59 10 8 -59 10 minecraft:oak_planks");
         look(0.0F, 0.0F);
         int back = 0;
         context.getInput().holdMouse(0);
         boolean air = false;
         for (int i = 0; i < 160; i++) {
            context.waitTick();
            boolean now = context.computeOnClient(mc -> mc.field_1687.method_8320(new net.minecraft.class_2338(8, -59, 10)).method_26215());
            if (air && !now) back++;
            air = now;
         }
         context.getInput().releaseMouse(0);
         say("Ohne Grenze mit 20x: Block kam " + back + "x zurueck, am Ende weg: " + air);
         disable(FastMine.class);

         // 2. Bilder der neuen Effekte.
         enable(SkyVisuals.class);
         set(SkyVisuals.class, "Himmel", "Planet");
         look(180.0F, -22.0F);
         shot("himmel-planet");
         for (String style : new String[]{"Nebula", "Eclipse", "Blutmond", "Sonnenuntergang", "Kirschblüte", "Tiefsee"}) {
            set(SkyVisuals.class, "Himmel", style);
            shot("himmel-" + style.replace("ü", "ue").toLowerCase());
         }
         set(SkyVisuals.class, "Himmel", "Galaxie");
         shot("himmel-galaxie");
         set(SkyVisuals.class, "Himmel", "Synthwave");
         look(180.0F, -5.0F);
         shot("himmel-synthwave");
         set(SkyVisuals.class, "Himmel", "Aurora");

         look(0.0F, 15.0F);
         server(world, "summon minecraft:zombie 9.5 -60 13.5 {NoAI:1b}");
         enable(Hitbox.class);
         enable(AncientDepri.class);
         context.waitTicks(20);
         shot("hitbox-debris");
         disable(Hitbox.class);
         disable(AncientDepri.class);

         enable(GhostSkin.class);
         view(class_5498.field_26666);
         set(GhostSkin.class, "Geisternebel (pro Sek.)", 6);
         look(20.0F, 0.0F);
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
         // Block unter mir mitten im Effekt entfernen, dann weiter springen: muss jedes Mal wieder funktionieren.
         server(world, "fill 7 -61 7 9 -61 9 minecraft:air");
         context.waitTicks(30);
         server(world, "fill 7 -61 7 9 -61 9 minecraft:stone_slab");
         server(world, "tp @a 8.5 -60 8.5 0 45");
         context.waitTicks(30);
         for (int jump = 1; jump <= 8; jump++) {
            context.runOnClient(mc -> mc.field_1724.method_6043());
            context.waitFor(mc -> !mc.field_1724.method_24828(), 40);
            context.waitFor(mc -> mc.field_1724.method_24828(), 100);
            context.waitTicks(3);
            int lifted = context.computeOnClient(mc -> ModuleManager.get(JumpCircles.class).liftedBlocks());
            say("Sprung " + jump + ": " + lifted + " Bloecke angehoben");
            if (jump == 8) shot("bloecke-nach-8-spruengen");
            context.waitTicks(25);
         }
         server(world, "fill 7 -61 7 9 -61 9 minecraft:grass_block");
         server(world, "tp @a 8.5 -60 8.5 0 8");
         disable(JumpCircles.class);

         enable(Atmosphere.class);
         look(0.0F, 5.0F);
         context.waitTicks(80);
         shot("atmosphaere");
         disable(Atmosphere.class);

         enable(BaseFinder.class);
         enable(ChunkEsp.class);
         // Echte Test-Basis bauen, die der BaseFinder selbst finden muss.
         server(world, "fill 2 -60 18 9 -59 19 minecraft:chest");
         server(world, "fill 2 -60 21 9 -60 21 minecraft:hopper");
         server(world, "fill 2 -60 23 9 -60 23 minecraft:furnace");
         server(world, "fill 2 -60 25 9 -60 25 minecraft:redstone_block");
         server(world, "fill 2 -60 26 9 -60 26 minecraft:piston");
         server(world, "fill 18 -60 18 25 -60 19 minecraft:barrel");
         server(world, "fill 18 -60 21 25 -60 21 minecraft:hopper");
         server(world, "fill 18 -60 23 25 -60 23 minecraft:furnace");
         server(world, "tp @a 8.5 -55 4.5 0 25");
         context.waitTicks(60);
         context.runOnClient(mc -> say("SUS vom BaseFinder: " + ModuleManager.get(BaseFinder.class).suspects().size()));
         server(world, "tp @a 12.5 -60 2.5 0 5");
         context.waitTicks(20);
         context.runOnClient(mc -> { if (ModuleManager.get(BaseFinder.class).suspects().isEmpty()) markChunks(mc); });
         shot("chunk-raender-oben");
         // Jetzt unter einer Steindecke mit einer Wand davor.
         server(world, "fill 0 -52 -8 31 -46 10 minecraft:stone");
         server(world, "fill 0 -60 8 31 -47 9 minecraft:stone");
         context.waitTicks(20);
         context.runOnClient(mc -> { if (ModuleManager.get(BaseFinder.class).suspects().isEmpty()) markChunks(mc); });
         shot("chunk-raender-unter-der-erde");
         server(world, "fill 0 -60 -8 31 -46 10 minecraft:air");
         disable(ChunkEsp.class);
         disable(BaseFinder.class);

         // 3. Freecam und Windcharge-Ablauf.
         enable(ParticleTrail.class);
         look(0.0F, 20.0F);
         context.getInput().holdKeyFor(options -> options.field_1894, 14);
         shot("partikelspur");
         disable(ParticleTrail.class);
         enable(FreecamController.class);
         context.getInput().holdKeyFor(options -> options.field_1903, 15);
         context.waitTicks(3);
         shot("freecam");
         disable(FreecamController.class);
         context.runOnClient(mc -> mc.method_1507(new NightfallGuiScreen()));
         context.waitTicks(20);
         // Direkt tippen: muss ohne Klick in der Suche landen.
         for (int key : new int[]{84, 65, 80}) context.getInput().pressKey(key);
         context.waitTicks(3);
         shot("menue-suche");
         context.runOnClient(mc -> mc.method_1507(new NightfallGuiScreen()));
         context.waitTicks(10);
         shot("menue");
         context.runOnClient(mc -> mc.method_1507(null));
         // StorageESP: Formen, Doppelkiste, Farben, Merken und ob die Boxen fest am Block sitzen.
         server(world, "kill @e[type=!minecraft:player]");
         server(world, "fill 0 -61 -20 20 -61 20 minecraft:grass_block");
         server(world, "fill 0 -60 -20 20 -55 20 minecraft:air");
         server(world, "setblock 5 -60 4 minecraft:chest[facing=north,type=left]");
         server(world, "setblock 6 -60 4 minecraft:chest[facing=north,type=right]");
         server(world, "setblock 8 -60 4 minecraft:barrel");
         server(world, "setblock 10 -60 4 minecraft:red_shulker_box");
         server(world, "setblock 11 -60 4 minecraft:black_shulker_box");
         server(world, "setblock 13 -60 5 minecraft:ender_chest");
         server(world, "setblock 10 -60 12 minecraft:chest");
         server(world, "setblock 9 -60 8 minecraft:stone");
         server(world, "setblock 9 -59 8 minecraft:stone");
         server(world, "setblock 9 -60 9 minecraft:barrel");
         server(world, "time set noon");
         server(world, "tp @a 8.5 -60 -2.5 0 14");
         view(class_5498.field_26664);
         enable(StorageEsp.class);
         set(StorageEsp.class, "Ender Chest", true);
         context.waitTicks(20);
         for (String style : new String[]{"Glas", "Ecken", "Nur Linien"}) {
            set(StorageEsp.class, "3D-Aussehen", style);
            context.waitTicks(8);
            shot("storage-" + style.replace(" ", "-").toLowerCase());
         }
         set(StorageEsp.class, "3D-Aussehen", "Glas");
         server(world, "tp @a 9.0 -60 0.5 0 12");
         context.waitTicks(12);
         shot("storage-nah");
         int[] near = context.computeOnClient(mc -> ModuleManager.get(StorageEsp.class).counts());
         say("StorageESP: " + near[0] + " Boxen (mit richtiger Doppelkiste eine weniger als vorher 18), " + near[1] + " gemerkt");
         // Beim Laufen mit Laufwackeln: weicht die alte eigene Rechnung vom echten Weltbild ab?
         context.getInput().holdKey(options -> options.field_1894);
         double worst = 0.0;
         for (int i = 0; i < 12; i++) {
            context.waitTick();
            worst = Math.max(worst, context.computeOnClient(mc -> {
               double[] exact = new double[2], old = new double[2];
               float delta = dev.nightfall.util.Projection.tickDelta();
               int w = mc.method_22683().method_4486(), h = mc.method_22683().method_4502();
               dev.nightfall.util.Projection.update(mc, delta, w, h);
               boolean a = dev.nightfall.util.Projection.project(8.0, -59.0, 12.0, exact);
               dev.nightfall.util.Projection.recompute = true;
               dev.nightfall.util.Projection.update(mc, delta, w, h);
               boolean b = dev.nightfall.util.Projection.project(8.0, -59.0, 12.0, old);
               dev.nightfall.util.Projection.recompute = false;
               dev.nightfall.util.Projection.update(mc, delta, w, h);
               return a && b ? Math.hypot(exact[0] - old[0], exact[1] - old[1]) : -1.0;
            }));
         }
         context.getInput().releaseKey(options -> options.field_1894);
         say(String.format(java.util.Locale.ROOT, "ESP beim Laufen: alte Rechnung lag bis zu %.3f Pixel neben dem Weltbild", worst));
         // Weit weg: Chunk ist nicht mehr geladen, die Kisten sollen trotzdem gezeigt werden.
         set(StorageEsp.class, "Reichweite", 512);
         server(world, "tp @a 408.5 -60 4.5 90 0");
         context.waitTicks(100);
         int[] away = context.computeOnClient(mc -> ModuleManager.get(StorageEsp.class).counts());
         say("StorageESP aus 400 Bloecken: " + away[0] + " Boxen, davon " + away[1] + " gemerkt aus nicht geladenen Chunks");
         shot("storage-weit");
         // Kiste abgebaut, waehrend ich weg bin: nach dem Zurueckkommen muss sie verschwinden.
         server(world, "forceload add 0 0");
         server(world, "setblock 8 -60 4 minecraft:air");
         server(world, "tp @a 8.5 -60 -2.5 0 14");
         context.waitTicks(80);
         int[] returned = context.computeOnClient(mc -> ModuleManager.get(StorageEsp.class).counts());
         say("StorageESP zurueck, ein Fass abgebaut: " + returned[0] + " Boxen (eine weniger als davor), " + returned[1] + " gemerkt");
         enable(BlockESP.class);
         disable(BlockESP.class);
         disable(StorageEsp.class);

         // Hugo-Modus: dreimal derselbe Bau (einmal gedreht, einmal mit fehlendem Werfer) und eine Basis, die es nur einmal gibt.
         server(world, "tp @a 8.5 -60 8.5 0 8");
         context.waitTicks(20);
         String[] parts = {"0 0 barrel", "1 0 barrel", "2 0 barrel", "0 2 barrel", "1 1 hopper", "2 1 hopper", "3 3 furnace", "3 0 furnace", "3 1 dispenser"};
         int[][] spots = {{36, 5, 0}, {57, 52, 1}, {-44, -28, 0}};
         for (int n = 0; n < spots.length; n++) {
            for (int i = 0; i < parts.length - (n == 2 ? 1 : 0); i++) {
               String[] q = parts[i].split(" ");
               int px = Integer.parseInt(q[0]), pz = Integer.parseInt(q[1]);
               int bx = spots[n][0] + (spots[n][2] == 1 ? -pz : px), bz = spots[n][1] + (spots[n][2] == 1 ? px : pz);
               server(world, "setblock " + bx + " -60 " + bz + " minecraft:" + q[2]);
            }
         }
         for (String real : new String[]{"-42 -60 40 barrel", "-42 -59 40 barrel", "-38 -60 42 barrel", "-37 -60 40 barrel", "-36 -60 44 barrel", "-39 -60 43 hopper", "-35 -60 41 hopper", "-38 -60 45 furnace", "-34 -60 44 dispenser"})
            server(world, "setblock " + real.replaceFirst(" ([a-z]+)$", " minecraft:$1"));
         enable(BaseFinder.class);
         set(BaseFinder.class, "Rescan (s)", 2);
         int[][] where = {{36, 5}, {57, 52}, {-44, -28}, {-38, 42}};
         for (int round = 0; round < 3; round++) {
            if (round == 1) set(BaseFinder.class, "Hugo-Modus (Fake-Basen ausblenden)", false);
            if (round == 2) set(BaseFinder.class, "Hugo-Modus (Fake-Basen ausblenden)", true);
            context.waitTicks(round == 0 ? 400 : 60);
            String seen = context.computeOnClient(mc -> {
               BaseFinder finder = ModuleManager.get(BaseFinder.class);
               StringBuilder line = new StringBuilder();
               for (int[] w : where) {
                  boolean shown = false;
                  for (var r : finder.suspects()) shown |= Math.abs(r.cx - (w[0] >> 4)) <= 0 && Math.abs(r.cz - (w[1] >> 4)) <= 0;
                  line.append(shown ? "sichtbar " : finder.isFakeChunk(w[0] >> 4, w[1] >> 4) ? "FAKE " : "fehlt ");
               }
               return line + "| Plaene " + finder.fakes().fakeLayouts() + ", Fake-Chunks " + finder.fakes().fakeChunks() + ", sichtbare Basen " + finder.suspects().size();
            });
            say("Hugo-Modus " + (round == 1 ? "AUS" : "AN") + " (Kopie, gedreht, beschaedigt, echte): " + seen);
         }
         disable(BaseFinder.class);

         // Verbundene Boxen, Spieler-Boxen und Lichtwerte.
         server(world, "kill @e[type=!minecraft:player]");
         server(world, "clear @a");
         server(world, "fill -4 -60 -30 22 -50 20 minecraft:air");
         server(world, "fill -4 -61 -30 22 -61 20 minecraft:stone");
         server(world, "fill 3 -60 -2 7 -60 -2 minecraft:barrel");
         for (String l : new String[]{"10 -60 -2", "11 -60 -2", "10 -59 -2"}) server(world, "setblock " + l + " minecraft:barrel");
         for (int k = 0; k < 4; k++) server(world, "setblock " + (13 + k % 2) + " " + (-60 + k / 2) + " -2 minecraft:chest[facing=north]");
         server(world, "setblock 16 -60 -2 minecraft:red_shulker_box");
         server(world, "setblock 17 -60 -2 minecraft:blue_shulker_box");
         server(world, "tp @a 9.5 -60 -9.5 0 12");
         view(class_5498.field_26664);
         enable(StorageEsp.class);
         context.waitTicks(30);
         shot("storage-verbunden");
         say("Storage verbunden: " + context.computeOnClient(mc -> ModuleManager.get(StorageEsp.class).shapeInfo()));
         look(33.0F, 8.0F);
         context.waitTicks(10);
         shot("storage-anschauen");
         server(world, "fill -4 -60 -4 22 -50 0 minecraft:stone");
         disable(StorageEsp.class);
         // Hinter dieser Wand stehen zwei "Spieler".
         server(world, "fill -4 -60 -5 22 -50 -3 minecraft:air");
         server(world, "fill 2 -60 -4 17 -56 -4 minecraft:stone");
         server(world, "fill -4 -60 -2 22 -50 0 minecraft:air");
         server(world, "summon minecraft:zombie 9.5 -60 -1.5 {NoAI:1b,CustomName:'Testgegner',Health:13f,equipment:{head:{id:\"minecraft:netherite_helmet\"},chest:{id:\"minecraft:diamond_chestplate\"},legs:{id:\"minecraft:diamond_leggings\"},feet:{id:\"minecraft:netherite_boots\"},mainhand:{id:\"minecraft:netherite_sword\"},offhand:{id:\"minecraft:totem_of_undying\"}}}");
         server(world, "summon minecraft:zombie 13.5 -60 2.5 {NoAI:1b}");
         server(world, "tp @a 9.5 -60 -9.5 0 5");
         enable(dev.nightfall.modules.PlayerEsp.class);
         context.runOnClient(mc -> ModuleManager.get(dev.nightfall.modules.PlayerEsp.class).mobsToo = true);
         context.waitTicks(15);
         shot("spieler-box");
         context.runOnClient(mc -> ModuleManager.get(dev.nightfall.modules.PlayerEsp.class).mobsToo = false);
         disable(dev.nightfall.modules.PlayerEsp.class);
         server(world, "kill @e[type=!minecraft:player]");
         server(world, "setblock 9 -60 -1 minecraft:torch");
         enable(dev.nightfall.modules.LightEsp.class);
         server(world, "tp @a 9.5 -60 -9.5 0 20");
         context.waitTicks(40);
         shot("lichtwerte");
         say("Light ESP: " + context.computeOnClient(mc -> ModuleManager.get(dev.nightfall.modules.LightEsp.class).valueInfo()));
         disable(dev.nightfall.modules.LightEsp.class);
         // Spieler-Aktivitaet: ein Steinblock mit Gang 1x3, Treppe nach unten, Schacht, ausgewachsenen Clustern, Seetang, Items.
         server(world, "kill @e[type=!minecraft:player]");
         server(world, "tp @a 30.5 -44 46.5 0 10");
         server(world, "fill 29 -46 45 31 -46 47 minecraft:stone");
         context.waitTicks(40);
         String[] traceCases = {"nur Stein mit Hoehle", "Gang 1x3", "Treppe nach unten", "Schacht", "Cluster", "Seetang", "Items und Boot", "gesetzte Bloecke"};
         for (int n = 0; n < traceCases.length; n++) {
            int ox = 16 * (n % 4), oz = 16 * (2 + n / 4);
            String stone = "fill " + ox + " -60 " + oz + " " + (ox + 15) + " -46 " + (oz + 15) + " minecraft:stone";
            server(world, stone);
            if (n == 0) server(world, "fill " + (ox + 3) + " -56 " + (oz + 3) + " " + (ox + 9) + " -52 " + (oz + 10) + " minecraft:air");
            if (n == 1) server(world, "fill " + (ox + 2) + " -55 " + (oz + 6) + " " + (ox + 13) + " -53 " + (oz + 6) + " minecraft:air");
            if (n == 2) for (int k = 0; k < 8; k++) server(world, "fill " + (ox + 3 + k) + " " + (-50 - k) + " " + (oz + 7) + " " + (ox + 3 + k) + " " + (-48 - k) + " " + (oz + 7) + " minecraft:air");
            if (n == 3) server(world, "fill " + (ox + 7) + " -58 " + (oz + 7) + " " + (ox + 7) + " -47 " + (oz + 7) + " minecraft:air");
            if (n == 4) { server(world, "fill " + (ox + 4) + " -55 " + (oz + 4) + " " + (ox + 8) + " -55 " + (oz + 8) + " minecraft:budding_amethyst"); server(world, "fill " + (ox + 4) + " -54 " + (oz + 4) + " " + (ox + 8) + " -53 " + (oz + 8) + " minecraft:air"); server(world, "fill " + (ox + 4) + " -54 " + (oz + 4) + " " + (ox + 8) + " -54 " + (oz + 6) + " minecraft:amethyst_cluster"); server(world, "setblock " + (ox + 4) + " -54 " + (oz + 8) + " minecraft:small_amethyst_bud"); }
            if (n == 5) { server(world, "fill " + (ox + 3) + " -55 " + (oz + 3) + " " + (ox + 12) + " -52 " + (oz + 5) + " minecraft:water"); server(world, "fill " + (ox + 3) + " -55 " + (oz + 4) + " " + (ox + 12) + " -55 " + (oz + 4) + " minecraft:kelp[age=25]"); }
            if (n == 6) { for (int k = 0; k < 4; k++) server(world, "summon minecraft:item " + (ox + 5 + k) + " -44 " + (oz + 6) + " {Item:{id:\"minecraft:diamond\",count:" + (k + 1) + "},PickupDelay:32767}"); server(world, "summon minecraft:oak_boat " + (ox + 8) + " -44 " + (oz + 10)); }
            if (n == 7) { server(world, "fill " + (ox + 4) + " -56 " + (oz + 4) + " " + (ox + 10) + " -52 " + (oz + 10) + " minecraft:air"); server(world, "fill " + (ox + 4) + " -56 " + (oz + 4) + " " + (ox + 9) + " -56 " + (oz + 4) + " minecraft:cobblestone"); for (int k = 0; k < 5; k++) server(world, "setblock " + (ox + 5 + k) + " -56 " + (oz + 7) + " minecraft:torch"); }
         }
         enable(BaseFinder.class);
         enable(dev.nightfall.modules.ClusterEsp.class);
         set(BaseFinder.class, "Rescan (s)", 2);
         for (int round = 0; round < 2; round++) {
            set(BaseFinder.class, "Hugo-Modus (Fake-Basen ausblenden)", round == 0);
            context.waitTicks(200);
            for (int n = 0; n < traceCases.length; n++) {
               int cx = n % 4, cz = 2 + n / 4;
               String found = context.computeOnClient(mc -> { var r = ModuleManager.get(BaseFinder.class).get(cx, cz); return r == null ? "nichts" : r.activity ? "AKTIVITAET " + Math.round(r.score * 10) / 10.0 + " " + r.reasons : "normal (" + r.status + ")"; });
               say("Aktivitaet, Hugo " + (round == 0 ? "AN" : "AUS") + ", " + traceCases[n] + ": " + found);
            }
         }
         set(BaseFinder.class, "Hugo-Modus (Fake-Basen ausblenden)", true);
         server(world, "tp @a 8.5 -45 42.5 90 20");
         context.waitTicks(20);
         server(world, "tp @a 12.5 -45 46.5 20 40");
         context.waitTicks(40);
         say("Cluster-ESP: " + context.computeOnClient(mc -> ModuleManager.get(dev.nightfall.modules.ClusterEsp.class).info()));
         shot("cluster");
         disable(dev.nightfall.modules.ClusterEsp.class);
         disable(BaseFinder.class);
         server(world, "kill @e[type=!minecraft:player]");
         server(world, "fill 0 -60 32 63 -46 47 minecraft:air");
         server(world, "fill 0 -60 48 63 -46 63 minecraft:air");
         server(world, "tp @a 9.5 -60 -9.5 0 12");
         context.waitTicks(40);

         // Gegner, der nicht hochfliegt: einmal nie, einmal erst nach dem zweiten Schlag.
         for (int run = 0; run < 4; run++) {
            Class<? extends Module> type = run % 2 == 0 ? DTap.class : TripleTap.class;
            server(world, "kill @e[type=!minecraft:player]");
            server(world, "fill -4 -60 -30 22 -50 20 minecraft:air");
            server(world, "fill -4 -61 -30 22 -61 20 minecraft:bedrock");
            server(world, "clear @a");
            server(world, "give @a minecraft:diamond_sword");
            server(world, "give @a minecraft:obsidian 64");
            server(world, "give @a minecraft:end_crystal 64");
            server(world, "effect give @a minecraft:resistance 1000 4");
            server(world, "summon minecraft:zombie 9.5 -60 -7.0 {Health:1000f,attributes:[{id:\"minecraft:max_health\",base:1000.0},{id:\"minecraft:movement_speed\",base:0.0},{id:\"minecraft:knockback_resistance\",base:1.0}]}");
            server(world, "tp @a 9.5 -60 -9.5 0 12");
            context.waitTicks(25);
            enable(type);
            set(type, "Auch bei Mobs", true);
            set(type, "Höchster Eigenschaden", 40);
            context.getInput().pressKey(options -> options.field_1886);
            String far = "";
            int used = 0;
            for (; used < 170; used++) {
               if (run > 1 && used == 7) server(world, "attribute @e[type=minecraft:zombie,limit=1] minecraft:knockback_resistance base set 0");
               context.waitTick();
               String now = run % 2 == 0 ? ModuleManager.get(DTap.class).progress() : ModuleManager.get(TripleTap.class).progress();
               if (now.equals("fertig") && used > 2) break;
               far = now;
            }
            int again = run % 2 == 0 ? ModuleManager.get(DTap.class).retries() : ModuleManager.get(TripleTap.class).retries();
            say("Kein Hochflug " + type.getSimpleName() + (run < 2 ? " (fliegt nie)" : " (fliegt ab dem zweiten Schlag)") + ": " + again + " mal nachgeschlagen, kam bis " + far + ", " + used + " Ticks, Leben " + ghostHealth());
            disable(type);
         }

         // AutoPvP in verschiedenen Lagen. Die Zombies schlagen wirklich zurueck.
         String tank = "{Health:400f,PersistenceRequired:1b,attributes:[{id:\"minecraft:max_health\",base:400.0}],equipment:{head:{id:\"minecraft:iron_helmet\"}}}";
         String normal = "{PersistenceRequired:1b,equipment:{head:{id:\"minecraft:iron_helmet\"}}}";
         String still = "{Health:400f,attributes:[{id:\"minecraft:max_health\",base:400.0},{id:\"minecraft:movement_speed\",base:0.0}],equipment:{head:{id:\"minecraft:iron_helmet\"}}}";
         String[] fights = {"Zweikampf", "drei Gegner", "auf 9x9-Plattform", "hinter einer Mauer", "Pearl auf 26 Bloecke", "wenig Leben, isst", "D-Tap", "Triple-Tap", "Windcharge und Mace", "nur Axt", "unter niedriger Decke", "Lava in der Mitte"};
         for (int run = 0; run < fights.length; run++) {
            server(world, "kill @e[type=!minecraft:player]");
            server(world, "clear @a");
            server(world, "effect clear @a");
            server(world, "fill -4 -60 -30 22 -50 20 minecraft:air");
            server(world, "fill -4 -49 -30 22 -41 20 minecraft:air");
            server(world, "fill -4 -61 -30 22 -61 20 minecraft:stone");
            for (String slot : new String[]{"head minecraft:diamond_helmet", "chest minecraft:diamond_chestplate", "legs minecraft:diamond_leggings", "feet minecraft:diamond_boots"}) server(world, "item replace entity @a armor." + slot.replace(" ", " with "));
            server(world, run == 9 ? "give @a minecraft:netherite_axe" : "give @a minecraft:diamond_sword");
            boolean high = run == 2;
            if (high) server(world, "fill 4 -50 -10 12 -50 -2 minecraft:stone");
            int groundY = high ? -49 : -60;
            if (run == 3) { server(world, "fill 2 -60 -2 15 -58 -2 minecraft:bedrock"); server(world, "fill 15 -60 -8 15 -58 -2 minecraft:bedrock"); }
            if (run == 4) server(world, "give @a minecraft:ender_pearl 16");
            if (run == 5) { server(world, "give @a minecraft:golden_apple 16"); }
            if (run == 6 || run == 7) { server(world, "give @a minecraft:obsidian 64"); server(world, "give @a minecraft:end_crystal 64"); server(world, "effect give @a minecraft:resistance 1000 3"); server(world, "fill -4 -61 -30 22 -61 20 minecraft:bedrock"); }
            if (run == 8) { server(world, "give @a minecraft:mace"); server(world, "give @a minecraft:wind_charge 64"); }
            if (run == 10) server(world, "fill -4 -58 -30 22 -58 20 minecraft:stone");
            if (run == 11) server(world, "fill 6 -61 -5 11 -61 -4 minecraft:lava");
            server(world, "effect give @a minecraft:instant_health 1 5");
            server(world, "effect give @a minecraft:saturation 1 10");
            server(world, "tp @a 8.5 " + groundY + " -8.5 0 0");
            context.waitTicks(25);
            enable(dev.nightfall.modules.AutoPvp.class);
            set(dev.nightfall.modules.AutoPvp.class, "Auch Monster bekämpfen", true);
            set(dev.nightfall.modules.AutoPvp.class, "Kristall-Kombis", run == 6 ? "D-Tap" : run == 7 ? "Triple-Tap" : "Aus");
            if (run == 6 || run == 7) for (Class<? extends Module> type : java.util.List.of(DTap.class, TripleTap.class)) set(type, "Höchster Eigenschaden", 40);
            context.runOnClient(mc -> { var bot = ModuleManager.get(dev.nightfall.modules.AutoPvp.class); bot.hits = bot.crits = bot.smashes = bot.combos = bot.pearls = bot.eaten = 0; });
            if (run == 5) server(world, "damage @p 14 minecraft:magic");
            String steady = tank.replace("base:400.0}", "base:400.0},{id:\"minecraft:knockback_resistance\",base:1.0}");
            String who = run == 2 || run == 11 ? steady : run == 1 ? normal : run == 4 || run == 8 ? still : tank;
            server(world, "summon minecraft:zombie 8.5 " + groundY + " " + (run == 4 ? "17.5 " : run == 3 ? "3.5 " : run == 2 ? "-3.5 " : "0.5 ") + who);
            if (run == 1) { server(world, "summon minecraft:zombie 4.5 -60 0.5 " + who); server(world, "summon minecraft:zombie 12.5 -60 0.5 " + who); }
            float lowest = 40.0F;
            java.util.ArrayDeque<String> trace = new java.util.ArrayDeque<>();
            boolean fell = false;
            double deepest = 99.0;
            int firstHit = -1, dead = -1;
            String shotName = run == 0 ? "autopvp" : null;
            for (int i = 0; i < 300; i++) {
               context.waitTick();
               if (i == 70 && shotName != null) shot(shotName);
               String[] now = context.computeOnClient(mc -> {
                  int alive = 0;
                  for (var entity : mc.field_1687.method_18112()) if (entity instanceof net.minecraft.class_1642 zombie && zombie.method_5805()) alive++;
                  return mc.field_1724.method_6032() + ";" + mc.field_1724.method_23318() + ";" + ModuleManager.get(dev.nightfall.modules.AutoPvp.class).hits + ";" + alive;
               }).split(";");
               lowest = Math.min(lowest, Float.parseFloat(now[0]));
               if (run == 2 && !fell) {
                  trace.addLast(context.computeOnClient(mc -> String.format(java.util.Locale.ROOT, "[%.1f %.1f %.1f v%.2f/%.2f h%d %s]", mc.field_1724.method_23317(), mc.field_1724.method_23318(), mc.field_1724.method_23321(),
                     mc.field_1724.method_18798().field_1352, mc.field_1724.method_18798().field_1350, mc.field_1724.field_6235, mc.field_1724.method_24828() ? "B" : "L")));
                  if (trace.size() > 16) trace.removeFirst();
                  if (Double.parseDouble(now[1]) < groundY - 0.6) { fell = true; say("AutoPvP Sturz: " + String.join(" ", trace)); }
               }
               deepest = Math.min(deepest, Double.parseDouble(now[1]));
               if (firstHit < 0 && !now[2].equals("0")) firstHit = i;
               if (i > 20 && now[3].equals("0")) { dead = i; break; }
            }
            int nr = run;
            String stats = context.computeOnClient(mc -> { var bot = ModuleManager.get(dev.nightfall.modules.AutoPvp.class);
               return bot.hits + " Schlaege, " + bot.crits + " Crits, " + bot.smashes + " Mace, " + bot.combos + " Kombis, " + bot.pearls + " Pearls, " + bot.eaten + " gegessen, an: " + bot.isEnabled(); });
            say(String.format(java.util.Locale.ROOT, "AutoPvP %s: erster Schlag Tick %d, %s, Gegner hat noch %.0f, %s, mein tiefstes Leben %.1f, tiefster Punkt %.1f", fights[nr], firstHit, stats, ghostHealth(), dead < 0 ? "lebt" : "besiegt nach Tick " + dead, lowest, deepest - groundY));
            disable(dev.nightfall.modules.AutoPvp.class);
            context.runOnClient(mc -> { if (mc.field_1724.method_29504()) mc.field_1724.method_7331(); });
            context.waitTicks(10);
         }
         server(world, "clear @a");
         server(world, "effect clear @a");
         server(world, "fill -4 -60 -30 22 -50 20 minecraft:air");
         server(world, "fill -4 -61 -30 22 -61 20 minecraft:stone");

         // ElyWeb: Zombies mit Mace werden auf mich geschleudert.
         server(world, "kill @e[type=!minecraft:player]");
         enable(dev.nightfall.modules.ElyWeb.class);
         context.runOnClient(mc -> ModuleManager.get(dev.nightfall.modules.ElyWeb.class).mobsToo = true);
         // Name, Start x/y/z relativ zu mir, Zielversatz x.
         String[][] flights = {{"flach von vorne", "0 1 26 0"}, {"schraeg von oben", "0 16 22 0"}, {"steil von oben", "0 24 8 0"}, {"schraeg von hinten", "0 12 -18 0"}, {"schraeg von der Seite", "11 14 12 0"}, {"senkrecht von oben", "0 24 0 0"}, {"fliegt 9 Bloecke vorbei", "9 6 24 9"}, {"ohne Mace", "0 16 22 0"}, {"Elytra von vorne oben", "0 20 30 0"}, {"Elytra steil", "0 28 16 0"}, {"Elytra von der Seite", "24 14 8 0"}, {"Elytra von hinten flach", "0 7 -24 0"}, {"Sturzflug mit Schwerkraft", "0 30 12 0"}, {"ich laufe ihm entgegen", "0 18 26 0"}};
         for (int run = 0; run < flights.length; run++) {
            String[] q = flights[run][1].split(" ");
            double sx = Double.parseDouble(q[0]), sy = Double.parseDouble(q[1]), sz = Double.parseDouble(q[2]), tx = Double.parseDouble(q[3]);
            server(world, "kill @e[type=!minecraft:player]");
            server(world, "fill -2 -60 -30 20 -55 20 minecraft:air");
            server(world, "fill -2 -61 -30 20 -61 20 minecraft:stone");
            server(world, "clear @a");
            server(world, "give @a minecraft:diamond_sword");
            server(world, "give @a minecraft:cobweb 16");
            server(world, "effect give @a minecraft:resistance 1000 4");
            server(world, "tp @a 8.5 -60 -5.5 0 0");
            context.waitTicks(50);
            double flat = (1.0 - Math.pow(0.91, 14)) / 0.09, tall = (1.0 - Math.pow(0.98, 14)) / 0.02;
            if (run > 7) {
               double len = Math.sqrt(sx * sx + sy * sy + sz * sz);
               boolean glide = run != 12;
               double fast = glide ? 1.7 : 0.0;
               server(world, String.format(java.util.Locale.ROOT, "summon minecraft:zombie %.2f %.2f %.2f {Silent:1b,%sHealth:1000f,%sRotation:[%.1ff,%.1ff],Motion:[%.3f,%.3f,%.3f],attributes:[{id:\"minecraft:max_health\",base:1000.0},{id:\"minecraft:movement_speed\",base:0.0}],equipment:{mainhand:{id:\"minecraft:mace\"}%s}}",
                  8.5 + sx, -60 + sy, -5.5 + sz, glide ? "FallFlying:1b," : "", glide ? "NoAI:1b," : "", Math.toDegrees(Math.atan2(sx, -sz)), Math.toDegrees(Math.atan2(sy, Math.hypot(sx, sz))),
                  glide ? -sx / len * fast : -sx / flat * 0.8, glide ? -sy / len * fast : 0.0, glide ? -sz / len * fast : -sz / flat * 0.8, glide ? ",chest:{id:\"minecraft:elytra\"}" : ""));
               if (run == 13) context.getInput().holdKey(options -> options.field_1894);
            } else server(world, String.format(java.util.Locale.ROOT, "summon minecraft:zombie %.2f %.2f %.2f {NoGravity:1b,Silent:1b,Health:1000f,Motion:[%.3f,%.3f,%.3f],%sattributes:[{id:\"minecraft:max_health\",base:1000.0},{id:\"minecraft:movement_speed\",base:0.0}]}",
               8.5 + sx, -60 + sy, -5.5 + sz, (tx - sx) / flat, (0.3 - sy) / tall, -sz / flat, run == 7 ? "" : "equipment:{mainhand:{id:\"minecraft:mace\"}},"));
            String caught = "nie im Cobweb";
            double nearest = 99.0, before = 99.0;
            int webs = 0, firstWeb = -1, meInWeb = 0;
            double startGap = Math.sqrt(sx * sx + sy * sy + sz * sz);
            double[] glideSpeed = {-sx / startGap * 1.7, -sy / startGap * 1.7, -sz / startGap * 1.7};
            for (int i = 0; i < 45; i++) {
               // Ein Elytra-Spieler zielt bis zuletzt auf mich.
               if (run > 7 && run != 12) world.getServer().runOnServer(server -> pilot(server, glideSpeed));
               context.waitTick();
               String now = context.computeOnClient(mc -> {
                  int n = 0;
                  for (int x = 2; x < 15; x++) for (int y = -61; y < -53; y++) for (int z = -12; z < 2; z++)
                     if (mc.field_1687.method_8320(new net.minecraft.class_2338(x, y, z)).method_27852(net.minecraft.class_2246.field_10343)) n++;
                  for (var entity : mc.field_1687.method_18112()) if (entity instanceof net.minecraft.class_1642 zombie) {
                     boolean in = false;
                     var b = zombie.method_5829();
                     for (double x : new double[]{b.field_1323, b.field_1320}) for (double z : new double[]{b.field_1321, b.field_1324}) for (double y : new double[]{b.field_1322 + 0.05, b.field_1322 + 1.0, b.field_1325 - 0.05})
                        in |= mc.field_1687.method_8320(net.minecraft.class_2338.method_49637(x, y, z)).method_27852(net.minecraft.class_2246.field_10343);
                     return n + ";" + in + ";" + dev.nightfall.util.Aim.reachTo(zombie) + ";" + String.format(java.util.Locale.ROOT, "%.1f %.1f %.1f", zombie.method_23317(), zombie.method_23318(), zombie.method_23321());
                  }
                  return n + ";false;99;weg";
               });
               String[] part = now.split(";");
               webs = Math.max(webs, Integer.parseInt(part[0]));
               if (firstWeb < 0 && webs > 0) firstWeb = i;
               nearest = Math.min(nearest, Double.parseDouble(part[2]));
               if (caught.startsWith("nie")) before = Math.min(before, Double.parseDouble(part[2]));
               if (part[1].equals("true") && caught.startsWith("nie")) caught = "im Cobweb ab Tick " + i + " bei " + part[3];
               if (run == 13 && i == 14) context.getInput().releaseKey(options -> options.field_1894);
               if (context.computeOnClient(mc -> dev.nightfall.modules.DTap.inWeb(mc.field_1724))) meInWeb++;
               if (i == 44) caught += ", am Ende bei " + part[3];
               if (run == 1 && i == 22) shot("elyweb");
            }
            say("ElyWeb " + flights[run][0] + ": " + webs + " Cobwebs (erstes Tick " + firstWeb + "), " + caught + String.format(java.util.Locale.ROOT, ", naechster Abstand %.1f, vor dem Cobweb %.1f, ich selbst im Cobweb: %d Ticks", nearest, before, meInWeb));
            say("  ElyWeb gesetzt: " + String.join(" | ", SETZEN));
            SETZEN.clear();
         }
         disable(dev.nightfall.modules.ElyWeb.class);
         server(world, "fill -2 -60 -30 20 -55 20 minecraft:air");

         // GhostHand und Hitbox durch eine Wand.
         server(world, "kill @e[type=!minecraft:player]");
         server(world, "clear @a");
         server(world, "give @a minecraft:diamond_sword");
         server(world, "fill 0 -60 -20 20 -55 4 minecraft:air");
         server(world, "fill 0 -61 -20 20 -61 4 minecraft:bedrock");
         server(world, "fill 7 -60 -8 9 -58 -8 minecraft:bedrock");
         server(world, "tp @a 8.5 -60 -9.5 0 15");
         server(world, "summon minecraft:zombie 8.5 -60 -6.6 {NoAI:1b,Health:1000f,attributes:[{id:\"minecraft:max_health\",base:1000.0}]}");
         server(world, "summon minecraft:zombie 11.5 -60 -5.5 {NoAI:1b,equipment:{head:{id:\"minecraft:iron_helmet\"}}}");
         server(world, "summon minecraft:cow 6.0 -60 -3.5 {NoAI:1b}");
         view(class_5498.field_26664);
         context.waitTicks(25);
         enable(Hitbox.class);
         context.waitTicks(5);
         shot("hitbox-wand");
         for (int round = 0; round < 2; round++) {
            if (round == 1) { enable(dev.nightfall.modules.GhostHand.class); set(dev.nightfall.modules.GhostHand.class, "Mobs durch Wände treffen", true); }
            context.waitTicks(25);
            float before = ghostHealth();
            if (round == 1) shot("ghosthand");
            String aimed = context.computeOnClient(mc -> String.valueOf(mc.field_1765 == null ? null : mc.field_1765.method_17783()));
            context.getInput().pressKey(options -> options.field_1886);
            context.waitTicks(10);
            say("GhostHand " + (round == 1 ? "AN" : "AUS") + ": Ziel " + aimed + ", Zombie hinter Wand " + before + " -> " + ghostHealth());
         }
         disable(dev.nightfall.modules.GhostHand.class);
         server(world, "kill @e[type=!minecraft:player]");
         for (String box : new String[]{"chest", "ender_chest", "shulker_box", "crafting_table"}) {
            server(world, "setblock 8 -60 -7 minecraft:" + box);
            server(world, "tp @a 8.5 -60 -9.5 0 25");
            StringBuilder line = new StringBuilder();
            for (int round = 0; round < 3; round++) {
               if (round == 1) enable(dev.nightfall.modules.GhostHand.class);
               context.waitTicks(8);
               if (round == 1 && box.equals("chest")) shot("ghosthand-kiste");
               if (round == 2) { context.getInput().holdKey(options -> options.field_1832); context.waitTicks(4); }
               context.getInput().pressKey(options -> options.field_1904);
               context.waitTicks(8);
               String state = context.computeOnClient(mc -> mc.field_1755 == null ? "zu" : "offen");
               line.append(round == 0 ? " AUS " : round == 1 ? ", AN " : ", AN und geschlichen ").append(state);
               if (round == 2) context.getInput().releaseKey(options -> options.field_1832);
               context.runOnClient(mc -> { if (mc.field_1755 != null) mc.field_1724.method_7346(); });
               context.waitTicks(4);
            }
            disable(dev.nightfall.modules.GhostHand.class);
            say("GhostHand " + box + " hinter Wand:" + line);
         }
         disable(Hitbox.class);

         // Freunde-Menue: Namen anzeigen, tippen, entfernen, alle entfernen, rueckgaengig.
         context.runOnClient(mc -> {
            FriendManager m = ModuleManager.get(FriendManager.class);
            m.friends.get().clear();
            for (String n : new String[]{"Alex", "Steve", "Notch", "jeb_", "Dinnerbone", "Herobrine_2011", "LangerName123456", "Zoe", "Ben10"}) m.addFriend(n);
            m.addFriend(mc.field_1724.method_5477().getString());
            mc.method_1507(new dev.nightfall.gui.FriendScreen(null));
         });
         context.waitTicks(5);
         shot("freunde");
         context.getInput().typeChars("Max!_1");
         context.waitTicks(2);
         shot("freunde-tippen");
         context.getInput().pressKey(257);
         context.waitTicks(3);
         say("Freunde nach Tippen von Max_1 + Enter: " + friendCount() + ", dabei: " + context.computeOnClient(mc -> ModuleManager.get(FriendManager.class).isFriend("Max_1")));
         friendClick(246, 106);
         say("Freunde nach Klick auf X in Zeile 1: " + friendCount());
         friendClick(90, 279);
         shot("freunde-sicher");
         say("Freunde nach 1. Klick auf Alle entfernen: " + friendCount());
         friendClick(90, 279);
         say("Freunde nach 2. Klick: " + friendCount());
         shot("freunde-leer");
         friendClick(80, 279);
         say("Freunde nach Rueckgaengig: " + friendCount());
         context.runOnClient(mc -> mc.method_1507(null));
         say("Fehlerzaehler am Ende: " + ModuleManager.errorCount);
      }
   }

   /** Ein Elytra-Spieler, der bis zuletzt auf mich zielt. Fliegt nach den Elytra-Formeln, im Cobweb haengt er fest. */
   private static void pilot(net.minecraft.server.MinecraftServer server, double[] v) {
      var world = server.method_30002();
      var me = server.method_3760().method_14571().get(0);
      for (var entity : world.method_27909()) {
         if (!(entity instanceof net.minecraft.class_1642 zombie)) continue;
         double dx = me.method_23317() - zombie.method_23317(), dy = me.method_23318() + 0.9 - zombie.method_23318() - 1.0, dz = me.method_23321() - zombie.method_23321();
         // Er lenkt gegen: zielt so, dass seine Flugrichtung auf mich zeigt, nicht nur sein Blick.
         double gap = Math.max(0.01, Math.sqrt(dx * dx + dy * dy + dz * dz)), now = Math.max(0.01, Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]));
         dx = dx / gap * 4.0 - v[0] / now * 3.0;
         dy = dy / gap * 4.0 - v[1] / now * 3.0;
         dz = dz / gap * 4.0 - v[2] / now * 3.0;
         double flat = Math.max(0.01, Math.hypot(dx, dz));
         float yaw = (float)Math.toDegrees(Math.atan2(-dx, dz)), pitch = (float)-Math.toDegrees(Math.atan2(dy, flat));
         zombie.method_36456(yaw);
         zombie.method_5847(yaw);
         zombie.method_36457(pitch);
         double f = Math.toRadians(pitch), lift = Math.cos(f) * Math.cos(f), fast = Math.hypot(v[0], v[2]), lx = dx / flat, lz = dz / flat;
         v[1] += 0.08 * (-1.0 + lift * 0.75);
         if (v[1] < 0.0) { double gain = v[1] * -0.1 * lift; v[0] += lx * gain; v[1] += gain; v[2] += lz * gain; }
         v[0] += (lx * fast - v[0]) * 0.1;
         v[2] += (lz * fast - v[2]) * 0.1;
         v[0] *= 0.99; v[1] *= 0.98; v[2] *= 0.99;
         boolean web = dev.nightfall.modules.DTap.inWeb(zombie);
         zombie.method_5784(net.minecraft.class_1313.field_6308, new net.minecraft.class_243(v[0] * (web ? 0.25 : 1.0), v[1] * (web ? 0.05 : 1.0), v[2] * (web ? 0.25 : 1.0)));
         if (web) v[0] = v[1] = v[2] = 0.0;
      }
   }

   /** Bloecke der Box und Hotbar, so wie diese Seite sie sieht. */
   private static String sees(net.minecraft.class_1937 world, net.minecraft.class_1657 player) {
      int obsidian = 0, webs = 0;
      StringBuilder where = new StringBuilder();
      for (int x = 5; x < 14; x++) for (int y = -60; y < -54; y++) for (int z = 9; z < 18; z++) {
         var state = world.method_8320(new net.minecraft.class_2338(x, y, z));
         if (state.method_27852(net.minecraft.class_2246.field_10540)) obsidian++;
         if (state.method_27852(net.minecraft.class_2246.field_10343)) webs++;
         where.append(state.method_26215() ? "" : x + y * 31 + z * 997);
      }
      StringBuilder bar = new StringBuilder();
      for (int i = 0; i < 36; i++) {
         var stack = player.method_31548().method_5438(i);
         if (!stack.method_7960()) bar.append(i).append(stack.method_7909().toString().replace("minecraft:", "=")).append('x').append(stack.method_7947()).append(' ');
      }
      return obsidian + " Obsidian, " + webs + " Cobwebs (" + where.toString().hashCode() + "), " + bar;
   }

   private float ghostHealth() {
      return this.game.computeOnClient(mc -> {
         float most = -1.0F;
         for (var entity : mc.field_1687.method_18112()) if (entity instanceof net.minecraft.class_1642 zombie) most = Math.max(most, zombie.method_6032());
         return most;
      });
   }

   private int friendCount() {
      int[] n = {0};
      this.game.runOnClient(mc -> n[0] = ModuleManager.get(FriendManager.class).friends.get().size());
      return n[0];
   }

   /** Klick auf einen Punkt der 560x315-Flaeche, ueber denselben Weg wie ein echter Mausklick. */
   private void friendClick(double x, double y) {
      this.game.runOnClient(mc -> {
         int w = mc.field_1755.field_22789, h = mc.field_1755.field_22790;
         dev.nightfall.modules.GUITheme g = ModuleManager.get(dev.nightfall.modules.GUITheme.class);
         float s = Math.min(w / 560.0F, h / 315.0F) * (g.menuTheme() == null ? 1.0F : g.menuScale());
         mc.field_1755.method_25402(new net.minecraft.class_11909((w - 560 * s) / 2 + x * s, (h - 315 * s) / 2 + y * s, new net.minecraft.class_11910(0, 0)), false);
      });
      this.game.waitTicks(3);
   }

   private static void server(TestSingleplayerContext world, String command) {
      try { world.getServer().runCommand(command); } catch (Throwable error) { say("Befehl ging nicht: " + command); }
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

   private static volatile boolean KAMERA_DREHEN;
   private static final java.util.List<String> SETZEN = java.util.Collections.synchronizedList(new java.util.ArrayList<>());

   static {
      // Bei jedem gesetzten Block: Wie weit zeigen Spieler und Bild am angeklickten Punkt vorbei, und trifft der Blick den Block?
      net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
         var mc = net.minecraft.class_310.method_1551();
         if (player == mc.field_1724 && mc.method_18854()) {
            var to = hit.method_17784().method_1020(player.method_33571());
            double yaw = Math.toDegrees(Math.atan2(-to.field_1352, to.field_1350)), pitch = -Math.toDegrees(Math.atan2(to.field_1351, Math.hypot(to.field_1352, to.field_1350)));
            var cam = mc.field_1773.method_19418();
            SETZEN.add(String.format(java.util.Locale.ROOT, "T%d %s an %s %s: Spieler daneben %.1f, Bild daneben %.1f, Neigung %.0f", world.method_75260() % 1000, player.method_6047().method_7909(), hit.method_17777().method_23854(), hit.method_17780(),
               off(player.method_36454() - yaw, player.method_36455() - pitch), off(cam.method_19330() - yaw, cam.method_19329() - pitch), player.method_36455()));
         }
         return net.minecraft.class_1269.field_5811;
      });
   }

   private static double off(double yaw, double pitch) {
      yaw -= 360.0 * Math.round(yaw / 360.0);
      return Math.hypot(yaw, pitch);
   }


   static {
      // Dreht mitten im Tick wie ein Modul.
      net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_WORLD_TICK.register(world -> {
         var me = net.minecraft.class_310.method_1551().field_1724;
         if (KAMERA_DREHEN && me != null) {
            KAMERA_DREHEN = false;
            me.method_36456(me.method_36454() + 90.0F);
         }
      });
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
      picture(this.game, name);
   }

   /** Bild als Text ins Protokoll, denn Dateien kommen hier nicht an. */
   static void picture(ClientGameTestContext game, String name) {
      try {
         Path file = game.takeScreenshot(name);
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
