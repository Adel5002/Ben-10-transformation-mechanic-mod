package dev.alienshift.item;

import dev.alienshift.server.ShiftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** The wrist device. Use: transform / revert. Sneak + use: next form. Works from anywhere in the inventory via keys. */
public class ShiftDeviceItem extends Item {
    public ShiftDeviceItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp) {
            if (player.isShiftKeyDown()) {
                ShiftServer.cycle(sp, 1);
            } else {
                ShiftServer.toggle(sp);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }
}
