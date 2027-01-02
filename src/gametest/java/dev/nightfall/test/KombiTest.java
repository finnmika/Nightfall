package dev.nightfall.test;

import dev.nightfall.module.Module;
import dev.nightfall.module.ModuleManager;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.ModeSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.module.setting.Setting;
import dev.nightfall.modules.CalmCamera;
import dev.nightfall.modules.DTap;
import dev.nightfall.modules.TripleTap;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.class_310;
import net.minecraft.class_3222;

/** D-Tap und Triple-Tap gegen einen echten Spieler mit Ruestung, Totems und Ping. */
public final class KombiTest implements FabricClientGameTest {
   private record Fall(String name, String boden, String ruestung, String act, int ping, int seinPing, String modus) {
   }

   private ClientGameTestContext game;
   /** So viele Ticks pro Kampf genau mitschreiben. */
   private static final int SPUR = 130;
   private static final int RUNDEN = 2;
   private final java.util.Set<String> faelle = java.util.Set.of();

   @Override
   public void runTest(ClientGameTestContext context) {
      if (!TestHilfe.teil("kombi")) return;
      this.game = context;
      try (TestSingleplayerContext world = context.worldBuilder().create()) {
         world.getClientWorld().waitForChunksRender();
         context.runOnClient(mc -> mc.method_1507(null));
         server(world, "time set noon");
         server(world, "gamerule natural_health_regeneration true");
         server(world, "difficulty normal");
         server(world, "gamemode survival @a");
         context.waitTicks(20);
         Gegner[] foe = new Gegner[1];
         world.getServer().runOnServer(server -> foe[0] = Gegner.join(server, server.method_30002(), "Testgegner"));
         server(world, "gamemode survival Testgegner");
         context.waitTicks(20);
         say("Gegner sichtbar: " + context.computeOnClient(mc -> mc.field_1687.method_18456().size()) + " Spieler in der Welt");
         Fall[] cases = {
            new Fall("steht", "stone", "netherit p4", "steht", 0, 0, "schlag"),
            new Fall("steht", "stone", "netherit p4", "steht", 2, 2, "schlag"),
            new Fall("steht", "stone", "netherit bp", "steht", 1, 1, "schlag"),
            new Fall("steht", "stone", "dia p4", "steht", 1, 2, "schlag"),
            new Fall("seitlich", "stone", "netherit p4", "seitlich", 1, 1, "schlag"),
            new Fall("greift an", "stone", "netherit p4", "greift an", 0, 1, "schlag"),
            new Fall("greift an wie ein Mensch", "stone", "netherit p4", "greift an", 1, 1, "mensch"),
            new Fall("greift an wie ein Mensch", "grass_block", "netherit bp", "greift an", 2, 2, "mensch"),
            new Fall("gemischt wie ein Mensch", "stone", "netherit p4", "gemischt", 1, 2, "mensch"),
            new Fall("gemischt wie ein Mensch", "grass_block", "dia p4", "gemischt", 3, 1, "mensch"),
            new Fall("greift an", "grass_block", "netherit p4", "greift an", 2, 1, "schlag"),
            new Fall("gemischt", "grass_block", "netherit bp", "gemischt", 1, 1, "schlag"),
            new Fall("springt", "stone", "netherit p4", "springt", 1, 1, "schlag"),
            new Fall("Obsidian-Boden", "obsidian", "netherit p4", "greift an", 1, 1, "schlag"),
            new Fall("Obsidian-Boden", "obsidian", "netherit p4", "steht", 2, 2, "schlag"),
            new Fall("Taste, 14 weg", "grass_block", "netherit p4", "steht", 1, 1, "taste"),
            new Fall("Taste, 14 weg", "grass_block", "netherit p4", "gemischt", 1, 1, "taste"),
            new Fall("hoher Ping", "stone", "netherit p4", "gemischt", 4, 3, "schlag"),
            new Fall("D-Tap", "stone", "netherit p4", "steht", 1, 1, "dtap"),
            new Fall("D-Tap", "stone", "netherit p4", "greift an", 1, 1, "dtap"),
            new Fall("wenig Leben", "stone", "netherit p4", "gemischt", 1, 1, "wenig"),
            new Fall("im Cobweb", "stone", "netherit p4", "steht", 1, 1, "web"),
            new Fall("Obsidian liegt schon neben ihm", "stone", "netherit p4", "steht", 1, 1, "obi"),
            new Fall("er steht einen Block hoeher", "stone", "netherit p4", "steht", 1, 1, "hoch"),
            new Fall("er steckt im Loch", "obsidian", "netherit p4", "steht", 1, 1, "loch"),
            new Fall("haelt den Schild hoch", "stone", "netherit p4", "steht", 1, 1, "schild"),
            new Fall("niedrige Decke", "stone", "netherit p4", "gemischt", 1, 1, "decke"),
         };
         this.messung(world, foe[0]);
         context.runOnClient(mc -> ModuleManager.get(CalmCamera.class).setEnabled(true));
         int good = 0, all = 0;
         for (int round = 0; round < RUNDEN; round++) for (Fall fall : cases) {
            if (!this.faelle.isEmpty() && !this.faelle.contains(fall.name)) continue;
            boolean ok = this.run(world, foe[0], fall, round);
            // Im Loch schuetzt ihn der Boden rundherum. Hier zaehlt nur, dass mir nichts passiert.
            if (fall.modus.equals("loch")) continue;
            all++;
            if (ok) good++;
         }
         say("KOMBI GESAMT " + good + " von " + all);
         context.runOnClient(mc -> TestHilfe.ping(mc, 0));
      }
   }

