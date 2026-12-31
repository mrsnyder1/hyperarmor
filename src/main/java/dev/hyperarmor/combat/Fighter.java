package dev.hyperarmor.combat;

/** One swordsman's state, advanced once a tick. The server's copy decides; the client runs its own for its player so that nothing waits for the network. */
public final class Fighter {
    public static final int DRAW_TIME = 25, DRAW_PAUSE = 100;

    public interface Events {
        void began(Cut cut);
        void lands(Cut cut);
        default void guard(boolean up) {}
    }

    public School school = School.SAMURAI;
    public Stance stance = Stance.CHUDAN;
    public Cut cut;
    public int time;
    public boolean guarding;
    public int guardTime, stepTime = 99, riposte, broken;
    /** Ticks until the cyborg has cooled down; until then he is slow and strikes weakly. */
    public int hot;
    /** Fighting spirit, 0..100: pays for steps and for blocked blows. */
    public float ki = 100;
    /** Light or force gathered for the finisher, 0..100. */
    public float charge;
    /** Off the ground, told by the owner before each tick; ticks left of a leap; ticks in which a fall does not hurt. */
    public boolean aloft;
    public int leap, soft;
    private boolean guardHeld, buffered;
    private int waited;
    private int chain, sinceCut = 99, sinceGuard = 99, sinceSpent = 99, sinceFed = 999, draw, drawPause;

    /** Taking the sword in hand: a samurai's first moments allow a drawing cut. */
    public void ready(School s) {
        if (school != s) charge = 0;
        school = s;
        if (stance.school != s) stance = s.stances().getFirst();
        leap = 0;
        cut = null;
        guarding = guardHeld = buffered = false;
        chain = 0;
        riposte = broken = 0;
        if (s != School.ZERO) hot = 0;
        draw = drawPause > 0 || s != School.SAMURAI ? 0 : DRAW_TIME;
    }

    /** The sword is away; only the slow recoveries go on. */
    public void rest() {
        cut = null;
        guarding = guardHeld = false;
        if (drawPause > 0) drawPause--;
        if (soft > 0) soft--;
        if (hot > 0) hot--;
        leap = 0;
        charge = Math.max(0, charge - .5f);
        ki = Math.min(100, ki + .8f);
    }

    public void click(Events events) {
        if (broken > 0 || school == School.COLOSSUS && stepTime < Colossus.THROW) return;       // his hands are full
        if (cut != null) {
            if (time >= 2) buffered = true;
        } else begin(events);
    }

    private void begin(Events events) {
        if (sinceCut > 12) chain = 0;
        if (leap > 0 && aloft) {
            cut = Cut.PLUNGE;
            waited = 0;
            chain = 0;
        } else if (riposte > 0) {
            cut = school.answer;
            riposte = 0;
            chain = 0;
        } else if (school == School.WARDEN && guarding) {
            cut = Cut.OVER_RIM;
        } else if (draw > 0) {
            cut = Cut.IAI;
            drawPause = DRAW_PAUSE;
        } else cut = stance.series[chain++ % 3];
        start(events);
    }

    /** The blow a full charge pays for. */
    public boolean finish(Events events) {
        if (broken > 0 || cut != null || school == School.COLOSSUS && stepTime < Colossus.THROW || charge < 100 || school.finisher == null || aloft) return false;
        charge = 0;
        chain = 0;
        cut = school.finisher;
        start(events);
        return true;
    }

    public void gather(float amount) { 
        if (school.finisher == null) return;
        charge = Math.min(100, charge + amount);
        sinceFed = 0;
    }

    /** The black sword goes hungry when nothing bleeds for a while. Only the server counts this. */
    void hunger() { if (++sinceFed > 140) charge = Math.max(0, charge - .3f); }

    /** The magma knight cools slowly once the fighting is over, and quickly in the wet. */
    void cools(boolean wet) { if (++sinceFed > 160 || wet) charge = Math.max(0, charge - (wet ? .7f : .25f)); }

    /** What the shield keeps leaks away as well, but only after a long quiet. */
    void forgets() { if (++sinceFed > 500) charge = Math.max(0, charge - .2f); }

