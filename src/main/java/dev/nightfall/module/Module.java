package dev.nightfall.module;

import dev.nightfall.Nightfall;
import dev.nightfall.module.setting.Setting;
import dev.nightfall.util.Lang;
import dev.nightfall.util.NotificationCenter;
import dev.nightfall.util.ModuleUsageStats;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.class_310;
import net.minecraft.class_332;

public abstract class Module {
   protected static final class_310 mc = class_310.method_1551();
   private final String name;
   private final String description;
   private final Category category;
   private boolean enabled;
   private boolean favorite;
   private int key = -1;
   private final List<Setting<?>> settings = new ArrayList<>();

   protected Module(String name, String description, Category category) {
      this.name = name;
      this.description = description;
      this.category = category;
   }

   protected <S extends Setting<?>> S add(S s) {
      this.settings.add(s);
      return s;
   }

   /** Wie add, aber fuer eigene Angaben wie Koordinaten, die das einmalige Zuruecksetzen ueberstehen. */
   protected <S extends Setting<?>> S own(S s) {
      s.markOwn();
      return this.add(s);
   }

   public String getName() {
      return this.name;
   }

   /** In der eingestellten Sprache. */
   public String getDescription() {
      return Lang.describe(this.name, this.description);
   }

   public Category getCategory() {
      return this.category;
   }

   public boolean isEnabled() {
      return this.enabled;
   }

   public long getUsageActivations() {
      return ModuleUsageStats.activations(this.name);
   }

   public long getUsageMillis() {
      return ModuleUsageStats.activeMillis(this.name);
   }

   public String getUsageSummary() {
      return ModuleUsageStats.summary(this.name);
   }

   public boolean isFavorite() {
      return this.favorite;
   }

   public void setFavorite(boolean value) {
      this.favorite = value;
   }

   public List<Setting<?>> getSettings() {
      return Collections.unmodifiableList(this.settings);
   }

   public int getKey() {
      return this.key;
   }

   public void setKey(int k) {
      this.key = k;
   }

   public void toggle() {
      this.setEnabled(!this.enabled);
   }

   public void setEnabled(boolean e) {
      if (e && ModuleManager.isSafeModeActive() && !ModuleManager.isSafeModeTransition()) {
         return;
      }

      if (e != this.enabled) {
         this.enabled = e;
         if (e) {
            try {
               this.onEnable();
            } catch (Throwable error) {
               this.enabled = false;
               ModuleManager.errorCount++;
               Nightfall.LOGGER.error("Modul {} konnte nicht aktiviert werden", this.name, error);
               NotificationCenter.push(this.name, Lang.t("Fehler beim Aktivieren"));
               return;
            }
            if (this.enabled) {
               ModuleUsageStats.onEnabled(this.name);
            }
         } else {
            try {
               this.onDisable();
            } catch (Throwable error) {
               ModuleManager.errorCount++;
               Nightfall.LOGGER.error("Fehler beim Deaktivieren von Modul {}", this.name, error);
            } finally {
               ModuleUsageStats.onDisabled(this.name);
            }
         }

         if (mc.field_1724 != null) {
            NotificationCenter.push(this.name, e ? Lang.t("Aktiviert") : Lang.t("Deaktiviert"));
         }
      }
   }

   protected void onEnable() {
   }

   protected void onDisable() {
   }

   public void onTick() {
   }

   public void onWorldLeave() {
   }

   public void renderHud(class_332 ctx) {
   }
}
