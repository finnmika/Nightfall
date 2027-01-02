package dev.nightfall.modules;

import dev.nightfall.module.Category;
import dev.nightfall.module.Module;
import dev.nightfall.module.ModuleManager;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.ModeSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.module.setting.StringSetting;
import dev.nightfall.scanner.ChunkResult;
import dev.nightfall.util.Lang;
import dev.nightfall.util.NotificationCenter;
import dev.nightfall.util.Storage;
import java.util.Locale;
import net.minecraft.class_1657;
import net.minecraft.class_1713;

/**
 * Sendet /rtp, klickt im Auswahl-Menue die gewuenschte Welt an und wiederholt das,
 * bis man nah genug an den Wunsch-Koordinaten gelandet ist.
 */
public final class AutoRtp extends Module {
   private final StringSetting command = this.add(new StringSetting("Befehl", "rtp", 64));
   private final ModeSetting world = this.own(new ModeSetting("Ziel-Welt", "Kein Menü", "Kein Menü", "Oberwelt", "Nether", "End"));
   private final NumberSetting overworldSlot = this.own(new NumberSetting("Slot Oberwelt", 1.0, 1.0, 54.0, 1.0));
   private final NumberSetting netherSlot = this.own(new NumberSetting("Slot Nether", 4.0, 1.0, 54.0, 1.0));
   private final NumberSetting endSlot = this.own(new NumberSetting("Slot End", 9.0, 1.0, 54.0, 1.0));
   private final NumberSetting clickDelay = this.add(new NumberSetting("Klick nach (Ticks)", 6.0, 1.0, 60.0, 1.0));
   private final BoolSetting useTarget = this.own(new BoolSetting("Wunsch-Koordinaten benutzen", false));
   private final NumberSetting targetX = this.own(new NumberSetting("Wunsch X", 0.0, -3.0E7, 3.0E7, 1.0));
   private final NumberSetting targetZ = this.own(new NumberSetting("Wunsch Z", 0.0, -3.0E7, 3.0E7, 1.0));
   private final NumberSetting targetRadius = this.own(new NumberSetting("Fertig im Umkreis von (Blöcke)", 2000.0, 50.0, 1000000.0, 50.0));
   private final NumberSetting maxTries = this.add(new NumberSetting("Höchstens Versuche (0 = endlos)", 0.0, 0.0, 1000.0, 1.0));
   private final NumberSetting interval = this.add(new NumberSetting("RTP Intervall (Sek.)", 10.0, 1.0, 3600.0, 1.0));
   private final BoolSetting stopOnPlayer = this.add(new BoolSetting("Stop bei Spieler", true));
   private final NumberSetting playerRadius = this.add(new NumberSetting("Spieler-Radius", 64.0, 8.0, 512.0, 8.0));
   private final BoolSetting stopOnSus = this.add(new BoolSetting("Stop bei SUS-Chunk", true));
   private final BoolSetting donutOnly = this.add(new BoolSetting("Nur DonutSMP", false));
   private int cooldownTicks;
   private int waitTicks;
   private int menuTicks;
   private boolean waiting;
   private boolean clicked;
   private int tries;
   private double best;
   private double startX;
   private double startZ;
   private Object startWorld;

   public AutoRtp() {
      super("Auto RTP", "Sendet /rtp, klickt Oberwelt, Nether oder End im Menü an und wiederholt, bis du nah an deinen Wunsch-Koordinaten bist.", Category.WORLD);
   }

   @Override
   protected void onEnable() {
      this.cooldownTicks = 0;
      this.waiting = false;
      this.tries = 0;
      this.best = Double.MAX_VALUE;
   }

   @Override
   protected void onDisable() {
      this.waiting = false;
   }

   @Override
   public void onWorldLeave() {
      this.setEnabled(false);
   }

   private void stop(String message) {
      NotificationCenter.push("Auto RTP", message);
      this.setEnabled(false);
   }

   private double distanceToTarget() {
      return Math.hypot(mc.field_1724.method_23317() - this.targetX.get(), mc.field_1724.method_23321() - this.targetZ.get());
   }

   private boolean inWantedWorld() {
      String dim = Storage.dim();
      return switch (this.world.get()) {
         case "Oberwelt" -> !dim.contains("nether") && !dim.contains("end");
         case "Nether" -> dim.contains("nether");
         case "End" -> dim.contains("end");
         default -> true;
      };
   }

