package dev.nightfall.render;

import dev.nightfall.module.ModuleManager;
import dev.nightfall.modules.GhostSkin;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.class_10055;
import net.minecraft.class_1007;
import net.minecraft.class_11659;
import net.minecraft.class_2960;
import net.minecraft.class_12249;
import net.minecraft.class_310;
import net.minecraft.class_3883;
import net.minecraft.class_3887;
import net.minecraft.class_4587;
import net.minecraft.class_4608;
import net.minecraft.class_591;
import net.minecraft.class_765;

public final class GhostSkinFeatureRenderer extends class_3887<class_10055, class_591> {
   public GhostSkinFeatureRenderer(class_3883 context) {
      super(context);
   }

   public static void register() {
      LivingEntityFeatureRendererRegistrationCallback.EVENT.register((entityType, entityRenderer, registrationHelper, context) -> {
         if (entityRenderer instanceof class_1007 playerRenderer) {
            registrationHelper.register(new GhostSkinFeatureRenderer(playerRenderer));
         }
      });
   }

   @Override
   public void method_4199(
      class_4587 matrices,
      class_11659 queue,
      int light,
      class_10055 state,
      float limbAngle,
      float limbDistance
   ) {
      GhostSkin module;
      try {
         module = ModuleManager.get(GhostSkin.class);
      } catch (Throwable ignored) {
         return;
      }
      if (!module.isEnabled()) return;

      class_310 mc = class_310.method_1551();
      // Never render this overlay on other players. The render state carries the entity ID.
      if (mc.field_1724 == null || state.field_53528 != mc.field_1724.method_5628()) return;
      String name = module.texture();
      class_2960 texture;
      if (name != null) {
         texture = class_2960.method_60655("nightfall", "textures/ghost/" + name + ".png");
      } else {
         if (state.field_53520 == null || state.field_53520.comp_1626() == null) return;
         texture = state.field_53520.comp_1626().comp_3627();
         if (texture == null) return;
      }

      double time = (System.nanoTime() % 1_000_000_000_000L) / 1.0E9;
      float pulse = 1.0F - module.pulse() * (0.5F + 0.5F * (float)Math.sin(time * 2.4));
      class_591 model = this.method_17165();
      float sway = module.wave() * 0.012F;

      // Koerper: durchsichtig und selbst leuchtend.
      submit(matrices, queue, state, model, texture,
         1.004F + sway * (float)Math.sin(time * 1.7), 1.004F, 1.004F + sway * (float)Math.cos(time * 1.4),
         0.0F, module.alpha() * pulse, module.color(0.0F), 0);
      // Augen zuletzt innen, damit sie immer durch den Schleier leuchten.
      if (module.eyes() > 0.01F) {
         submit(matrices, queue, state, model, EYES, 1.012F, 1.012F, 1.012F, 0.0F, module.eyes(), module.eyeColor(), 1);
      }
      // Weiche Huellen, die nach hinten wegziehen.
      int shells = module.shells();
      for (int i = 1; i <= shells; i++) {
         float fade = 1.0F - 0.75F * (i - 1) / Math.max(1, shells);
         float spread = 1.0F + module.shellSpread() * i;
         float flow = sway * i * (float)Math.sin(time * 2.2 + i * 1.3);
         submit(matrices, queue, state, model, texture, spread + flow, 1.0F + module.shellSpread() * 0.45F * i, spread - flow,
            module.afterimage() * 0.035F * i, module.shellAlpha() * pulse * fade, module.color(i * 0.05F), 1 + i);
      }
   }

   private static final class_2960 EYES = class_2960.method_60655("nightfall", "textures/ghost/augen.png");

   private static void submit(
      class_4587 matrices, class_11659 queue, class_10055 state, class_591 model, class_2960 texture,
      float scaleX, float scaleY, float scaleZ, float back, float alpha, int rgb, int order
   ) {
      int a = Math.max(0, Math.min(255, Math.round(alpha * 255.0F)));
      if (a < 3) return;
      matrices.method_22903();
      try {
         matrices.method_22904(0.0, 0.75, back);
         matrices.method_22905(scaleX, scaleY, scaleZ);
         matrices.method_22904(0.0, -0.75, 0.0);
         // entityTranslucentEmissive: echte Durchsichtigkeit und volle Helligkeit auch nachts.
         queue.method_73529(order).method_73490(model, state, matrices, class_12249.method_76002(texture),
            class_765.field_32767, class_4608.field_21444, a << 24 | rgb & 0xFFFFFF, null, 0, null);
      } finally {
         matrices.method_22909();
      }
   }
}
