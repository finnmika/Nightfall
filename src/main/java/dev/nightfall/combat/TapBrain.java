package dev.nightfall.combat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Denkt fuer D-Tap und Triple-Tap voraus. Die Reihenfolge steht fest: Bei Triple-Tap ein Kristall, dann ein Schlag, dann
 * zwei Kristalle direkt hintereinander; bei D-Tap zwei Kristalle auf demselben Obsidian. Wann und wo das passiert, wird
 * jeden Tick neu durchgespielt. Gemacht wird der erste Schritt des besten Ablaufs. Schaden an mir selbst haelt die Kombi
 * nie auf; bei gleich guten Plaetzen nimmt sie nur den, der mich weniger kostet.
 */
public final class TapBrain {
   public enum Item { WEAPON, AXE, OBSIDIAN, CRYSTAL }

   public record Crystal(int id, double x, double y, double z) {
   }

   /** Hitbox von jemandem oder etwas. loose: Items und Aehnliches, die nur Kristalle blockieren. id 0: nicht merken. */
   public record Box(int id, double x1, double y1, double z1, double x2, double y2, double z2, boolean loose) {
      boolean touches(double ax, double ay, double az, double bx, double by, double bz) {
         return this.x2 > ax && this.x1 < bx && this.y2 > ay && this.y1 < by && this.z2 > az && this.z1 < bz;
      }
   }

   public record Cell(int x, int y, int z) {
      public double cx() {
         return this.x + 0.5;
      }

      public double cy() {
         return this.y + 1.0;
      }

      public double cz() {
         return this.z + 0.5;
      }
   }

   /** Was die Kombi darf. */
   public static final class Rules {
      public int pops = 3;
      public double hitReach = 3.0;
      public double buildReach = 4.5;
      public double igniteReach = 3.0;
      /** So lange schaue ich auf den Platz, bevor dort Obsidian steht. Wird es hektisch, reicht ein Tick. */
      public int lookTicks = 3;
      public boolean lift = true;
      public boolean airHit = true;
      /** 0 beste Stelle, 1 rechts, 2 links, 3 hinter dem Gegner. */
      public int side;
      /** Nach dem Schlag geht es auf einem zweiten Block weiter. false: Ein Obsidian reicht fuer alles. */
      public boolean secondBase = true;
      /** So viele Kristalle kommen, bevor der Gegner wieder geschlagen wird. Triple-Tap: erst einer. */
      public int opening = 1;
      /** Und so viele direkt hintereinander nach jedem weiteren Schlag. */
      public int pair = 2;
      public int longest = 200;
      /** false: Ich laufe selbst, die Kombi rechnet nicht damit, dass ich naeher komme. */
      public boolean walks = true;
   }

   /** Was die Kombi gerade sieht. */
   public static final class View {
      public Field field;
      public Body me;
      public Armor myArmor;
      public double myHealth;
      public Armor enemyArmor;
      /** Leben mit Absorption. 0, wenn der Server es nicht verraet. */
      public double enemyHealth;
      /** Rest der Schadenspause, so wie das Spiel sie anzeigt: zaehlt von 20 runter, ab 10 zaehlt Schaden wieder voll. */
      public int immune;
      /** Ping in Ticks. */
      public int ping;
      public int enemyPing;
      public final List<Crystal> crystals = new ArrayList<>();
      /** Alles, was beim Setzen im Weg stehen kann, auch der Gegner und die Kristalle. */
      public final List<Box> boxes = new ArrayList<>();
      public int obsidian;
      public int crystalCount;
      /** Was ich in der Hand habe, null bei etwas anderem. */
      public Item held;
      /** So viele Ticks laedt der Schlag auf dem Server schon auf. Jeder Wechsel und jeder Schlag, auch auf einen Kristall, faengt von vorn an. */
      public int rested = 99;
      /** So viele Ticks dauert es, bis der Schlag voll ist: Schwert 12,5, Netherit-Axt 20. */
      public double weaponPeriod = 12.5;
      public double axePeriod = 20.0;
      /** Ich habe gar kein Schwert, die Waffe ist schon die Axt. */
      public boolean onlyAxe;
      /** Er blockt mit dem Schild in meine Richtung. */
      public boolean shield;
      public boolean hasAxe;
      /** In wie vielen Ticks ich mit Sprint zuschlagen kann. Nur dann fliegt jemand in Netherit hoch genug. */
      public int sprintIn;
      /** Stufe des Rueckstoss-Zaubers auf meiner Waffe. */
      public int weaponPush;
      /** Ich wurde gerade getroffen, oder er bewegt sich schnell: dann zaehlt jeder Tick. */
      public boolean hectic;
      /** Er laeuft herum: Wo er in zehn Ticks steht, weiss niemand. */
      public boolean moving;
      /** So viele Ticks ist sein letzter Treffer an mir her. Vorher kann er selbst nicht wieder voll zuschlagen. */
      public int sinceHurt = 999;
      public double weaponDamage = 11.0;
      public double axeDamage = 13.0;
   }

   /** Was die Kombi tun kann. Alles, was true liefert, hat wirklich stattgefunden. */
   public interface Hands {
      boolean hold(Item item);

      void lookEnemy();

      void lookCrystal(Crystal crystal);

      /** Blickpunkt auf einen Block, der gleich gesetzt oder bebaut wird. ticks: so lange dauert es noch. */
      boolean lookBlock(Cell cell, boolean crystal, int ticks);

      void lookSpawn(Cell cell);

      boolean strike(boolean sprint);

      boolean ignite(Crystal crystal);

      boolean build(Cell cell);

      boolean put(Cell cell);

      /** Mein Schaden, ganz genau gerechnet. */
      double selfDamage(double x, double y, double z);

      /** Dieses Cobweb wegschlagen, jeden Tick aufs Neue. */
      void dig(Cell cell);

      void walk(double x, double z, boolean sprint);

      /** Beim Hinlaufen springen, das ist schneller. */
      void hop();

      void stay();
   }

   private enum Act { HIT, BUILD, PUT, WAIT, IGNITE, DIG }

   /** Ein durchgespielter Ablauf. first ist sein naechster Schritt. */
   private static final class Option {
      String name;
      Act first;
      Cell cell;
      Crystal crystal;
      boolean isNew;
      boolean axe;
      boolean sprint;
      int hit = -1;
      int ignite;
      double damage;
      double self;
      double score;
      /** Was dieser eine Kristall wert ist, ohne das, was danach noch kommt. */
      double worth;
      /** Abzug, weil der Ablauf nur ganz knapp aufgeht. */
      double risk;
      /** Weicht von der festen Reihenfolge ab. Das gibt es nur, wenn es anders nicht weitergeht. */
      boolean odd;
      /** Erst kommt noch der Kristall auf den Block, dann der Schlag. */
      boolean putFirst;
      boolean pop;
      /** Von hier aus zuenden, weil mich die Explosion sonst zu hart trifft. */
      Spot stand;

      Option(String name, Act first, Cell cell, Crystal crystal, boolean isNew) {
         this.name = name;
         this.first = first;
         this.cell = cell;
         this.crystal = crystal;
         this.isNew = isNew;
      }
   }

   /** Platz zum Stehen, y: Hoehe der Fuesse, way: so weit ist es bis dorthin. */
   private record Spot(double x, double y, double z, double way) {
   }

   private static final int FAR = 32;
   /** Spaeter geplante Schlaege sind nur geraten. */
   private static final int LATE = 24;
   /** So weit komme ich pro Tick. */
   private static final double PACE = 0.22;
   /** Abstand zum Kristall beim Zuenden: gerade noch in Reichweite. */
   private static final double STAND = 3.3;
   /** Abstand zum Gegner beim Schlagen: so nah, dass auch der Platz hinter ihm noch in Reichweite ist. */
   private static final double CLOSE = 1.9;
   private static final double NEARLY = 0.25;
   /** Was ein Tick Warten kostet. Ein Pop ist 10 wert. */
   private static final double TICK = 0.28;
   public static double RESTLESS = 0.8;
   /** Fuer einen Plan, der weniger wert ist, kommt das aufgeladene Schwert nicht aus der Hand. */
   public static double LEAST = 0.0;
   /** Im Nahkampf zaehlt jeder Tick vor dem Schlag: Wer wartet, wird selbst getroffen. */
   public static double LITTLE = 6.0;
   public static double PAIN = 30.0;
   public static double HURRY = 1.0;
   public static boolean FIRST = true;
   /** Steht der Platz noch ausser Reichweite, kommt im Nahkampf oft ein Schlag dazwischen. */
   public static double REACHING = 0.0;
   public static double STICKY = 2.5;
   /** Um so viel muss ein Ablauf besser sein, der aus der Reihenfolge faellt. */
   public static double ODD = 6.0;
   /** Ein Kristall ohne Totem kostet einen ganzen Durchgang. */
   public static double WASTE = 5.0;
   /** Die zwei letzten Kristalle sollen schnell hintereinander kommen. So viel kostet jeder Tick dazwischen. */
   public static double QUICK = 0.12;
   /** Beim zweiten Kristall ist noch nicht ganz sicher, wo er dann fliegt. Etwas Luft muss sein. */
   public static double SURE = 1.03;
   /** So viele Ticks Wartezeit ist es wert, wenn der zweite Kristall nicht nur in genau einem Tick passt. */
   public static double THIN = 6.0;
   /** So viele Ticks dauert ein neuer Durchgang, wenn der zweite Kristall nicht mehr geht. */
   public static double ROUND = 40.0;
   /** Mehr Schaden als noetig macht ein Totem nur sicherer. */
   public static double EXTRA = 0.6;
   /** So oft kommt etwas im Internet einen Tick spaeter an. Ein Kristall, der nur in genau einem Tick passt, ist weniger wert. */
   public static double SHAKE = 0.3;
   /** Laeuft er herum und ist bis zum Schlag laenger als so viele Ticks am Boden, wird vorher nichts hingestellt. */
   public static int CALM = 2;
   /** So viele Ticks vor dem Schlag steht das Obsidian hoechstens schon. Frueher weiss man nicht genau, wo er herunterkommt. */
   public static int EARLY = 7;
   private final Rules rules;
   private final Tracker tracker = new Tracker();
   private int time;
   private int pops;
   private int idle;
   /** Worauf ich gerade schaue und seit wie vielen Ticks. */
   private Object aim;
   private int aimTicks;
   private Option current;
   private final Set<Cell> used = new HashSet<>();
   /** So viele Kristalle sind noch dran, bevor wieder ein Schlag kommt. */
   private int left;
   /** Hier ist gerade der erste von zwei Kristallen hochgegangen, gleich kommt auf demselben Block der zweite. */
   private Cell twin;
   /** Mein Obsidian, auf dem noch nichts gezuendet wurde. */
   private Cell ready;
   private int readySince;
   private int placed;
   /** So lange geht in der festen Reihenfolge schon nichts. */
   private int stuck;
   /** So lange waere ein Schlag schon dran, aber er ist nicht zu erreichen. */
   private int missed;
   /** So lange ist es schon jeden Tick erst im naechsten Tick so weit. */
   private int holding;
   private int held = Integer.MIN_VALUE;
   private final Map<Cell, Integer> bad = new HashMap<>();
   private final Set<Integer> gone = new HashSet<>();
   /** Kristall ist unterwegs: hier erscheint er gleich. */
   private Cell awaited;
   private int awaitedTicks;
   private double counted;
   private int sinceDamage = 100;
   private int sinceShield = 100;
   private int hits;
   private int ignitions;
   private int airHits;
   /** Obsidian seit dem letzten Kristall. */
   private int wasted;
   private String note = "";
   private final StringBuilder log = new StringBuilder();

