package dev.nightfall.modules;

import dev.nightfall.module.Category;
import dev.nightfall.module.Module;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.ColorSetting;
import dev.nightfall.util.CombatUtil;
import dev.nightfall.util.WorldFx;
import java.util.Optional;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.class_1297;
import net.minecraft.class_1309;
import net.minecraft.class_1531;
import net.minecraft.class_1657;
import net.minecraft.class_2248;
import net.minecraft.class_2269;
import net.minecraft.class_2304;
import net.minecraft.class_2323;
import net.minecraft.class_2336;
import net.minecraft.class_2338;
import net.minecraft.class_2349;
import net.minecraft.class_238;
import net.minecraft.class_239;
import net.minecraft.class_2401;
import net.minecraft.class_243;
import net.minecraft.class_2533;
import net.minecraft.class_2680;
import net.minecraft.class_3965;
import net.minecraft.class_3966;
import net.minecraft.class_746;

/** Kisten durch Waende oeffnen und Gegner durch Waende treffen. Es gilt die normale Reichweite des Spielers. */
public final class GhostHand extends Module {
   private static boolean registered;
   private final BoolSetting chests = this.add(new BoolSetting("Kisten durch Wände öffnen", true));
   private final BoolSetting stations = this.add(new BoolSetting("Auch Werkbank, Ofen, Amboss usw.", true));
   private final BoolSetting switches = this.add(new BoolSetting("Auch Türen, Knöpfe und Hebel", false));
   private final BoolSetting sneakOff = this.add(new BoolSetting("Beim Schleichen normal klicken", true));
   private final BoolSetting players = this.add(new BoolSetting("Spieler durch Wände treffen", true));
   private final BoolSetting mobs = this.add(new BoolSetting("Mobs durch Wände treffen", false));
   private final BoolSetting friends = this.add(new BoolSetting("Freunde auslassen", true));
   private final BoolSetting mark = this.add(new BoolSetting("Ziel hinter der Wand umranden", true));
   private final ColorSetting color = this.add(new ColorSetting("Rahmenfarbe", 0x8FE8FF));
   private class_3965 block;
   private class_1297 entity;
   private class_239 original;

   public GhostHand() {
      super("Ghost Hand", "Öffnet Kisten durch Wände und trifft Spieler durch Wände, innerhalb deiner normalen Reichweite.", Category.PLAYER);
      if (!registered) {
         registered = true;
         WorldFx.register("Ghost Hand", this::renderWorld);
      }
   }

   /** Direkt nachdem Minecraft das Ziel im Fadenkreuz bestimmt hat. */
   public void update(float delta) {
      this.block = null;
      this.entity = null;
      class_746 me = mc.field_1724;
      if (!this.isEnabled() || me == null || mc.field_1687 == null || mc.field_1755 != null || mc.method_1560() != me) return;
      // Ein Ziel, das man normal trifft, geht immer vor.
      if (mc.field_1765 instanceof class_3966) return;
      class_243 eye = me.method_5836(delta), look = me.method_5828(delta);
      if (this.chests.get() && !(this.sneakOff.get() && me.method_5715())) this.block = this.findBlock(eye, look, me.method_55754());
      if (this.players.get() || this.mobs.get()) this.findEntity(eye, look, me.method_55755());
   }

   private class_3965 findBlock(class_243 eye, class_243 look, double reach) {
      class_243 end = eye.method_1019(look.method_1021(reach));
      class_2338 last = null;
      for (double d = 0.0; d <= reach; d += 0.04) {
         class_2338 pos = class_2338.method_49637(eye.field_1352 + look.field_1352 * d, eye.field_1351 + look.field_1351 * d, eye.field_1350 + look.field_1350 * d);
         if (pos.equals(last)) continue;
         last = pos;
         class_2680 state = mc.field_1687.method_8320(pos);
         if (state.method_26215() || !this.opens(state, pos)) continue;
         class_3965 hit = state.method_26218(mc.field_1687, pos).method_1092(eye, end, pos);
         if (hit == null) continue;
         // Liegt sie ohnehin frei vor mir, macht Minecraft das selbst.
         return mc.field_1765 instanceof class_3965 seen && seen.method_17783() == class_239.class_240.field_1332 && seen.method_17777().equals(pos) ? null : hit;
      }
      return null;
   }

