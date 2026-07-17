package dev.genesi.slimewalls.command;

import dev.genesi.slimewalls.SlimeWallsPlugin;
import dev.genesi.slimewalls.model.Arena;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

public final class SlimeWallsAdminCommand implements CommandExecutor, TabCompleter {

    private final SlimeWallsPlugin plugin;

    public SlimeWallsAdminCommand(SlimeWallsPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("slimewalls.admin")) {
            plugin.getMessageService().send(sender, "no-permission");
            return true;
        }

        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "help" -> sendHelp(sender);
            case "create" -> handleCreate(sender, args);
            case "delete", "remove" -> handleDelete(sender, args);
            case "setlobby", "lobby" -> handleSetLobby(sender, args);
            case "setspectator", "spectator" -> handleSetSpectator(sender, args);
            case "setpos1", "pos1" -> handleSetPos(sender, args, true);
            case "setpos2", "pos2" -> handleSetPos(sender, args, false);
            case "setfee", "fee" -> handleSetFee(sender, args);
            case "list" -> handleList(sender);
            case "info" -> handleInfo(sender, args);
            case "forcestart" -> handleForceStart(sender, args);
            case "forcestop", "cancel" -> handleForceStop(sender, args);
            case "givepoints" -> handleGivePoints(sender, args);
            case "takepoints" -> handleTakePoints(sender, args);
            case "setplayerpoints" -> handleSetPlayerPoints(sender, args);
            case "redeem" -> handleRedeem(sender, args);
            case "reload" -> {
                plugin.reloadPlugin();
                plugin.getMessageService().send(sender, "reloaded");
            }
            default -> sendHelp(sender);
        }
        return true;
    }

    private void handleCreate(CommandSender sender, String[] args) {
        if (args.length < 2) {
            plugin.getMessageService().sendRaw(sender, "&cUsage: /slimewallsadmin create <name>");
            return;
        }
        String name = args[1].toLowerCase(Locale.ROOT);
        if (plugin.getArenaManager().exists(name)) {
            plugin.getMessageService().sendRaw(sender, "&cArena already exists.");
            return;
        }
        plugin.getArenaManager().create(name);
        plugin.getMessageService().send(sender, "arena-created", Map.of("arena", name));
        plugin.getMessageService().sendRaw(sender, "&7Next: setlobby, setspectator, setpos1, setpos2 (opposite corner of platform volume)");
    }

    private void handleDelete(CommandSender sender, String[] args) {
        if (args.length < 2) {
            plugin.getMessageService().sendRaw(sender, "&cUsage: /slimewallsadmin delete <name>");
            return;
        }
        String name = args[1];
        if (plugin.getGameManager().isActive(name)) {
            plugin.getArenaManager().get(name).ifPresent(plugin.getGameManager()::forceStop);
        }
        if (!plugin.getArenaManager().delete(name)) {
            plugin.getMessageService().send(sender, "arena-not-found", Map.of("arena", name));
            return;
        }
        plugin.getMessageService().send(sender, "arena-deleted", Map.of("arena", name.toLowerCase(Locale.ROOT)));
    }

    private void handleSetLobby(CommandSender sender, String[] args) {
        Player player = requirePlayer(sender);
        if (player == null) {
            return;
        }
        Arena arena = requireArena(sender, args, 1);
        if (arena == null) {
            return;
        }
        arena.setLobby(player.getLocation());
        plugin.getArenaManager().save();
        plugin.getMessageService().send(sender, "lobby-set", Map.of("arena", arena.getName()));
    }

    private void handleSetSpectator(CommandSender sender, String[] args) {
        Player player = requirePlayer(sender);
        if (player == null) {
            return;
        }
        Arena arena = requireArena(sender, args, 1);
        if (arena == null) {
            return;
        }
        arena.setSpectator(player.getLocation());
        plugin.getArenaManager().save();
        plugin.getMessageService().send(sender, "spectator-set", Map.of("arena", arena.getName()));
    }

    private void handleSetPos(CommandSender sender, String[] args, boolean pos1) {
        Player player = requirePlayer(sender);
        if (player == null) {
            return;
        }
        Arena arena = requireArena(sender, args, 1);
        if (arena == null) {
            return;
        }
        Location loc = player.getLocation().getBlock().getLocation();
        if (pos1) {
            arena.setPos1(loc);
            plugin.getMessageService().send(sender, "pos1-set", Map.of("arena", arena.getName()));
        } else {
            arena.setPos2(loc);
            plugin.getMessageService().send(sender, "pos2-set", Map.of("arena", arena.getName()));
        }
        plugin.getArenaManager().save();
    }

    private void handleSetFee(CommandSender sender, String[] args) {
        if (args.length < 3) {
            plugin.getMessageService().sendRaw(sender, "&cUsage: /slimewallsadmin setfee <arena> <amount>");
            return;
        }
        Arena arena = requireArena(sender, args, 1);
        if (arena == null) {
            return;
        }
        try {
            double fee = Double.parseDouble(args[2]);
            arena.setEntryFeeOverride(fee);
            plugin.getArenaManager().save();
            plugin.getMessageService().send(sender, "fee-set", Map.of(
                    "arena", arena.getName(),
                    "fee", plugin.getEconomyService().format(fee)
            ));
        } catch (NumberFormatException e) {
            plugin.getMessageService().sendRaw(sender, "&cInvalid amount.");
        }
    }

    private void handleList(CommandSender sender) {
        String list = plugin.getArenaManager().getArenas().stream()
                .map(a -> a.getName() + (a.isReady() ? " &a✔" : " &c✖"))
                .collect(Collectors.joining("&7, "));
        plugin.getMessageService().sendRaw(sender, list.isEmpty() ? "&7No arenas." : "&7Arenas: " + list);
    }

    private void handleInfo(CommandSender sender, String[] args) {
        Arena arena = requireArena(sender, args, 1);
        if (arena == null) {
            return;
        }
        plugin.getMessageService().sendRaw(sender, "&e" + arena.getName()
                + " &7ready=" + arena.isReady()
                + " lobby=" + (arena.getLobby() != null)
                + " spectator=" + (arena.getSpectator() != null)
                + " platform=" + (arena.getPos1() != null && arena.getPos2() != null));
    }

    private void handleForceStart(CommandSender sender, String[] args) {
        Arena arena = requireArena(sender, args, 1);
        if (arena == null) {
            return;
        }
        plugin.getGameManager().forceStart(arena);
        plugin.getMessageService().send(sender, "force-started", Map.of("arena", arena.getName()));
    }

    private void handleForceStop(CommandSender sender, String[] args) {
        Arena arena = requireArena(sender, args, 1);
        if (arena == null) {
            return;
        }
        plugin.getGameManager().forceStop(arena);
        plugin.getMessageService().send(sender, "force-stopped", Map.of("arena", arena.getName()));
    }

    private void handleGivePoints(CommandSender sender, String[] args) {
        if (args.length < 3) {
            plugin.getMessageService().sendRaw(sender, "&cUsage: /slimewallsadmin givepoints <player> <amount>");
            return;
        }
        OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
        int amount;
        try {
            amount = Integer.parseInt(args[2]);
        } catch (NumberFormatException e) {
            plugin.getMessageService().sendRaw(sender, "&cInvalid amount.");
            return;
        }
        int next = plugin.getPointsService().addPoints(target, amount);
        plugin.getMessageService().send(sender, "points-added", Map.of(
                "player", args[1],
                "amount", String.valueOf(amount),
                "points", String.valueOf(next)
        ));
    }

    private void handleTakePoints(CommandSender sender, String[] args) {
        if (args.length < 3) {
            plugin.getMessageService().sendRaw(sender, "&cUsage: /slimewallsadmin takepoints <player> <amount>");
            return;
        }
        OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
        int amount;
        try {
            amount = Integer.parseInt(args[2]);
        } catch (NumberFormatException e) {
            plugin.getMessageService().sendRaw(sender, "&cInvalid amount.");
            return;
        }
        if (!plugin.getPointsService().removePoints(target, amount)) {
            plugin.getMessageService().send(sender, "not-enough-points", Map.of(
                    "player", args[1],
                    "points", String.valueOf(plugin.getPointsService().getPoints(target))
            ));
            return;
        }
        plugin.getMessageService().send(sender, "points-removed", Map.of(
                "player", args[1],
                "amount", String.valueOf(amount),
                "points", String.valueOf(plugin.getPointsService().getPoints(target))
        ));
    }

    private void handleSetPlayerPoints(CommandSender sender, String[] args) {
        if (args.length < 3) {
            plugin.getMessageService().sendRaw(sender, "&cUsage: /slimewallsadmin setplayerpoints <player> <amount>");
            return;
        }
        OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
        int amount;
        try {
            amount = Integer.parseInt(args[2]);
        } catch (NumberFormatException e) {
            plugin.getMessageService().sendRaw(sender, "&cInvalid amount.");
            return;
        }
        plugin.getPointsService().setPoints(target, amount);
        plugin.getMessageService().send(sender, "points-set", Map.of(
                "player", args[1],
                "points", String.valueOf(amount)
        ));
    }

    private void handleRedeem(CommandSender sender, String[] args) {
        if (args.length < 3) {
            plugin.getMessageService().sendRaw(sender, "&cUsage: /slimewallsadmin redeem <player> <amount>");
            return;
        }
        OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
        int amount;
        try {
            amount = Integer.parseInt(args[2]);
        } catch (NumberFormatException e) {
            plugin.getMessageService().sendRaw(sender, "&cInvalid amount.");
            return;
        }
        if (!plugin.getPointsService().removePoints(target, amount)) {
            plugin.getMessageService().send(sender, "not-enough-points", Map.of(
                    "player", args[1],
                    "points", String.valueOf(plugin.getPointsService().getPoints(target))
            ));
            return;
        }
        plugin.getMessageService().send(sender, "redeem-success", Map.of(
                "player", args[1],
                "amount", String.valueOf(amount),
                "points", String.valueOf(plugin.getPointsService().getPoints(target))
        ));
    }

    private Player requirePlayer(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            plugin.getMessageService().send(sender, "players-only");
            return null;
        }
        return player;
    }

    private Arena requireArena(CommandSender sender, String[] args, int index) {
        if (args.length <= index) {
            plugin.getMessageService().sendRaw(sender, "&cSpecify an arena name.");
            return null;
        }
        Optional<Arena> arena = plugin.getArenaManager().get(args[index]);
        if (arena.isEmpty()) {
            plugin.getMessageService().send(sender, "arena-not-found", Map.of("arena", args[index]));
            return null;
        }
        return arena.get();
    }

    private void sendHelp(CommandSender sender) {
        plugin.getMessageService().sendRaw(sender, "&a/swadmin create|delete <arena>");
        plugin.getMessageService().sendRaw(sender, "&a/swadmin setlobby|setspectator|setpos1|setpos2 <arena>");
        plugin.getMessageService().sendRaw(sender, "&a/swadmin setfee <arena> <amount>");
        plugin.getMessageService().sendRaw(sender, "&a/swadmin forcestart|forcestop <arena>");
        plugin.getMessageService().sendRaw(sender, "&a/swadmin givepoints|takepoints|setplayerpoints|redeem <player> <amount>");
        plugin.getMessageService().sendRaw(sender, "&a/swadmin reload|list|info");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("slimewalls.admin")) {
            return List.of();
        }
        if (args.length == 1) {
            return filter(Arrays.asList(
                    "create", "delete", "setlobby", "setspectator", "setpos1", "setpos2",
                    "setfee", "list", "info", "forcestart", "forcestop",
                    "givepoints", "takepoints", "setplayerpoints", "redeem", "reload", "help"
            ), args[0]);
        }
        if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (List.of("delete", "setlobby", "setspectator", "setpos1", "setpos2", "setfee", "info", "forcestart", "forcestop")
                    .contains(sub)) {
                return filter(plugin.getArenaManager().getArenas().stream().map(Arena::getName).toList(), args[1]);
            }
            if (List.of("givepoints", "takepoints", "setplayerpoints", "redeem").contains(sub)) {
                return null;
            }
        }
        return List.of();
    }

    private static List<String> filter(List<String> options, String input) {
        String lower = input.toLowerCase(Locale.ROOT);
        return options.stream().filter(o -> o.toLowerCase(Locale.ROOT).startsWith(lower)).toList();
    }
}
