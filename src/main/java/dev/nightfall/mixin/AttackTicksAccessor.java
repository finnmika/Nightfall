package dev.nightfall.mixin;

import net.minecraft.class_1309;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** So viele Ticks ist der letzte Schlag oder Waffenwechsel her. */
@Mixin(class_1309.class)
public interface AttackTicksAccessor {
   @Accessor("field_6273")
   int nightfall$attackTicks();
}
