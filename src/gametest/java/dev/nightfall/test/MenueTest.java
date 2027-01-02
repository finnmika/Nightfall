package dev.nightfall.test;

import dev.nightfall.config.Config;
import dev.nightfall.gui.FriendScreen;
import dev.nightfall.gui.HudEditorScreen;
import dev.nightfall.gui.MapScreen;
import dev.nightfall.gui.MenuTheme;
import dev.nightfall.gui.NightfallGuiScreen;
import dev.nightfall.gui.Ui;
import dev.nightfall.module.Module;
import dev.nightfall.module.ModuleManager;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.KeySetting;
import dev.nightfall.module.setting.ListSetting;
import dev.nightfall.module.setting.ModeSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.module.setting.Setting;
import dev.nightfall.module.setting.StringSetting;
import dev.nightfall.modules.FriendManager;
import dev.nightfall.modules.GUITheme;
import dev.nightfall.modules.TripleTap;
import dev.nightfall.util.Lang;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.class_11909;
import net.minecraft.class_11910;
import net.minecraft.class_310;

/** Menue in beiden Sprachen, eigene Bloecke, alle Fenster, und ob eine alte Config richtig uebernommen wird. */
public final class MenueTest implements FabricClientGameTest {
   private ClientGameTestContext game;
   private final Map<String, Float> small = new TreeMap<>();

   @Override
   public void runTest(ClientGameTestContext context) {
      if (!TestHilfe.teil("menue")) return;
      this.game = context;
      try (TestSingleplayerContext world = context.worldBuilder().create()) {
         world.getClientWorld().waitForChunksRender();
         context.runOnClient(mc -> mc.method_1507(null));
         context.waitTicks(20);
         this.oldConfig();
         this.texts();
         context.runOnClient(mc -> Ui.probe = (text, scale) -> { if (scale < 0.8F) this.small.merge(text, scale, Math::min); });
         this.menu();
         this.blocks();
         this.windows();
         this.sizes();
         context.runOnClient(mc -> Ui.probe = null);
         for (Map.Entry<String, Float> e : this.small.entrySet()) say(String.format(Locale.ROOT, "STARK VERKLEINERT %.2f: %s", e.getValue(), e.getKey()));
         this.mouseKeys();
         say("Fehlerzaehler am Ende: " + ModuleManager.errorCount);
      }
   }

   /** Maustasten fuer Module, fuer Einstellungen und fuer das H-Menue. */
   private void mouseKeys() {
      this.game.runOnClient(mc -> {
         int hud = Config.hudKey;
         NightfallGuiScreen screen = new NightfallGuiScreen();
         mc.method_1507(screen);
         Module module = ModuleManager.get(TripleTap.class);
         int before = module.getKey();
         try {
            var binding = NightfallGuiScreen.class.getDeclaredField("bindingModule");
            binding.setAccessible(true);
            binding.set(screen, module);
            screen.method_25402(new class_11909(1.0, 1.0, new class_11910(3, 0)), false);
            var key = NightfallGuiScreen.class.getDeclaredField("bindingKey");
            key.setAccessible(true);
            var opener = NightfallGuiScreen.class.getDeclaredField("hudKey");
            opener.setAccessible(true);
            key.set(screen, opener.get(screen));
            screen.method_25402(new class_11909(1.0, 1.0, new class_11910(4, 0)), false);
            say("MAUSTASTEN: Modul " + module.getKey() + " = " + dev.nightfall.util.Keys.name(module.getKey()) + ", H-Menue " + Config.hudKey + " = " + dev.nightfall.util.Keys.name(Config.hudKey));
         } catch (ReflectiveOperationException error) {
            say("FEHLER Maustasten: " + error);
         }
         module.setKey(before);
         Config.hudKey = hud;
         mc.method_1507(null);
      });
   }

   // ---------------------------------------------------------------- Alte Config

   private static Setting<?> setting(Module module, String name) {
      for (Setting<?> setting : module.getSettings()) if (setting.getName().equals(name)) return setting;
      return null;
   }

