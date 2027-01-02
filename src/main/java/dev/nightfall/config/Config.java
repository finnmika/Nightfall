package dev.nightfall.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.nightfall.Nightfall;
import dev.nightfall.module.Module;
import dev.nightfall.module.ModuleManager;
import dev.nightfall.module.ModuleNames;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.ColorSetting;
import dev.nightfall.module.setting.ModeSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.module.setting.Setting;
import dev.nightfall.modules.SafeMode;
import dev.nightfall.util.Storage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import net.fabricmc.loader.api.FabricLoader;

public final class Config {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("nightfall.json");
   /** Aeltere Configs werden einmal auf die neuen Standardwerte gesetzt. */
   private static final int SETTINGS_VERSION = 45;
   public static int guiKey = 344;
   public static int hudKey = 72;
   public static int mapKey = 77;
   public static boolean snapGrid = true;
   public static boolean keySounds = true;
   public static int gridSize = 4;
   /** Modul, das beim letzten Schliessen des Menues offen war. */
   public static String lastModule = "";
   public static final Map<String, int[]> hud = new HashMap<>();

   private Config() {
   }

   public static Path file() {
      return FILE;
   }

   public static void save() {
      try {
         JsonObject root = new JsonObject();
         root.addProperty("version", Nightfall.VERSION);
         root.addProperty("settingsVersion", SETTINGS_VERSION);
         root.addProperty("guiKey", guiKey);
         root.addProperty("hudKey", hudKey);
         root.addProperty("mapKey", mapKey);
         root.addProperty("snapGrid", snapGrid);
         root.addProperty("keySounds", keySounds);
         root.addProperty("gridSize", gridSize);
         root.addProperty("lastModule", lastModule);
         JsonObject mods = new JsonObject();
         SafeMode safeMode = ModuleManager.get(SafeMode.class);
         for (Module m : ModuleManager.all()) {
            JsonObject o = new JsonObject();
            boolean savedEnabled = safeMode.isEnabled() && safeMode.hasPreviousState(m)
               ? safeMode.getPreviousState(m)
               : m.isEnabled();
            o.addProperty("enabled", savedEnabled);
            o.addProperty("favorite", m.isFavorite());
            o.addProperty("key", m.getKey());
            JsonObject s = new JsonObject();
            for (Setting<?> st : m.getSettings()) s.add(st.getName(), st.save());
            o.add("settings", s);
            mods.add(m.getName(), o);
         }
         root.add("modules", mods);
         root.add("hud", mapToJson(hud));
         Path tmp = FILE.resolveSibling("nightfall.json.tmp");
         Files.writeString(tmp, GSON.toJson(root));
         Files.move(tmp, FILE, StandardCopyOption.REPLACE_EXISTING);
      } catch (IOException error) {
         Nightfall.LOGGER.error("Config konnte nicht gespeichert werden", error);
      }
   }

   private static JsonObject mapToJson(Map<String, int[]> map) {
      JsonObject pj = new JsonObject();
      for (Entry<String, int[]> e : map.entrySet()) {
         JsonArray a = new JsonArray();
         for (int v : e.getValue()) a.add(v);
         pj.add(e.getKey(), a);
      }
      return pj;
   }

   private static void loadHud(JsonObject o) {
      hud.clear();
      for (Entry<String, JsonElement> e : o.entrySet()) {
         JsonArray a = e.getValue().getAsJsonArray();
         if (a.size() != 4) continue;
         int[] v = new int[4];
         for (int i = 0; i < 4; i++) v[i] = a.get(i).getAsInt();
         hud.put(ModuleNames.current(e.getKey()), v);
      }
   }

   /** Regler, Schalter, Auswahl und Farben gehen zurueck, eigene Angaben wie Listen, Texte, Tasten und Koordinaten bleiben. */
   private static boolean resets(Setting<?> setting) {
      return !setting.isOwn() && (setting instanceof BoolSetting || setting instanceof NumberSetting || setting instanceof ModeSetting || setting instanceof ColorSetting);
   }

