package fr.ironage.plugin.commands;

import fr.ironage.plugin.FfaManager;
import fr.ironage.plugin.IronAgePlugin;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * /ironffa : controle du mode FFA (voir FfaListener). Reserve aux OP et a la console.
 * - /ironffa              : active/desactive le mode ;
 * - /ironffa on | off     : force l'etat ;
 * - /ironffa status       : etat, eliminés, reglages ;
 * - /ironffa revive <joueur> : un joueur elimine peut de nouveau pvp ;
 * - /ironffa reset        : tous les joueurs peuvent de nouveau pvp ;
 * - /ironffa steal <n>    : nombre d'objets que le dernier attaquant peut voler (1 a 10).
 */
public final class IronFfaCommand implements TabExecutor {

    private final IronAgePlugin plugin;
    private final FfaManager ffa;

    public IronFfaCommand(IronAgePlugin plugin, FfaManager ffa) {
        this.plugin = plugin;
        this.ffa = ffa;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.isOp()) {
            sender.sendMessage(ChatColor.RED + "Cette commande est reservee aux joueurs OP.");
            return true;
        }

        if (args.length == 0) {
            if (ffa.isPassive()) {
                sender.sendMessage(ChatColor.RED + "[IronAge] Mode passif actif : le FFA est active en permanence. Utilise d'abord /ironffa passive off.");
                return true;
            }
            ffa.setEnabled(!ffa.isEnabled());
            announceState(sender);
            return true;
        }

