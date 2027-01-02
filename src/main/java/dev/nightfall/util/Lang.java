package dev.nightfall.util;

import dev.nightfall.module.Module;
import dev.nightfall.module.setting.Setting;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Alle sichtbaren Texte auf Deutsch und Englisch, aus assets/nightfall/texts.txt.
 * Die Namen im Code bleiben gleich, denn unter ihnen liegen die Einstellungen in der Config.
 */
public final class Lang {
   /** Ein Text in beiden Sprachen, dazu Einheit (steht hinter dem Wert) und Erklaerung. */
   private record Entry(String de, String en, String deUnit, String enUnit, String deHelp, String enHelp) { }

   private static final Map<String, Entry> SETTINGS = new HashMap<>();
   private static final Map<String, Entry> MODULES = new HashMap<>();
   private static final Map<String, Entry> TEXTS = new HashMap<>();
   /** Feineinstellungen, und was nur unter einer Bedingung etwas bewirkt. */
   private static final Set<String> FINE = new HashSet<>();
   private static final Map<String, String> NEEDS = new HashMap<>();
   private static volatile boolean english;

   static {
      read();
   }

   private Lang() {
   }

   public static boolean english() {
      return english;
   }

   public static void setEnglish(boolean value) {
      english = value;
   }

   // ---------------------------------------------------------------- Datei lesen

   private static void read() {
      try (InputStream in = Lang.class.getResourceAsStream("/assets/nightfall/texts.txt")) {
         if (in == null) return;
         BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
         for (String line; (line = reader.readLine()) != null; ) {
            if (line.isBlank() || line.startsWith("#")) continue;
            String[] part = line.split("¦");
            if (line.startsWith("~")) {
               for (String key : line.substring(1).split("\\|")) FINE.add(key.trim());
               continue;
            }
            if (line.startsWith("?")) {
               for (String key : part[0].substring(1).split("\\|")) NEEDS.put(key.trim(), part.length > 1 ? part[1].trim() : "");
               continue;
            }
            if (part.length < 3) continue;
            for (int i = 0; i < part.length; i++) part[i] = part[i].trim();
            char kind = part[0].charAt(0);
            String key = kind == '@' || kind == '>' ? part[0].substring(1) : part[0];
            boolean setting = kind != '@' && kind != '>';
            String[] de = setting ? unit(same(part[1], key)) : new String[]{same(part[1], key), ""};
            String[] en = setting ? unit(same(part[2], key)) : new String[]{same(part[2], key), ""};
            Entry entry = new Entry(de[0], en[0], de[1], en[1], part.length > 3 ? part[3] : "", part.length > 4 ? part[4] : "");
            (kind == '@' ? MODULES : kind == '>' ? TEXTS : SETTINGS).put(key, entry);
         }
      } catch (IOException ignored) {
         // Ohne Datei erscheinen die Namen aus dem Code.
      }
   }

   private static String same(String text, String key) {
      return text.equals("=") ? key : text;
   }

   /** "Suchen bis {Bloecke}" wird zu "Suchen bis" und "Bloecke". */
   private static String[] unit(String text) {
      int open = text.indexOf('{');
      int close = text.indexOf('}', open + 1);
      if (open < 0 || close < 0) return new String[]{text, ""};
      String rest = (text.substring(0, open) + text.substring(close + 1)).replaceAll(" {2,}", " ").trim();
      return new String[]{rest, text.substring(open + 1, close)};
   }

   // ---------------------------------------------------------------- Texte im Code

   /** Uebersetzt einen Text aus dem Code. Leerzeichen am Anfang und Ende bleiben stehen. */
   public static String t(String text) {
      String key = text.strip();
      if (key.isEmpty()) return text;
      Entry entry = TEXTS.get(key);
      if (entry == null) return text;
      String translated = english ? entry.en : entry.de;
      int start = text.indexOf(key);
      return text.substring(0, start) + translated + text.substring(start + key.length());
   }

   /** Kurzform fuer Stellen, an denen beide Sprachen direkt nebeneinander stehen. */
   public static String t(String german, String englishText) {
      return english ? englishText : german;
   }

   // ---------------------------------------------------------------- Module und Einstellungen

   public static String describe(String module, String fallback) {
      Entry entry = MODULES.get(module);
      return entry == null ? fallback : english ? entry.en : entry.de;
   }

