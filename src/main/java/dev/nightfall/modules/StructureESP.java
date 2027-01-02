package dev.nightfall.modules;

import dev.nightfall.util.BlockScanner;
import dev.nightfall.module.Category;
import dev.nightfall.module.Module;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.NumberSetting;
import dev.nightfall.module.setting.ModeSetting;
import dev.nightfall.util.Draw;
import dev.nightfall.util.Esp2DRenderer;
import dev.nightfall.util.Projection;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.class_2246;
import net.minecraft.class_2248;
import net.minecraft.class_2338;
import net.minecraft.class_238;
import net.minecraft.class_332;

public final class StructureESP extends Module {
   private final NumberSetting range = this.add(new NumberSetting("Reichweite", 48.0, 8.0, 256.0, 8.0));
   private final ModeSetting display = this.add(new ModeSetting("Darstellung", "3D", "3D", "2D", "Aus"));
   private final BoolSetting spawners = this.add(new BoolSetting("Spawner", true));
   private final BoolSetting portals = this.add(new BoolSetting("Portalrahmen", true));
   private final BoolSetting trial = this.add(new BoolSetting("Trial-Spawner", true));
   private final BoolSetting chests = this.add(new BoolSetting("Kisten", true));
   private final BoolSetting suspicious = this.add(new BoolSetting("Verdächtige Bloecke", true));
   private final BoolSetting extraContainers = this.add(new BoolSetting("Weitere Truhen und Fässer", true));
   private final BoolSetting pots = this.add(new BoolSetting("Dekotöpfe", true));
   private final BoolSetting beeHomes = this.add(new BoolSetting("Bienenstöcke", true));
   private final BoolSetting gateways = this.add(new BoolSetting("End-Gateways", true));
   private final BoolSetting shulkers = this.add(new BoolSetting("Shulkerboxen", true));
   private final BoolSetting vaults = this.add(new BoolSetting("Tresore", true));
   private final List<class_238> positions = new ArrayList<>();
   private final BlockScanner scanner = new BlockScanner();
   private final List<class_238> pending = new ArrayList<>();
   private boolean completedOnce;
   private int timer;

   public StructureESP() {
      super("Structure ESP", "Markiert weitere Struktur-Hinweise in bereits geladenen Chunks.", Category.VISUALS);
   }

   private boolean match(class_2248 b) {
      String id = ((net.minecraft.class_2378)net.minecraft.class_7923.field_41175).method_10221(b).toString();
      if (this.extraContainers.get() && (id.equals("minecraft:barrel") || id.equals("minecraft:ender_chest") || id.equals("minecraft:trapped_chest"))) return true;
      if (this.pots.get() && id.equals("minecraft:decorated_pot")) return true;
      if (this.beeHomes.get() && (id.equals("minecraft:beehive") || id.equals("minecraft:bee_nest"))) return true;
      if (this.gateways.get() && id.equals("minecraft:end_gateway")) return true;
      if (this.shulkers.get() && id.endsWith("_shulker_box")) return true;
      if (this.vaults.get() && id.equals("minecraft:vault")) return true;
      return this.spawners.get() && b == class_2246.field_10260
         || this.portals.get() && b == class_2246.field_10398
         || this.trial.get() && (b == class_2246.field_47336 || b == class_2246.field_48851)
         || this.chests.get() && (b == class_2246.field_10034 || b == class_2246.field_10380)
         || this.suspicious.get() && (b == class_2246.field_42728 || b == class_2246.field_43227);
   }

   @Override
   public void onTick() {
      if (mc.field_1724 == null || mc.field_1687 == null) return;
      if (!this.scanner.isRunning()) {
         if (this.timer-- > 0) return;
         this.timer = 30;
         this.pending.clear();
         this.scanner.begin(mc.field_1724.method_24515(), this.range.getInt(), this.range.getInt(), this::match, (pos, block) -> {
            this.pending.add(new class_238(pos));
            return this.pending.size() < 160;
         });
      }
      boolean finished = this.scanner.step();
      if (finished || !this.completedOnce) {
         this.positions.clear();
         this.positions.addAll(this.pending);
      }
      if (finished) this.completedOnce = true;
   }

   @Override
   public void renderHud(class_332 ctx) {
      if (Projection.valid() && !this.display.is("Aus")) {
         for (class_238 box : this.positions) {
            if (this.display.is("2D")) {
               Esp2DRenderer.draw(ctx, box, -571164350, 1, 35, true);
            } else {
               Draw.box(ctx, box, -571164350, 1, true);
            }
         }
      }
   }

   @Override
   protected void onDisable() {
      this.resetScan();
   }

   @Override
   public void onWorldLeave() {
      this.resetScan();
   }

   private void resetScan() {
      this.scanner.stop();
      this.pending.clear();
      this.completedOnce = false;
      this.timer = 0;
      this.positions.clear();
   }
}
