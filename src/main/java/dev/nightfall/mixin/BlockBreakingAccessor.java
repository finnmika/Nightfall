package dev.nightfall.mixin;

import net.minecraft.class_2338;
import net.minecraft.class_636;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(class_636.class)
public interface BlockBreakingAccessor {
   @Accessor("field_3714")
   class_2338 nightfall$getBreakingPos();

   @Accessor("field_3715")
   float nightfall$getProgress();

   @Accessor("field_3715")
   void nightfall$setProgress(float progress);

   @Accessor("field_3716")
   int nightfall$getCooldown();

   @Accessor("field_3716")
   void nightfall$setCooldown(int ticks);
}
