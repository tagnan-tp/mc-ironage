package fr.ironage.plugin.listeners;

import fr.ironage.plugin.FfaManager;
import fr.ironage.plugin.IronAgePlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Mode FFA (/ironffa). Quand il est actif :
 * - (sauf en mode PASSIF, ou personne n'est jamais elimine) un joueur qui MEURT est "elimine" : il ne peut plus pvp (ni frapper un joueur, ni etre frappe par
 *   un joueur, voir ffa-eliminated-protected) tant que l'admin ne le fait pas revenir (/ironffa revive|reset) ;
 * - il GARDE son inventaire (rien ne tombe au sol), SAUF que le dernier joueur qui l'a frappe (dans les
 *   ffa-attacker-window-seconds dernieres secondes) peut choisir ffa-steal-count objets (2 par defaut) a lui voler,
 *   via un menu coffre.
 * <p>
 * Anti-duplication : le menu ne contient que des COPIES d'affichage ; tous les clics y sont annules, seul ce
 * code deplace un objet (retire du joueur vole, puis donne au voleur, en une seule operation).
 */
public final class FfaListener implements Listener {

    private static final int INFO_SLOT = 49;
    private static final int LAST_ITEM_SLOT = 40;

    private static final class StealHolder implements InventoryHolder {
        private Inventory inventory;

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private static final class StealSession {
        private final UUID victimId;
        private final Set<Integer> taken = new HashSet<>();
        private int remaining;

        private StealSession(UUID victimId, int remaining) {
            this.victimId = victimId;
            this.remaining = remaining;
        }
    }

    private final IronAgePlugin plugin;
    private final FfaManager ffa;
    private final Map<UUID, StealSession> sessions = new HashMap<>();

    public FfaListener(IronAgePlugin plugin, FfaManager ffa) {
        this.plugin = plugin;
        this.ffa = ffa;
    }

    private Player resolvePlayer(Entity damager) {
        if (damager instanceof Player player) {
            return player;
        }
        if (damager instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter) {
            return shooter;
        }
        return null;
    }

    // ---------------------------------------------------------------- PvP des elimines

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        if (!ffa.isEnabled() || !(event.getEntity() instanceof Player victim)) {
            return;
        }
        Player attacker = resolvePlayer(event.getDamager());
        if (attacker == null || attacker.equals(victim)) {
            return;
        }

        if (ffa.isEliminated(attacker.getUniqueId())) {
            event.setCancelled(true);
            attacker.sendActionBar(Component.text("Tu es elimine : tu ne peux plus pvp.", NamedTextColor.RED));
            return;
        }
        if (ffa.isEliminated(victim.getUniqueId())
                && plugin.getConfig().getBoolean("ffa-eliminated-protected", true)) {
            event.setCancelled(true);
            attacker.sendActionBar(Component.text("Ce joueur est elimine : il ne peut plus etre attaque.",
                    NamedTextColor.RED));
        }
    }

    /** Memorise le dernier joueur qui a frappe chaque victime (seulement les coups qui passent). */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamageRecord(EntityDamageByEntityEvent event) {
        if (!ffa.isEnabled() || !(event.getEntity() instanceof Player victim)) {
            return;
        }
        Player attacker = resolvePlayer(event.getDamager());
        if (attacker != null && !attacker.equals(victim)) {
            ffa.recordHit(victim.getUniqueId(), attacker.getUniqueId());
        }
    }

    // ---------------------------------------------------------------- mort + vol

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(PlayerDeathEvent event) {
        if (!ffa.isEnabled()) {
            return;
        }
        Player victim = event.getEntity();
        UUID victimId = victim.getUniqueId();

        UUID thiefId = ffa.getRecentAttacker(victimId);
        ffa.forgetHit(victimId);
        ffa.eliminate(victimId);

        // La victime garde tout : seuls les objets choisis par le voleur lui seront retires.
        event.setKeepInventory(true);
        event.setKeepLevel(true);
        event.getDrops().clear();
        event.setDroppedExp(0);

        if (ffa.isPassive()) {
            victim.sendMessage(ChatColor.RED + "Tu es mort : ton dernier attaquant peut te voler des objets (mode FFA passif).");
        } else {
            victim.sendMessage(ChatColor.RED + "Tu es mort : tu ne peux plus pvp (mode FFA).");
        }

        if (thiefId == null || ffa.isEliminated(thiefId)) {
            return;
        }
        Player thief = Bukkit.getPlayer(thiefId);
        if (thief == null || !thief.isOnline()) {
            return;
        }
        int count = Math.max(1, plugin.getConfig().getInt("ffa-steal-count", 2));
        Bukkit.getScheduler().runTask(plugin, () -> openStealGui(thief, victim, count));
    }