   public TapBrain(Rules rules) {
      this.rules = rules;
      this.left = rules.opening;
   }

   /** Jetzt ist erst wieder ein Schlag dran. */
   private boolean must() {
      return this.left <= 0;
   }

   /** So viele Kristalle sind nach einem Schlag erlaubt. */
   private int refill() {
      return this.ignitions == 0 ? this.rules.opening : this.rules.pair;
   }

   /** Ein Schlag ist raus: Die naechsten Kristalle duerfen kommen. */
   private void struckNow() {
      this.left = this.refill();
      this.twin = null;
      this.missed = 0;
      // Liegt mein Obsidian jetzt zu weit weg, darf es in der neuen Runde ein anderes sein.
      if (this.ready != null && this.free != null && Math.hypot(this.free[0].x - this.ready.cx(), this.free[0].z - this.ready.cz()) > FARTHER) this.ready = null;
   }

   public static double FARTHER = 3.0;
   public static int ALONE = 30;

   /** Double-Tap kommt pro Schlag mit einem Obsidian aus. Ein weiteres gibt es erst, wenn damit lange nichts geht. */
   private boolean alone() {
      return !this.rules.secondBase && (this.twin != null || this.ready != null) && this.stuck < ALONE;
   }

   /** Weicht dieser Schritt von der festen Reihenfolge ab? */
   private boolean odd(Cell cell, boolean isNew, int hit) {
      // Der zweite Kristall kommt sofort und auf denselben Block.
      if (this.twin != null) return hit >= 0 || !cell.equals(this.twin);
      // Nicht mehr Obsidian als noetig.
      if (isNew) return this.ready != null || this.placed >= (this.rules.secondBase ? 2 : 1);
      // Nach dem Schlag geht es auf dem zweiten Block weiter.
      return this.rules.secondBase && this.used.size() == 1 && this.used.contains(cell);
   }

   public Tracker tracker() {
      return this.tracker;
   }

   public int pops() {
      return this.pops;
   }

   public int hits() {
      return this.hits;
   }

   public int airHits() {
      return this.airHits;
   }

   public int ignitions() {
      return this.ignitions;
   }

   public int time() {
      return this.time;
   }

   public int idle() {
      return this.idle;
   }

   public String note() {
      return this.note;
   }

   public String log() {
      return this.log.toString();
   }

   /** Der Gegner hat ein Totem verbraucht. */
   public void popped() {
      this.pops++;
      this.write("POP " + this.pops);
   }

   /** Nur fuer den Spieltest: bekommt jeden Tick eine Zeile. */
   public static java.util.function.Consumer<String> trace;
   private String done = "";

   private void write(String what) {
      this.done += what + " ";
      if (this.log.length() < 6000) this.log.append(this.time).append(' ').append(what).append("; ");
   }

   /** Was gerade geplant ist, fuer Anzeige und Test. */
   public String current() {
      Option o = this.current;
      return o == null ? "-" : String.format(Locale.ROOT, "%s @%d,%d,%d in %d, Schaden %.1f, ich %.1f, Wert %.1f", o.name, o.cell.x, o.cell.y, o.cell.z, o.ignite, o.damage, o.self, o.score);
   }

   public Body shape() {
      return this.shape;
   }

   // ------------------------------------------------------------------ Vorausrechnen

   private View v;
   private Hands h;
   private final Body shape = new Body();
   private Body[] free;
   /** Ich selbst, wenn ich nichts druecke: wichtig ist die Hoehe, denn im Sprung trifft mich die Explosion voll. */
   private Body[] mine;
   private final Map<Integer, Body[]> lifted = new HashMap<>();
   private final List<Option> options = new ArrayList<>();
   private double bestSoFar;
   private Cell probe;
   private int lookTicks;

   /** Strecke, die ich bis Tick k in diese Richtung schaffe, mit Anlauf. In der Luft lenke ich kaum. */
   private double walked(int k, double ux, double uz) {
      if (!this.rules.walks) return 0.0;
      double speed = this.v.me.vx * ux + this.v.me.vz * uz, way = 0.0;
      for (int i = 0; i < k; i++) {
         boolean ground = this.mine[Math.min(FAR - 1, i)].ground;
         speed += ground ? 0.12 : 0.024;
         way += speed;
         speed *= ground ? 0.546 : 0.91;
      }
      return way;
   }

   private interface Reach {
      double from(Body me);
   }

   /** In wie vielen Ticks etwas bei x, z in Reichweite ist. */
   private int until(double x, double z, double allowed, Reach reach) {
      for (int k = 0; k < 16; k++) if (reach.from(this.closer(k, x, z, 1.3)) <= allowed) return k;
      return 99;
   }

   /** Wie lange ich nach einem Schlag in Tick hit brauche, bis etwas bei x, z in Reichweite ist. Der Sprint-Schlag bremst mich. */
   private int after(int hit, double x, double z, double allowed, Reach reach) {
      Body b = this.closer(hit, this.free[hit].x, this.free[hit].z, CLOSE);
      double dx = x - b.x, dz = z - b.z, far = Math.max(0.01, Math.hypot(dx, dz)), speed = 0.05;
      for (int k = 0; k < 14; k++) {
         if (reach.from(b) <= allowed) return k;
         speed += 0.12;
         double step = Math.min(speed, Math.max(0.0, Math.hypot(x - b.x, z - b.z) - 1.3));
         b.x += dx / far * step;
         b.z += dz / far * step;
         speed *= 0.546;
      }
      return 99;
   }

   /** Ich in k Ticks, wenn ich auf diesen Abstand zu x, z gehe. */
   private Body closer(int k, double x, double z, double keep) {
      Body b = this.v.me.copy();
      double dx = x - b.x, dz = z - b.z, far = Math.max(0.01, Math.hypot(dx, dz)), wanted = far - keep;
      // So genau laeuft niemand: Was fast passt, bleibt so.
      double step = Math.abs(wanted) < NEARLY ? 0.0 : wanted > 0.0 ? Math.min(wanted, this.walked(k, dx / far, dz / far)) : Math.max(wanted, -this.walked(k, -dx / far, -dz / far));
      b.x += dx / far * step;
      b.z += dz / far * step;
      Body self = this.mine[Math.min(FAR - 1, k)];
      b.y = self.y;
      if (self.ground && Math.abs(step) > 0.05) {
         // Eine Stufe hoch stehe ich frei in der Explosion, eine runter bin ich geschuetzt.
         double floor = this.floorAt(b.x, b.z, self.y);
         if (floor > self.y || k >= 5) b.y = floor;
      }
      return b;
   }

   private final Map<Long, Double> floors = new HashMap<>();

   /** Hoehe des Bodens, auf dem ich dort stehe, wenn ich von y komme: hoechstens eine Stufe hoch und drei runter. */
   private double floorAt(double x, double z, double y) {
      int from = Field.floor(y + 0.01), x1 = Field.floor(x - 0.29), x2 = Field.floor(x + 0.29), z1 = Field.floor(z - 0.29), z2 = Field.floor(z + 0.29);
      long key = ((long)(x1 & 0xFFFF) << 32 | (long)(z1 & 0xFFFF) << 16 | from & 0xFFFF) * 4 + (x2 - x1) * 2 + (z2 - z1);
      return this.floors.computeIfAbsent(key, k -> {
         for (int top = from + 1; top > from - 4; top--)
            for (int cx = x1; cx <= x2; cx++) for (int cz = z1; cz <= z2; cz++) if (this.v.field.solid(cx, top - 1, cz)) return top > from || top < from ? (double)top : y;
         return from - 3.0;
      });
   }

   /** Dieses Obsidian steht gerade nur probeweise, davor war hier bare. */
   private Cell laid;
   private byte bare;
   private final Map<Landing, Body[]> landings = new HashMap<>();

   private record Landing(Cell cell, int hit, boolean sprint) {
   }

   private Body[] flight(int hit, boolean sprint) {
      return this.tracker.track(this.v.field, this.time, FAR, hit < 0 ? null
         : new Tracker.Push(this.time + hit, true, this.v.weaponPush + (sprint ? 1 : 0), true, this.v.me.x, 0.0, this.v.me.z));
   }

   /** Der Gegner, wenn ich ihn in hit Ticks schlage. */
   private Body[] lifted(int hit, boolean sprint) {
      Body[] plain = this.lifted.get(hit * 2 + (sprint ? 1 : 0));
      if (plain == null) {
         if (this.laid != null) this.v.field.set(this.laid.x, this.laid.y, this.laid.z, this.bare);
         plain = this.flight(hit, sprint);
         if (this.laid != null) this.v.field.set(this.laid.x, this.laid.y, this.laid.z, Field.BASE);
         this.lifted.put(hit * 2 + (sprint ? 1 : 0), plain);
      }
      return this.onto(plain, hit, sprint);
   }

