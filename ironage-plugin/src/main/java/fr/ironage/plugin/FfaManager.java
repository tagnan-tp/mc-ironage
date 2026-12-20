package fr.ironage.plugin;

import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Etat du mode FFA (/ironffa) : mode actif ou non, joueurs "elimines" (morts depuis le debut de la
 * manche : ils ne peuvent plus pvp), et dernier attaquant de chaque joueur (pour le vol a la mort).
 * L'etat (actif + elimines) est sauvegarde dans ffa-state.yml ; les derniers coups restent en memoire.
 */
public final class FfaManager {

    private record Hit(UUID attacker, long timeMillis) {
    }

    private final IronAgePlugin plugin;
    private final File file;
    private final Set<UUID> eliminated = new HashSet<>();
    private final Map<UUID, Hit> lastHits = new HashMap<>();
    private boolean enabled;

    public FfaManager(IronAgePlugin plugin) {
        this.plugin = plugin;
        if (!plugin.getDataFolder().exists()) {
            plugin.getDataFolder().mkdirs();
        }
        this.file = new File(plugin.getDataFolder(), "ffa-state.yml");
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        this.enabled = yaml.getBoolean("enabled", false);
        for (String raw : yaml.getStringList("eliminated")) {
            try {
                eliminated.add(UUID.fromString(raw));
            } catch (IllegalArgumentException ignored) {
                // entree invalide : ignoree
            }
        }
        // Mode passif : plus aucun joueur n'est elimine (on ressuscite ceux qui l'etaient).
        if (isPassive() && !eliminated.isEmpty()) {
            eliminated.clear();
            save();
        }
    }

    public boolean isEnabled() {
        return enabled || isPassive();
    }

    /** Mode passif : le FFA est actif EN PERMANENCE (cle ffa-passive de config.yml : conservee apres un redemarrage ou une mise a jour). */
    public boolean isPassive() {
        return plugin.getConfig().getBoolean("ffa-passive", false);
    }

    public void setPassive(boolean passive) {
        plugin.getConfig().set("ffa-passive", passive);
        plugin.saveConfig();
        // Activer le passif ressuscite d'un coup tous les joueurs elimines.
        if (passive && !eliminated.isEmpty()) {
            eliminated.clear();
            save();
        }
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        save();
    }

    /** En mode passif, personne n'est jamais elimine. */
    public boolean isEliminated(UUID id) {
        return !isPassive() && eliminated.contains(id);
    }

    public void eliminate(UUID id) {
        if (isPassive()) {
            return;
        }
        if (eliminated.add(id)) {
            save();
        }
    }

    /** Retourne true si le joueur etait elimine. */
    public boolean revive(UUID id) {
        boolean removed = eliminated.remove(id);
        if (removed) {
            save();
        }
        return removed;
    }

    public void reset() {
        eliminated.clear();
        lastHits.clear();
        save();
    }

    public Set<UUID> getEliminated() {
        return new HashSet<>(eliminated);
    }

    public void recordHit(UUID victim, UUID attacker) {
        lastHits.put(victim, new Hit(attacker, System.currentTimeMillis()));
    }

    /** Dernier joueur ayant frappe la victime dans la fenetre de temps configuree, sinon null. */
    public UUID getRecentAttacker(UUID victim) {
        Hit hit = lastHits.get(victim);
        if (hit == null) {
            return null;
        }
        long windowMillis = Math.max(1, plugin.getConfig().getInt("ffa-attacker-window-seconds", 30)) * 1000L;
        if (System.currentTimeMillis() - hit.timeMillis() > windowMillis) {
            return null;
        }
        return hit.attacker();
    }

    public void forgetHit(UUID victim) {
        lastHits.remove(victim);
    }

    private void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("enabled", enabled);
        List<String> ids = new ArrayList<>();
        for (UUID id : eliminated) {
            ids.add(id.toString());
        }
        yaml.set("eliminated", ids);
        try {
            yaml.save(file);
        } catch (IOException e) {
            plugin.getLogger().log(Level.WARNING, "Impossible de sauvegarder ffa-state.yml", e);
        }
    }
}
