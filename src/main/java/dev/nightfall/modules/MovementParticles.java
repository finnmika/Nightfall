package dev.nightfall.modules;

import dev.nightfall.module.Category;
import dev.nightfall.module.FxSettings;
import dev.nightfall.module.Module;
import dev.nightfall.module.setting.BoolSetting;
import dev.nightfall.module.setting.NumberSetting;
import net.minecraft.class_243;

/** Eigene Partikel beim Laufen, Sprinten, Springen und Landen. */
public final class MovementParticles extends Module {
   private final NumberSetting amount = this.add(new NumberSetting("Menge", 4.0, 1.0, 80.0, 1.0));
   private final NumberSetting burstAmount = this.add(new NumberSetting("Menge beim Landen", 36.0, 0.0, 400.0, 1.0));
   private final NumberSetting burstPower = this.add(new NumberSetting("Wucht beim Landen", 1.0, 0.1, 8.0, 0.1));
   private final BoolSetting running = this.add(new BoolSetting("Beim Laufen", true));
   private final BoolSetting jumping = this.add(new BoolSetting("Beim Springen", true));
   private final BoolSetting landing = this.add(new BoolSetting("Beim Landen", true));
   private final BoolSetting sprintRing = this.add(new BoolSetting("Ring beim Lossprinten", true));
   private final FxSettings fx = new FxSettings(this, "Funke", 0x9B4DFF, 0x39D9FF, 0.08, 0.9, 1.2);
   private boolean wasGrounded = true;
   private boolean wasSprinting;
   private double fastestFall;

   public MovementParticles() {
      super("Movement Particles", "Eigene leuchtende Partikel beim Laufen, Lossprinten, Springen und Landen.", Category.VISUALS);
   }

   @Override
   public void onWorldLeave() {
      this.wasGrounded = true;
      this.wasSprinting = false;
      this.fastestFall = 0.0;
   }

   @Override
   public void onTick() {
      if (mc.field_1724 == null || mc.field_1687 == null) return;
      class_243 velocity = mc.field_1724.method_18798();
      double x = mc.field_1724.method_23317(), y = mc.field_1724.method_23318(), z = mc.field_1724.method_23321();
      boolean grounded = mc.field_1724.method_24828();
      boolean moving = velocity.method_37268() > 0.003;
      boolean sprinting = mc.field_1724.method_5624();
      if (!grounded) this.fastestFall = Math.max(this.fastestFall, -velocity.field_1351);

      if (this.running.get() && moving && grounded) {
         for (int i = 0; i < this.amount.getInt(); i++) {
            this.fx.spawn(x + (Math.random() - 0.5) * 0.5, y + 0.06, z + (Math.random() - 0.5) * 0.5,
               -velocity.field_1352 * 7.0 + (Math.random() - 0.5) * 0.9, 0.6 + Math.random() * 1.1, -velocity.field_1350 * 7.0 + (Math.random() - 0.5) * 0.9,
               Math.random(), 0.9);
         }
      }
      if (this.jumping.get() && this.wasGrounded && !grounded && velocity.field_1351 > 0.05) this.ring(x, y + 0.05, z, this.amount.getInt() * 4, 1.6, 0.5, 1.0);
      if (this.landing.get() && grounded && !this.wasGrounded) {
         double power = this.burstPower.get() * (0.7 + Math.min(2.5, this.fastestFall * 1.4));
         this.ring(x, y + 0.08, z, this.burstAmount.getInt(), 2.6 * power, 1.7 * power, 1.1);
      }
      if (this.sprintRing.get() && sprinting && !this.wasSprinting) {
         double yaw = Math.toRadians(mc.field_1724.method_36454());
         int n = Math.max(12, this.amount.getInt() * 6);
         for (int i = 0; i < n; i++) {
            double a = Math.PI * 2.0 * i / n, u = Math.cos(a), v = Math.sin(a);
            this.fx.spawn(x + Math.cos(yaw) * u * 0.4, y + 0.95 + v * 0.7, z + Math.sin(yaw) * u * 0.4,
               Math.cos(yaw) * u * 1.8, v * 1.8, Math.sin(yaw) * u * 1.8, i / (double)n, 1.0);
         }
      }
      if (grounded) this.fastestFall = 0.0;
      this.wasGrounded = grounded;
      this.wasSprinting = sprinting;
   }

   private void ring(double x, double y, double z, int count, double out, double up, double scale) {
      for (int i = 0; i < count; i++) {
         double a = Math.PI * 2.0 * i / Math.max(1, count), force = 0.7 + Math.random() * 0.5;
         this.fx.spawn(x + Math.cos(a) * 0.3, y, z + Math.sin(a) * 0.3, Math.cos(a) * out * force, up * Math.random(), Math.sin(a) * out * force,
            i / (double)Math.max(1, count), scale);
      }
   }
}