   private static Module module(String name) {
      for (Module module : ModuleManager.all()) if (module.getName().equals(name)) return module;
      return null;
   }

   private void oldConfig() {
      this.game.runOnClient(mc -> {
         try {
            Path file = Config.file();
            Files.writeString(file, """
               {"version":"0.5.44","guiKey":344,"hudKey":72,"mapKey":77,"accentHue":12.0,"blurStrength":90,"panels":{"Combat":[1,2,1]},
                "modules":{
                 "Triple-Tap":{"enabled":true,"favorite":true,"key":86,"settings":{"Totems knacken":7.0,"Reichweite beim Schlagen":5.5,"Gibt es nicht mehr":3}},
                 "FriendManager":{"enabled":false,"favorite":false,"key":-1,"settings":{"Freunde":["alex","steve"]}},
                 "AutoRTP":{"enabled":false,"favorite":false,"key":78,"settings":{"Wunsch X":1234.0,"Befehl":"wild","RTP Intervall (Sek.)":99.0}},
                 "GUITheme":{"enabled":true,"favorite":false,"key":-1,"settings":{"Menü-Theme":"Nether","Schriftart":"Klar","Textgröße (%)":140.0,"Preset":"Violet"}},
                 "ArmorHUD":{"enabled":true,"favorite":false,"key":-1,"settings":{}},
                 "Ruhige Kamera":{"enabled":false,"favorite":false,"key":-1,"settings":{}}},
                "hud":{"ArmorHUD":[11,22,130,1]}}
               """);
            Config.load();
            Module tap = module("Triple Tap"), rtp = module("Auto RTP"), look = module("Menu Design");
            say("CONFIG Triple Tap: an " + tap.isEnabled() + ", Favorit " + tap.isFavorite() + ", Taste " + tap.getKey() + ", Totems " + setting(tap, "Totems knacken").get() + " (soll 3), Reichweite " + setting(tap, "Reichweite beim Schlagen").get() + " (soll 3)");
            say("CONFIG Freunde: " + ModuleManager.get(FriendManager.class).friends.get());
            say("CONFIG Auto RTP: Taste " + rtp.getKey() + ", X " + setting(rtp, "Wunsch X").get() + " (bleibt 1234), Befehl " + setting(rtp, "Befehl").get() + " (bleibt wild), Intervall " + setting(rtp, "RTP Intervall (Sek.)").get() + " (soll 10)");
            say("CONFIG Menue: " + setting(look, "Menü-Theme").get() + ", " + setting(look, "Schriftart").get() + " (bleiben), Textgroesse " + setting(look, "Textgröße (%)").get() + " (soll 100)");
            say("CONFIG Anzeige: " + java.util.Arrays.toString(Config.hud.get("Armor HUD")) + ", Calm Camera an " + module("Calm Camera").isEnabled());
            String now = Files.readString(file);
            say("CONFIG neu: Reste weg " + (!now.contains("Gibt es nicht mehr") && !now.contains("Preset") && !now.contains("accentHue") && !now.contains("panels") && !now.contains("GUITheme")) + ", Sicherung " + Files.exists(file.resolveSibling("nightfall-vor-0.5.45.json")));
            ((NumberSetting)setting(tap, "Totems knacken")).set(5.0);
            Config.save();
            Config.load();
            say("CONFIG zweites Laden behaelt Eigenes: Totems " + setting(tap, "Totems knacken").get() + " (soll 5)");
            ((NumberSetting)setting(tap, "Totems knacken")).set(3.0);
            tap.setEnabled(false);
            tap.setKey(-1);
            rtp.setKey(-1);
            module("Calm Camera").setEnabled(true);
         } catch (Exception error) {
            say("CONFIG FEHLER " + error);
            error.printStackTrace();
         }
      });
   }

   // ---------------------------------------------------------------- Texte