   @Override
   public void onTick() {
      if (mc.field_1724 == null || mc.field_1687 == null || mc.field_1724.field_3944 == null) return;
      if (this.donutOnly.get() && !Storage.server().toLowerCase(Locale.ROOT).contains("donutsmp")) {
         this.stop(Lang.t("Nicht auf DonutSMP, gestoppt"));
         return;
      }

      if (this.waiting) {
         this.clickMenu();
         double dx = mc.field_1724.method_23317() - this.startX, dz = mc.field_1724.method_23321() - this.startZ;
         if (mc.field_1687 != this.startWorld || dx * dx + dz * dz >= 64.0 * 64.0) {
            this.waiting = false;
            this.cooldownTicks = this.interval.getInt() * 20;
            if (this.useTarget.get() && this.inWantedWorld()) {
               double distance = this.distanceToTarget();
               this.best = Math.min(this.best, distance);
               NotificationCenter.push("Auto RTP", Lang.t("Versuch ") + this.tries + Lang.t(": noch ") + Math.round(distance) + Lang.t(" Blöcke, bester ") + Math.round(this.best));
            }
         } else if (++this.waitTicks >= 1200) {
            // Kein Teleport: vielleicht war der Befehl noch gesperrt. Nach der Pause neu versuchen.
            this.waiting = false;
            this.cooldownTicks = this.interval.getInt() * 20;
            NotificationCenter.push("Auto RTP", Lang.t("Kein Teleport nach 60 Sekunden, neuer Versuch"));
         }
         return;
      }

      if (this.useTarget.get() && this.inWantedWorld() && this.distanceToTarget() <= this.targetRadius.get()) {
         this.stop(Lang.t("Angekommen: ") + Math.round(this.distanceToTarget()) + Lang.t(" Blöcke vom Ziel"));
         return;
      }
      if (this.stopOnPlayer.get()) {
         double limit = this.playerRadius.get() * this.playerRadius.get();
         for (class_1657 player : mc.field_1687.method_18456()) {
            if (player != mc.field_1724 && player.method_5858(mc.field_1724) <= limit) {
               this.stop(Lang.t("Spieler in der Nähe: ") + player.method_5477().getString());
               return;
            }
         }
      }
      if (this.stopOnSus.get()) {
         BaseFinder finder = ModuleManager.get(BaseFinder.class);
         if (!finder.isEnabled()) {
            NotificationCenter.push("Auto RTP", Lang.t("BaseFinder wurde mit eingeschaltet, damit SUS-Chunks erkannt werden"));
            finder.setEnabled(true);
         }
         int cx = mc.field_1724.method_31477() >> 4, cz = mc.field_1724.method_31479() >> 4;
         for (ChunkResult result : finder.results()) {
            if (result.status == ChunkResult.Status.SUS && Math.abs(result.cx - cx) <= 2 && Math.abs(result.cz - cz) <= 2) {
               this.stop(Lang.t("SUS-Chunk gefunden (") + result.cx + ", " + result.cz + ")");
               return;
            }
         }
      }
      if (this.cooldownTicks > 0) {
         this.cooldownTicks--;
         return;
      }
      if (mc.field_1755 != null) return;
      if (this.maxTries.getInt() > 0 && this.tries >= this.maxTries.getInt()) {
         this.stop(Lang.t("Nach ") + this.tries + Lang.t(" Versuchen gestoppt"));
         return;
      }

      String text = this.command.get().startsWith("/") ? this.command.get().substring(1) : this.command.get();
      if (text.isBlank()) text = "rtp";
      this.startX = mc.field_1724.method_23317();
      this.startZ = mc.field_1724.method_23321();
      this.startWorld = mc.field_1687;
      this.waitTicks = 0;
      this.menuTicks = 0;
      this.clicked = false;
      this.waiting = true;
      this.tries++;
      mc.field_1724.field_3944.method_45730(text);
   }

   /** Klickt den eingestellten Slot an, sobald das Kisten-Menue des Servers offen und gefuellt ist. */
   private void clickMenu() {
      if (this.clicked || this.world.is("Kein Menü") || mc.field_1761 == null) return;
      var handler = mc.field_1724.field_7512;
      if (mc.field_1755 == null || handler == mc.field_1724.field_7498) {
         this.menuTicks = 0;
         return;
      }
      int slot = (switch (this.world.get()) {
         case "Nether" -> this.netherSlot.getInt();
         case "End" -> this.endSlot.getInt();
         default -> this.overworldSlot.getInt();
      }) - 1;
      // Die letzten 36 Plaetze gehoeren dem eigenen Inventar.
      if (slot >= handler.field_7761.size() - 36) return;
      if (++this.menuTicks < this.clickDelay.getInt() || handler.method_7611(slot).method_7677().method_7960()) return;
      this.clicked = true;
      mc.field_1761.method_2906(handler.field_7763, slot, 0, class_1713.field_7790, mc.field_1724);
   }
}
