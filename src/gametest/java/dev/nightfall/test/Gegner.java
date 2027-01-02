package dev.nightfall.test;

import com.mojang.authlib.GameProfile;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import net.minecraft.class_1313;
import net.minecraft.class_1799;
import net.minecraft.class_1802;
import net.minecraft.class_1304;
import net.minecraft.class_2535;
import net.minecraft.class_2547;
import net.minecraft.class_2596;
import net.minecraft.class_2598;
import net.minecraft.class_2664;
import net.minecraft.class_2743;
import net.minecraft.class_3218;
import net.minecraft.class_3222;
import net.minecraft.class_243;
import net.minecraft.class_8791;
import net.minecraft.class_8792;
import net.minecraft.class_9127;
import net.minecraft.server.MinecraftServer;

/**
 * Ein echter Spieler auf dem Testserver, nur ohne Mensch davor: Ruestung, Totems, Absorption und Schadenspause rechnet
 * Minecraft selbst. Was sonst das Spiel des Gegners macht, also laufen und fliegen, steht hier, samt seinem Ping.
 */
final class Gegner extends class_3222 {
   private static final class Leitung extends class_2535 {
      Gegner owner;

      Leitung() {
         super(class_2598.field_11941);
         try {
            var field = class_2535.class.getDeclaredField("field_11651");
            field.setAccessible(true);
            field.set(this, new EmbeddedChannel());
         } catch (ReflectiveOperationException error) {
            throw new IllegalStateException(error);
         }
      }

      @Override
      public void method_10743(class_2596<?> packet) {
         this.take(packet);
      }

      @Override
      public void method_10752(class_2596<?> packet, ChannelFutureListener listener) {
         this.take(packet);
      }

      @Override
      public void method_52906(class_2596<?> packet, ChannelFutureListener listener, boolean flush) {
         this.take(packet);
      }

      private void take(class_2596<?> packet) {
         if (this.owner == null) return;
         if (packet instanceof class_2743 v && v.method_11818() == this.owner.method_5628()) this.owner.later(v.method_73085(), true);
         if (packet instanceof class_2664 e && e.comp_2884().isPresent()) this.owner.later(e.comp_2884().get(), false);
      }

      @Override
      public void method_52915() {
      }

      @Override
      public void method_10757() {
      }

      @Override
      public void method_10768() {
      }

      @Override
      public boolean method_10758() {
         return true;
      }

      @Override
      public <T extends class_2547> void method_56330(class_9127<T> state, T listener) {
      }

      @Override
      public void method_56329(class_9127<?> state) {
      }
   }

   private record Stoss(int when, class_243 v, boolean absolute) {
   }

   private final List<Stoss> pushes = new ArrayList<>();
   private final Random random = new Random(7L);
   private double vx;
   private double vy;
   private double vz;
   private boolean ground = true;
   private int age;
   private int wait;
   private double ax;
   private double az;
   private int cooldown;
   private boolean jumps;
   private int empty;
   /** Ping in Ticks, Verhalten und wie schnell er ein neues Totem nimmt. */
   int ping;
   String act = "steht";
   int refill = 2;
   int pops;
   final List<Integer> popTicks = new ArrayList<>();
   int clock;
   class_3222 enemy;
   /** true: reagiert wie ein Mensch, sieht mich etwas verspaetet und trifft nicht immer. false: schlaegt zu wie ein Automat. */
   boolean mensch;
   /** Haelt dauernd den Schild hoch, das Totem ist dann in der anderen Hand. */
   boolean schild;
   int treffer;
   private final java.util.ArrayDeque<class_243> gesehen = new java.util.ArrayDeque<>();

   private Gegner(MinecraftServer server, class_3218 world, GameProfile profile) {
      super(server, world, profile, class_8791.method_53821());
   }