   /** Hat in beiden Sprachen alles einen Text? */
   private void texts() {
      this.game.runOnClient(mc -> {
         int all = 0;
         for (Module module : ModuleManager.all()) {
            Lang.setEnglish(true);
            String english = module.getDescription();
            Lang.setEnglish(false);
            if (english.equals(module.getDescription())) say("OHNE ENGLISCH: " + module.getName());
            for (Setting<?> setting : module.getSettings()) {
               all++;
               if (!Lang.known(module, setting.getName())) say("OHNE TEXT: " + module.getName() + " / " + setting.getName());
               if (setting instanceof ModeSetting mode) for (String value : mode.modes()) if (!Lang.known(module, value)) say("OHNE TEXT: " + module.getName() + " / " + setting.getName() + " = " + value);
            }
         }
         say("TEXTE geprueft: " + ModuleManager.all().size() + " Module, " + all + " Einstellungen");
      });
   }

   // ---------------------------------------------------------------- Menue

   private void open() {
      this.game.runOnClient(mc -> mc.method_1507(new NightfallGuiScreen()));
      this.game.waitTicks(6);
   }

   private void click(double x, double y, int button) {
      this.game.runOnClient(mc -> {
         if (mc.field_1755 == null) {
            say("KEIN FENSTER offen beim Klick auf " + x + ", " + y);
            return;
         }
         int w = mc.field_1755.field_22789, h = mc.field_1755.field_22790;
         float s = Math.min(w / 560.0F, h / 315.0F) * ModuleManager.get(GUITheme.class).menuScale();
         class_11909 click = new class_11909((w - 560 * s) / 2 + x * s, (h - 315 * s) / 2 + y * s, new class_11910(button, 0));
         mc.field_1755.method_25402(click, false);
      });
      this.game.waitTicks(1);
      this.game.runOnClient(mc -> { if (mc.field_1755 != null) mc.field_1755.method_25406(new class_11909(0.0, 0.0, new class_11910(button, 0))); });
      this.game.waitTicks(2);
   }

   private void wheel(double x, double y, double amount) {
      this.game.runOnClient(mc -> mc.field_1755.method_25401(x, y, 0.0, amount));
      this.game.waitTicks(2);
   }

   private static String screen(class_310 mc) {
      return mc.field_1755 == null ? "keins" : mc.field_1755.getClass().getSimpleName();
   }

   private void design(String name) {
      this.game.runOnClient(mc -> {
         ModuleManager.get(GUITheme.class).design().set(name);
         ModuleManager.get(GUITheme.class).apply();
      });
   }

   private void language(String name) {
      this.game.runOnClient(mc -> {
         ModuleManager.get(GUITheme.class).language().set(name);
         ModuleManager.get(GUITheme.class).apply();
      });
   }

   private void menu() {
      ClientGameTestContext context = this.game;
      context.runOnClient(mc -> {
         Config.lastModule = "Triple Tap";
         ModuleManager.get(TripleTap.class).setEnabled(true);
         ((ModeSetting)setting(module("Menu Design"), "Schriftart")).set("Pixel");
      });
      this.design("Steampunk");
      this.language("Deutsch");
      this.open();
      this.shot("menue-kampf-de");
      // Alle Bereiche einmal, in beiden Sprachen.
      String[] tabs = {"Combat", "Movement", "Visuals", "Player", "World", "Misc", "HUD", "Config"};
      int rowH = this.rowHeight();
      for (int i = 1; i < tabs.length; i++) {
         this.click(60, 24 + 33 + i * rowH + rowH / 2.0, 0);
         this.shot("menue-" + tabs[i].toLowerCase(Locale.ROOT) + "-de");
      }
      this.language("English");
      for (int i : new int[]{0, 2, 4, 7}) {
         this.click(60, 24 + 33 + i * rowH + rowH / 2.0, 0);
         this.shot("menue-" + tabs[i].toLowerCase(Locale.ROOT) + "-en");
      }
      // Nach unten: Items, Schrift, Tasten.
      this.wheel(300, 200, -12.0);
      this.shot("menue-seite-unten-en");
      this.language("Deutsch");
      this.click(60, 24 + 33 + rowH / 2.0, 0);
      // Feineinstellungen aufklappen und nach unten.
      context.runOnClient(mc -> mc.field_1755.method_25400(new net.minecraft.class_11905('x', 0)));
      context.waitTicks(2);
      context.runOnClient(mc -> mc.method_1507(null));
      say("LETZTES MODUL gespeichert: " + Config.lastModule);
      this.open();
      String first = context.computeOnClient(mc -> Config.lastModule);
      say("LETZTES MODUL beim Oeffnen: " + first);
      context.getInput().typeChars("tap");
      context.waitTicks(2);
      this.shot("menue-suche-de");
      context.runOnClient(mc -> mc.method_1507(null));
   }

