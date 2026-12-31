package dev.nightfall.util;

import java.util.HashSet;
import java.util.Set;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.class_304;
import net.minecraft.class_310;

/** Drueckt Bewegungstasten fuer ein Modul und stellt danach wieder her, was der Spieler selbst gedrueckt haelt. */
public final class MoveKeys {
   private final Set<class_304> held = new HashSet<>();

   public void set(class_304 key, boolean down) {
      key.method_23481(down);
      this.held.add(key);
   }

   public void release() {
      class_310 mc = class_310.method_1551();
      for (class_304 key : this.held) {
         int code = KeyBindingHelper.getBoundKeyOf(key).method_1444();
         key.method_23481(mc.field_1755 == null && code >= 32 && Keys.down(mc.method_22683().method_4490(), code));
      }
      this.held.clear();
   }
}
