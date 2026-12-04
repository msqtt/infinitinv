package com.infinitinv.event;

import com.infinitinv.network.InfinitInvNet;
import com.infinitinv.storage.IExtendedStorageHolder;
import com.infinitinv.storage.StorageIO;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;

/**
 * Server side events of the infinite inventory.
 *
 * <p>The client mirror starts empty, so the authoritative store has to be
 * pushed whenever the client player is (re)created: login, respawn and
 * dimension changes. Without this the 27 main slots look empty until the
 * player performs an action.
 */
public class ServerEvents {

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        sendSnapshot(event);
    }

    @SubscribeEvent
    public void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        sendSnapshot(event);
    }

    @SubscribeEvent
    public void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        sendSnapshot(event);
    }

    /**
     * Respawn and dimension travel build a brand new player entity; the store
     * lives in a mixin field that vanilla does not copy, so without this the
     * whole inventory would vanish on death.
     */
    @SubscribeEvent
    public void onPlayerClone(net.minecraftforge.event.entity.player.PlayerEvent.Clone event) {
        if (event.getOriginal() instanceof IExtendedStorageHolder
            && event.getEntityPlayer() instanceof IExtendedStorageHolder) {
            NBTTagCompound tag = new NBTTagCompound();
            StorageIO.write(((IExtendedStorageHolder) event.getOriginal()).infinitinv$getExtendedStorage(), tag);
            StorageIO.read(((IExtendedStorageHolder) event.getEntityPlayer()).infinitinv$getExtendedStorage(), tag);
        }
    }

    private static void sendSnapshot(PlayerEvent event) {
        if (event.player instanceof EntityPlayerMP) {
            InfinitInvNet.sendSnapshotTo((EntityPlayerMP) event.player);
        }
    }
}