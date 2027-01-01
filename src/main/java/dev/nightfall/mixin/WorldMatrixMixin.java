package dev.nightfall.mixin;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import dev.nightfall.util.Projection;
import net.minecraft.class_4184;
import net.minecraft.class_761;
import net.minecraft.class_9779;
import net.minecraft.class_9922;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Merkt sich genau die Matrizen, mit denen Minecraft die Welt zeichnet. Damit sitzen alle ESPs exakt auf den Bloecken. */
@Mixin(class_761.class)
abstract class WorldMatrixMixin {
   @Inject(method = "method_22710", at = @At("HEAD"))
   private void nightfall$captureMatrices(class_9922 allocator, class_9779 counter, boolean outline, class_4184 camera, Matrix4f view,
         Matrix4f projection, Matrix4f culling, GpuBufferSlice fog, Vector4f fogColor, boolean sky, CallbackInfo ci) {
      Projection.capture(camera, view, projection);
   }
}
