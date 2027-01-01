package dev.nightfall.mixin;

import dev.nightfall.module.ModuleManager;
import dev.nightfall.modules.GhostHand;
import net.minecraft.class_757;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Nach der Hitbox-Erweiterung, deshalb die hoehere Zahl. */
@Mixin(value = class_757.class, priority = 1100)
public abstract class GhostHandTargetMixin {
   @Inject(method = "method_3190", at = @At("TAIL"))
   private void nightfall$ghostTarget(float delta, CallbackInfo ci) {
      GhostHand module = ModuleManager.get(GhostHand.class);
      if (module != null) module.update(delta);
   }
}