   private int rowHeight() {
      return Math.min((267 - 26 - 12) / 8, Math.max(26, 16 + 8));
   }

   // ---------------------------------------------------------------- Eigene Bloecke

   private void blocks() {
      ClientGameTestContext context = this.game;
      String[][] sets = {
         {"diamond_block;70", "gold_block;100", "dark_oak_planks;60", "spruce_planks;55", "stone;70", "emerald_block;80", "obsidian;100"},
         {"grass_block;90", "bookshelf;100", "quartz_block;100", "white_concrete;95", "birch_planks;100", "lime_concrete;90", "smooth_stone;80"},
         {"lava;80", "magma_block;100", "blackstone;80", "nether_bricks;80", "glass;100", "crying_obsidian;100", "oak_leaves;60"},
         {"furnace;80", "chest;100", "crafting_table;60", "tnt;60", "poppy;90", "redstone_lamp;100", "water;80"},
      };
      this.design("Eigenes");
      for (int i = 0; i < sets.length; i++) {
         String[] set = sets[i];
         context.runOnClient(mc -> {
            GUITheme gui = ModuleManager.get(GUITheme.class);
            MenuTheme.Part[] parts = MenuTheme.Part.values();
            for (int k = 0; k < parts.length; k++) {
               String[] part = set[k].split(";");
               gui.choose(parts[k], new MenuTheme.Choice("minecraft:" + part[0], Integer.parseInt(part[1]), false));
            }
            gui.icon("logo", i(set));
         });
         this.open();
         this.shot("bloecke-" + (i + 1));
         if (i < 2) {
            this.click(60, 24 + 33 + 7 * this.rowHeight() + this.rowHeight() / 2.0, 0);
            this.shot("bloecke-seite-" + (i + 1));
         }
         context.runOnClient(mc -> mc.method_1507(null));
      }
      // Auswahl: Block suchen, anklicken, steht er danach drin?
      this.open();
      this.click(60, 24 + 33 + 7 * this.rowHeight() + this.rowHeight() / 2.0, 0);
      this.game.runOnClient(mc -> say("FENSTER nach Klick auf Menue: " + screen(mc)));
      this.click(152, 187, 0);
      this.game.runOnClient(mc -> say("FENSTER nach Klick auf eine Flaeche: " + screen(mc)));
      this.shot("auswahl-bloecke");
      context.getInput().typeChars("quarz");
      context.waitTicks(2);
      int german = context.computeOnClient(mc -> 1);
      context.getInput().pressKey(259);
      for (int k = 0; k < 5; k++) context.getInput().pressKey(259);
      context.getInput().typeChars("quartz");
      context.waitTicks(3);
      this.shot("auswahl-suche");
      this.click(52, 90, 0);
      this.game.runOnClient(mc -> say("FENSTER nach der Wahl: " + screen(mc) + ", Hintergrund jetzt " + ModuleManager.get(GUITheme.class).look().blockOf(MenuTheme.Part.BACK)));
      context.runOnClient(mc -> {
         ModuleManager.get(GUITheme.class).resetMenu();
         mc.method_1507(null);
      });
      for (String name : new String[]{"Nether", "Deep Dark", "Das End", "Eigenes"}) {
         this.design(name);
         this.open();
         this.shot("design-" + name.replace(" ", "-").toLowerCase(Locale.ROOT));
         context.runOnClient(mc -> mc.method_1507(null));
      }
   }

   private static String i(String[] set) {
      return "minecraft:diamond";
   }

   // ---------------------------------------------------------------- Andere Fenster

