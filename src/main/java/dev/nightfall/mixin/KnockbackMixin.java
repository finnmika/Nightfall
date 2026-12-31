package dev.nightfall.mixin;

import dev.nightfall.modules.AntiKnockback;
import net.minecraft.class_2664;
import net.minecraft.class_2743;
import net.minecraft.class_634;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Umrahmt die beiden Pakete, die den eigenen Spieler wegstossen. */
@Mixin(class_634.class)
abstract class KnockbackMixin {
   @Inject(method = "method_11132", at = @At("HEAD"))
   private void nightfall$beforeVelocity(class_2743 packet, CallbackInfo ci) {
      AntiKnockback.before();
   }

   @Inject(method = "method_11132", at = @At("RETURN"))
   private void nightfall$afterVelocity(class_2743 packet, CallbackInfo ci) {
      AntiKnockback.after(false);
   }

   @Inject(method = "method_11124", at = @At("HEAD"))
   private void nightfall$beforeExplosion(class_2664 packet, CallbackInfo ci) {
      AntiKnockback.before();
   }

   @Inject(method = "method_11124", at = @At("RETURN"))
   private void nightfall$afterExplosion(class_2664 packet, CallbackInfo ci) {
      AntiKnockback.after(true);
   }
}