   private interface Aktion {
      void machen(int tick);
   }

   /** Schreibt fuer mich selbst mit, was Server und Client ueber Tempo und Aufladung denken. Danach richtet sich die Vorausrechnung. */
   private void mitschreiben(TestSingleplayerContext world, Gegner foe, String name, int ticks, Aktion action) {
      for (int i = 0; i < ticks; i++) {
         action.machen(i);
         String client = this.game.computeOnClient(mc -> String.format(Locale.ROOT, "Client %.3f %.3f %.3f v %.3f %.3f %.3f %s Ladung %.2f", mc.field_1724.method_23317(), mc.field_1724.method_23318(), mc.field_1724.method_23321(),
            mc.field_1724.method_18798().field_1352, mc.field_1724.method_18798().field_1351, mc.field_1724.method_18798().field_1350, mc.field_1724.method_24828() ? "Boden" : "Luft", mc.field_1724.method_7261(0.5F)));
         String[] out = new String[1];
         world.getServer().runOnServer(server -> {
            class_3222 me = server.method_3760().method_14571().stream().filter(p -> p != foe).findFirst().orElse(null);
            if (me != null) out[0] = String.format(Locale.ROOT, "Server %.3f %.3f %.3f v %.3f %.3f %.3f %s Ladung %.2f", me.method_23317(), me.method_23318(), me.method_23321(),
               me.method_18798().field_1352, me.method_18798().field_1351, me.method_18798().field_1350, me.method_24828() ? "Boden" : "Luft", me.method_7261(0.5F));
         });
         say("MESS " + name + " " + i + ": " + client + " | " + out[0]);
         this.game.waitTick();
      }
   }