   /** Kommt er dort auf, wo das neue Obsidian liegen soll, steht er danach einen Block hoeher und die Explosion trifft ihn voll. */
   private Body[] onto(Body[] plain, int hit, boolean sprint) {
      Cell c = this.laid;
      if (c == null) return plain;
      boolean meets = false;
      for (int k = Math.max(1, hit + 1); k < FAR && !meets; k++) meets = plain[k].touches(c.x, c.y, c.z, c.x + 1.0, c.y + 1.0, c.z + 1.0);
      return meets ? this.landings.computeIfAbsent(new Landing(c, hit, sprint), key -> this.flight(hit, sprint)) : plain;
   }

   private boolean aimedAt(Object what) {
      return what.equals(this.aim);
   }

   /** In so vielen Ticks geht dieser Schritt fruehestens: erst hinschauen, dabei das Item nehmen. */
   private int soon(Act act, Object what) {
      int need = act == Act.BUILD ? this.lookTicks : 1, look = this.aimedAt(what) ? Math.max(0, need - this.aimTicks) : need;
      Item item = act == Act.BUILD ? Item.OBSIDIAN : act == Act.PUT ? Item.CRYSTAL : null;
      return item == null || this.v.held == item ? look : Math.max(1, look);
   }

   /** Nach einem Wechsel zaehlt der Server erst zwei Ticks nach meinem Bild los. */
   private static final int SWAP = 2;

   private Item weapon(Item item) {
      return item == Item.AXE && (!this.v.hasAxe || this.v.onlyAxe) ? Item.WEAPON : item;
   }

   private double period(Item item) {
      return item == Item.AXE ? this.v.axePeriod : this.v.weaponPeriod;
   }

   /** So weit ist mein Schlag in k Ticks aufgeladen, wenn ich in Tick from nach der Waffe greife. */
   private double charge(Item item, int k, int from) {
      item = this.weapon(item);
      int rested = from <= 0 && this.v.held == item ? this.v.rested + k : k - from - 1 - SWAP;
      return Math.max(0.0, Math.min(1.0, (rested + 0.5) / this.period(item)));
   }

   /** Was ein Schlag mit dieser Aufladung macht, vor der Ruestung. */
   private static double blow(double full, double charge) {
      return full * (0.2 + charge * charge * 0.8);
   }

   private final int[] sprints = new int[FAR];

   /** Erster Tick, in dem ein voller Sprint-Schlag vom Boden aus geht, wenn ich in Tick from nach der Waffe greife. -1: gar nicht. */
   private int sprintHit(int from) {
      if (from >= FAR) return -1;
      if (this.sprints[from] != -2) return this.sprints[from];
      int found = -1;
      for (int k = Math.max(this.v.sprintIn, Math.max(from + (from > 0 ? 1 : 0), this.pause())); k < LATE && found < 0; k++) {
         if (this.charge(Item.WEAPON, k, from) > 0.9 && this.canLift(this.free[k]) && reachTo(this.closer(k, this.free[k].x, this.free[k].z, 1.2), this.free[k]) <= this.rules.hitReach - 0.1) found = k;
      }
      return this.sprints[from] = found;
   }

   /**
    * So lange zaehlt neuer Schaden noch nicht voll. Meine eigenen Treffer kenne ich auf den Tick genau, das Bild zeigt sie
    * spaeter. Es zaehlt nur, wenn ihn inzwischen jemand anderes getroffen hat.
    */
   private int pause() {
      int mine = 10 - this.sinceDamage, seen = this.v.immune - this.v.ping - 10;
      return Math.max(0, this.sinceDamage < 24 && seen <= mine + 3 ? mine : Math.max(seen, mine));
   }

   private double need() {
      if (this.v.enemyHealth > 0.0) return Math.max(2.0, this.v.enemyHealth);
      return this.pops > 0 ? 10.0 : 20.0;
   }

   private static double reachTo(Body me, double x1, double y1, double z1, double x2, double y2, double z2) {
      double ey = me.y + me.eye;
      double dx = Math.max(0.0, Math.max(x1 - me.x, me.x - x2)), dy = Math.max(0.0, Math.max(y1 - ey, ey - y2)), dz = Math.max(0.0, Math.max(z1 - me.z, me.z - z2));
      return Math.sqrt(dx * dx + dy * dy + dz * dz);
   }

   private static double reachTo(Body me, Body b) {
      double r = b.width / 2.0;
      return reachTo(me, b.x - r, b.y, b.z - r, b.x + r, b.y + b.tall, b.z + r);
   }

   private static double reachCrystal(Body me, double cx, double cy, double cz) {
      return reachTo(me, cx - 1.0, cy, cz - 1.0, cx + 1.0, cy + 2.0, cz + 1.0);
   }

   private static double value(double damage, double need, int k) {
      double part = damage / need;
      return (part >= 1.03 ? 10.0 + Math.min(EXTRA, (part - 1.03) * 3.0) : 7.0 * part) - TICK * k;
   }

   private static double roughExposure(double above) {
      return above >= 1.0 ? 1.0 : above >= 0.66 ? 0.8 : above >= 0.25 ? 0.6 : 0.4;
   }

   private double floorBelow(Body b) {
      int x = Field.floor(b.x), z = Field.floor(b.z), y = Field.floor(b.y + 0.01);
      for (int i = 0; i < 12; i++) if (this.v.field.solid(x, y - 1 - i, z)) return y - i;
      return y - 12;
   }

   /** Nach so vielen Ticks sitzt auf demselben Block schon der zweite Kristall richtig. wait: bis Schaden wieder voll zaehlt. -1: gar nicht. */
   private double second(Body b, Cell cell, int wait, double rest, double cx, double cy, double cz) {
      int see = this.v.ping + 2, put = -1, good = -1;
      double enough = rest * SURE;
      for (int i = 1; i <= 18; i++) {
         b.step(this.v.field);
         // Steht er auf dem Block, geht dort noch kein neuer Kristall hin.
         if (put < 0 && !b.touches(cell.x, cell.y + 1.0, cell.z, cell.x + 1.0, cell.y + 3.0, cell.z + 1.0)) put = i;
         if (put < 0 || i < put + see || i < wait) continue;
         double far = Math.sqrt((b.x - cx) * (b.x - cx) + (b.y - cy) * (b.y - cy) + (b.z - cz) * (b.z - cz));
         boolean pops = this.v.enemyArmor.left(Armor.raw(far, Field.ceiling(b.y, b.tall, cy)), 0.0) >= enough && this.v.enemyArmor.damage(this.v.field, b, cx, cy, cz, 0.0) >= enough;
         if (good < 0) {
            if (pops) good = i;
         } else {
            // Ein Tick spaeter sitzt er auch noch: sicher. Sonst ist es knapp.
            return pops ? good : good + THIN;
         }
      }
      return good < 0 ? -1 : good + THIN;
   }

   /** Nach diesem Knall ist erst wieder ein Schlag dran. So lange dauert es, bis danach der naechste Kristall sitzen kann. */
   private int again(Body b, int wait) {
      Armor armor = this.v.enemyArmor;
      double ground = this.floorBelow(b), eye = this.v.me.y + this.v.me.eye;
      int lift = (int)Math.ceil(this.v.weaponPeriod * 0.9) + 6, hit = -1, landed = -1;
      for (int i = 1; i <= 40; i++) {
         b.step(this.v.field);
         if (b.ground && landed < 0) landed = i;
         if (hit < 0) {
            if (i < wait) continue;
            double flat = Math.max(0.0, Math.hypot(b.x - this.v.me.x, b.z - this.v.me.z) - 0.3 - i * PACE), up = Math.max(0.0, b.y - eye);
            if (flat * flat + up * up > 7.8) continue;
            // Liegt er schon wieder am Boden, muss ihn ein voller Sprint-Schlag erst noch einmal hochwerfen.
            if (landed > 0) return Math.max(i + 6, lift);
            hit = i;
            continue;
         }
         if (landed > 0) return Math.max(i + 6, lift);
         double above = b.y - ground;
         if (above > 3.0) continue;
         double d = Math.sqrt(1.2 + (above - 1.0) * (above - 1.0));
         if (armor.left(Armor.raw(d, roughExposure(above)), 4.0) >= 9.5) return i;
      }
      return 46;
   }

   private final List<Spot> spots = new ArrayList<>();
   private final Map<Long, java.util.Optional<Spot>> covers = new HashMap<>();

   /** Alle Plaetze in meiner Naehe, auf denen ich stehen kann. */
   private void findSpots() {
      this.spots.clear();
      this.covers.clear();
      int mx = Field.floor(this.v.me.x), mz = Field.floor(this.v.me.z), my = Field.floor(this.v.me.y + 0.01);
      for (int x = mx - 5; x <= mx + 5; x++) for (int z = mz - 5; z <= mz + 5; z++) for (int y = my + 1; y >= my - 3; y--) {
         if (!this.v.field.solid(x, y - 1, z)) continue;
         if (!this.v.field.solid(x, y, z) && !this.v.field.solid(x, y + 1, z) && this.v.field.at(x, y, z) != Field.WEB)
            this.spots.add(new Spot(x + 0.5, y, z + 0.5, Math.hypot(x + 0.5 - this.v.me.x, z + 0.5 - this.v.me.z)));
         break;
      }
   }

   /** Der naechste Platz, von dem aus ich diesen Kristall gefahrlos zuenden kann: tiefer als er. */
   private Spot cover(double cx, double cy, double cz) {
      return this.covers.computeIfAbsent(((long)Field.floor(cx) & 0xFFFFF) << 40 | ((long)Field.floor(cz) & 0xFFFFF) << 20 | (long)Field.floor(cy) & 0xFFFFF, key -> {
         Spot best = null;
         for (Spot s : this.spots) {
            double far = Math.hypot(s.x - cx, s.z - cz);
            if (s.y > cy - 0.99 || far < 1.7 || far > 3.5 || s.way > 4.5 || best != null && s.way >= best.way) continue;
            best = s;
         }
         return java.util.Optional.ofNullable(best);
      }).orElse(null);
   }

