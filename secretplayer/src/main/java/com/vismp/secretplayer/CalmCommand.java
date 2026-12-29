package com.vismp.secretplayer;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** Player-accessible safety command that stops phantoms stalking the caller. */
public final class CalmCommand implements CommandExecutor {
    private final SecretPlayerPlugin plugin;

    public CalmCommand(SecretPlayerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only an in-game player can calm stalkers targeting them.");
            return true;
        }
        int stopped = plugin.actors().calm(player);
        if (stopped == 0) {
            player.sendMessage("§7Nothing is stalking you right now.");
        } else {
            player.sendMessage("§aThe stalking has stopped. (" + stopped + " phantom(s))");
        }
        return true;
    }
}