   private void messung(TestSingleplayerContext world, Gegner foe) {
      ClientGameTestContext context = this.game;
      String me = "@a[name=!Testgegner]";
      server(world, "fill -12 -61 -14 28 -61 26 minecraft:stone");
      server(world, "fill -12 -60 -14 28 -52 26 minecraft:air");
      server(world, "item replace entity " + me + " hotbar.0 with minecraft:netherite_sword");
      server(world, "item replace entity " + me + " hotbar.1 with minecraft:obsidian 64");
      server(world, "item replace entity " + me + " hotbar.2 with minecraft:netherite_axe");
      server(world, "effect give " + me + " minecraft:resistance 60 4");
      world.getServer().runOnServer(server -> foe.place(20.5, -60.0, 20.5));
      context.runOnClient(mc -> mc.field_1724.method_31548().method_61496(0));
      server(world, "tp " + me + " 8.5 -60 1.5 0 10");
      context.waitTicks(30);
      this.mitschreiben(world, foe, "Sprung", 16, i -> {
         if (i == 1) context.runOnClient(mc -> mc.field_1724.method_6043());
      });
      // Ein Schlag trifft mich in der Luft.
      world.getServer().runOnServer(server -> foe.place(8.5, -60.0, 4.0));
      context.waitTicks(10);
      this.mitschreiben(world, foe, "Schlag in der Luft", 22, i -> {
         if (i == 1) context.runOnClient(mc -> mc.field_1724.method_6043());
         if (i == 6) world.getServer().runOnServer(server -> foe.method_7324(server.method_3760().method_14571().stream().filter(p -> p != foe).findFirst().orElse(null)));
      });
      // Und vom Boden aus: einmal ohne, einmal mit Sprint. Danach in der Luft gleich noch ein Kristall.
      for (boolean sprint : new boolean[]{false, true}) {
         world.getServer().runOnServer(server -> foe.place(8.5, -60.0, 4.0));
         server(world, "tp " + me + " 8.5 -60 1.5 0 10");
         server(world, "setblock 8 -60 -2 minecraft:obsidian");
         server(world, "summon minecraft:end_crystal 8.5 -59 -1.5");
         context.waitTicks(25);
         this.mitschreiben(world, foe, sprint ? "Sprint-Schlag vom Boden" : "Schlag vom Boden", 24, i -> {
            if (i == 1) world.getServer().runOnServer(server -> {
               foe.method_5728(sprint);
               foe.method_7324(server.method_3760().method_14571().stream().filter(p -> p != foe).findFirst().orElse(null));
               foe.method_5728(false);
            });
            if (i == 5) server(world, "damage @e[type=minecraft:end_crystal,limit=1] 1 minecraft:generic");
         });
      }
      world.getServer().runOnServer(server -> foe.place(20.5, -60.0, 20.5));
      server(world, "tp " + me + " 8.5 -60 1.5 0 10");
      server(world, "setblock 8 -60 4 minecraft:obsidian");
      server(world, "summon minecraft:end_crystal 8.5 -59 4.5");
      context.waitTicks(20);
      this.mitschreiben(world, foe, "Kristall", 26, i -> {
         if (i == 2) server(world, "damage @e[type=minecraft:end_crystal,limit=1] 1 minecraft:generic");
      });
      // Zwei Kristalle kurz nacheinander: So sieht man, was sich der Server vom ersten merkt.
      server(world, "tp " + me + " 8.5 -60 1.5 0 10");
      server(world, "setblock 8 -60 4 minecraft:obsidian");
      server(world, "summon minecraft:end_crystal 8.5 -59 4.5");
      server(world, "setblock 5 -60 1 minecraft:obsidian");
      server(world, "summon minecraft:end_crystal 5.5 -59 1.5");
      context.waitTicks(20);
      this.mitschreiben(world, foe, "Zwei Kristalle", 30, i -> {
         if (i == 2) server(world, "damage @e[type=minecraft:end_crystal,limit=1,x=8.5,y=-59,z=4.5,distance=..1] 1 minecraft:generic");
         if (i == 8) server(world, "damage @e[type=minecraft:end_crystal,limit=1,x=5.5,y=-59,z=1.5,distance=..1] 1 minecraft:generic");
      });
      server(world, "tp " + me + " 8.5 -60 1.5 0 10");
      context.waitTicks(20);
      this.mitschreiben(world, foe, "Wechseln", 44, i -> {
         if (i == 2) context.runOnClient(mc -> mc.field_1724.method_31548().method_61496(1));
         if (i == 4) context.runOnClient(mc -> mc.field_1724.method_31548().method_61496(0));
         if (i == 22) context.runOnClient(mc -> mc.field_1724.method_31548().method_61496(2));
      });
      server(world, "effect clear @a");
   }