   /** In so vielen der naechsten Ticks koennte er mich treffen. Nach einem Schlag braucht auch er zwoelf Ticks. */
   private int exposed(int ticks) {
      return Math.max(0, Math.min(ticks, ticks - (12 - this.v.sinceHurt)));
   }

   /** Nur zum Vergleichen: Der Platz, der mich weniger kostet, ist der bessere. Aufgehalten wird die Kombi davon nie. */
   private double price(double own) {
      double part = own / Math.max(1.0, this.v.myHealth);
      return part * 1.5 + part * part * PAIN;
   }

   /** Was ein Kristall an dieser Stelle in jedem Tick bringt. Viele Ablaeufe unterscheiden sich nur in den Schritten davor. */
   private static final class Shots {
      final double[] damage = new double[FAR];
      final double[] later = new double[FAR];

      Shots() {
         java.util.Arrays.fill(this.damage, Double.NaN);
         java.util.Arrays.fill(this.later, Double.NaN);
      }
   }

   private record Shot(Cell cell, int hit, boolean sprint, int blow) {
   }

   private final Map<Shot, Shots> shots = new HashMap<>();
   private final Map<Cell, double[]> owns = new HashMap<>();

   /** Was in der Schadenspause schon gezaehlt hat, zieht Minecraft ab. */
   private double before(int k, int hit, double hitDamage) {
      if (hit >= 0 && k > hit) return k - hit < 10 ? hitDamage : 0.0;
      return k < this.pause() ? this.counted : 0.0;
   }

   private double damage(Shots s, Body[] body, int k, int hit, double hitDamage, double cx, double cy, double cz) {
      if (Double.isNaN(s.damage[k])) s.damage[k] = this.v.enemyArmor.damage(this.v.field, body[k], cx, cy, cz, this.before(k, hit, hitDamage));
      return s.damage[k];
   }

   /** Mein eigener Schaden, wenn ich in k Ticks so weit weg wie moeglich stehe. */
   private double own(Cell cell, int k, double cx, double cy, double cz) {
      double[] all = this.owns.computeIfAbsent(cell, c -> {
         double[] empty = new double[FAR];
         java.util.Arrays.fill(empty, Double.NaN);
         return empty;
      });
      if (Double.isNaN(all[k])) all[k] = this.v.myArmor.damage(this.v.field, this.closer(k, cx, cz, STAND), cx, cy, cz, 0.0);
      return all[k];
   }

   /** Was nach diesem Kristall noch fehlt, kostet Zeit. left: so viele Kristalle duerfen danach noch ohne Schlag kommen. */
   private double later(Shots s, Option o, Body[] body, int k, int left, double damage, double need, boolean pop, double cx, double cy, double cz) {
      if (!Double.isNaN(s.later[k])) return s.later[k];
      int end = o.hit >= 0 ? o.hit + 10 : this.pause();
      boolean fresh = k >= end;
      int wait = fresh ? 10 : end - k;
      Body b = this.tracker.blown(body[k], this.v.field, cx, cy, cz, fresh);
      double ticks, extra = 0.0;
      if (left > 0) {
         double n = this.second(b, o.cell, wait, pop ? 9.5 : need - damage, cx, cy, cz);
         ticks = n < 0 ? ROUND : n;
         if (n > 0) extra = QUICK * Math.max(0.0, n - this.v.ping - 3);
      } else {
         ticks = this.again(b, wait);
      }
      return s.later[k] = (ticks - 4.0) * TICK * 0.8 + extra;
   }

   /** Spielt einen Ablauf durch: ab earliest kann gezuendet werden, body ist der Gegner in jedem Tick. */
   private void judge(Option o, Body[] body, int earliest, double cx, double cy, double cz, double hitDamage) {
      double need = this.need();
      Armor armor = this.v.enemyArmor;
      Shots shots = this.shots.computeIfAbsent(new Shot(o.cell, o.hit, o.sprint, (int)(hitDamage * 2.0)), key -> new Shots());
      int left = (o.hit >= 0 ? this.refill() : Math.max(1, this.left)) - 1;
      boolean keeps = this.current != null && o.cell.equals(this.current.cell);
      // Weniger als das kann den besten Ablauf nicht mehr schlagen.
      double bar = this.bestSoFar + (o.odd ? ODD : 0.0) - (keeps ? STICKY + 0.5 : 0.0) - (this.rules.side > 0 ? 1.5 : 0.0) + o.risk - 0.3;
      boolean found = false;
      for (int k = Math.max(0, earliest); k < FAR; k++) {
         Body b = body[k];
         double far = Math.sqrt((b.x - cx) * (b.x - cx) + (b.y - cy) * (b.y - cy) + (b.z - cz) * (b.z - cz));
         if (far > 7.0) continue;
         // Lohnt es sich selbst im besten Fall nicht, spart das die vielen Sichtlinien.
         double most = armor.left(Armor.raw(far, Field.ceiling(b.y, b.tall, cy)), this.before(k, o.hit, hitDamage)), limit = value(most, need, k) + 0.3;
         if (most < 1.5 || found && limit <= o.score || limit < bar) continue;
         double damage = this.damage(shots, body, k, o.hit, hitDamage, cx, cy, cz);
         double score = value(damage, need, k);
         // Im Internet kommt mal mein Kristall einen Tick spaeter an, mal fliegt er einen Tick spaeter los.
         if (SHAKE > 0.0 && k > 0 && k + 1 < FAR) score = (1.0 - 2.0 * SHAKE) * score + SHAKE * (value(this.damage(shots, body, k + 1, o.hit, hitDamage, cx, cy, cz), need, k) + value(this.damage(shots, body, k - 1, o.hit, hitDamage, cx, cy, cz), need, k));
         if (damage / need < 0.12 && damage < 3.0 || found && score + 0.3 <= o.score || score < bar) continue;
         double own = this.own(o.cell, k, cx, cy, cz);
         Spot stand = null;
         if (own > 5.0) {
            // Hier trifft es mich hart. Gibt es einen Platz, an dem mich der Block unter dem Kristall schuetzt, geht es von dort aus.
            Spot s = this.cover(cx, cy, cz);
            double less = s == null || k < Math.ceil(s.way / 0.2) + 2 ? own : this.v.myArmor.damage(this.v.field, this.v.me.copy().at(s.x, s.y, s.z), cx, cy, cz, 0.0);
            if (less + 1.0 < own) {
               stand = s;
               own = less;
               score -= 0.5;
            }
         }
         // Kleine Kratzer bei ihm sind keinen Kristall wert.
         boolean pop = damage >= need * 1.03;
         if (!pop && damage < Math.min(LITTLE, need * 0.5)) continue;
         score -= this.price(own) + (pop ? 0.0 : WASTE);
         if (found && score + 0.3 <= o.score || score < bar) continue;
         // Danach soll er so fliegen, dass der naechste Schritt klappt.
         if (this.pops + (pop ? 1 : 0) < this.rules.pops) score -= this.later(shots, o, body, k, left, damage, need, pop, cx, cy, cz);
         if (found && score <= o.score) continue;
         found = true;
         o.ignite = k;
         o.stand = stand;
         o.damage = damage;
         o.self = own;
         o.score = score;
         o.worth = value(damage, need, k);
         o.pop = pop;
      }
      if (!found) return;
      o.score -= o.risk;
      if (o.isNew && !keeps) o.score -= 0.4 + 0.15 * Math.min(10, this.wasted);
      o.score += this.taste(o.cell, body[Math.min(o.ignite, 6)]);
      // Nicht dauernd umentscheiden.
      if (keeps) o.score += STICKY + (o.hit >= 0 == this.current.hit >= 0 ? 0.5 : 0.0);
      if (!o.odd) this.bestSoFar = Math.max(this.bestSoFar, o.score);
      this.options.add(o);
   }

   /** Gewuenschte Seite fuer das Obsidian. */
   private double taste(Cell cell, Body enemy) {
      double score = 0.0;
      if (this.rules.side > 0) {
         double dx = enemy.x - this.v.me.x, dz = enemy.z - this.v.me.z, length = Math.max(0.01, Math.hypot(dx, dz));
         dx /= length;
         dz /= length;
         double wx = this.rules.side == 3 ? dx : this.rules.side == 2 ? dz : -dz, wz = this.rules.side == 3 ? dz : this.rules.side == 2 ? -dx : dx;
         double ox = cell.cx() - enemy.x, oz = cell.cz() - enemy.z, far = Math.max(0.01, Math.hypot(ox, oz));
         score += (ox * wx + oz * wz) / far * 1.5;
      }
      return score;
   }

   /** Nur wer fuer den Server auf dem Boden steht, fliegt von einem Schlag hoch. */
   private boolean canLift(Body b) {
      return b.ground && b.stands && !b.inWeb(this.v.field);
   }

