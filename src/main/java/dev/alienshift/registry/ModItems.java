package dev.alienshift.registry;

import dev.alienshift.AlienShift;
import dev.alienshift.item.ShiftDeviceItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(AlienShift.MOD_ID);

    public static final DeferredItem<ShiftDeviceItem> SHIFT_DEVICE = ITEMS.register("shift_device",
            () -> new ShiftDeviceItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));

    private ModItems() {}
}