    private void openStealGui(Player thief, Player victim, int count) {
        if (!thief.isOnline() || !victim.isOnline()) {
            return;
        }

        StealHolder holder = new StealHolder();
        Inventory gui = Bukkit.createInventory(holder, 54,
                Component.text("Vole " + count + " objet(s) a " + victim.getName()));
        holder.inventory = gui;

        PlayerInventory victimInventory = victim.getInventory();
        for (int slot = 0; slot <= LAST_ITEM_SLOT; slot++) {
            ItemStack item = victimInventory.getItem(slot);
            if (item != null && item.getType() != Material.AIR) {
                gui.setItem(slot, item.clone());
            }
        }
        for (int slot = LAST_ITEM_SLOT + 1; slot < 54; slot++) {
            gui.setItem(slot, named(Material.GRAY_STAINED_GLASS_PANE, " "));
        }
        gui.setItem(INFO_SLOT, infoItem(count));

        sessions.put(thief.getUniqueId(), new StealSession(victim.getUniqueId(), count));
        thief.sendMessage(ChatColor.AQUA + "Tu peux voler " + count + " objet(s) a " + victim.getName()
                + " : clique dessus dans le menu.");
        thief.openInventory(gui);
    }

    private ItemStack named(Material material, String name) {
        ItemStack item = new ItemStack(material);
        item.editMeta(meta -> meta.setDisplayName(name));
        return item;
    }

    private ItemStack infoItem(int remaining) {
        return named(Material.PAPER, "\u00A7eIl te reste " + remaining + " objet(s) a voler");
    }

    // ---------------------------------------------------------------- menu de vol

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onClick(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder() instanceof StealHolder)) {
            return;
        }
        // Aucun deplacement libre : pas de duplication possible.
        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player thief)) {
            return;
        }
        int slot = event.getRawSlot();
        if (slot < 0 || slot > LAST_ITEM_SLOT) {
            return;
        }

        StealSession session = sessions.get(thief.getUniqueId());
        if (session == null) {
            thief.closeInventory();
            return;
        }
        ItemStack shown = top.getItem(slot);
        if (shown == null || shown.getType() == Material.AIR || session.taken.contains(slot)) {
            return;
        }

        Player victim = Bukkit.getPlayer(session.victimId);
        if (victim == null || !victim.isOnline()) {
            thief.sendMessage(ChatColor.RED + "La cible s'est deconnectee.");
            thief.closeInventory();
            return;
        }

        PlayerInventory victimInventory = victim.getInventory();
        ItemStack real = victimInventory.getItem(slot);
        if (real == null || !real.isSimilar(shown) || real.getAmount() != shown.getAmount()) {
            top.setItem(slot, null);
            thief.sendMessage(ChatColor.RED + "Cet objet n'est plus la.");
            return;
        }

        // Un seul transfert, atomique : retire chez la victime, donne au voleur.
        ItemStack stolen = real.clone();
        victimInventory.setItem(slot, null);
        var leftover = thief.getInventory().addItem(stolen);
        if (!leftover.isEmpty()) {
            leftover.values().forEach(remaining ->
                    thief.getWorld().dropItemNaturally(thief.getLocation(), remaining));
        }

        session.taken.add(slot);
        session.remaining--;
        top.setItem(slot, named(Material.RED_STAINED_GLASS_PANE, "\u00A7cDeja vole"));
        thief.sendMessage(ChatColor.GREEN + "Objet vole !");

        if (session.remaining <= 0) {
            thief.closeInventory();
        } else {
            top.setItem(INFO_SLOT, infoItem(session.remaining));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof StealHolder) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof StealHolder
                && event.getPlayer() instanceof Player player) {
            sessions.remove(player.getUniqueId());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID quitting = event.getPlayer().getUniqueId();
        sessions.remove(quitting);
        for (Map.Entry<UUID, StealSession> entry : new ArrayList<>(sessions.entrySet())) {
            if (entry.getValue().victimId.equals(quitting)) {
                sessions.remove(entry.getKey());
                Player thief = Bukkit.getPlayer(entry.getKey());
                if (thief != null) {
                    thief.sendMessage(ChatColor.RED + "La cible s'est deconnectee.");
                    thief.closeInventory();
                }
            }
        }
    }
}