   private void collect() {
      View v = this.v;
      this.options.clear();
      this.shots.clear();
      this.owns.clear();
      this.bestSoFar = Double.NEGATIVE_INFINITY;
      int see = v.ping + 2;
      // Schlaege: so frueh wie moeglich und sobald er auf dem Boden ist. Volle Sprint-Schlaege sucht sich jeder Ablauf selbst.
      Set<Integer> hits = new HashSet<>();
      java.util.Arrays.fill(this.sprints, -2);
      int now = Math.max(Math.max(this.soon(Act.HIT, "enemy"), v.held == Item.WEAPON || v.held == Item.AXE ? 0 : 1), this.pause());
      int first = -1, landing = -1;
      for (int k = now; k < LATE; k++) {
         if (reachTo(this.closer(k, this.free[k].x, this.free[k].z, 1.2), this.free[k]) > this.rules.hitReach - 0.1) continue;
         if (first < 0) first = k;
         if (landing < 0 && this.canLift(this.free[k])) landing = k;
      }
      if (first >= 0) hits.add(first);
      if (landing >= 0) {
         hits.add(landing);
         // Ein paar Schritte naeher ran, dann passt auch der Platz hinter ihm.
         for (int k = landing + 2; k <= landing + 6; k += 2) if (k < LATE && this.canLift(this.free[k])) hits.add(k);
      }
      int full = this.sprintHit(0);
      if (full >= 0 && full >= now) {
         hits.add(full);
         for (int k = full + 2; k <= full + 4; k += 2) if (k < LATE && this.canLift(this.free[k])) hits.add(k);
      }
      // Was eben noch der Plan war, bleibt moeglich: derselbe Schlag, einen Tick naeher.
      if (this.current != null && this.current.hit > now && this.current.hit - 1 < LATE) {
         int k = this.current.hit - 1;
         if (reachTo(this.closer(k, this.free[k].x, this.free[k].z, 1.2), this.free[k]) <= this.rules.hitReach - 0.1) hits.add(k);
      }
      boolean must = this.must();
      // Der Schlag vor den zwei letzten Kristallen muss genau passen: Die Schadenspause soll enden, wenn der zweite kommt.
      if (must && first >= 0) for (int k = first; k < LATE && k <= first + 14; k += k < first + 4 ? 1 : 2)
         if (reachTo(this.closer(k, this.free[k].x, this.free[k].z, 1.2), this.free[k]) <= this.rules.hitReach - 0.1) hits.add(k);
      // Kommt er gar nicht mehr in Reichweite, geht es ausnahmsweise ohne den Schlag weiter.
      this.skips = must && this.missed > PATIENCE;
      boolean free = !must || this.skips;

      for (Crystal c : v.crystals) {
         if (this.gone.contains(c.id)) continue;
         int go = this.until(c.x, c.z, this.rules.igniteReach - 0.05, me -> reachCrystal(me, c.x, c.y, c.z));
         if (go > 15) continue;
         Cell cell = new Cell(Field.floor(c.x), Field.floor(c.y) - 1, Field.floor(c.z));
         if (free) this.judge(this.mark(new Option("zuenden", Act.IGNITE, cell, c, false)), this.free, Math.max(go, this.soon(Act.IGNITE, c.id)), c.x, c.y, c.z, 0.0);
         for (int hit : hits) this.withHit("Schlag, zuenden", Act.HIT, cell, c, false, hit, Math.max(go, hit + 1), true, 0);
      }
      if (this.awaited != null) {
         // Schon gesetzt, aber noch nicht zu sehen.
         Cell c = this.awaited;
         int go = this.until(c.cx(), c.cz(), this.rules.igniteReach - 0.05, me -> reachCrystal(me, c.cx(), c.cy(), c.cz()));
         int ready = Math.max(go, Math.max(1, see - this.awaitedTicks));
         if (go < 16) {
            if (free) this.judge(this.mark(new Option("warten, zuenden", Act.WAIT, c, null, false)), this.free, ready, c.cx(), c.cy(), c.cz(), 0.0);
            for (int hit : hits) this.withHit("Schlag, zuenden", Act.HIT, c, null, false, hit, Math.max(ready, hit + 1), true, 0);
         }
      }
      if (v.crystalCount <= 0) return;
      this.clearWeb();
      int ex = Field.floor(v.me.x), ez = Field.floor(v.me.z), ey = Field.floor(v.me.y + 0.01);
      // Der Platz von eben zuerst, dann die naechsten am Gegner: So faellt der Rest schnell weg.
      if (this.current != null) this.place(this.current.cell, see, hits);
      List<double[]> near = new ArrayList<>();
      for (int x = ex - 6; x <= ex + 6; x++) for (int z = ez - 6; z <= ez + 6; z++) {
         // Nur was dem Gegner auf seinem Weg nahe kommt.
         double least = 99.0;
         for (int k = 1; k < FAR; k += 3) least = Math.min(least, Math.hypot(this.free[k].x - x - 0.5, this.free[k].z - z - 0.5) + k * 0.05);
         if (least < 4.4) near.add(new double[]{least, x, z});
      }
      near.sort(java.util.Comparator.comparingDouble(n -> n[0]));
      for (double[] n : near) for (int y = ey + 2; y >= ey - 4; y--) {
         Cell cell = new Cell((int)n[1], y, (int)n[2]);
         if (this.current == null || !cell.equals(this.current.cell)) this.place(cell, see, hits);
      }
   }

   public static int PATIENCE = 40;
   public static boolean DEBUG;
   private boolean skips;

   private Option mark(Option o) {
      o.odd = this.odd(o.cell, o.isNew, o.hit) || o.hit < 0 && this.skips;
      return o;
   }

   /** Alle Cobwebs, in denen er gerade steckt. */
   private List<Cell> webs(Body b) {
      List<Cell> found = new ArrayList<>();
      double r = b.width / 2.0 - 0.01;
      for (int y = Field.floor(b.y + 0.01); y <= Field.floor(b.y + b.tall - 0.01); y++)
         for (int x = Field.floor(b.x - r); x <= Field.floor(b.x + r); x++)
            for (int z = Field.floor(b.z - r); z <= Field.floor(b.z + r); z++) if (this.v.field.at(x, y, z) == Field.WEB) found.add(new Cell(x, y, z));
      return found;
   }

   /** So viele Ticks braucht ein Schwert fuer ein Cobweb. */
   private static final int WEB_TICKS = 9;
   private Cell digging;
   private int digTicks;
   private int noDig;

   /** Steckt er unten im Cobweb, fliegt er von keinem Schlag hoch. Dann schlage ich es ihm erst weg. */
   private void clearWeb() {
      List<Cell> webs = this.webs(this.free[0]);
      if (webs.isEmpty() || this.time < this.noDig) return;
      Cell best = null;
      double least = this.rules.buildReach - 0.1;
      for (Cell c : webs) {
         double far = reachTo(this.v.me, c.x, c.y, c.z, c.x + 1.0, c.y + 1.0, c.z + 1.0) - (c.equals(this.digging) ? 1.0 : 0.0);
         if (far > least) continue;
         least = far;
         best = c;
      }
      if (best == null) return;
      Option o = new Option("Cobweb weg", Act.DIG, best, null, false);
      o.ignite = WEB_TICKS * webs.size() - (best.equals(this.digging) ? this.digTicks : 0) + 14;
      o.damage = this.need();
      o.score = 10.0 - TICK * o.ignite + (this.current != null && this.current.first == Act.DIG ? STICKY : 0.0);
      this.options.add(o);
   }

   private void doDig(Option o) {
      this.h.hold(Item.WEAPON);
      if (!o.cell.equals(this.digging)) {
         this.digging = o.cell;
         this.digTicks = 0;
         this.write("COBWEB WEG");
      }
      if (++this.digTicks > WEB_TICKS + 8 + this.v.ping * 2) {
         // Es geht einfach nicht weg, zum Beispiel in einem geschuetzten Gebiet.
         this.noDig = this.time + 100;
         this.digging = null;
      }
      this.h.dig(o.cell);
      this.aim = null;
   }

   private void place(Cell cell, int see, Set<Integer> hits) {
      View v = this.v;
      byte what = v.field.at(cell.x, cell.y, cell.z);
      boolean there = what == Field.BASE;
      if (!there && (v.obsidian <= 0 || what != Field.AIR && what != Field.SOFT || !this.supported(cell))) return;
      if (v.field.at(cell.x, cell.y + 1, cell.z) != Field.AIR || this.coming(cell)) return;
      Integer pause = this.bad.get(cell);
      if (pause != null && pause > this.time) return;
      double cx = cell.cx(), cy = cell.cy(), cz = cell.cz();
      // Angeklickt wird beim Obsidian der Boden darunter, beim Kristall die Oberseite.
      double face = there ? cell.y + 1.0 : cell.y;
      Reach toBlock = me -> reachTo(me, cell.x + 0.1, face, cell.z + 0.1, cell.x + 0.9, face, cell.z + 0.9), toCrystal = me -> reachCrystal(me, cx, cy, cz);
      int go = this.until(cx, cz, this.rules.buildReach - 0.05, toBlock);
      if (go > 8) return;
      int goIgnite = this.until(cx, cz, this.rules.igniteReach - 0.05, toCrystal);
      if (goIgnite > 15) return;
      if (there) {
         if (!this.puttable(cell, this.rules.buildReach + (go > 0 ? 2.0 : 0.0))) return;
         int p = Math.max(go, this.soon(Act.PUT, cell));
         boolean roomy = this.roomy(this.free, p, cell);
         if (roomy && (!this.must() || this.skips)) this.judge(this.mark(new Option("Kristall, zuenden", Act.PUT, cell, null, false)), this.free, Math.max(goIgnite, p + see), cx, cy, cz, 0.0);
         for (int hit : hits) {
            int put = hit + Math.max(1, this.after(hit, cx, cz, this.rules.buildReach - 0.05, toBlock));
            int ignite = hit + this.after(hit, cx, cz, this.rules.igniteReach - 0.05, toCrystal);
            this.withHit("Schlag, Kristall, zuenden", Act.HIT, cell, null, false, hit, Math.max(ignite, put + see), false, 0);
         }
         if (roomy && p < LATE - 1) for (int hit : this.after(p, hits)) this.withHit("Kristall, Schlag, zuenden", Act.PUT, cell, null, false, hit, Math.max(Math.max(goIgnite, hit + 1), p + see), false, p);
         return;
      }
      if (!this.buildable(cell, this.rules.buildReach + (go > 0 ? 2.0 : 0.0))) return;
      v.field.set(cell.x, cell.y, cell.z, Field.BASE);
      this.laid = cell;
      this.bare = what;
      try {
         int q = Math.max(go, this.soon(Act.BUILD, cell));
         boolean fits = this.fits(this.free, q, cell);
         boolean roomy = fits && this.roomy(this.free, q + 1, cell);
         boolean alone = this.alone();
         if (!alone && roomy && (!this.must() || this.skips) && !(v.moving && this.walks(q + 1 + see) > CALM)) {
            Option o = this.mark(new Option("Obsidian, Kristall, zuenden", Act.BUILD, cell, null, true));
            o.risk = (this.roomy(this.free, q + 2, cell) ? 0.0 : 1.0) + (v.hectic ? REACHING * go : 0.0);
            this.judge(o, this.onto(this.free, -1, false), Math.max(goIgnite, q + 1 + see), cx, cy, cz, 0.0);
         }
         for (int hit : hits) {
            int build = hit + Math.max(this.lookTicks, this.after(hit, cx, cz, this.rules.buildReach - 0.05, toBlock));
            int ignite = hit + this.after(hit, cx, cz, this.rules.igniteReach - 0.05, toCrystal);
            this.withHit("Schlag, Obsidian, Kristall, zuenden", Act.HIT, cell, null, true, hit, Math.max(ignite, build + 1 + see), false, 0);
         }
         if (!alone && fits && q < LATE - 1) for (int hit : this.after(q, hits)) this.withHit("Obsidian, Schlag, Kristall, zuenden", Act.BUILD, cell, null, true, hit, Math.max(goIgnite, hit + 1 + see), false, q);
         // Solange er noch fliegt, ist Zeit, beides schon hinzustellen. Nach dem Schlag muss ich dann nur noch zuenden.
         if (!alone && roomy && q < LATE - 2) for (int hit : this.after(q + 1, hits)) this.withHit("Obsidian, Kristall, Schlag, zuenden", Act.BUILD, cell, null, true, hit, Math.max(Math.max(goIgnite, hit + 1), q + 1 + see), true, q + 1);
      } finally {
         v.field.set(cell.x, cell.y, cell.z, what);
         this.laid = null;
      }
   }