   private void openSetting(String module, String name) {
      this.game.runOnClient(mc -> {
         NightfallGuiScreen menu = new NightfallGuiScreen();
         mc.method_1507(menu);
         menu.edit(module(module), setting(module(module), name));
      });
      this.game.waitTicks(4);
   }

   private void windows() {
      ClientGameTestContext context = this.game;
      this.design("Steampunk");
      this.openSetting("Obsidian Box", "Wenn ein Block nicht geht");
      this.shot("fenster-auswahl");
      this.openSetting("Player ESP", "Farbe");
      this.shot("fenster-farbe");
      this.openSetting("Triple Tap", "Auswahl-Reichweite");
      context.getInput().typeChars("5");
      this.shot("fenster-zahl");
      context.runOnClient(mc -> {
         for (String text : new String[]{"Hallo zusammen, ich verkaufe gerade sehr viele Diamanten und Netherit an meinem Shop bei spawn", "/ah sell 5000", "Wer hat Lust auf PvP?"})
            ((dev.nightfall.module.setting.MessageListSetting)setting(module("Auto Text"), "Nachrichten")).addMessage(text);
      });
      this.openSetting("Auto Text", "Nachrichten");
      this.shot("fenster-liste");
      this.openSetting("Entity ESP", "Entity-Index öffnen");
      context.waitTicks(3);
      this.shot("fenster-tiere");
      this.openSetting("Block ESP", "Eigene Block-IDs");
      this.click(60, 90, 0);
      this.click(140, 117, 0);
      this.shot("fenster-blockesp");
      context.runOnClient(mc -> {
         FriendManager friends = ModuleManager.get(FriendManager.class);
         for (String n : new String[]{"Alex", "Notch", "jeb_", "LangerName123456"}) friends.addFriend(n);
         mc.method_1507(new FriendScreen(null));
      });
      this.shot("fenster-freunde");
      context.runOnClient(mc -> {
         for (String name : new String[]{"Armor HUD", "Coordinates", "Module List", "Combat Status", "Axe Warning", "Waypoint List", "Scanner Status", "Direction", "Biome", "Staff Watch", "Vanish Detector", "Cooldown HUD", "Debug Info"}) module(name).setEnabled(true);
         dev.nightfall.util.NotificationCenter.push("Auto RTP", Lang.t("BaseFinder wurde mit eingeschaltet, damit SUS-Chunks erkannt werden"));
         mc.method_1507(new HudEditorScreen());
      });
      this.shot("fenster-anzeigen-de");
      this.language("English");
      context.waitTicks(2);
      this.shot("fenster-anzeigen-en");
      context.runOnClient(mc -> mc.method_1507(new MapScreen()));
      this.shot("fenster-karte-en");
      this.language("Deutsch");
      context.runOnClient(mc -> mc.method_1507(null));
      context.waitTicks(4);
      this.shot("spiel-anzeigen-de");
   }

   /** Grosse Schrift, grosse Items und die anderen Schriftarten. */
   private void sizes() {
      for (String[] set : new String[][]{{"Pixel", "140", "150"}, {"Klar", "110", "100"}, {"Minecraft", "100", "100"}, {"Block", "80", "75"}}) {
         this.game.runOnClient(mc -> {
            Module look = module("Menu Design");
            ((ModeSetting)setting(look, "Schriftart")).set(set[0]);
            ((NumberSetting)setting(look, "Textgröße (%)")).set(Double.parseDouble(set[1]));
            ((NumberSetting)setting(look, "Item-Größe (%)")).set(Double.parseDouble(set[2]));
         });
         this.open();
         this.shot("groesse-" + set[0].toLowerCase(Locale.ROOT) + "-" + set[1]);
         if (set[1].equals("140")) {
            this.click(60, 24 + 43 + 7 * 26 + 13, 0);
            this.shot("groesse-seite-" + set[1]);
         }
         this.game.runOnClient(mc -> mc.method_1507(null));
      }
   }

   private void shot(String name) {
      this.game.waitTicks(3);
      SpielTest.picture(this.game, name, 1120);
   }

   private static void say(String text) {
      System.out.println("NFTEST " + text);
   }
}
