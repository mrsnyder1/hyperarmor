package dev.hyperarmor.combat;

import java.util.function.BooleanSupplier;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.SwordItem;
import net.minecraft.item.ToolMaterial;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.world.World;

/** A sword that raises a guard when its bearer wears the whole suit it belongs to. */
public final class KatanaItem extends SwordItem {
    /** Raises the local player's guard; set by the client. */
    public static BooleanSupplier raiseGuard = () -> false;

    public KatanaItem(ToolMaterial material, float damage, float speed, Settings settings) { super(material, damage, speed, settings); }

    @Override
    public ActionResult use(World world, PlayerEntity user, Hand hand) {
        if (hand != Hand.MAIN_HAND || School.of(user) == null) return ActionResult.PASS;
        return !world.isClient || raiseGuard.getAsBoolean() ? ActionResult.CONSUME : ActionResult.PASS;
    }
}