   /** Schlaege nach einem Handgriff in Tick from: gleich danach oder erst, wenn die Waffe wieder voll ist. */
   private Set<Integer> after(int from, Set<Integer> hits) {
      Set<Integer> later = new HashSet<>();
      for (int hit : hits) if (Math.max(hit, from + 1) < LATE) later.add(Math.max(hit, from + 1));
      int full = this.sprintHit(from);
      if (full > from) later.add(full);
      return later;
   }

   /** placed: Der Kristall steht schon. from: ab wann ich die Waffe in die Hand nehme. */
   private void withHit(String name, Act act, Cell cell, Crystal crystal, boolean isNew, int hit, int earliest, boolean placed, int from) {
      if (hit >= LATE || earliest >= FAR || earliest < 0 || this.pause() > hit) return;
      boolean ground = this.canLift(this.free[hit]);
      // Wer herumlaeuft, steht beim Schlag laengst woanders. Dann kommt zuerst der Schlag, sonst steht ueberall Obsidian.
      if (act != Act.HIT && this.v.moving && (ground || this.walks(hit) > CALM)) return;
      if (act == Act.BUILD && !ground && hit - from > EARLY) return;
      if (ground ? !this.rules.lift : !this.rules.airHit) return;
      double charge = this.charge(ground ? Item.WEAPON : Item.AXE, hit, from);
      this.withHit(name, act, cell, crystal, isNew, hit, earliest, placed, ground, false, charge);
      if (ground && hit >= this.v.sprintIn && charge > 0.9) this.withHit(name, act, cell, crystal, isNew, hit, earliest, placed, true, true, charge);
   }

   private void withHit(String name, Act act, Cell cell, Crystal crystal, boolean isNew, int hit, int earliest, boolean placed, boolean ground, boolean sprint, double charge) {
      Body[] body = this.lifted(hit, sprint);
      // Beim Setzen darf er nicht im Weg stehen.
      boolean tight = false;
      if (!placed) {
         int put = earliest - this.v.ping - 2;
         if (act == Act.HIT && isNew && !this.fits(body, put - 1, cell)) return;
         if (put > hit && !this.roomy(body, put, cell)) return;
         tight = put > hit && !this.roomy(body, put + 1, cell);
      }
      Option o = new Option(name, act, cell, crystal, isNew);
      o.hit = hit;
      o.odd = this.odd(cell, isNew, hit);
      o.putFirst = placed && isNew;
      o.axe = !ground;
      o.sprint = sprint;
      double cx = crystal == null ? cell.cx() : crystal.x, cy = crystal == null ? cell.cy() : crystal.y, cz = crystal == null ? cell.cz() : crystal.z;
      o.risk = tight ? 1.5 : 0.0;
      // Wer herumlaeuft, steht beim Schlag laengst woanders als das Obsidian. Im Flug ist er dagegen berechenbar.
      if (this.v.moving && (act == Act.BUILD || act == Act.PUT)) o.risk += RESTLESS * this.walks(hit);
      else if (this.v.hectic) o.risk += HURRY * this.exposed(hit);
      this.judge(o, body, earliest, cx, cy, cz, blow(ground ? this.v.weaponDamage : this.v.axeDamage, charge));
   }

   /** So viele der naechsten Ticks steht er am Boden und kann hinlaufen, wohin er will. */
   private int walks(int ticks) {
      int n = 0;
      for (int k = 0; k < Math.min(ticks, FAR); k++) if (this.free[k].ground) n++;
      return n;
   }

   private static final int[][] SIDES = {{0, -1, 0}, {0, 1, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}};
   private static final double[][] SPOTS = {{0.0, 0.0}, {0.3, 0.3}, {-0.3, 0.3}, {0.3, -0.3}, {-0.3, -0.3}, {0.42, 0.0}, {-0.42, 0.0}, {0.0, 0.42}, {0.0, -0.42}};

   /** Sehe ich diese Seite von irgendwo aus meiner Hoehe? out: knapp vor oder hinter der Flaeche. */
   private boolean seen(Cell c, int[] side, double out, double reach) {
      Body me = this.v.me;
      double ey = me.y + me.eye;
      for (double[] spot : SPOTS) {
         double x = c.x + 0.5 + side[0] * out + (side[0] != 0 ? 0.0 : spot[0]);
         double y = c.y + 0.5 + side[1] * out + (side[1] != 0 ? 0.0 : side[0] != 0 ? spot[0] : spot[1]);
         double z = c.z + 0.5 + side[2] * out + (side[2] != 0 ? 0.0 : spot[1]);
         double far = Math.sqrt((me.x - x) * (me.x - x) + (ey - y) * (ey - y) + (me.z - z) * (me.z - z));
         if (far <= reach && this.v.field.clear(me.x, ey, me.z, x, y, z)) return true;
      }
      return false;
   }

   /** Kann ich hier Obsidian setzen, also Flaeche zum Anklicken und niemand im Weg? */
   private boolean buildable(Cell c, double reach) {
      byte what = this.v.field.at(c.x, c.y, c.z);
      if (what != Field.AIR && what != Field.SOFT && !this.probing(c)) return false;
      for (Box b : this.v.boxes) if (!b.loose && !this.gone.contains(b.id) && b.touches(c.x, c.y, c.z, c.x + 1.0, c.y + 1.0, c.z + 1.0)) return false;
      for (int[] side : SIDES) if (this.v.field.solid(c.x + side[0], c.y + side[1], c.z + side[2]) && this.seen(c, side, 0.499, reach)) return true;
      return false;
   }

   private boolean probing(Cell c) {
      return c.equals(this.probe);
   }

   /** Kann ich hier einen Kristall setzen? */
   private boolean puttable(Cell c, double reach) {
      if (!this.v.field.base(c.x, c.y, c.z) || this.v.field.at(c.x, c.y + 1, c.z) != Field.AIR) return false;
      for (Box b : this.v.boxes) if (!this.gone.contains(b.id) && b.touches(c.x, c.y + 1.0, c.z, c.x + 1.0, c.y + 3.0, c.z + 1.0)) return false;
      for (int[] side : SIDES) if (this.seen(c, side, 0.501, reach)) return true;
      return false;
   }

   private boolean coming(Cell cell) {
      return this.awaited != null && this.awaited.equals(cell);
   }

   /** Ein Nachbarblock, an den man setzen kann. */
   private boolean supported(Cell c) {
      Field f = this.v.field;
      return f.solid(c.x, c.y - 1, c.z) || f.solid(c.x + 1, c.y, c.z) || f.solid(c.x - 1, c.y, c.z) || f.solid(c.x, c.y, c.z + 1) || f.solid(c.x, c.y, c.z - 1);
   }

   private boolean fits(Body[] body, int k, Cell c) {
      Body b = body[Math.max(0, Math.min(FAR - 1, k))];
      return !b.touches(c.x, c.y, c.z, c.x + 1.0, c.y + 1.0, c.z + 1.0) && !this.v.me.touches(c.x, c.y, c.z, c.x + 1.0, c.y + 1.0, c.z + 1.0);
   }

   private boolean roomy(Body[] body, int k, Cell c) {
      Body b = body[Math.max(0, Math.min(FAR - 1, k))];
      return !b.touches(c.x, c.y + 1.0, c.z, c.x + 1.0, c.y + 3.0, c.z + 1.0) && !this.v.me.touches(c.x, c.y + 1.0, c.z, c.x + 1.0, c.y + 3.0, c.z + 1.0);
   }

   // ------------------------------------------------------------------ Ein Tick

   /** Der Gegner ist schon im Fadenkreuz, der erste Schlag braucht keinen Tick zum Hinschauen. */
   public void aimedAtEnemy() {
      this.aim = "enemy";
      this.aimTicks = 1;
   }

   /** Der Klick zum Start war ein normaler Schlag. true: mit vollem Sprint. */
   public boolean struck() {
      double charge = this.charge(this.v.held == Item.AXE ? Item.AXE : Item.WEAPON, 0, 0);
      boolean sprint = charge > 0.9 && this.v.sprintIn == 0, fresh = this.pause() <= 0;
      this.hits++;
      this.struckNow();
      this.write("NORMALER SCHLAG" + (sprint ? " sprint" : ""));
      this.tracker.hit(this.time, this.v.me.x, this.v.me.z, this.v.weaponPush + (sprint ? 1 : 0), fresh);
      if (fresh) {
         this.sinceDamage = 0;
         this.counted = blow(this.v.weaponDamage, charge);
      }
      return sprint;
   }

