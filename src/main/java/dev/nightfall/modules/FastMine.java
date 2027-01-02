package dev.nightfall.modules;

import dev.nightfall.mixin.BlockBreakingAccessor;
import dev.nightfall.module.Category;
import dev.nightfall.module.Module;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.util.InvUtil;
import dev.nightfall.util.Lang;
import dev.nightfall.util.NotificationCenter;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.class_2248;
import net.minecraft.class_2338;
import net.minecraft.class_239;
import net.minecraft.class_2680;
import net.minecraft.class_3965;

/** Baut schneller ab: keine Pause zwischen Bloecken, mehr Tempo und automatisch das beste Werkzeug. */
public final class FastMine extends Module {
   private final NumberSetting speed = this.add(new NumberSetting("Abbau-Tempo (x)", 1.4, 1.0, 20.0, 0.05));
   private final NumberSetting pause = this.add(new NumberSetting("Pause zwischen Blöcken (Ticks)", 0.0, 0.0, 5.0, 1.0));
   private final BoolSetting serverSafe = this.add(new BoolSetting("Server-Grenze einhalten", true));
   private final NumberSetting margin = this.add(new NumberSetting("Reserve für Lag (Ticks)", 1.0, 0.0, 10.0, 1.0));
   private final BoolSetting tool = this.add(new BoolSetting("Bestes Werkzeug wählen", true));
   private final BoolSetting back = this.add(new BoolSetting("Danach zurückwechseln", true));
   private int previousSlot = -1;
   private class_2338 currentPos;
   private class_2248 currentBlock;
   private float lastProgress;
   private int elapsed;
   private int ticks;
   private int rejected;
   private boolean refused;
   /** Gerade abgebaute Bloecke: taucht einer wieder auf, hat der Server ihn abgelehnt. */
   private final Map<class_2338, Broken> broken = new HashMap<>();

   private record Broken(class_2248 block, int tick) {
   }

   public FastMine() {
      super("Fast Mine", "Baut Blöcke so schnell ab, wie ein normaler Server es annimmt (bis etwa 1,4x), ohne Pause dazwischen und mit dem besten Werkzeug.", Category.WORLD);
   }

   @Override
   protected void onDisable() {
      this.restore();
      this.currentPos = null;
      this.broken.clear();
      this.rejected = 0;
      this.refused = false;
   }

   @Override
   public void onWorldLeave() {
      this.previousSlot = -1;
      this.currentPos = null;
      this.broken.clear();
      this.rejected = 0;
      this.refused = false;
   }

   private void restore() {
      if (this.previousSlot >= 0 && mc.field_1724 != null) InvUtil.select(this.previousSlot);
      this.previousSlot = -1;
   }

   @Override
   public void onTick() {
      if (mc.field_1724 == null || mc.field_1687 == null || mc.field_1761 == null) return;
      this.ticks++;
      this.watchServer();
      boolean mining = mc.field_1755 == null && mc.field_1690.field_1886.method_1434() && mc.field_1765 instanceof class_3965 hit
         && hit.method_17783() == class_239.class_240.field_1332;
      if (!mining) {
         this.restore();
         return;
      }
      class_2338 aimed = ((class_3965)mc.field_1765).method_17777();
      if (this.tool.get()) this.selectTool(mc.field_1687.method_8320(aimed));

      BlockBreakingAccessor breaking = (BlockBreakingAccessor)mc.field_1761;
      if (this.refused) return;
      if (breaking.nightfall$getCooldown() > this.pause.getInt()) breaking.nightfall$setCooldown(this.pause.getInt());
      if (this.speed.get() <= 1.0 || !mc.field_1761.method_2923()) return;
      class_2338 pos = breaking.nightfall$getBreakingPos();
      class_2680 state = mc.field_1687.method_8320(pos);
      if (state.method_26215()) return;
      float step = state.method_26165(mc.field_1724, mc.field_1687, pos);
      if (step <= 0.0F) return;
      float progress = breaking.nightfall$getProgress();
      if (!pos.equals(this.currentPos) || progress < this.lastProgress) {
         this.currentPos = pos.method_10062();
         this.currentBlock = state.method_26204();
         this.elapsed = 0;
      }
      this.elapsed++;
      float boosted = progress + step * (float)(this.speed.get() - 1.0);
      if (this.serverSafe.get()) {
         // Bis dahin kurz vor dem Ende warten. Der Server zaehlt selbst mit und nimmt den Block erst ab 70 Prozent seiner Abbauzeit an.
         int needed = (int)Math.ceil(0.7F / step) + this.margin.getInt();
         if (this.elapsed < needed) boosted = Math.max(step * this.elapsed, Math.min(boosted, 0.999F - step));
      }
      breaking.nightfall$setProgress(boosted);
      this.lastProgress = boosted;
   }

   /** Merkt, ob der Server abgebaute Bloecke zurueckbringt, und baut dann normal weiter statt Geisterbloecke zu erzeugen. */
   private void watchServer() {
      if (this.currentPos != null && mc.field_1687.method_8320(this.currentPos).method_26215()) {
         this.broken.put(this.currentPos, new Broken(this.currentBlock, this.ticks));
         this.currentPos = null;
         this.lastProgress = 0.0F;
      }
      this.broken.entrySet().removeIf(entry -> {
         if (this.ticks - entry.getValue().tick > 60) {
            this.rejected = 0;
            return true;
         }
         if (mc.field_1687.method_8320(entry.getKey()).method_26204() != entry.getValue().block) return false;
         this.rejected++;
         return true;
      });
      if (this.rejected >= 3 && !this.refused) {
         this.refused = true;
         NotificationCenter.push("Fast Mine", Lang.t("Der Server lehnt schnelleres Abbauen ab: ab jetzt normales Tempo"));
      }
   }

   private void selectTool(class_2680 state) {
      int selected = InvUtil.selected();
      int best = selected;
      float fastest = InvUtil.hotbarStack(selected).method_7924(state);
      for (int i = 0; i < 9; i++) {
         float value = InvUtil.hotbarStack(i).method_7924(state);
         if (value > fastest + 0.01F) {
            fastest = value;
            best = i;
         }
      }
      if (best == selected) return;
      if (this.previousSlot < 0 && this.back.get()) this.previousSlot = selected;
      InvUtil.select(best);
   }
}
