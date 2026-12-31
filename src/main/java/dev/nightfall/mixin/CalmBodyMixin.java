package dev.nightfall.mixin;

import dev.nightfall.modules.CalmCamera;
import net.minecraft.class_10042;
import net.minecraft.class_1309;
import net.minecraft.class_310;
import net.minecraft.class_922;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** F5-Ansicht: Kopf und Koerper des eigenen Spielers drehen weich mit. Nur auf dem eigenen Bildschirm. */
@Mixin(class_922.class)
public abstract class CalmBodyMixin {
   @Inject(method = "method_62355(Lnet/minecraft/class_1309;Lnet/minecraft/class_10042;F)V", at = @At("TAIL"))
   private void nightfall$calmBody(class_1309 entity, class_10042 state, float tickDelta, CallbackInfo ci) {
      if (!CalmCamera.active() || entity != class_310.method_1551().field_1724) return;
      float head = entity.method_36454() + CalmCamera.yaw();
      float turn = head - state.field_53446;
      turn -= 360.0F * Math.round(turn / 360.0F);
      // Der Kopf darf sich nicht verdrehen, den Rest macht der Koerper mit.
      float neck = Math.max(-50.0F, Math.min(50.0F, turn));
      state.field_53446 += turn - neck;
      state.field_53447 = neck;
      state.field_53448 = CalmCamera.pitch(entity.method_36455());
   }
}
