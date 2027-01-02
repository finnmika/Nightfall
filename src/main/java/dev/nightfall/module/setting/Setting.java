package dev.nightfall.module.setting;

import com.google.gson.JsonElement;

public abstract class Setting<T> {
   private final String name;
   protected T value;
   private final T def;
   private boolean own;

   protected Setting(String name, T def) {
      this.name = name;
      this.value = def;
      this.def = def;
   }

   /** Wert, mit dem das Modul ausgeliefert wird. Bei Listen ist das die Liste selbst, sie werden nie zurueckgesetzt. */
   public T getDefault() {
      return this.def;
   }

   /** Auf den Standardwert. Listen bleiben, denn darin stehen eigene Namen, Bloecke und Texte. */
   public void reset() {
      this.value = this.def;
   }

   public boolean isDefault() {
      return this.value.equals(this.def);
   }

   /** Eigene Angabe, zum Beispiel Koordinaten: bleibt beim einmaligen Zuruecksetzen stehen. */
   public void markOwn() {
      this.own = true;
   }

   public boolean isOwn() {
      return this.own;
   }

   public String getName() {
      return this.name;
   }

   public T get() {
      return this.value;
   }

   public abstract JsonElement save();

   public abstract void load(JsonElement var1);
}