    /** Running with the shield ahead, which stops blows as if it were raised. */
    public boolean rushing() { return school == School.WARDEN && stepTime < Warden.RUSH && broken == 0; }

    /** For tests: as if n strokes of the series had just been made. */
    public void skip(int n) {
        chain = n;
        sinceCut = 0;
    }

    private void start(Events events) {
        draw = 0;
        time = 0;
        buffered = false;
        if (cut != Cut.OVER_RIM) lower(events);
        if (school == School.ZERO) {        // strokes use power as well, but never the last of it
            ki = Math.max(Math.min(ki, 5), ki - 3);
            sinceSpent = 0;
        }
        events.began(cut);
    }

    public void holdGuard(boolean held, Events events) {
        guardHeld = held;
        if (!held) lower(events);
    }

    private void lower(Events events) {
        if (!guarding) return;
        guarding = false;
        sinceGuard = 0;
        events.guard(false);
    }

    /** The blink takes what power there is; when that was the last of it, he overheats. It breaks off a stroke. */
    private boolean blink() {
        if (stepTime < school.stepPause || broken > 0 || hot > 0 || ki <= 0 || cut == Cut.ZERO_HOUR) return false;
        stepTime = 0;
        cut = null;
        buffered = false;
        spend(school.stepCost);
        if (ki <= 0) hot = Zero.HOT;
        return true;
    }

    public boolean step() {
        if (school == School.ZERO) return blink();
        if (stepTime < school.stepPause || ki < school.stepCost || broken > 0 || (school == School.KNIGHT || school == School.DREAD || school == School.WARDEN || school == School.CALDERA || school == School.COLOSSUS) && cut != null || cut == Cut.RESONANCE) return false;
        stepTime = 0;
        if (school == School.PALADIN) leap = 100;
        spend(school.stepCost);
        return true;
    }

    public void take(Stance s) {
        if (s == stance) return;
        stance = s;
        chain = 0;
    }

    public void spend(float amount) {
        ki = Math.max(0, ki - amount);
        sinceSpent = 0;
    }

    /** Knocked out of whatever was going on. */
    public void stagger(int ticks, Events events) {
        cut = null;
        buffered = false;
        broken = ticks;
        lower(events);
    }

    /** Is a blow arriving now turned aside entirely? */
    public boolean deflects() { return guarding && guardTime >= 0 && guardTime <= stance.parry; }

    public boolean evades() { return stepTime < school.stepSafe; }

    public void tick(Events events) {
        stepTime = Math.min(stepTime + 1, 99);
        sinceGuard = Math.min(sinceGuard + 1, 99);
        sinceSpent = Math.min(sinceSpent + 1, 99);
        if (riposte > 0) riposte--;
        if (broken > 0) broken--;
        if (hot > 0) hot--;
        if (draw > 0) draw--;
        if (drawPause > 0) drawPause--;
        if (leap > 0 && (--leap == 0 || stepTime > 4 && !aloft)) leap = 0;
        soft = leap > 0 || cut == Cut.PLUNGE ? 8 : Math.max(soft - 1, 0);
        if (cut == Cut.PLUNGE && time == cut.hit - 1 && aloft && waited++ < 80) {
            // still falling
        } else if (cut != null) {
            time++;
            if (time == cut.hit) events.lands(cut);
            if (cut != null && time >= cut.total - (buffered ? 3 : 0)) {
                sinceCut = 0;
                cut = null;
                if (buffered) begin(events);
            }
        } else sinceCut = Math.min(sinceCut + 1, 99);
        if (guarding) guardTime++;
        else if (guardHeld && cut == null && broken == 0 && !(school == School.COLOSSUS && stepTime < Colossus.THROW)) {
            guarding = true;
            // tapping the button over and over does not keep the deflecting moment open
            guardTime = sinceGuard < 8 ? 50 : 0;
            events.guard(true);
        }
        if (cut == null && !guarding && sinceSpent > 15) ki = Math.min(100, ki + 1.1f);
    }
}