   static Gegner join(MinecraftServer server, class_3218 world, String name) {
      GameProfile profile = new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name);
      Gegner player = new Gegner(server, world, profile);
      Leitung line = new Leitung();
      server.method_3760().method_14570(line, player, class_8792.method_53824(profile, false));
      line.owner = player;
      return player;
   }

   String state() {
      return String.format(java.util.Locale.ROOT, "ER %.2f %.2f %.2f v %.2f %.2f %.2f%s Leben %.1f+%.1f", this.method_23317(), this.method_23318(), this.method_23321(), this.vx, this.vy, this.vz, this.ground ? "" : " luft",
         this.method_6032(), this.method_6067());
   }

   private void later(class_243 v, boolean absolute) {
      this.pushes.add(new Stoss(this.age + this.ping, v, absolute));
   }

   void place(double x, double y, double z) {
      this.method_5808(x, y, z, 180.0F, 0.0F);
      this.field_13987.method_14372();
      this.vx = this.vy = this.vz = 0.0;
      this.ground = true;
      this.pushes.clear();
      this.pops = 0;
      this.popTicks.clear();
      this.clock = 0;
      this.method_18799(class_243.field_1353);
   }

   @Override
   public void method_5773() {
      this.age++;
      this.clock++;
      if (this.age % 10 == 0) {
         this.field_13987.method_14372();
         ((class_3218)this.method_73183()).method_14178().method_14096(this);
      }
      class_1799 before = this.method_6079();
      super.method_5773();
      // Wie bei jedem echten Spieler: Der Server rechnet selbst mit und stellt ihn danach wieder dorthin, wo sein Spiel ihn sieht.
      double sx = this.method_23317(), sy = this.method_23318(), sz = this.method_23321();
      this.method_24830(this.ground);
      this.method_14226();
      this.method_5814(sx, sy, sz);
      this.fly();
      // Neues Totem, so schnell wie mit AutoTotem.
      // Nach einem Schlag mit der Axt geht der Schild fuenf Sekunden lang nicht, wie bei jedem echten Spieler.
      if (this.schild && !this.method_6115() && !this.method_7357().method_7904(this.method_6079())) this.method_6019(net.minecraft.class_1268.field_5810);
      if ((this.schild ? this.method_6047() : this.method_6079()).method_7960()) {
         if (++this.empty >= this.refill) {
            this.method_5673(this.schild ? class_1304.field_6173 : class_1304.field_6171, new class_1799(class_1802.field_8288));
            this.empty = 0;
         }
      } else {
         this.empty = 0;
      }
   }

   /** Der Server hat ein Totem verbraucht. */
   @Override
   public void method_6033(float health) {
      boolean pop = health == 1.0F && this.method_6032() <= 0.0F && this.clock > 1;
      super.method_6033(health);
      if (pop) {
         this.pops++;
         this.popTicks.add(this.clock);
      }
   }

   private void fly() {
      for (Iterator<Stoss> i = this.pushes.iterator(); i.hasNext();) {
         Stoss s = i.next();
         if (s.when > this.age) continue;
         i.remove();
         this.vx = s.absolute ? s.v.field_1352 : this.vx + s.v.field_1352;
         this.vy = s.absolute ? s.v.field_1351 : this.vy + s.v.field_1351;
         this.vz = s.absolute ? s.v.field_1350 : this.vz + s.v.field_1350;
         if (this.vy > 0.0) this.ground = false;
      }
      double px = 0.0, pz = 0.0;
      if (this.enemy != null) {
         this.gesehen.addLast(new class_243(this.enemy.method_23317(), this.enemy.method_23318(), this.enemy.method_23321()));
         while (this.gesehen.size() > (this.mensch ? this.ping / 2 + 3 : 1)) this.gesehen.removeFirst();
         class_243 ich = this.gesehen.peekFirst();
         double dx = ich.field_1352 - this.method_23317(), dz = ich.field_1350 - this.method_23321(), far = Math.max(0.01, Math.hypot(dx, dz));
         float yaw = (float)Math.toDegrees(Math.atan2(-dx, dz));
         this.method_36456(yaw);
         this.method_5847(yaw);
         if (--this.wait <= 0) {
            this.wait = 8 + this.random.nextInt(18);
            double a = this.random.nextDouble() * 6.283;
            this.ax = Math.cos(a);
            this.az = Math.sin(a);
            this.jumps = this.act.equals("springt") || this.act.equals("gemischt") && this.random.nextInt(3) == 0;
         }
         switch (this.act) {
            case "seitlich" -> {
               double s = Math.signum(this.ax);
               px = -dz / far * s;
               pz = dx / far * s;
            }
            case "greift an", "gemischt", "springt" -> {
               double in = far > 2.6 ? 1.0 : -0.3;
               px = dx / far * in + this.ax * 0.7;
               pz = dz / far * in + this.az * 0.7;
            }
            default -> {
            }
         }
         double length = Math.hypot(px, pz);
         if (length > 1.0) {
            px /= length;
            pz /= length;
         }
         if ((this.act.equals("greift an") || this.act.equals("gemischt")) && --this.cooldown <= 0 && far < 3.3 && Math.abs(ich.field_1351 - this.method_23318()) < 2.0
            && (!this.mensch || this.random.nextInt(2) == 0)) {
            this.cooldown = 12 + this.random.nextInt(6);
            double echt = Math.hypot(this.enemy.method_23317() - this.method_23317(), this.enemy.method_23321() - this.method_23321());
            if (!this.mensch || this.random.nextInt(100) >= 15 && echt < 4.2) {
               this.treffer++;
               this.method_5728(true);
               this.method_7324(this.enemy);
            }
         }
         if (this.jumps && this.ground) this.vy = 0.42;
      }
      boolean stood = this.method_24828();
      double from = this.method_23318(), speed = this.ground ? 0.127 : 0.026, drag = this.ground ? 0.546 : 0.91;
      this.vx += px * speed;
      this.vz += pz * speed;
      boolean web = TestHilfe.web(this);
      double f = web ? 0.25 : 1.0;
      this.method_5784(class_1313.field_6308, new class_243(this.vx * f, this.vy * (web ? 0.05 : 1.0), this.vz * f));
      if (this.field_5992) {
         this.ground = this.vy < 0.0;
         this.vy = 0.0;
      } else {
         this.ground = false;
      }
      if (this.field_5976) this.vx = this.vz = 0.0;
      if (web) this.vx = this.vy = this.vz = 0.0;
      // Hebt er ab, haelt der Server das bei jedem Spieler fuer einen Sprung und merkt sich dessen Tempo.
      if (stood && !this.ground && this.method_23318() > from + 1.0E-6) this.method_6043();
      this.method_24830(this.ground);
      this.vy = (this.vy - 0.08) * 0.98;
      this.vx *= drag;
      this.vz *= drag;
   }
}
