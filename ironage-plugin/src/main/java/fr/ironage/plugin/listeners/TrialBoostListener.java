package fr.ironage.plugin.listeners;

import fr.ironage.plugin.IronAgePlugin;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.BlockState;
import org.bukkit.block.TrialSpawner;
import org.bukkit.entity.EntityType;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockDispenseLootEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Bonus lies aux Trial Chambers :
 * 1) HEAVY CORE : la probabilite de heavy core dans une vault OMINOUS est multipliee (x2 par defaut) ;
 * 2) BREEZE ROD : un breeze lache plus de breeze rods (x2 par defaut) ;
 * 3) TRIAL SPAWNERS (normaux et ominous) : cooldown reduit (600 s par defaut, vanilla = 1800 s).
 */
public final class TrialBoostListener implements Listener {

    private final IronAgePlugin plugin;

    public TrialBoostListener(IronAgePlugin plugin) {
        this.plugin = plugin;
    }

    // ------------------------------------------------------------ 1) heavy core dans les vaults ominous

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onVaultLoot(BlockDispenseLootEvent event) {
        double multiplier = plugin.getConfig().getDouble("heavy-core-multiplier", 2.0);
        if (multiplier <= 1.0) {
            return;
        }
        if (!(event.getBlock().getBlockData() instanceof org.bukkit.block.data.type.Vault vaultData)
                || !vaultData.isOminous()) {
            return;
        }

        List<ItemStack> loot = event.getDispensedLoot();
        for (ItemStack item : loot) {
            if (item != null && item.getType() == Material.HEAVY_CORE) {
                return; // le vanilla en a deja donne un
            }
        }

        // P(final) = P(vanilla) + (1 - P(vanilla)) * bonus = multiplier * P(vanilla)  =>  bonus ci-dessous.
        double base = plugin.getConfig().getDouble("heavy-core-base-chance", 0.075);
        if (base <= 0.0 || base >= 1.0) {
            return;
        }
        double target = Math.min(1.0, base * multiplier);
        double bonus = (target - base) / (1.0 - base);
        if (ThreadLocalRandom.current().nextDouble() < bonus) {
            List<ItemStack> boosted = new ArrayList<>(loot);
            boosted.add(new ItemStack(Material.HEAVY_CORE));
            event.setDispensedLoot(boosted);
        }
    }

    // ------------------------------------------------------------ 2) breeze rods

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreezeDeath(EntityDeathEvent event) {
        if (event.getEntityType() != EntityType.BREEZE) {
            return;
        }
        double multiplier = plugin.getConfig().getDouble("breeze-rod-drop-multiplier", 2.0);
        if (multiplier <= 0.0 || multiplier == 1.0) {
            return;
        }
        for (ItemStack drop : event.getDrops()) {
            if (drop != null && drop.getType() == Material.BREEZE_ROD) {
                drop.setAmount(scaled(drop.getAmount(), multiplier));
            }
        }
    }

    /** amount * multiplier, la partie decimale devenant une chance d'en avoir un de plus. */
    private int scaled(int amount, double multiplier) {
        double value = amount * multiplier;
        int whole = (int) Math.floor(value);
        if (ThreadLocalRandom.current().nextDouble() < value - whole) {
            whole++;
        }
        return Math.max(1, Math.min(64, whole));
    }

    // ------------------------------------------------------------ 3) cooldown des trial spawners

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        applyToChunk(event.getChunk());
    }

    /** Appele periodiquement (voir IronAgePlugin) pour les chunks deja charges. */
    public void applyToLoadedChunks() {
        for (World world : Bukkit.getWorlds()) {
            for (Chunk chunk : world.getLoadedChunks()) {
                applyToChunk(chunk);
            }
        }
    }

    private void applyToChunk(Chunk chunk) {
        int seconds = plugin.getConfig().getInt("trial-spawner-cooldown-seconds", 600);
        if (seconds < 0) {
            return; // -1 = ne pas modifier (vanilla)
        }
        int ticks = seconds * 20;

        for (BlockState state : chunk.getTileEntities(block -> block.getType() == Material.TRIAL_SPAWNER, false)) {
            if (!(state instanceof TrialSpawner spawner)) {
                continue;
            }
            boolean changed = false;
            if (spawner.getCooldownLength() > ticks) {
                spawner.setCooldownLength(ticks);
                changed = true;
            }
            // Un spawner deja en cooldown ne doit pas attendre plus longtemps que le nouveau maximum.
            long maxEnd = chunk.getWorld().getGameTime() + ticks;
            if (spawner.getCooldownEnd() > maxEnd) {
                spawner.setCooldownEnd(maxEnd);
                changed = true;
            }
            if (changed) {
                spawner.update();
            }
        }
    }
}
