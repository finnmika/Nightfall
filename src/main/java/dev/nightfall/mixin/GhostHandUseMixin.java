package dev.nightfall.mixin;

import dev.nightfall.module.ModuleManager;
import dev.nightfall.modules.GhostHand;
import net.minecraft.class_310;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(class_310.class)
public abstract class GhostHandUseMixin {
   @Inject(method = "method_1583", at = @At("HEAD"))
   private void nightfall$ghostUse(CallbackInfo ci) {
      GhostHand module = ModuleManager.get(GhostHand.class);
      if (module != null) module.beforeUse();
   }

   @Inject(method = "method_1583", at = @At("RETURN"))
   private void nightfall$ghostUseDone(CallbackInfo ci) {
      GhostHand module = ModuleManager.get(GhostHand.class);
      if (module != null) module.afterUse();
   }
}
