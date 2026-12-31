package dev.nightfall.mixin;

import dev.nightfall.module.ModuleManager;
import dev.nightfall.modules.GhostSkin;
import net.minecraft.class_10042;
import net.minecraft.class_10055;
import net.minecraft.class_1921;
import net.minecraft.class_310;
import net.minecraft.class_922;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Blendet den normalen Skin des eigenen Spielers aus, solange GhostSkin ihn ersetzt. */
@Mixin(class_922.class)
public abstract class GhostSkinBodyMixin {
   @Inject(method = "method_24302", at = @At("HEAD"), cancellable = true)
   private void nightfall$hideBody(class_10042 state, boolean showBody, boolean translucent, boolean showOutline, CallbackInfoReturnable<class_1921> cir) {
      class_310 mc = class_310.method_1551();
      if (mc.field_1724 != null && state instanceof class_10055 player && player.field_53528 == mc.field_1724.method_5628()
         && ModuleManager.get(GhostSkin.class).replacesSkin()) {
         cir.setReturnValue(null);
      }
   }
}
