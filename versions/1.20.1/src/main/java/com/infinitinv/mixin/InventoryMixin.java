//? if>=1.20 {
package com.infinitinv.mixin;

import com.infinitinv.network.InfinitInvNet;
import com.infinitinv.storage.IExtendedStorageHolder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Routes item pickup (and /give) into the store.
 *
 * <p>The vanilla main-inventory slots 9-35 are replaced by the store and are
 * invisible, but {@link Inventory#add} still fills them, so picked-up items
 * would be stranded. On the server the hotbar is filled first and everything
 * else goes into the unbounded store.
 */
@Mixin(Inventory.class)
public abstract class InventoryMixin {

    @Inject(method = "add(Lnet/minecraft/world/item/ItemStack;)Z", at = @At("HEAD"), cancellable = true)
    private void infinitinv$redirectAdd(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        Inventory self = (Inventory) (Object) this;
        if (!(self.player instanceof ServerPlayer player)) {
            return;
        }
        if (stack == null || stack.isEmpty()) {
            cir.setReturnValue(false);
            return;
        }
        for (int i = 0; i < 9 && !stack.isEmpty(); i++) {
            ItemStack existing = self.getItem(i);
            if (!existing.isEmpty() && ItemStack.isSameItemSameTags(existing, stack)
                && existing.getCount() < existing.getMaxStackSize()) {
                int move = Math.min(existing.getMaxStackSize() - existing.getCount(), stack.getCount());
                existing.grow(move);
                stack.shrink(move);
                self.setItem(i, existing);
            }
        }
        for (int i = 0; i < 9 && !stack.isEmpty(); i++) {
            if (self.getItem(i).isEmpty()) {
                self.setItem(i, stack.split(Math.min(stack.getCount(), stack.getMaxStackSize())));
            }
        }
        if (!stack.isEmpty()) {
            ((IExtendedStorageHolder) player).infinitinv$getExtendedStorage().add(stack);
            InfinitInvNet.sendSnapshotTo(player);
        }
        self.setChanged();
        player.inventoryMenu.broadcastChanges();
        if (player.containerMenu != player.inventoryMenu) {
            player.containerMenu.broadcastChanges();
        }
        cir.setReturnValue(true);
    }
}
//? }