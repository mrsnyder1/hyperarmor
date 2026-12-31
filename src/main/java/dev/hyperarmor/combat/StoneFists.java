package dev.hyperarmor.combat;

import dev.hyperarmor.Hyperarmor;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

/** The golem carries no weapon. In the whole suit and with nothing in the hand, a blow of the fist is worth one of a heavy sword. */
public final class StoneFists {
    private static final Identifier ID = Hyperarmor.id("stone_fists");
    public static final double DAMAGE = 9, SPEED = -2.4, KNOCKBACK = 1;

    private StoneFists() {}

    public static void register() { ServerTickEvents.END_SERVER_TICK.register(server -> server.getPlayerManager().getPlayerList().forEach(StoneFists::tick)); }

    public static boolean has(LivingEntity e) {
        if (!e.getMainHandStack().isEmpty()) return false;
        for (ItemStack worn : e.getArmorItems()) if (!"golem".equals(Hyperarmor.suit(worn))) return false;
        return true;
    }

    private static void tick(ServerPlayerEntity p) {
        boolean has = has(p);
        set(p, EntityAttributes.ATTACK_DAMAGE, DAMAGE, has);
        set(p, EntityAttributes.ATTACK_SPEED, SPEED, has);
        set(p, EntityAttributes.ATTACK_KNOCKBACK, KNOCKBACK, has);
    }

    private static void set(ServerPlayerEntity p, RegistryEntry<EntityAttribute> what, double by, boolean on) {
        EntityAttributeInstance a = p.getAttributeInstance(what);
        if (a == null || a.hasModifier(ID) == on) return;
        if (on) a.addTemporaryModifier(new EntityAttributeModifier(ID, by, EntityAttributeModifier.Operation.ADD_VALUE));
        else a.removeModifier(ID);
    }
}