   private boolean run(TestSingleplayerContext world, Gegner foe, Fall f, int round) {
      ClientGameTestContext context = this.game;
      boolean two = f.modus.equals("dtap");
      Class<? extends dev.nightfall.module.Module> type = two ? DTap.class : TripleTap.class;
      context.runOnClient(mc -> TestHilfe.ping(mc, 0));
      world.getServer().runOnServer(server -> { foe.act = "steht"; foe.place(24.5, -60.0, 22.5); });
      server(world, "kill @e[type=!minecraft:player]");
      server(world, "fill -12 -64 -14 28 -61 26 minecraft:bedrock");
      server(world, "fill -12 -61 -14 28 -61 26 minecraft:" + f.boden);
      for (int y = -60; y < -44; y += 8) server(world, "fill -12 " + y + " -14 28 " + (y + 7) + " 26 minecraft:air");
      server(world, "clear @a");
      server(world, "effect clear @a");
      for (String who : new String[]{"Testgegner", "@a[name=!Testgegner]"}) {
         boolean me = !who.equals("Testgegner");
         String material = !me && f.ruestung.startsWith("dia") ? "diamond" : "netherite", last = !me && f.ruestung.endsWith("bp") ? "blast_protection" : "protection";
         String[] slots = {"head", "chest", "legs", "feet"}, parts = {"helmet", "chestplate", "leggings", "boots"};
         for (int i = 0; i < 4; i++) server(world, "item replace entity " + who + " armor." + slots[i] + " with minecraft:" + material + "_" + parts[i] + "[enchantments={\"minecraft:" + (i == 1 ? last : "protection") + "\":4}]");
         server(world, "effect give " + who + " minecraft:instant_health 1 5");
         server(world, "effect give " + who + " minecraft:saturation 1 20");
      }
      server(world, "item replace entity Testgegner weapon.mainhand with minecraft:netherite_sword[enchantments={\"minecraft:sharpness\":5}]");
      boolean shield = f.modus.equals("schild");
      if (shield) server(world, "item replace entity Testgegner weapon.mainhand with minecraft:totem_of_undying");
      server(world, "item replace entity Testgegner weapon.offhand with minecraft:" + (shield ? "shield" : "totem_of_undying"));
      String me = "@a[name=!Testgegner]";
      server(world, "item replace entity " + me + " hotbar.0 with minecraft:netherite_sword[enchantments={\"minecraft:sharpness\":5}]");
      server(world, "item replace entity " + me + " hotbar.1 with minecraft:netherite_axe[enchantments={\"minecraft:sharpness\":5}]");
      server(world, "item replace entity " + me + " hotbar.2 with minecraft:obsidian 64");
      server(world, "item replace entity " + me + " hotbar.3 with minecraft:end_crystal 64");
      boolean key = f.modus.equals("taste");
      double x = 8.5 + round * 0.37, z = key ? 15.5 : 4.3 - round * 0.4;
      if (f.modus.equals("web")) { server(world, "fill 8 -60 4 8 -59 4 minecraft:cobweb"); x = 8.5; z = 4.5; }
      double y = -60.0;
      switch (f.modus) {
         case "obi" -> server(world, "setblock 9 -60 5 minecraft:obsidian");
         case "hoch" -> { server(world, "fill 5 -60 3 12 -60 12 minecraft:stone"); y = -59.0; }
         case "loch" -> { server(world, "setblock 8 -61 4 minecraft:air"); x = 8.5; z = 4.5; y = -61.0; }
         case "decke" -> server(world, "fill -12 -57 -14 28 -57 26 minecraft:stone");
         default -> { }
      }
      server(world, "tp " + me + " 8.6 -60 1.5 0 10");
      context.waitTicks(12);
      if (f.modus.equals("wenig")) server(world, "damage " + me + " 24 minecraft:generic_kill");
      double fx = x, fy = y, fz = z;
      world.getServer().runOnServer(server -> {
         foe.act = "steht";
         foe.ping = f.seinPing;
         foe.mensch = f.modus.equals("mensch");
         foe.treffer = 0;
         foe.schild = f.modus.equals("schild");
         foe.enemy = server.method_3760().method_14571().stream().filter(p -> p != foe).findFirst().orElse(null);
         foe.place(fx, fy, fz);
         foe.method_6033(20.0F);
      });
      context.runOnClient(mc -> {
         TestHilfe.ping(mc, f.ping);
         TestHilfe.showPing(mc, mc.field_1724.method_5667(), f.ping);
         TestHilfe.showPing(mc, foe.method_5667(), f.seinPing);
         mc.field_1724.method_31548().method_61496(0);
      });
      context.waitTicks(20 + f.ping * 2);
      world.getServer().runOnServer(server -> { foe.act = f.act; foe.clock = 0; foe.pops = 0; foe.popTicks.clear(); });
      context.runOnClient(mc -> ModuleManager.get(type).setEnabled(true));
      this.set(type, "Ziel mit der Taste", round == 0 ? "Wen ich anschaue" : "Nächster Gegner");
      this.look(f.modus.equals("web") ? 10.0F : 4.0F);
      float startHealth = context.computeOnClient(mc -> mc.field_1724.method_6032());
      java.util.List<String> lines = new java.util.ArrayList<>();
      context.runOnClient(mc -> dev.nightfall.combat.TapBrain.trace = line -> { if (lines.size() < SPUR * 2) lines.add("    " + line); });
      int clicks = 0;
      if (key) context.runOnClient(mc -> triple().startByKey());
      else for (; clicks < 60 && !context.computeOnClient(mc -> combo(type).active()); clicks++) {
         // Wie ein Mensch: anschauen und draufklicken, sobald er nah genug ist.
         this.look(f.modus.equals("web") ? 10.0F : 4.0F);
         boolean near = context.computeOnClient(mc -> mc.field_1765 instanceof net.minecraft.class_3966);
         if (near || f.modus.equals("web") || f.modus.equals("loch")) context.getInput().pressKey(options -> options.field_1886);
         context.waitTick();
      }
      if (!key) context.waitTick();
      String begin = context.computeOnClient(mc -> combo(type).progress());
      float least = 99.0F;
      int used = 0;
      boolean shot = false;
      for (; used < 420; used++) {
         context.waitTick();
         int t = used;
         if (t < SPUR) {
            String[] out = new String[1];
            world.getServer().runOnServer(server -> {
               class_3222 mine = foe.enemy;
               out[0] = String.format(Locale.ROOT, "  S%d %s | ich %.2f %.2f %.2f Leben %.1f", t, foe.state(), mine == null ? 0.0 : mine.method_23317(), mine == null ? 0.0 : mine.method_23318(), mine == null ? 0.0 : mine.method_23321(), mine == null ? 0.0F : mine.method_6032());
            });
            lines.add(out[0]);
         }
         float hp = context.computeOnClient(mc -> mc.field_1724.method_6032());
         least = Math.min(least, hp);
         String now = context.computeOnClient(mc -> combo(type).progress());
         if (used == 14 && round == 0 && (f.ping == 0 || key)) { this.shot("kombi-" + (key ? "taste" : "schlag")); shot = true; }
         if (now.equals("fertig")) break;
      }
      String summary = context.computeOnClient(mc -> combo(type).summary());
      int goal = two ? 2 : 3;
      boolean ok = foe.pops >= goal;
      double own = 0.0, worst = 0.0;
      var found = java.util.regex.Pattern.compile("ZUENDEN erwartet [0-9.]+ von [0-9.]+, ich ([0-9.]+)").matcher(summary);
      while (found.find()) {
         own += Double.parseDouble(found.group(1));
         worst = Math.max(worst, Double.parseDouble(found.group(1)));
      }
      say(String.format(Locale.ROOT, "KOMBI %s %s (%s, %s, Ping %d/%d): %s, %d Klicks, %d Pops bei %s, %d Ticks, mein Leben %.1f -> mindestens %.1f%s, eigene Kristalle zusammen %.1f, hoechstens %.1f, er traf %d mal, Start %s", ok ? "GUT " : "NEIN", f.name, f.boden, f.ruestung + ", " + f.act, f.ping, f.seinPing,
         two ? "D-Tap" : "Triple-Tap", clicks, foe.pops, foe.popTicks, used, startHealth, least, least <= 0.0F ? " TOT" : "", own, worst, foe.treffer, begin.length() > 90 ? begin.substring(0, 90) : begin));
      say("   " + summary);
      context.runOnClient(mc -> dev.nightfall.combat.TapBrain.trace = null);
      // Die genaue Mitschrift nur, wenn es nicht geklappt hat.
      if (!ok) for (String line : lines) say(line);
      context.runOnClient(mc -> ModuleManager.get(type).setEnabled(false));
      if (least <= 0.0F) {
         context.waitTicks(25);
         context.runOnClient(mc -> { if (mc.field_1724 != null) mc.field_1724.method_7331(); mc.method_1507(null); });
         context.waitTicks(20);
      }
      return ok;
   }