   /** Geht hier gerade etwas Gutes? Tut noch nichts. */
   public boolean promising(View view) {
      this.v = view;
      this.prepare();
      Option best = this.choose();
      if (trace != null) {
         this.current = best;
         trace.accept("START? " + this.current() + String.format(Locale.ROOT, ", weit %.2f, Hand %s seit %d, Sprint %d, Pause %d, %d Ablaeufe", reachTo(view.me, this.free[0]), view.held, view.rested, view.sprintIn, view.immune, this.options.size()));
         this.current = null;
      }
      return best != null && best.ignite <= 18;
   }

   private void prepare() {
      this.lifted.clear();
      this.landings.clear();
      this.floors.clear();
      this.lookTicks = this.v.hectic ? 1 : this.rules.lookTicks;
      this.free = this.tracker.track(this.v.field, this.time, FAR, null);
      this.mine = new Body[FAR];
      Body self = this.v.me.copy();
      for (int i = 0; i < FAR; i++) {
         this.mine[i] = self.copy();
         self.step(this.v.field);
      }
      this.findSpots();
   }

   /** Der beste Ablauf, null, wenn sich keiner lohnt. */
   private Option choose() {
      this.collect();
      Option best = null;
      // Im Nahkampf gewinnt, wer zuerst trifft: Er ist gleich wieder dran, mein Schlag ist voll und er steht in Reichweite.
      if (FIRST && this.twin == null && this.v.hectic && this.exposed(2) > 0 && this.soon(Act.HIT, "enemy") == 0 && this.v.held == Item.WEAPON && this.sprintHit(0) == 0) {
         for (Option o : this.options) if (o.first == Act.HIT && o.sprint && o.hit == 0 && (best == null || o.score > best.score)) best = o;
         Option now = null;
         for (Option o : this.options) if (o.first == Act.IGNITE && o.ignite == 0 && o.score > 0.0 && (now == null || o.score > now.score)) now = o;
         if (now == null) {
            if (best != null) return best;
            Option o = new Option("Schlag", Act.HIT, new Cell(Field.floor(this.free[0].x), Field.floor(this.free[0].y) - 1, Field.floor(this.free[0].z)), null, false);
            o.hit = 0;
            o.sprint = true;
            o.ignite = 12;
            return o;
         }
         best = null;
      }
      Option odd = null;
      for (Option o : this.options) {
         if (o.odd) {
            if (odd == null || o.score > odd.score) odd = o;
         } else if (best == null || o.score > best.score) best = o;
      }
      if (trace != null && DEBUG) for (Option o : this.options) trace.accept(String.format(Locale.ROOT, "      %s%s @%d,%d,%d hit %d zuenden %d Schaden %.1f ich %.1f risk %.1f Wert %.1f", o.odd ? "ODD " : "", o.name, o.cell.x, o.cell.y, o.cell.z, o.hit, o.ignite, o.damage, o.self, o.risk, o.score));
      // Aus der Reihenfolge faellt die Kombi nur, wenn sonst nichts mehr geht.
      if (odd != null && (best == null ? this.stuck > 4 : odd.score > best.score + ODD)) best = odd;
      if (best != null && best.worth < LEAST && (best.first == Act.BUILD || best.first == Act.PUT) && this.v.held == Item.WEAPON && this.v.rested < 90) return null;
      // Kommt er gerade gar nicht hoch, sind viele kleine Treffer besser als nichts.
      double least = this.idle > 15 || this.free[0].inWeb(this.v.field) ? 2.0 : Math.min(5.0, this.need() * 0.3);
      return best == null || best.damage < least ? null : best;
   }

   /** true, solange die Kombi laeuft. */
   public boolean tick(View view, Hands hands) {
      this.done = "";
      boolean running = this.think(view, hands);
      if (trace != null && this.free != null) {
         Body me = view.me, e = this.free[0];
         trace.accept(String.format(Locale.ROOT, "%d ICH %.2f %.2f %.2f v %.2f %.2f%s%s ER %.2f %.2f %.2f v %.2f %.2f %.2f%s weit %.2f | Leben %.1f Pause %d Hand %s seit %d Sprint %d | schaut %s %d%s | %s => %s", this.time,
            me.x, me.y, me.z, me.vx, me.vz, me.ground ? "" : " luft", view.hectic ? " hektisch" : "", e.x, e.y, e.z, e.vx, e.vy, e.vz, e.ground ? "" : e.stands ? " landet" : " luft", reachTo(me, e),
            view.enemyHealth, view.immune, view.held, view.rested, view.sprintIn, this.aim, this.aimTicks, this.awaited == null ? "" : " wartet " + this.awaitedTicks, this.current(), this.done));
      }
      return running;
   }

   private boolean think(View view, Hands hands) {
      this.v = view;
      this.h = hands;
      this.time++;
      this.sinceDamage++;
      this.sinceShield++;
      if (this.pops >= this.rules.pops) return this.end("geschafft");
      if (this.time > this.rules.longest) return this.end("zu lange");
      if (this.awaited != null && ++this.awaitedTicks > 5 + view.ping + view.ping / 2) this.awaited = null;
      if (this.awaited != null) {
         for (Crystal c : view.crystals) {
            if (this.gone.contains(c.id) || Math.abs(c.x - this.awaited.cx()) + Math.abs(c.z - this.awaited.cz()) + Math.abs(c.y - this.awaited.cy()) > 0.6) continue;
            // Da ist er. Auf diese Stelle schaue ich schon.
            if ("spawn".equals(this.aim)) this.aim = c.id;
            this.awaited = null;
            break;
         }
      }
      // Hat der Server mein Obsidian doch nicht gesetzt, darf ich noch einmal.
      if (this.ready != null && this.time > this.readySince + view.ping + 3 && !view.field.base(this.ready.x, this.ready.y, this.ready.z)) {
         // Hier laesst er es gerade nicht zu, zum Beispiel in einem geschuetzten Gebiet.
         this.bad.put(this.ready, this.time + 40);
         this.ready = null;
         this.placed--;
      }
      this.prepare();
      if (view.shield && view.hasAxe && this.breakShield()) return true;
      if (this.must() && this.pause() <= 0) this.missed++;
      Option best = this.choose();
      boolean regular = false;
      for (Option o : this.options) regular |= !o.odd;
      this.stuck = regular ? 0 : this.stuck + 1;
      if (best == null) {
         this.idle++;
         this.current = null;
         this.wander();
         return true;
      }
      this.idle = 0;
      this.current = best;
      this.move(best);
      switch (best.first) {
         case HIT -> this.doHit(best);
         case BUILD -> this.doBuild(best);
         case PUT -> this.doPut(best);
         case IGNITE -> this.doIgnite(best);
         case DIG -> this.doDig(best);
         case WAIT -> {
            this.h.hold(Item.WEAPON);
            this.h.lookSpawn(best.cell);
            this.aimAt("spawn");
         }
      }
      return true;
   }

   private boolean end(String why) {
      this.note = why;
      this.h.stay();
      return false;
   }

   /** Hinter dem Schild bringt weder Schlag noch Kristall etwas. Die Axt haut es fuer fuenf Sekunden weg. */
   private boolean breakShield() {
      if (reachTo(this.closer(3, this.free[3].x, this.free[3].z, CLOSE), this.free[3]) > this.rules.hitReach) return false;
      this.current = null;
      this.goNear(this.free[1].x, this.free[1].z, CLOSE);
      boolean inHand = this.h.hold(Item.AXE);
      if (this.aimedAt("enemy") && inHand && this.sinceShield > 8 + this.v.ping && reachTo(this.v.me, this.free[0]) <= this.rules.hitReach && this.h.strike(false)) {
         this.sinceShield = 0;
         this.write("SCHILD");
      }
      this.h.lookEnemy();
      this.aimAt("enemy");
      return true;
   }

   /**
    * Der beste Platz zum Warten: nah am Gegner und moeglichst tief. Steht man auf dem eigenen Obsidian, trifft einen jede
    * Explosion voll, dann geht gar nichts mehr. null: Hier ist es schon gut.
    */
   private Spot waitingSpot(Body enemy) {
      if (!this.v.me.ground) return null;
      double lowest = this.v.me.y, bestPrice = Double.MAX_VALUE;
      for (Spot s : this.spots) if (around(s, enemy)) lowest = Math.min(lowest, s.y);
      if (lowest > this.v.me.y - 0.5) return null;
      Spot best = null;
      for (Spot s : this.spots) {
         double price = s.way + (s.y - lowest) * 3.0;
         if (!around(s, enemy) || price >= bestPrice) continue;
         bestPrice = price;
         best = s;
      }
      return best;
   }

   private static boolean around(Spot s, Body enemy) {
      double far = Math.hypot(s.x - enemy.x, s.z - enemy.z);
      return far >= 1.5 && far <= 3.4;
   }

   /** Nichts Gutes in Sicht: dranbleiben, hinschauen und auf den richtigen Moment warten. */
   private void wander() {
      Body b = this.free[8];
      Spot spot = this.waitingSpot(b);
      if (spot != null) this.h.walk(spot.x, spot.z, false);
      else this.dance(b);
      if (this.awaited != null) {
         this.h.hold(Item.WEAPON);
         this.h.lookSpawn(this.awaited);
         this.aimAt("spawn");
         return;
      }
      // Das Schwert bleibt in der Hand und laedt auf. Jeder Wechsel wuerde wieder von vorn anfangen.
      this.h.hold(Item.WEAPON);
      this.h.lookEnemy();
      this.aimAt("enemy");
   }

   private void aimAt(Object what) {
      if (what.equals(this.aim)) this.aimTicks++;
      else {
         this.aim = what;
         this.aimTicks = 1;
      }
   }

   private void goNear(double x, double z, double wanted) {
      double dx = this.v.me.x - x, dz = this.v.me.z - z, far = Math.max(0.01, Math.hypot(dx, dz));
      if (Math.abs(far - wanted) < NEARLY) {
         this.h.stay();
         return;
      }
      this.h.walk(x + dx / far * wanted, z + dz / far * wanted, far - wanted > 0.8);
   }