   private boolean opens(class_2680 state, class_2338 pos) {
      class_2248 type = state.method_26204();
      if (type instanceof class_2336) return true;
      if (type instanceof class_2323 || type instanceof class_2533 || type instanceof class_2349 || type instanceof class_2269 || type instanceof class_2401) return this.switches.get();
      boolean storage = mc.field_1687.method_8321(pos) instanceof net.minecraft.class_1263;
      if (storage && !(mc.field_1687.method_8321(pos) instanceof net.minecraft.class_2609)) return state.method_26196(mc.field_1687, pos) != null;
      return this.stations.get() && (type instanceof class_2304 || state.method_26196(mc.field_1687, pos) != null);
   }

   private void findEntity(class_243 eye, class_243 look, double reach) {
      class_243 end = eye.method_1019(look.method_1021(reach));
      double best = reach * reach;
      class_243 point = null;
      for (class_1297 other : mc.field_1687.method_8335(mc.field_1724, new class_238(eye, end).method_1014(1.0))) {
         if (!this.allows(other)) continue;
         Optional<class_243> hit = other.method_5829().method_1014(other.method_5871()).method_992(eye, end);
         if (hit.isEmpty() || eye.method_1025(hit.get()) > best) continue;
         best = eye.method_1025(hit.get());
         this.entity = other;
         point = hit.get();
      }
      if (this.entity == null) return;
      mc.field_1692 = this.entity;
      mc.field_1765 = new class_3966(this.entity, point);
   }

   private boolean allows(class_1297 other) {
      if (!(other instanceof class_1309 living) || living instanceof class_1531 || !living.method_5805() || !living.method_5863() || living.method_5626(mc.field_1724)) return false;
      if (living instanceof class_1657 player) return this.players.get() && !player.method_7325() && !(this.friends.get() && CombatUtil.isFriend(player));
      return this.mobs.get();
   }

   /** Nur fuer den Rechtsklick wird die Kiste zum Ziel, abgebaut wird weiter die Wand. */
   public void beforeUse() {
      this.original = null;
      if (!this.isEnabled() || this.block == null || mc.field_1724 == null || this.sneakOff.get() && mc.field_1724.method_5715()) return;
      this.original = mc.field_1765;
      mc.field_1765 = this.block;
   }

   public void afterUse() {
      if (this.original == null) return;
      mc.field_1765 = this.original;
      this.original = null;
   }

   private void renderWorld(WorldRenderContext context) {
      if (!this.isEnabled() || !this.mark.get() || this.block == null && this.entity == null) return;
      WorldFx fx = WorldFx.begin(context, true);
      if (fx == null) return;
      int rgb = this.color.rgb();
      if (this.block != null) {
         class_2338 pos = this.block.method_17777();
         class_2680 state = mc.field_1687.method_8320(pos);
         if (!state.method_26218(mc.field_1687, pos).method_1110()) Hitbox.glass(fx, state.method_26218(mc.field_1687, pos).method_1107().method_996(pos).method_1014(0.004), rgb, 1.0, 0.16, 1.2);
      }
      if (this.entity != null) Hitbox.glass(fx, Hitbox.boxAt(this.entity, mc.method_61966().method_60637(false)), rgb, 1.0, 0.12, 1.2);
   }

   @Override
   protected void onDisable() {
      this.block = null;
      this.entity = null;
   }

   @Override
   public void onWorldLeave() {
      this.block = null;
      this.entity = null;
   }
}
