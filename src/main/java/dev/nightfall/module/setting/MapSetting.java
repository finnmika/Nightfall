package dev.nightfall.module.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Map;
import java.util.TreeMap;

/** Namen mit je einem Wert, zum Beispiel welcher Block welche Flaeche im Menue ausfuellt. */
public final class MapSetting extends Setting<Map<String, String>> {
   public MapSetting(String name) {
      super(name, new TreeMap<>());
   }

   public String get(String key) {
      return this.value.get(key);
   }

   /** null oder leer entfernt den Eintrag. */
   public void put(String key, String text) {
      if (text == null || text.isBlank()) this.value.remove(key);
      else this.value.put(key, text);
   }

   public void removeAll(String prefix) {
      this.value.keySet().removeIf(key -> key.startsWith(prefix));
   }

   @Override
   public JsonElement save() {
      JsonObject o = new JsonObject();
      for (Map.Entry<String, String> e : this.value.entrySet()) o.addProperty(e.getKey(), e.getValue());
      return o;
   }

   @Override
   public void load(JsonElement e) {
      if (e == null || !e.isJsonObject()) return;
      this.value.clear();
      for (Map.Entry<String, JsonElement> entry : e.getAsJsonObject().entrySet()) {
         if (entry.getValue().isJsonPrimitive()) this.value.put(entry.getKey(), entry.getValue().getAsString());
      }
   }
}
