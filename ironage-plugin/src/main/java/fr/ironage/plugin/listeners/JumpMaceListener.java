package fr.ironage.plugin.listeners;

import fr.ironage.plugin.DiamondItems;
import fr.ironage.plugin.IronAgePlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * JumpMace : apres un coup de masse, un cooldown (reglable) est applique a TOUTES les masses de
 * l'inventaire au moment ou le joueur retouche le sol. Le cooldown s'affiche comme celui des ender
 * pearls (voile gris sur l'objet) ; la duree est celle de la masse utilisee pour frapper :
 * "jumpmace-windburst-cooldown-seconds" si elle porte Wind Burst, sinon "jumpmace-cooldown-seconds".
 * <p>
 * Un cooldown d'objet n'empeche pas, a lui seul, de frapper avec : tant qu'il est actif, ce listener
 * annule donc aussi les coups de masse. Reglages : /jumpmace (OP/console), ou config.yml.
 * <p>
 * Detection du retour au sol (corrige un faux declenchement avec Wind Burst) : juste apres un coup,
 * l'indicateur "au sol" du joueur peut encore etre a vrai alors que Wind Burst le projette deja en l'air.
 * On exige donc d'abord de le VOIR decoller (plus au sol, ou monte d'au moins 0,25 bloc), puis de le voir
 * redescendre au sol. Un joueur qui ne decolle jamais (coup donne au sol) recoit le cooldown apres un court delai.
 */
public final class JumpMaceListener implements Listener {

    /** Au bout de ce delai sans toucher le sol (elytres, vol...), le cooldown est applique quand meme. */
    private static final long MAX_PENDING_MILLIS = 15_000L;
    /** Delai (en ticks) apres lequel un joueur qui n'a jamais decolle est considere comme "deja au sol". */
    private static final int NO_LAUNCH_GRACE_TICKS = 15;

    private static final class Pending {
        private final boolean windBurst;
        private final long startMillis;
        private final double hitY;
        private double lastY;
        private boolean airborne;
        private int ticks;

        private Pending(boolean windBurst, double hitY) {
            this.windBurst = windBurst;
            this.startMillis = System.currentTimeMillis();
            this.hitY = hitY;
            this.lastY = hitY;
        }
    }

    private final IronAgePlugin plugin;
    private final Map<UUID, Pending> pending = new HashMap<>();

    public JumpMaceListener(IronAgePlugin plugin) {
        this.plugin = plugin;
    }

    private boolean enabled() {
        return plugin.getConfig().getBoolean("jumpmace-enabled", true);
    }

    /** Pas de coup de masse tant que le cooldown est actif. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHitCheck(EntityDamageByEntityEvent event) {
        if (!enabled() || !(event.getDamager() instanceof Player player)) {
            return;
        }
        if (player.getInventory().getItemInMainHand().getType() != Material.MACE) {
            return;
        }
        int remaining = player.getCooldown(Material.MACE);
        if (remaining > 0) {
            event.setCancelled(true);
            player.sendActionBar(Component.text(
                    "Masse en recharge : " + String.format("%.1f", remaining / 20.0) + " s", NamedTextColor.RED));
        }
    }

    /** Un coup de masse qui passe : le cooldown sera applique au retour au sol. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHitMark(EntityDamageByEntityEvent event) {
        if (!enabled() || !(event.getDamager() instanceof Player player) || !(event.getEntity() instanceof LivingEntity)) {
            return;
        }
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (hand.getType() != Material.MACE) {
            return;
        }
        pending.put(player.getUniqueId(),
                new Pending(DiamondItems.isWindBurstMace(hand), player.getLocation().getY()));
    }

    /** Appele a chaque tick (voir IronAgePlugin) : applique le cooldown aux joueurs qui ont retouche le sol. */
    public void tick() {
        if (pending.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        for (Map.Entry<UUID, Pending> entry : new ArrayList<>(pending.entrySet())) {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player == null || !player.isOnline()) {
                pending.remove(entry.getKey());
                continue;
            }

            Pending state = entry.getValue();
            state.ticks++;

            double y = player.getLocation().getY();
            boolean onGround = player.isOnGround();
            boolean rising = y > state.lastY + 0.02;
            state.lastY = y;

            // Le joueur a-t-il quitte le sol depuis le coup ? (l'indicateur "au sol" peut etre en retard,
            // d'ou le test de hauteur en plus)
            if (!onGround || y > state.hitY + 0.25) {
                state.airborne = true;
            }

            boolean landed = state.airborne && onGround && !rising;
            boolean inFluid = state.airborne && (player.isInWater() || player.isClimbing());
            boolean neverLeftGround = !state.airborne && state.ticks >= NO_LAUNCH_GRACE_TICKS;
            boolean timedOut = now - state.startMillis > MAX_PENDING_MILLIS;

            if (landed || inFluid || neverLeftGround || timedOut) {
                pending.remove(entry.getKey());
                applyCooldown(player, state.windBurst);
            }
        }
    }

    private void applyCooldown(Player player, boolean windBurst) {
        double seconds = windBurst
                ? plugin.getConfig().getDouble("jumpmace-windburst-cooldown-seconds", 10.0)
                : plugin.getConfig().getDouble("jumpmace-cooldown-seconds", 5.0);
        int ticks = (int) Math.round(seconds * 20.0);
        if (ticks > 0) {
            // Un cooldown d'objet porte sur le TYPE d'objet : toutes les masses de l'inventaire sont concernees.
            player.setCooldown(Material.MACE, ticks);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        pending.remove(event.getPlayer().getUniqueId());
    }
}
