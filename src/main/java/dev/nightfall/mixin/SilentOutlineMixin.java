package dev.nightfall.mixin;

import dev.nightfall.modules.SilentAim;
import net.minecraft.class_757;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Der Rahmen liegt um den Block, den der Spieler anschaut, nicht um den im eigenen Crosshair. */
@Mixin(class_757.class)
public abstract class SilentOutlineMixin {
   @Inject(method = "method_3202", at = @At("HEAD"), cancellable = true)
   private void nightfall$hideOutline(CallbackInfoReturnable<Boolean> cir) {
      if (SilentAim.hidesOutline()) cir.setReturnValue(false);
   }
}