   /** Im Nahkampf: mit vollem Schlag ran, sonst ausser Reichweite bleiben, bis er geladen ist. */
   private void dance(Body b) {
      if (this.chase(b)) return;
      if (!DANCE || !this.v.hectic || this.v.held != Item.WEAPON) {
         this.goNear(b.x, b.z, 2.5);
         return;
      }
      int load = this.loaded();
      if (load <= 3) {
         double far = Math.hypot(b.x - this.v.me.x, b.z - this.v.me.z);
         if (far > 1.0) this.h.walk(b.x, b.z, true);
         else this.h.stay();
      } else if (this.v.sinceHurt < 80 && this.exposed(load) > 2) this.back(b);
      else this.goNear(b.x, b.z, 2.5);
   }

   /** Er ist weit weg oder laeuft weg: hinterher, so schnell es geht. */
   private boolean chase(Body b) {
      double dx = this.free[0].x - this.v.me.x, dz = this.free[0].z - this.v.me.z, far = Math.max(0.01, Math.hypot(dx, dz));
      double away = ((this.free[4].x - this.free[0].x) * dx + (this.free[4].z - this.free[0].z) * dz) / far / 4.0;
      if (far < 4.6 && (away < 0.05 || far < 2.0)) return false;
      this.h.walk(b.x, b.z, true);
      if (far > 4.6 && HOP) this.h.hop();
      return true;
   }

   public static boolean HOP = true;

   private void back(Body b) {
      double dx = this.v.me.x - b.x, dz = this.v.me.z - b.z, far = Math.max(0.01, Math.hypot(dx, dz));
      if (far < 4.4) this.h.walk(b.x + dx / far * 5.0, b.z + dz / far * 5.0, false);
      else this.h.stay();
   }

   public static boolean DANCE = true;

   /** Ticks, bis das Schwert in der Hand voll aufgeladen ist. */
   private int loaded() {
      for (int k = 0; k < FAR; k++) if (this.charge(Item.WEAPON, k, 0) > 0.9) return k;
      return FAR;
   }

   private void move(Option o) {
      double cx = o.crystal != null ? o.crystal.x : o.cell.cx(), cz = o.crystal != null ? o.crystal.z : o.cell.cz();
      boolean block = o.first == Act.BUILD || o.first == Act.PUT;
      if (o.hit >= 0 && !(block && !this.near(o.cell))) {
         Body b = this.free[Math.min(FAR - 1, o.hit + 1)];
         // Ohne Anlauf kein Sprint-Schlag.
         if (o.sprint && o.hit <= 3 && (this.v.sprintIn > 0 || this.v.hectic)) this.h.walk(b.x, b.z, true);
         else if (o.sprint && this.v.hectic && DANCE) this.dance(b);
         else this.goNear(b.x, b.z, CLOSE);
         return;
      }
      if (o.first == Act.DIG) {
         this.goNear(this.free[1].x, this.free[1].z, 2.2);
         return;
      }
      if (o.stand != null) {
         this.h.walk(o.stand.x, o.stand.z, false);
         return;
      }
      // Nah genug zum Zuenden, aber so weit weg wie moeglich.
      this.goNear(cx, cz, STAND);
   }

   private boolean near(Cell c) {
      double face = this.v.field.base(c.x, c.y, c.z) ? c.y + 1.0 : c.y;
      return reachTo(this.v.me, c.x + 0.1, face, c.z + 0.1, c.x + 0.9, face, c.z + 0.9) <= this.rules.buildReach - 0.1;
   }

   private void doHit(Option o) {
      boolean inHand = this.h.hold(o.axe ? Item.AXE : Item.WEAPON);
      if (this.aimedAt("enemy") && inHand && o.hit == 0) {
         double charge = this.charge(o.axe ? Item.AXE : Item.WEAPON, 0, 0);
         boolean sprint = o.sprint && charge > 0.9 && this.v.sprintIn == 0;
         if (this.h.strike(sprint)) {
            this.hits++;
            this.struckNow();
            if (o.axe) this.airHits++;
            this.write((o.axe ? "AXT" : "SCHLAG") + (sprint ? " sprint" : ""));
            this.tracker.hit(this.time, this.v.me.x, this.v.me.z, (o.axe ? 0 : this.v.weaponPush) + (sprint ? 1 : 0), true);
            this.sinceDamage = 0;
            this.counted = blow(o.axe ? this.v.axeDamage : this.v.weaponDamage, charge);
            this.aim = null;
            // Gleich auf das naechste Ziel schauen, dann geht kein Tick verloren.
            if (o.crystal != null) {
               this.h.lookCrystal(o.crystal);
               this.aimAt(o.crystal.id);
            } else if (this.coming(o.cell)) {
               this.h.lookSpawn(o.cell);
               this.aimAt("spawn");
            } else if (!o.name.equals("Schlag")) {
               this.h.hold(o.isNew ? Item.OBSIDIAN : Item.CRYSTAL);
               if (this.h.lookBlock(o.cell, !o.isNew, o.isNew ? this.lookTicks : 1)) this.aimAt(o.cell);
            }
            return;
         }
      }
      this.h.lookEnemy();
      this.aimAt("enemy");
   }

   private void skip(Cell cell, int ticks) {
      this.bad.put(cell, this.time + ticks);
      this.aim = null;
   }

   private void doBuild(Option o) {
      boolean inHand = this.h.hold(Item.OBSIDIAN);
      if (this.aimedAt(o.cell) && this.aimTicks >= this.lookTicks && inHand && this.buildable(o.cell, this.rules.buildReach)) {
         if (!this.h.build(o.cell)) {
            this.skip(o.cell, 6);
            return;
         }
         this.wasted++;
         this.placed++;
         this.ready = o.cell;
         this.readySince = this.time;
         this.write("OBSIDIAN " + o.cell.x + "," + o.cell.y + "," + o.cell.z);
         this.aim = null;
         if (o.hit >= 0 && !o.putFirst) {
            this.h.hold(o.axe ? Item.AXE : Item.WEAPON);
            this.h.lookEnemy();
            this.aimAt("enemy");
         } else {
            this.h.hold(Item.CRYSTAL);
            if (this.h.lookBlock(o.cell, true, 1)) this.aimAt(o.cell);
         }
         return;
      }
      if (this.h.lookBlock(o.cell, false, Math.max(0, this.lookTicks - (this.aimedAt(o.cell) ? this.aimTicks + 1 : 0)))) this.aimAt(o.cell);
      else this.wanderTo(o);
   }

   /** Noch nicht in Reichweite: erst hinlaufen, dabei den Gegner im Blick behalten. */
   private void wanderTo(Option o) {
      if (reachTo(this.v.me, o.cell.x, o.cell.y, o.cell.z, o.cell.x + 1.0, o.cell.y + 1.0, o.cell.z + 1.0) < this.rules.buildReach - 0.6) this.skip(o.cell, 6);
      this.h.lookEnemy();
      this.aimAt("enemy");
   }

   private void doPut(Option o) {
      boolean inHand = this.h.hold(Item.CRYSTAL);
      if (this.aimedAt(o.cell) && inHand && this.puttable(o.cell, this.rules.buildReach)) {
         if (!this.h.put(o.cell)) {
            this.skip(o.cell, 4);
            return;
         }
         this.write("KRISTALL " + o.cell.x + "," + o.cell.y + "," + o.cell.z);
         this.awaited = o.cell;
         this.awaitedTicks = 0;
         this.aim = null;
         if (o.hit >= 0) {
            this.h.hold(o.axe ? Item.AXE : Item.WEAPON);
            this.h.lookEnemy();
            this.aimAt("enemy");
            return;
         }
         // Gezuendet wird mit dem Schwert in der Hand, dann laedt es sofort wieder auf.
         this.h.hold(Item.WEAPON);
         this.h.lookSpawn(o.cell);
         this.aimAt("spawn");
         return;
      }
      if (this.h.lookBlock(o.cell, true, 1)) this.aimAt(o.cell);
      else this.wanderTo(o);
   }

   private void doIgnite(Option o) {
      Crystal c = o.crystal;
      // Der beste Moment ist immer erst im naechsten Tick? Dann nicht ewig warten.
      this.holding = o.ignite == 0 || o.ignite > 2 || c.id != this.held ? 0 : this.holding + 1;
      this.held = c.id;
      boolean enough = this.holding > 6 && this.v.enemyArmor.damage(this.v.field, this.free[0], c.x, c.y, c.z, this.before(0, -1, 0.0)) >= Math.min(o.damage * 0.97, this.need() * 1.03);
      if (this.aimedAt(c.id) && (o.ignite == 0 || enough) && reachCrystal(this.v.me, c.x, c.y, c.z) <= this.rules.igniteReach) {
         double own = this.h.selfDamage(c.x, c.y, c.z);
         if (this.h.ignite(c)) {
            this.ignitions++;
            this.wasted = 0;
            this.write(String.format(Locale.ROOT, "ZUENDEN erwartet %.1f von %.1f, ich %.1f", o.damage, this.need(), own));
            this.gone.add(c.id);
            this.used.add(o.cell);
            if (o.cell.equals(this.ready)) this.ready = null;
            this.left = Math.max(0, this.left - 1);
            this.twin = this.left > 0 ? o.cell : null;
            this.missed = 0;
            Body b = this.free[0];
            double raw = this.v.enemyArmor.scaled(Armor.raw(Math.sqrt((b.x - c.x) * (b.x - c.x) + (b.y - c.y) * (b.y - c.y) + (b.z - c.z) * (b.z - c.z)),
               this.v.field.exposure(c.x, c.y, c.z, b.x, b.y, b.z, b.width, b.tall)));
            boolean fresh = this.pause() <= 0;
            this.tracker.blast(this.time, c.x, c.y, c.z, fresh);
            if (fresh) {
               this.sinceDamage = 0;
               this.counted = raw;
            } else {
               this.counted = Math.max(raw, this.counted);
            }
            this.aim = null;
            if (this.twin != null && this.pops + (o.pop ? 1 : 0) < this.rules.pops) {
               // Gleich den zweiten Kristall in die Hand nehmen und auf denselben Block schauen.
               this.h.hold(Item.CRYSTAL);
               if (this.h.lookBlock(o.cell, true, 1)) this.aimAt(o.cell);
            } else this.h.hold(Item.WEAPON);
            return;
         }
      }
      this.h.hold(Item.WEAPON);
      this.h.lookCrystal(c);
      this.aimAt(c.id);
   }
}