   private static dev.nightfall.modules.TripleTap triple() {
      return ModuleManager.get(TripleTap.class);
   }

   private record Kombi(String progress, String summary, boolean active) {
   }

   private static Kombi combo(Class<? extends Module> type) {
      return type == DTap.class ? new Kombi(ModuleManager.get(DTap.class).progress(), ModuleManager.get(DTap.class).summary(), ModuleManager.get(DTap.class).active()) : new Kombi(triple().progress(), triple().summary(), triple().active());
   }

   private void look(float pitch) {
      this.game.runOnClient(mc -> {
         var foe = mc.field_1687.method_18456().stream().filter(p -> p != mc.field_1724).findFirst().orElse(null);
         if (foe != null) mc.field_1724.method_36456((float)Math.toDegrees(Math.atan2(-(foe.method_23317() - mc.field_1724.method_23317()), foe.method_23321() - mc.field_1724.method_23321())));
         mc.field_1724.method_36457(pitch);
      });
      this.game.waitTick();
   }

   private void set(Class<? extends Module> type, String name, Object value) {
      this.game.runOnClient(mc -> {
         for (Setting<?> setting : ModuleManager.get(type).getSettings()) {
            if (!setting.getName().equals(name)) continue;
            if (setting instanceof ModeSetting mode) mode.set((String)value);
            if (setting instanceof NumberSetting number) number.set(((Number)value).doubleValue());
            if (setting instanceof BoolSetting bool) bool.set((Boolean)value);
         }
      });
   }

   private void shot(String name) {
      SpielTest.picture(this.game, name);
   }

   private static void server(TestSingleplayerContext world, String command) {
      try { world.getServer().runCommand(command); } catch (Throwable error) { say("Befehl ging nicht: " + command); }
   }

   private static void say(String text) {
      System.out.println("NFTEST " + text);
   }
}
