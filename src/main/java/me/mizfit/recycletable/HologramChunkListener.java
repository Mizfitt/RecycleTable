package me.mizfit.recycletable;

import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;

import java.util.List;

/**
 * Hologram stands are not saved with the world, so they vanish whenever a
 * table's chunk unloads (including on restart). This brings them back when
 * the chunk loads again.
 */
public class HologramChunkListener implements Listener {

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent e) {
        List<String> keys = TablePersistence.getKeysInChunk(e.getChunk());
        if (keys.isEmpty()) return;
        // Spawn a tick later; adding entities during the load event itself is unreliable
        Bukkit.getScheduler().runTask(RecycleTable.getInstance(), () -> {
            for (String key : keys) HologramManager.ensureHologram(key);
        });
    }

    @EventHandler
    public void onChunkUnload(ChunkUnloadEvent e) {
        for (String key : TablePersistence.getKeysInChunk(e.getChunk())) HologramManager.despawn(key);
    }
}
