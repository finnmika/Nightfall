package dev.nightfall.module.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

public class NumberSetting extends Setting<Double> {
   public final double min;
   public final double max;
   public final double step;
   private final double curve;

   public NumberSetting(String name, double def, double min, double max, double step) {
      super(name, def);
      this.min = min;
      this.max = max;
      this.step = step;
      // Liegt der Standardwert ganz am Anfang eines grossen Bereichs, bekommt er trotzdem Platz auf dem Regler.
      double part = max > min ? (def - min) / (max - min) : 1.0;
      this.curve = part > 0.0 && part < 0.25 ? Math.min(4.0, Math.log(part) / Math.log(0.25)) : 1.0;
   }

   /** Reglerstellung 0 bis 1 fuer den aktuellen Wert. */
   public double fraction() {
      if (this.max <= this.min) return 0.0;
      double part = Math.max(0.0, Math.min(1.0, (this.value - this.min) / (this.max - this.min)));
      return Math.pow(part, 1.0 / this.curve);
   }

   /** Setzt den Wert ueber die Reglerstellung 0 bis 1. */
   public void setFraction(double position) {
      double part = Math.pow(Math.max(0.0, Math.min(1.0, position)), this.curve);
      this.set(this.min + part * (this.max - this.min));
   }

   /** Eingetippter Wert, Komma und Punkt sind erlaubt. */
   public boolean setText(String text) {
      try {
         double typed = Double.parseDouble(text.trim().replace(',', '.'));
         if (!Double.isFinite(typed)) return false;
         this.set(typed);
         return true;
      } catch (NumberFormatException e) {
         return false;
      }
   }

   public void set(double v) {
      v = Math.round(v / this.step) * this.step;
      this.value = Math.max(this.min, Math.min(this.max, v));
   }

   public int getInt() {
      return (int)Math.round(this.value);
   }

   public String display() {
      return this.text(this.value);
   }

   /** Ohne unnoetige Nullen und mit Komma oder Punkt, je nach Sprache. */
   public String text(double number) {
      if (this.step >= 1.0) return String.valueOf(Math.round(number));
      String text = String.format(java.util.Locale.ROOT, "%.3f", number).replaceAll("0+$", "").replaceAll("\\.$", "");
      return dev.nightfall.util.Lang.english() ? text : text.replace('.', ',');
   }

   @Override
   public JsonElement save() {
      return new JsonPrimitive(this.value);
   }

   @Override
   public void load(JsonElement e) {
      if (e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber()) {
         this.set(e.getAsDouble());
      }
   }
}
