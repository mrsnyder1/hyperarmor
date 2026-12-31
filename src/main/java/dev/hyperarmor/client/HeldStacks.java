package dev.hyperarmor.client;

import net.minecraft.item.ItemStack;

/** Render states know item models only; the rig needs the items and how the wearer moves. Added to LivingEntityRenderState by a mixin. */
public interface HeldStacks {
    ItemStack hyperarmor$right();
    ItemStack hyperarmor$left();
    void hyperarmor$set(ItemStack right, ItemStack left);
    Motion hyperarmor$motion();
    void hyperarmor$move(Motion motion);
}
