package dev.nightfall.test;

import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;
import java.util.ArrayDeque;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.class_1297;
import net.minecraft.class_2535;
import net.minecraft.class_310;

/** Kleine Helfer fuer die Spieltests. */
final class TestHilfe {
   private TestHilfe() {
   }

   static boolean web(class_1297 entity) {
      return dev.nightfall.modules.DTap.inWeb(entity);
   }

   /** Welcher Teil der Tests laeuft: Auf GitHub laufen mehrere nebeneinander. */
   static boolean teil(String name) {
      return name.equals(System.getProperty("nftest.teil", "alles"));
   }

   private static final class Verzug extends ChannelDuplexHandler {
      private record Brief(int when, Object what, ChannelPromise promise) {
      }

      private final ArrayDeque<Brief> out = new ArrayDeque<>(), in = new ArrayDeque<>();
      private ChannelHandlerContext ctx;
      private volatile int now;
      private volatile int up;
      private volatile int down;

      @Override
      public void handlerAdded(ChannelHandlerContext ctx) {
         this.ctx = ctx;
      }

      @Override
      public void write(ChannelHandlerContext ctx, Object message, ChannelPromise promise) throws Exception {
         if (this.up <= 0 && this.out.isEmpty()) super.write(ctx, message, promise);
         else this.out.add(new Brief(this.now + this.up, message, promise));
      }

      @Override
      public void channelRead(ChannelHandlerContext ctx, Object message) throws Exception {
         if (this.down <= 0 && this.in.isEmpty()) super.channelRead(ctx, message);
         else this.in.add(new Brief(this.now + this.down, message, null));
      }

      private void tick() {
         this.now++;
         if (this.ctx == null) return;
         this.ctx.channel().eventLoop().execute(() -> {
            boolean sent = false;
            while (!this.out.isEmpty() && this.out.peek().when <= this.now) {
               Brief b = this.out.poll();
               this.ctx.write(b.what, b.promise);
               sent = true;
            }
            if (sent) this.ctx.flush();
            while (!this.in.isEmpty() && this.in.peek().when <= this.now) this.ctx.fireChannelRead(this.in.poll().what);
         });
      }
   }

   private static Verzug verzug;

   /** Kuenstlicher Ping fuer mich, in Ticks hin und zurueck. */
   static void ping(class_310 mc, int ticks) {
      try {
         if (verzug == null) {
            verzug = new Verzug();
            var field = class_2535.class.getDeclaredField("field_11651");
            field.setAccessible(true);
            var channel = (io.netty.channel.Channel)field.get(mc.method_1562().method_48296());
            channel.pipeline().addBefore("packet_handler", "verzug", verzug);
            ClientTickEvents.START_CLIENT_TICK.register(client -> verzug.tick());
         }
         verzug.up = ticks / 2;
         verzug.down = ticks - ticks / 2;
      } catch (ReflectiveOperationException error) {
         throw new IllegalStateException(error);
      }
   }

   /** Was in der Spielerliste als Ping steht. */
   static void showPing(class_310 mc, java.util.UUID id, int ticks) {
      try {
         var entry = mc.method_1562().method_2871(id);
         if (entry == null) return;
         var field = net.minecraft.class_640.class.getDeclaredField("field_3739");
         field.setAccessible(true);
         field.setInt(entry, ticks * 50);
      } catch (ReflectiveOperationException error) {
         throw new IllegalStateException(error);
      }
   }
}
