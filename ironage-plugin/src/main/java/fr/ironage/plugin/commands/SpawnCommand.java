package fr.ironage.plugin.commands;

import fr.ironage.plugin.IronAgePlugin;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * /spawn : teleporte immediatement le joueur aux coordonnees de spawn (0 80 0 par defaut, au centre du
 * bloc ; monde, X, Y et Z reglables dans config.yml : spawn-world, spawn-x, spawn-y, spawn-z). Sans
 * "spawn-world", c'est le monde principal du serveur. Utilisable par tous les joueurs.
 */
public final class SpawnCommand implements CommandExecutor {

    private final IronAgePlugin plugin;

    public SpawnCommand(IronAgePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatColor.RED + "Cette commande doit etre executee par un joueur.");
            return true;
        }

        String worldName = plugin.getConfig().getString("spawn-world", "");
        World world = (worldName == null || worldName.isEmpty()) ? Bukkit.getWorlds().get(0) : Bukkit.getWorld(worldName);
        if (world == null) {
            player.sendMessage(ChatColor.RED + "Monde de spawn introuvable : " + worldName
                    + " (verifie spawn-world dans config.yml).");
            return true;
        }

        double x = plugin.getConfig().getDouble("spawn-x", 0.5);
        double y = plugin.getConfig().getDouble("spawn-y", 80.0);
        double z = plugin.getConfig().getDouble("spawn-z", 0.5);

        Location current = player.getLocation();
        player.teleport(new Location(world, x, y, z, current.getYaw(), current.getPitch()));
        player.sendMessage(ChatColor.AQUA + "Teleporte au spawn.");
        return true;
    }
}