   private static Entry find(Module module, String key) {
      Entry own = module == null ? null : SETTINGS.get(module.getName() + "/" + key);
      return own != null ? own : SETTINGS.get(key);
   }

   /** Gibt es zu diesem Namen einen Text? */
   public static boolean known(Module module, String key) {
      if (find(module, key) != null) return true;
      for (int dash = key.indexOf('-'); dash > 0; dash = key.indexOf('-', dash + 1)) if (SETTINGS.containsKey(key.substring(dash))) return true;
      return false;
   }

   public static String label(Module module, Setting<?> setting) {
      String key = setting.getName();
      Entry entry = find(module, key);
      if (entry != null) return english ? entry.en : entry.de;
      // Partikel-Einstellungen: "Nebel-Form" besteht aus der Vorsilbe "Nebel" und der Endung "-Form".
      for (int dash = key.indexOf('-'); dash > 0; dash = key.indexOf('-', dash + 1)) {
         Entry tail = SETTINGS.get(key.substring(dash));
         if (tail != null) return value(module, key.substring(0, dash)) + (english ? tail.en : tail.de);
      }
      return key;
   }

   /** Einheit hinter dem Wert, zum Beispiel "Bloecke" oder "Sek.". */
   public static String unit(Module module, Setting<?> setting) {
      String key = setting.getName();
      Entry entry = find(module, key);
      for (int dash = key.indexOf('-'); entry == null && dash > 0; dash = key.indexOf('-', dash + 1)) entry = SETTINGS.get(key.substring(dash));
      return entry == null ? "" : english ? entry.enUnit : entry.deUnit;
   }

   public static String help(Module module, Setting<?> setting) {
      Entry entry = find(module, setting.getName());
      return entry == null ? "" : english ? entry.enHelp : entry.deHelp;
   }

   /** Alle Schreibweisen, unter denen eine Regel fuer diese Einstellung stehen kann: genau, mit Modul, mit beliebiger Vorsilbe oder Endung. */
   private static List<String> keys(Module module, String name) {
      List<String> out = new ArrayList<>(List.of(module.getName() + "/" + name, name));
      for (int dash = name.indexOf('-'); dash > 0; dash = name.indexOf('-', dash + 1)) {
         out.add(module.getName() + "/" + name.substring(0, dash) + "-*");
         out.add("*" + name.substring(dash));
      }
      return out;
   }

   /** Gehoert zu den Feineinstellungen, die zugeklappt ganz unten stehen. */
   public static boolean fine(Module module, Setting<?> setting) {
      for (String key : keys(module, setting.getName())) if (FINE.contains(key)) return true;
      return false;
   }

   /** Bewirkt diese Einstellung gerade etwas? */
   public static boolean useful(Module module, Setting<?> setting) {
      for (String key : keys(module, setting.getName())) {
         String rule = NEEDS.get(key);
         if (rule == null) continue;
         for (String condition : rule.split("&")) if (!holds(module, condition.trim())) return false;
         return true;
      }
      return true;
   }

   private static boolean holds(Module module, String condition) {
      if (condition.isEmpty()) return true;
      boolean not = condition.startsWith("!");
      if (not) condition = condition.substring(1);
      int equals = condition.indexOf('=');
      boolean other = equals > 0 && condition.charAt(equals - 1) == '!';
      String name = equals < 0 ? condition : condition.substring(0, other ? equals - 1 : equals);
      if (name.startsWith(module.getName() + "/")) name = name.substring(module.getName().length() + 1);
      // Manche Namen enthalten selbst ein Gleichheitszeichen, dann steht dort gar kein Vergleich.
      for (Setting<?> setting : module.getSettings()) {
         if (setting.getName().equals(condition)) return on(setting) != not;
         if (!setting.getName().equals(name) || equals < 0) continue;
         boolean found = false;
         for (String value : condition.substring(equals + 1).split("\\|\\|")) found |= String.valueOf(setting.get()).equals(value.trim());
         return found != (other || not);
      }
      return true;
   }

   private static boolean on(Setting<?> setting) {
      Object value = setting.get();
      return value instanceof Boolean on ? on : value instanceof Number number ? number.doubleValue() >= 0.0 : value instanceof String text ? !text.isBlank() : true;
   }

   /** Auswahlwerte wie "Automatisch". */
   public static String value(Module module, String value) {
      Entry entry = find(module, value);
      return entry == null ? value : english ? entry.en : entry.de;
   }
}
