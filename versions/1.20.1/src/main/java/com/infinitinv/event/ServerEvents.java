package com.infinitinv.event;

import com.infinitinv.InfiniteInv;
import com.infinitinv.network.InfinitInvNet;
import com.infinitinv.storage.IExtendedStorageHolder;
import com.infinitinv.storage.StorageIO;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Server side events of the infinite inventory. */
@Mod.EventBusSubscriber(modid = InfiniteInv.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class ServerEvents {

    /**
     * Pushes the authoritative store to the client the moment it joins, so
     * the client side mirror is filled without the player having to touch
     * anything first.
     */
    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            InfinitInvNet.sendSnapshotTo(player);
        }
    }

    /**
     * Respawn and dimension changes create a fresh client player whose mirror
     * is empty; push the store again so the inventory is never shown blank.
     */
    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            InfinitInvNet.sendSnapshotTo(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            InfinitInvNet.sendSnapshotTo(player);
        }
    }

    /**
     * Respawn and dimension travel build a brand new player entity; the store
     * lives in a mixin field that vanilla does not copy, so without this the
     * whole inventory would vanish on death.
     */
    @SubscribeEvent
    public static void onPlayerClone(PlayerEvent.Clone event) {
        if (event.getOriginal() instanceof IExtendedStorageHolder from
            && event.getEntity() instanceof IExtendedStorageHolder to) {
            CompoundTag tag = new CompoundTag();
            StorageIO.write(from.infinitinv$getExtendedStorage(), tag);
            StorageIO.read(to.infinitinv$getExtendedStorage(), tag);
        }
    }
}
