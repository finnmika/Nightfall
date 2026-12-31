package dev.nightfall.mixin;

import dev.nightfall.util.MoveGuard;
import net.minecraft.class_2708;
import net.minecraft.class_634;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(class_634.class)
abstract class ServerPositionMixin {
   @Inject(method = "method_11157", at = @At("TAIL"))
   private void nightfall$serverPosition(class_2708 packet, CallbackInfo ci) {
      MoveGuard.onServerPosition();
   }
}