        String sub = args[0].toLowerCase();
        switch (sub) {
            case "on" -> {
                ffa.setEnabled(true);
                announceState(sender);
            }
            case "off" -> {
                if (ffa.isPassive()) {
                    sender.sendMessage(ChatColor.RED + "[IronAge] Mode passif actif : le FFA est active en permanence. Utilise d'abord /ironffa passive off.");
                } else {
                    ffa.setEnabled(false);
                    announceState(sender);
                }
            }
            case "status" -> showStatus(sender);
            case "reset" -> {
                ffa.reset();
                sender.sendMessage(ChatColor.GREEN + "[IronAge] Tous les joueurs peuvent de nouveau pvp (liste des elimines videe).");
            }
            case "revive" -> revive(sender, args);
            case "steal" -> setStealCount(sender, args);
            case "passive" -> setPassive(sender, args);
            default -> sender.sendMessage("[IronAge] Usage : /ironffa [on|off|status|reset|revive <joueur>|steal <n>|passive [on|off]]");
        }
        return true;
    }

    private void announceState(CommandSender sender) {
        sender.sendMessage((ffa.isEnabled() ? ChatColor.GREEN + "[IronAge] Mode FFA ACTIVE : " : ChatColor.RED + "[IronAge] Mode FFA DESACTIVE.")
                + (ffa.isEnabled() ? ChatColor.WHITE + "un joueur qui meurt ne peut plus pvp, et son dernier attaquant lui vole "
                + plugin.getConfig().getInt("ffa-steal-count", 2) + " objet(s)." : ""));
    }

    private void showStatus(CommandSender sender) {
        sender.sendMessage(ChatColor.AQUA + "[IronAge] Mode FFA : " + (ffa.isEnabled() ? "ACTIF" : "inactif") + (ffa.isPassive() ? " (PASSIF : permanent)" : ""));
        sender.sendMessage(ChatColor.GRAY + "Objets voles par kill : " + plugin.getConfig().getInt("ffa-steal-count", 2)
                + " | fenetre du dernier coup : " + plugin.getConfig().getInt("ffa-attacker-window-seconds", 30) + " s"
                + " | elimines proteges : " + plugin.getConfig().getBoolean("ffa-eliminated-protected", true));
        List<String> names = new ArrayList<>();
        for (UUID id : ffa.getEliminated()) {
            OfflinePlayer offline = Bukkit.getOfflinePlayer(id);
            names.add(offline.getName() != null ? offline.getName() : id.toString().substring(0, 8));
        }
        sender.sendMessage(ChatColor.GRAY + "Elimines (" + names.size() + ") : "
                + (names.isEmpty() ? "(aucun)" : String.join(", ", names)));
    }

    private void setPassive(CommandSender sender, String[] args) {
        boolean value;
        if (args.length == 1) {
            value = !ffa.isPassive();
        } else if (args[1].equalsIgnoreCase("on")) {
            value = true;
        } else if (args[1].equalsIgnoreCase("off")) {
            value = false;
        } else {
            sender.sendMessage("[IronAge] Usage : /ironffa passive [on|off]");
            return;
        }
        ffa.setPassive(value);
        if (value) {
            sender.sendMessage(ChatColor.GREEN + "[IronAge] Mode FFA PASSIF : actif en permanence (meme apres un redemarrage). "
                    + "Plus personne n'est elimine (les elimines sont ressuscites) : un joueur qui meurt perd seulement "
                    + plugin.getConfig().getInt("ffa-steal-count", 2) + " objet(s), voles par son dernier attaquant.");
        } else {
            sender.sendMessage(ChatColor.YELLOW + "[IronAge] Mode passif desactive. Le FFA est maintenant "
                    + (ffa.isEnabled() ? "actif (active avec /ironffa on)." : "inactif."));
        }
    }

    private void revive(CommandSender sender, String[] args) {
        if (args.length != 2) {
            sender.sendMessage("[IronAge] Usage : /ironffa revive <joueur>");
            return;
        }
        UUID target = null;
        Player online = Bukkit.getPlayerExact(args[1]);
        if (online != null) {
            target = online.getUniqueId();
        } else {
            OfflinePlayer cached = Bukkit.getOfflinePlayerIfCached(args[1]);
            if (cached != null) {
                target = cached.getUniqueId();
            }
        }
        if (target == null) {
            sender.sendMessage(ChatColor.RED + "Joueur inconnu : " + args[1]);
            return;
        }
        if (ffa.revive(target)) {
            sender.sendMessage(ChatColor.GREEN + "[IronAge] " + args[1] + " peut de nouveau pvp.");
        } else {
            sender.sendMessage(ChatColor.YELLOW + "[IronAge] " + args[1] + " n'etait pas elimine.");
        }
    }

    private void setStealCount(CommandSender sender, String[] args) {
        if (args.length != 2) {
            sender.sendMessage("[IronAge] Usage : /ironffa steal <1-10> (actuellement "
                    + plugin.getConfig().getInt("ffa-steal-count", 2) + ")");
            return;
        }
        int value;
        try {
            value = Integer.parseInt(args[1]);
        } catch (NumberFormatException e) {
            sender.sendMessage(ChatColor.RED + "Nombre invalide : " + args[1]);
            return;
        }
        if (value < 1 || value > 10) {
            sender.sendMessage(ChatColor.RED + "Le nombre doit etre entre 1 et 10.");
            return;
        }
        plugin.getConfig().set("ffa-steal-count", value);
        plugin.saveConfig();
        sender.sendMessage(ChatColor.GREEN + "[IronAge] Le dernier attaquant pourra voler " + value + " objet(s).");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> result = new ArrayList<>();
        if (!sender.isOp()) {
            return result;
        }
        if (args.length == 1) {
            for (String option : List.of("on", "off", "status", "reset", "revive", "steal", "passive")) {
                if (option.startsWith(args[0].toLowerCase())) {
                    result.add(option);
                }
            }
        } else if (args.length == 2 && args[0].equalsIgnoreCase("revive")) {
            for (UUID id : ffa.getEliminated()) {
                String name = Bukkit.getOfflinePlayer(id).getName();
                if (name != null && name.toLowerCase().startsWith(args[1].toLowerCase())) {
                    result.add(name);
                }
            }
        } else if (args.length == 2 && args[0].equalsIgnoreCase("passive")) {
            for (String option : List.of("on", "off")) {
                if (option.startsWith(args[1].toLowerCase())) {
                    result.add(option);
                }
            }
        } else if (args.length == 2 && args[0].equalsIgnoreCase("steal")) {
            for (String option : List.of("1", "2", "3", "5")) {
                if (option.startsWith(args[1])) {
                    result.add(option);
                }
            }
        }
        return result;
    }
}
