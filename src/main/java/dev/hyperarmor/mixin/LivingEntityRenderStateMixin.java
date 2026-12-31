package dev.hyperarmor.mixin;

import dev.hyperarmor.client.HeldStacks;
import dev.hyperarmor.client.Motion;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(LivingEntityRenderState.class)
public abstract class LivingEntityRenderStateMixin implements HeldStacks {
    @Unique private ItemStack hyperarmor$rightStack = ItemStack.EMPTY, hyperarmor$leftStack = ItemStack.EMPTY;

    @Unique private Motion hyperarmor$motion;

    @Override public Motion hyperarmor$motion() { return hyperarmor$motion; }
    @Override public void hyperarmor$move(Motion motion) { hyperarmor$motion = motion; }
    @Override public ItemStack hyperarmor$right() { return hyperarmor$rightStack; }
    @Override public ItemStack hyperarmor$left() { return hyperarmor$leftStack; }

    @Override
    public void hyperarmor$set(ItemStack right, ItemStack left) {
        hyperarmor$rightStack = right;
        hyperarmor$leftStack = left;
    }
}
