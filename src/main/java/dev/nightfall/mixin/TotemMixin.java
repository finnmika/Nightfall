package dev.nightfall.mixin;

import dev.nightfall.modules.TripleTap;
import net.minecraft.class_2663;
import net.minecraft.class_310;
import net.minecraft.class_634;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Zustand 35 heisst: Dieses Wesen hat gerade ein Totem verbraucht. */
@Mixin(class_634.class)
abstract class TotemMixin {
   @Inject(method = "method_11148", at = @At("TAIL"))
   private void nightfall$totem(class_2663 packet, CallbackInfo ci) {
      class_310 mc = class_310.method_1551();
      if (packet.method_11470() == 35 && mc.field_1687 != null) TripleTap.popped(packet.method_11469(mc.field_1687));
   }
}
