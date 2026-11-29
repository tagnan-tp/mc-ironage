package fr.ironage.plugin.commands;

import fr.ironage.plugin.IronAgePlugin;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;

import java.util.ArrayList;
import java.util.List;

/**
 * /jumpmace : reglages du cooldown des masses (voir JumpMaceListener). Reserve aux OP et a la console.
 * - /jumpmace status | on | off ;
 * - /jumpmace cooldown &lt;secondes&gt; : cooldown des masses normales ;
 * - /jumpmace windburst &lt;secondes&gt; : cooldown quand le coup est donne avec une masse Wind Burst.
 * 0 = pas de cooldown pour ce type de masse.
 */
public final class JumpMaceCommand implements TabExecutor {

    private static final double MAX_SECONDS = 3600.0;

    private final IronAgePlugin plugin;

    public JumpMaceCommand(IronAgePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.isOp()) {
            sender.sendMessage(ChatColor.RED + "Cette commande est reservee aux joueurs OP.");
            return true;
        }

        if (args.length == 0 || args[0].equalsIgnoreCase("status")) {
            showStatus(sender);
            return true;
        }

        String sub = args[0].toLowerCase();
        switch (sub) {
            case "on" -> {
                plugin.getConfig().set("jumpmace-enabled", true);
                plugin.saveConfig();
                sender.sendMessage(ChatColor.GREEN + "[IronAge] JumpMace active.");
            }
            case "off" -> {
                plugin.getConfig().set("jumpmace-enabled", false);
                plugin.saveConfig();
                sender.sendMessage(ChatColor.RED + "[IronAge] JumpMace desactive.");
            }
            case "cooldown" -> setSeconds(sender, args, "jumpmace-cooldown-seconds", "masses normales");
            case "windburst" -> setSeconds(sender, args, "jumpmace-windburst-cooldown-seconds", "masses Wind Burst");
            default -> sender.sendMessage("[IronAge] Usage : /jumpmace [status|on|off|cooldown <secondes>|windburst <secondes>]");
        }
        return true;
    }

    private void showStatus(CommandSender sender) {
        sender.sendMessage(ChatColor.AQUA + "[IronAge] JumpMace : "
                + (plugin.getConfig().getBoolean("jumpmace-enabled", true) ? "ACTIF" : "inactif"));
        sender.sendMessage(ChatColor.GRAY + "Cooldown masses normales : "
                + plugin.getConfig().getDouble("jumpmace-cooldown-seconds", 5.0) + " s | masse Wind Burst : "
                + plugin.getConfig().getDouble("jumpmace-windburst-cooldown-seconds", 10.0) + " s");
    }

    private void setSeconds(CommandSender sender, String[] args, String key, String label) {
        if (args.length != 2) {
            sender.sendMessage("[IronAge] Usage : /jumpmace " + args[0].toLowerCase() + " <secondes> (0 = aucun cooldown)");
            return;
        }
        double seconds;
        try {
            seconds = Double.parseDouble(args[1].replace(',', '.'));
        } catch (NumberFormatException e) {
            sender.sendMessage(ChatColor.RED + "Valeur invalide : " + args[1]);
            return;
        }
        if (Double.isNaN(seconds) || seconds < 0 || seconds > MAX_SECONDS) {
            sender.sendMessage(ChatColor.RED + "La duree doit etre entre 0 et " + (int) MAX_SECONDS + " secondes.");
            return;
        }
        plugin.getConfig().set(key, seconds);
        plugin.saveConfig();
        sender.sendMessage(ChatColor.GREEN + "[IronAge] Cooldown des " + label + " : " + seconds + " s.");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> result = new ArrayList<>();
        if (!sender.isOp()) {
            return result;
        }
        if (args.length == 1) {
            for (String option : List.of("status", "on", "off", "cooldown", "windburst")) {
                if (option.startsWith(args[0].toLowerCase())) {
                    result.add(option);
                }
            }
        } else if (args.length == 2 && (args[0].equalsIgnoreCase("cooldown") || args[0].equalsIgnoreCase("windburst"))) {
            for (String option : List.of("0", "3", "5", "10", "15")) {
                if (option.startsWith(args[1])) {
                    result.add(option);
                }
            }
        }
        return result;
    }
}
