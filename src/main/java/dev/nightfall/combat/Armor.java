package dev.nightfall.combat;

/** Was von einem Kristall nach Ruestung, Verzauberungen und Schwierigkeit uebrig bleibt. */
public final class Armor {
   public double points;
   public double toughness;
   /** Schutz zaehlt 1 pro Stufe, Explosionsschutz 2. Mehr als 20 bringt nichts. */
   public double protection;
   /** Stufe des Resistenz-Effekts, 0 ohne. */
   public int resistance;
   /** 1 leicht, 2 normal, 3 schwer. Gilt nur fuer Spieler. */
   public int difficulty = 2;

   public Armor of(double points, double toughness, double protection) {
      this.points = points;
      this.toughness = toughness;
      this.protection = protection;
      return this;
   }

   /** Schaden eines Kristalls vor der Ruestung. */
   public static double raw(double distance, double exposure) {
      double impact = (1.0 - distance / 12.0) * exposure;
      return distance > 12.0 || impact <= 0.0 ? 0.0 : (impact * impact + impact) / 2.0 * 84.0 + 1.0;
   }

   public double scaled(double raw) {
      return this.difficulty == 0 ? 0.0 : this.difficulty == 1 ? Math.min(raw / 2.0 + 1.0, raw) : this.difficulty == 3 ? raw * 1.5 : raw;
   }

   /** raw nach der Schwierigkeit, before: was in der Schadenspause schon gezaehlt hat. */
   public double left(double raw, double before) {
      double damage = this.scaled(raw) - before;
      if (damage <= 0.0) return 0.0;
      double shield = Math.min(20.0, Math.max(this.points * 0.2, this.points - damage / (2.0 + this.toughness / 4.0)));
      damage *= 1.0 - shield / 25.0;
      if (this.resistance > 0) damage *= Math.max(0.0, 1.0 - 0.2 * this.resistance);
      return damage * (1.0 - Math.min(20.0, this.protection) / 25.0);
   }

   /** Schaden, den dieser Koerper hier abbekommt. */
   public double damage(Field f, Body body, double cx, double cy, double cz, double before) {
      double far = Math.sqrt((body.x - cx) * (body.x - cx) + (body.y - cy) * (body.y - cy) + (body.z - cz) * (body.z - cz));
      if (far > 12.0) return 0.0;
      return this.left(raw(far, f.exposure(cx, cy, cz, body.x, body.y, body.z, body.width, body.tall)), before);
   }
}