   private static void loadModule(JsonObject mods, Module m, boolean defaults) {
      JsonElement saved = mods.has(m.getName()) ? mods.get(m.getName()) : mods.get(ModuleNames.former(m.getName()));
      if (saved == null) return;
      try {
         JsonObject o = saved.getAsJsonObject();
         if (o.has("settings")) {
            JsonObject s = o.getAsJsonObject("settings");
            for (Setting<?> st : m.getSettings()) {
               if (!s.has(st.getName()) || defaults && resets(st)) continue;
               try {
                  st.load(s.get(st.getName()));
               } catch (RuntimeException error) {
                  Nightfall.LOGGER.warn("Einstellung {} / {} ist ungueltig und wird uebersprungen", m.getName(), st.getName());
               }
            }
         }
         if (o.has("key")) m.setKey(o.get("key").getAsInt());
         if (o.has("favorite")) m.setFavorite(o.get("favorite").getAsBoolean());
         if (o.has("enabled")) m.setEnabled(o.get("enabled").getAsBoolean());
      } catch (RuntimeException error) {
         Nightfall.LOGGER.error("Einstellungen von {} konnten nicht geladen werden", m.getName(), error);
      }
   }

   /** Frueher hatte KillAura eine eigene Freundesliste. Die Namen kommen in die gemeinsame Liste. */
   private static void adoptOldFriends(JsonObject mods) {
      try {
         JsonElement old = mods.getAsJsonObject("KillAura").getAsJsonObject("settings").get("Freunde");
         if (old == null) return;
         for (JsonElement name : old.getAsJsonArray()) ModuleManager.get(dev.nightfall.modules.FriendManager.class).friends.add(name.getAsString());
      } catch (RuntimeException ignored) {
         // Keine alte Liste vorhanden.
      }
   }

   public static void load() {
      load(false);
   }

   private static void load(boolean profile) {
      if (!Files.exists(FILE)) return;
      try {
         JsonObject root = JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
         boolean defaults = !profile && (!root.has("settingsVersion") || root.get("settingsVersion").getAsInt() < SETTINGS_VERSION);
         if (defaults) Files.copy(FILE, FILE.resolveSibling("nightfall-vor-0.5.45.json"), StandardCopyOption.REPLACE_EXISTING);
         if (root.has("guiKey")) guiKey = root.get("guiKey").getAsInt();
         if (root.has("hudKey")) hudKey = root.get("hudKey").getAsInt();
         if (root.has("mapKey")) mapKey = root.get("mapKey").getAsInt();
         if (root.has("snapGrid")) snapGrid = root.get("snapGrid").getAsBoolean();
         if (root.has("keySounds")) keySounds = root.get("keySounds").getAsBoolean();
         if (root.has("gridSize")) gridSize = Math.max(1, root.get("gridSize").getAsInt());
         if (root.has("lastModule")) lastModule = root.get("lastModule").getAsString();
         JsonObject mods = root.has("modules") ? root.getAsJsonObject("modules") : new JsonObject();

         // Ein fehlerhafter Eintrag darf nicht die Einstellungen aller anderen Module kosten.
         SafeMode safeMode = ModuleManager.get(SafeMode.class);
         for (Module m : ModuleManager.all()) if (m != safeMode) loadModule(mods, m, defaults);
         loadModule(mods, safeMode, defaults);
         adoptOldFriends(mods);
         if (root.has("hud")) loadHud(root.getAsJsonObject("hud"));
         // Gleich sauber speichern: Was es nicht mehr gibt, faellt damit aus der Datei.
         if (defaults) save();
      } catch (Exception broken) {
         Nightfall.LOGGER.error("Config ist defekt und wird ignoriert: {}", FILE, broken);
         try {
            Files.copy(FILE, FILE.resolveSibling("nightfall.json.defekt"), StandardCopyOption.REPLACE_EXISTING);
         } catch (IOException copyError) {
            Nightfall.LOGGER.error("Sicherung der defekten Config fehlgeschlagen", copyError);
         }
      }
   }

   public static Path profile(String name) {
      Path d = Storage.dir().resolve("profiles");
      try {
         Files.createDirectories(d);
      } catch (IOException ignored) {
         // Beim Schreiben faellt es ohnehin auf.
      }
      return d.resolve(name.replaceAll("[^A-Za-z0-9._-]", "_") + ".json");
   }

   public static boolean saveProfile(String name) {
      try {
         save();
         Files.copy(FILE, profile(name), StandardCopyOption.REPLACE_EXISTING);
         return true;
      } catch (IOException error) {
         Nightfall.LOGGER.error("Profil speichern fehlgeschlagen", error);
         return false;
      }
   }

   public static boolean loadProfile(String name) {
      Path p = profile(name);
      if (!Files.exists(p)) return false;
      try {
         Files.copy(p, FILE, StandardCopyOption.REPLACE_EXISTING);
         load(true);
         save();
         return true;
      } catch (IOException error) {
         Nightfall.LOGGER.error("Profil laden fehlgeschlagen", error);
         return false;
      }
   }
}
