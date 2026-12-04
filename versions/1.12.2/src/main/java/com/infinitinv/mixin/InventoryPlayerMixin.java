package com.infinitinv.mixin;

import com.infinitinv.network.InfinitInvNet;
import com.infinitinv.storage.IExtendedStorageHolder;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Routes item pickup (and /give) into the store.
 *
 * <p>The vanilla main-inventory slots 9-35 are replaced by the store and are
 * invisible, but {@link InventoryPlayer#addItemStackToInventory} still fills
 * them, so picked-up items would be stranded. On the server the hotbar is
 * filled first and everything else goes into the unbounded store.
 */
@Mixin(InventoryPlayer.class)
public abstract class InventoryPlayerMixin {

    @Inject(method = "addItemStackToInventory(Lnet/minecraft/item/ItemStack;)Z", at = @At("HEAD"), cancellable = true)
    private void infinitinv$redirectAdd(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        InventoryPlayer self = (InventoryPlayer) (Object) this;
        if (!(self.player instanceof EntityPlayerMP)) {
            return;
        }
        EntityPlayerMP player = (EntityPlayerMP) self.player;
        if (stack == null || stack.isEmpty()) {
            cir.setReturnValue(false);
            return;
        }
        for (int i = 0; i < 9 && !stack.isEmpty(); i++) {
            ItemStack existing = self.getStackInSlot(i);
            if (!existing.isEmpty() && ItemStack.areItemsEqual(existing, stack)
                && ItemStack.areItemStackTagsEqual(existing, stack)
                && existing.getCount() < existing.getMaxStackSize()) {
                int move = Math.min(existing.getMaxStackSize() - existing.getCount(), stack.getCount());
                existing.grow(move);
                stack.shrink(move);
                self.setInventorySlotContents(i, existing);
            }
        }
        for (int i = 0; i < 9 && !stack.isEmpty(); i++) {
            if (self.getStackInSlot(i).isEmpty()) {
                self.setInventorySlotContents(i,
                    stack.splitStack(Math.min(stack.getCount(), stack.getMaxStackSize())));
            }
        }
        if (!stack.isEmpty()) {
            ((IExtendedStorageHolder) player).infinitinv$getExtendedStorage().add(stack);
            InfinitInvNet.sendSnapshotTo(player);
        }
        self.markDirty();
        if (player.openContainer != null) {
            player.openContainer.detectAndSendChanges();
        }
        cir.setReturnValue(true);
    }
}