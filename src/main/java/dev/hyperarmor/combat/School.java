package dev.hyperarmor.combat;

import dev.hyperarmor.Hyperarmor;
import java.util.List;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.Item;

/** A way of fighting: it belongs to one whole suit and its sword. */
public enum School {
    /** Nimble and exact: turn the blow aside, step out of the way, answer. */
    SAMURAI("samurai", 25, 12, 6, .3f, 5, .2, Cut.RIPOSTE, null),
    /** Slow and not to be stopped: the guard is a wall that throws shards back, the step a charge with the shoulder. Blows given and taken load the crystal. */
    KNIGHT("knight", 30, 24, 0, .15f, 3.2f, -.25, null, Cut.SHATTER),
    /** Quick, one-handed and airborne: the step is a leap with a plunging blow at its end. Turned blows heal; hits gather light. */
    PALADIN("gold", 28, 18, 5, .4f, 5.5f, .2, Cut.ANSWER, Cut.JUDGEMENT),
    /** Slow, upright and patient. His sword feeds on blows given and taken and strikes harder for it; the step is a hand that drags somebody closer. No way out, a poor guard. */
    DREAD("black", 30, 50, 0, .5f, 2.6f, .2, null, Cut.EXECUTION),
    /** Upright and patient, behind a great shield that stops whatever comes from ahead and keeps its force; the step is a run with the shield before him. His back is open. */
    WARDEN("emerald", 30, 45, 0, 0, 2.6f, .2, null, Cut.BASTION),
    /** Cool and exact: his cuts leave splinters behind that he breaks when it suits him. The guard sends shots back; the step leaves a likeness of him standing. Little force in a single blow. */
    PRISM("quartz", 32, 60, 6, .4f, 3, .2, null, Cut.RESONANCE),
    /** He heats up as he fights: hotter, he strikes harder and burns more, and rain or water cools him down. The guard is a crust that bursts when it comes down; the step a surge that leaves the ground burning. */
    CALDERA("magma", 32, 50, 8, .3f, 3, .1, null, Cut.ERUPTION),
    /** A machine that reads whoever it fights: blows given and caught mark him, and a mark is worth a harder stroke. The step goes straight through somebody. All of it runs on the same power, and too much of it overheats him. */
    ZERO("cyborg", 30, 12, 6, .3f, 2.5f, .1, null, Cut.ZERO_HOUR),
    /** Stone, and no weapon but his fists: slow, not to be pushed about, and every blow he takes makes his own heavier. The step tears a boulder out of the ground and throws it. No dodge, and nothing in his way of standing stops an arrow. */
    COLOSSUS("golem", 30, 70, 0, .25f, 2.2f, -.1, null, Cut.QUAKE);

    public final String suit;
    /** What a step costs, the ticks until the next one, and those in which nothing touches you. */
    public final int stepCost, stepPause, stepSafe;
    /** Share of a blocked blow that comes through; spirit it costs per point; how far round the guard reaches (cosine). */
    public final float through, cost;
    public final double front;
    /** The stroke after a deflected blow, and the one a full charge pays for; null where there is none. */
    public final Cut answer, finisher;

    School(String suit, int stepCost, int stepPause, int stepSafe, float through, float cost, double front, Cut answer, Cut finisher) {
        this.suit = suit;
        this.stepCost = stepCost;
        this.stepPause = stepPause;
        this.stepSafe = stepSafe;
        this.through = through;
        this.cost = cost;
        this.front = front;
        this.answer = answer;
        this.finisher = finisher;
    }

    public List<Stance> stances() { return java.util.Arrays.stream(Stance.values()).filter(s -> s.school == this).toList(); }

    /** The way this figure can fight just now, null without the whole suit, its sword in the right hand and nothing in the left; the emerald knight wants his shield there. */
    public static School of(LivingEntity e) {
        Item sword = e.getMainHandStack().getItem();
        School s = e.getMainHandStack().isEmpty() ? COLOSSUS : sword == Hyperarmor.KATANA ? SAMURAI : sword == Hyperarmor.GREATSWORD ? KNIGHT : sword == Hyperarmor.LONGSWORD ? PALADIN : sword == Hyperarmor.DREAD_SWORD ? DREAD : sword == Hyperarmor.EMERALD_SWORD ? WARDEN : sword == Hyperarmor.QUARTZ_SWORD ? PRISM : sword == Hyperarmor.MAGMA_SWORD ? CALDERA : sword == Hyperarmor.CYBER_KATANA ? ZERO : null;
        if (s == null || !(s == WARDEN ? Hyperarmor.isShield(e.getOffHandStack()) : e.getOffHandStack().isEmpty()) || e.isSpectator() || !e.isAlive() || e.isGliding() || e.isSwimming()) return null;
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET})
            if (!s.suit.equals(Hyperarmor.suit(e.getEquippedStack(slot)))) return null;
        return s;
    }
}
