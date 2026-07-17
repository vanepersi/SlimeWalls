package dev.genesi.slimewalls.manager;

import dev.genesi.slimewalls.SlimeWallsPlugin;
import dev.genesi.slimewalls.model.ActiveWall;
import dev.genesi.slimewalls.model.Arena;
import dev.genesi.slimewalls.model.GameSession;
import dev.genesi.slimewalls.model.PlayerState;
import dev.genesi.slimewalls.model.Team;
import dev.genesi.slimewalls.model.WallDirection;
import dev.genesi.slimewalls.model.WallPattern;
import dev.genesi.slimewalls.util.WallVisual;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class GameManager {

    private final SlimeWallsPlugin plugin;
    private final Map<String, GameSession> byArena = new HashMap<>();
    private final Map<UUID, GameSession> byPlayer = new HashMap<>();

    public GameManager(SlimeWallsPlugin plugin) {
        this.plugin = plugin;
    }

    public Optional<GameSession> getByPlayer(UUID uuid) {
        return Optional.ofNullable(byPlayer.get(uuid));
    }

    public Optional<GameSession> getByArena(String arenaName) {
        return Optional.ofNullable(byArena.get(arenaName.toLowerCase(Locale.ROOT)));
    }

    public boolean isBusy(String arenaName) {
        GameSession session = byArena.get(arenaName.toLowerCase(Locale.ROOT));
        return session != null && session.getState() != GameSession.State.WAITING
                && session.getState() != GameSession.State.LOBBY_COUNTDOWN;
    }

    public boolean isActive(String arenaName) {
        return byArena.containsKey(arenaName.toLowerCase(Locale.ROOT));
    }

    public String join(Player player, Arena arena) {
        if (byPlayer.containsKey(player.getUniqueId())) {
            return "already-playing";
        }
        if (!arena.isReady()) {
            return "arena-not-ready";
        }

        GameSession session = byArena.computeIfAbsent(arena.getName(), GameSession::new);
        if (session.getState() != GameSession.State.WAITING && session.getState() != GameSession.State.LOBBY_COUNTDOWN) {
            return "arena-busy";
        }

        int max = plugin.getArenaManager().maxPlayers();
        if (session.playerCount() >= max) {
            plugin.getMessageService().send(player, "arena-full", Map.of(
                    "arena", arena.getName(),
                    "max", String.valueOf(max)
            ));
            return "handled";
        }

        double fee = plugin.getArenaManager().resolveEntryFee(arena);
        if (fee > 0) {
            if (!plugin.getEconomyService().isReady()) {
                return "economy-missing";
            }
            if (!plugin.getEconomyService().has(player, fee) && !player.hasPermission("slimewalls.bypass.fee")) {
                plugin.getMessageService().send(player, "not-enough-money", Map.of(
                        "amount", plugin.getEconomyService().format(fee),
                        "balance", plugin.getEconomyService().format(plugin.getEconomyService().getBalance(player))
                ));
                return "handled";
            }
            if (!plugin.getEconomyService().charge(player, fee)) {
                plugin.getMessageService().send(player, "not-enough-money", Map.of(
                        "amount", plugin.getEconomyService().format(fee),
                        "balance", plugin.getEconomyService().format(plugin.getEconomyService().getBalance(player))
                ));
                return "handled";
            }
        }

        PlayerState state = new PlayerState(player);
        snapshotPlayer(player, state);
        session.getPlayers().put(player.getUniqueId(), state);
        byPlayer.put(player.getUniqueId(), session);

        Location lobby = arena.getLobby();
        if (lobby != null) {
            player.teleport(lobby);
        }

        plugin.getMessageService().send(player, "joined-waiting", Map.of(
                "arena", arena.getName(),
                "count", String.valueOf(session.playerCount()),
                "max", String.valueOf(max)
        ));

        broadcast(session, "joined-waiting", Map.of(
                "arena", arena.getName(),
                "count", String.valueOf(session.playerCount()),
                "max", String.valueOf(max)
        ), player.getUniqueId());

        maybeStartLobbyCountdown(session, arena);
        return "ok";
    }

    public boolean leave(Player player, boolean announce) {
        GameSession session = byPlayer.get(player.getUniqueId());
        if (session == null) {
            if (announce) {
                plugin.getMessageService().send(player, "not-playing");
            }
            return false;
        }

        GameSession.State phase = session.getState();
        PlayerState state = session.getPlayers().remove(player.getUniqueId());
        byPlayer.remove(player.getUniqueId());

        if (phase == GameSession.State.RUNNING || phase == GameSession.State.STARTING) {
            if (state != null && state.isAlive()) {
                state.setAlive(false);
                state.setEliminated(true);
                awardFallCoins(session, state);
            }
            restorePlayer(player, state);
            if (announce) {
                plugin.getMessageService().send(player, "left");
            }
            if (shouldEndRound(session)) {
                endRound(session, false);
            }
            cleanupIfEmpty(session);
            return true;
        }

        restorePlayer(player, state);
        if (announce) {
            plugin.getMessageService().send(player, "left");
            broadcast(session, "player-left", Map.of("player", player.getName()), player.getUniqueId());
        }

        if (session.playerCount() < plugin.getArenaManager().minPlayers()
                && session.getState() == GameSession.State.LOBBY_COUNTDOWN) {
            session.cancelTasks();
            session.setState(GameSession.State.WAITING);
            broadcast(session, "need-more-players", Map.of(
                    "min", String.valueOf(plugin.getArenaManager().minPlayers())
            ), null);
        }

        cleanupIfEmpty(session);
        return true;
    }

    public void tryStart(Player player) {
        GameSession session = byPlayer.get(player.getUniqueId());
        if (session == null) {
            plugin.getMessageService().send(player, "not-playing");
            return;
        }
        Optional<Arena> arena = plugin.getArenaManager().get(session.getArenaName());
        if (arena.isEmpty()) {
            return;
        }
        if (session.getState() != GameSession.State.WAITING && session.getState() != GameSession.State.LOBBY_COUNTDOWN) {
            plugin.getMessageService().send(player, "arena-busy", Map.of("arena", session.getArenaName()));
            return;
        }
        if (session.playerCount() < plugin.getArenaManager().minPlayers()) {
            plugin.getMessageService().send(player, "need-more-players", Map.of(
                    "min", String.valueOf(plugin.getArenaManager().minPlayers())
            ));
            return;
        }
        beginStartCountdown(session, arena.get());
    }

    public void forceStart(Arena arena) {
        GameSession session = byArena.computeIfAbsent(arena.getName(), GameSession::new);
        if (session.playerCount() < 1) {
            return;
        }
        beginStartCountdown(session, arena);
    }

    public void forceStop(Arena arena) {
        getByArena(arena.getName()).ifPresent(this::endRoundImmediate);
    }

    public void shutdown() {
        for (GameSession session : new ArrayList<>(byArena.values())) {
            endRoundImmediate(session);
        }
        byArena.clear();
        byPlayer.clear();
    }

    private void maybeStartLobbyCountdown(GameSession session, Arena arena) {
        if (session.getState() != GameSession.State.WAITING) {
            return;
        }
        if (session.playerCount() < plugin.getArenaManager().minPlayers()) {
            return;
        }
        session.setState(GameSession.State.LOBBY_COUNTDOWN);
        session.setLobbySecondsLeft(plugin.getConfig().getInt("lobby-countdown-seconds", 15));
        session.setLobbyTask(Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (session.playerCount() < plugin.getArenaManager().minPlayers()) {
                session.cancelTasks();
                session.setState(GameSession.State.WAITING);
                return;
            }
            int left = session.getLobbySecondsLeft();
            if (left <= 0) {
                session.cancelTasks();
                beginStartCountdown(session, arena);
                return;
            }
            if (left <= 5 || left % 5 == 0) {
                broadcast(session, "lobby-countdown", Map.of("seconds", String.valueOf(left)), null);
            }
            session.setLobbySecondsLeft(left - 1);
        }, 0L, 20L));
    }

    private void beginStartCountdown(GameSession session, Arena arena) {
        session.cancelTasks();
        session.setState(GameSession.State.STARTING);
        assignTeams(session);
        resetPlayBounds(session, arena);
        teleportToPlatform(session, arena);

        int countdown = Math.max(0, plugin.getConfig().getInt("start-countdown-seconds", 5));
        session.setStartSecondsLeft(countdown);
        boolean freeze = plugin.getConfig().getBoolean("freeze-during-countdown", true);

        session.setStartTask(Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            int left = session.getStartSecondsLeft();
            if (freeze) {
                for (UUID uuid : session.getPlayers().keySet()) {
                    Player player = Bukkit.getPlayer(uuid);
                    PlayerState state = session.getPlayer(uuid);
                    if (player == null || state == null || !state.isAlive()) {
                        continue;
                    }
                    player.setVelocity(new Vector(0, 0, 0));
                }
            }
            if (left <= 0) {
                session.cancelTasks();
                startRound(session, arena);
                return;
            }
            for (UUID uuid : session.getPlayers().keySet()) {
                Player player = Bukkit.getPlayer(uuid);
                if (player != null) {
                    plugin.getMessageService().title(player, plugin.getMessageService().apply(
                            plugin.getConfig().getString("messages.countdown", "&a{seconds}"),
                            Map.of("seconds", String.valueOf(left))
                    ), "");
                    player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 1f, 1.2f);
                }
            }
            session.setStartSecondsLeft(left - 1);
        }, 0L, 20L));
    }

    private void startRound(GameSession session, Arena arena) {
        session.setState(GameSession.State.RUNNING);
        session.setSecondsRemaining(plugin.getConfig().getInt("round-duration-seconds", 210));
        session.setCurrentSpeed(plugin.getConfig().getDouble("wall-speed", 4.5));
        session.setCurrentSpawnInterval(plugin.getConfig().getDouble("wall-spawn-interval-seconds", 4.0));
        session.setSpawnAccumulator(0);
        session.setSpeedRampCount(0);
        session.setShrinkCount(0);

        for (UUID uuid : session.getPlayers().keySet()) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                plugin.getMessageService().title(player,
                        plugin.getConfig().getString("messages.go", "&a&lDODGE!"), "");
                player.playSound(player.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.4f, 1.6f);
            }
        }

        session.setTickTask(Bukkit.getScheduler().runTaskTimer(plugin, () -> tick(session, arena), 1L, 1L));
    }

    private void tick(GameSession session, Arena arena) {
        if (session.getState() != GameSession.State.RUNNING) {
            return;
        }
        session.incrementTick();
        long tick = session.getTickCounter();

        if (tick % 20 == 0) {
            int remaining = session.getSecondsRemaining() - 1;
            session.setSecondsRemaining(remaining);
            if (remaining <= 0) {
                endRound(session, true);
                return;
            }
            handleTimedEvents(session, arena, remaining);
        }

        double dt = 1.0 / 20.0;
        session.setSpawnAccumulator(session.getSpawnAccumulator() + dt);
        if (session.getSpawnAccumulator() >= session.getCurrentSpawnInterval()) {
            session.setSpawnAccumulator(0);
            spawnWall(session, arena);
        }

        double distance = session.getCurrentSpeed() * dt;
        List<ActiveWall> finished = new ArrayList<>();
        for (ActiveWall wall : session.getWalls()) {
            wall.advance(distance);
            checkWallCollisions(session, wall);
            if (wall.isFinished()) {
                finished.add(wall);
            }
        }
        for (ActiveWall wall : finished) {
            wall.remove();
            session.getWalls().remove(wall);
        }

        checkVoids(session);
        updateActionBars(session);

        if (shouldEndRound(session)) {
            endRound(session, false);
        }
    }

    private void handleTimedEvents(GameSession session, Arena arena, int remaining) {
        int elapsed = plugin.getConfig().getInt("round-duration-seconds", 210) - remaining;

        int speedEvery = plugin.getConfig().getInt("wall-speed-ramp-seconds", 30);
        int speedMax = plugin.getConfig().getInt("wall-speed-ramp-max-times", 5);
        if (speedEvery > 0 && elapsed > 0 && elapsed % speedEvery == 0 && session.getSpeedRampCount() < speedMax) {
            session.setSpeedRampCount(session.getSpeedRampCount() + 1);
            double next = Math.min(
                    plugin.getConfig().getDouble("wall-speed-max", 11.0),
                    session.getCurrentSpeed() + plugin.getConfig().getDouble("wall-speed-ramp-amount", 0.85)
            );
            session.setCurrentSpeed(next);

            double intervalMin = plugin.getConfig().getDouble("wall-spawn-interval-min-seconds", 1.6);
            double intervalNext = Math.max(intervalMin,
                    session.getCurrentSpawnInterval() - plugin.getConfig().getDouble("wall-spawn-interval-ramp-amount", 0.35));
            session.setCurrentSpawnInterval(intervalNext);

            int coins = plugin.getConfig().getInt("coins.speed-increase", 6);
            awardAliveTeamCoins(session, coins, "coins-speed");
            broadcast(session, "speed-up", Map.of(), null);
        }

        int shrinkEvery = plugin.getConfig().getInt("platform-shrink-interval-seconds", 60);
        int shrinkMax = plugin.getConfig().getInt("platform-shrink-max-times", 2);
        if (shrinkEvery > 0 && elapsed > 0 && elapsed % shrinkEvery == 0 && session.getShrinkCount() < shrinkMax) {
            session.setShrinkCount(session.getShrinkCount() + 1);
            shrinkPlatform(session, arena);
            int coins = plugin.getConfig().getInt("coins.difficulty-increase", 6);
            awardAliveTeamCoins(session, coins, "coins-difficulty");
            broadcast(session, "shrink", Map.of(), null);
        }
    }

    private void spawnWall(GameSession session, Arena arena) {
        WallDirection direction = WallDirection.random(ThreadLocalRandom.current());
        WallPattern pattern = plugin.getWallPatternManager().random();

        boolean axisX = direction.isAxisX();
        int crossWidth = axisX
                ? Math.max(1, (int) Math.floor(session.getPlayMaxZ() - session.getPlayMinZ()) + 1)
                : Math.max(1, (int) Math.floor(session.getPlayMaxX() - session.getPlayMinX()) + 1);
        int height = Math.max(1, (int) Math.floor(session.getCeilingY() - session.getFloorY()) + 1);
        boolean[][] solids = pattern.fit(crossWidth, height);

        double minCross = axisX ? session.getPlayMinZ() : session.getPlayMinX();
        double plane;
        double end;
        double margin = 2.0;
        switch (direction) {
            case EAST -> {
                plane = session.getPlayMinX() - margin;
                end = session.getPlayMaxX() + margin;
            }
            case WEST -> {
                plane = session.getPlayMaxX() + margin;
                end = session.getPlayMinX() - margin;
            }
            case SOUTH -> {
                plane = session.getPlayMinZ() - margin;
                end = session.getPlayMaxZ() + margin;
            }
            default -> {
                plane = session.getPlayMaxZ() + margin;
                end = session.getPlayMinZ() - margin;
            }
        }

        Material material = Material.matchMaterial(plugin.getConfig().getString("wall-display.material", "SLIME_BLOCK"));
        if (material == null) {
            material = Material.SLIME_BLOCK;
        }
        float scale = (float) plugin.getConfig().getDouble("wall-display.block-scale", 0.98);
        boolean glow = plugin.getConfig().getBoolean("wall-display.glow", false);
        Color glowColor = parseColor(plugin.getConfig().getString("wall-display.glow-color", "LIME"));
        float viewRange = (float) plugin.getConfig().getDouble("wall-display.view-range", 2.0);
        int teleportDuration = plugin.getConfig().getInt("wall-display.teleport-duration", 1);

        World world = arena.getWorld();
        WallVisual visual = WallVisual.spawnOriented(
                world, plane, minCross, session.getFloorY() + 1.0, axisX, solids,
                material, scale, glow, glowColor, viewRange, teleportDuration
        );

        ActiveWall wall = new ActiveWall(
                direction, pattern, solids, visual, plane, end, minCross,
                session.getFloorY() + 1.0, axisX
        );
        session.getWalls().add(wall);
    }

    private void checkWallCollisions(GameSession session, ActiveWall wall) {
        boolean eliminate = plugin.getConfig().getBoolean("eliminate-on-wall-hit", true);
        double knockback = plugin.getConfig().getDouble("wall-hit-knockback", 1.35);

        for (Map.Entry<UUID, PlayerState> entry : session.getPlayers().entrySet()) {
            PlayerState state = entry.getValue();
            if (!state.isAlive()) {
                continue;
            }
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player == null) {
                continue;
            }
            if (!wall.collides(player)) {
                continue;
            }
            Vector push = wall.getDirection().getTravel().multiply(knockback);
            push.setY(0.25);
            player.setVelocity(push);
            if (eliminate) {
                eliminate(session, player, state, "wall");
            }
        }
    }

    private void checkVoids(GameSession session) {
        double voidY = session.getFloorY() - plugin.getConfig().getDouble("void-below-platform", 3.0);
        for (Map.Entry<UUID, PlayerState> entry : session.getPlayers().entrySet()) {
            PlayerState state = entry.getValue();
            if (!state.isAlive()) {
                continue;
            }
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player == null) {
                continue;
            }
            Location loc = player.getLocation();
            boolean outside = loc.getX() < session.getPlayMinX() - 0.3
                    || loc.getX() > session.getPlayMaxX() + 1.3
                    || loc.getZ() < session.getPlayMinZ() - 0.3
                    || loc.getZ() > session.getPlayMaxZ() + 1.3
                    || loc.getY() < voidY;
            if (outside) {
                eliminate(session, player, state, "void");
            }
        }
    }

    private void eliminate(GameSession session, Player player, PlayerState state, String reason) {
        if (state == null || !state.isAlive()) {
            return;
        }
        state.setAlive(false);
        state.setEliminated(true);
        awardFallCoins(session, state);

        String messageKey = "wall".equals(reason) ? "eliminated-wall" : "eliminated-void";
        plugin.getMessageService().send(player, messageKey);
        broadcast(session, "player-out", Map.of(
                "player", player.getName(),
                "reason", reason
        ), player.getUniqueId());

        Optional<Arena> arena = plugin.getArenaManager().get(session.getArenaName());
        Location spectator = arena.map(Arena::getSpectator).orElse(null);
        if (spectator != null) {
            player.teleport(spectator);
        }
        player.setGameMode(GameMode.SPECTATOR);
        player.playSound(player.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 0.5f, 1.2f);

        Team team = state.getTeam();
        if (team != null && teamAliveCount(session, team) == 0) {
            broadcast(session, "team-eliminated", Map.of("team", team.coloredName()), null);
        }
    }

    private long teamAliveCount(GameSession session, Team team) {
        return session.getPlayers().values().stream()
                .filter(PlayerState::isAlive)
                .filter(state -> team.equals(state.getTeam()))
                .count();
    }

    private boolean shouldEndRound(GameSession session) {
        if (plugin.getConfig().getBoolean("team-mode", true)) {
            long livingTeams = session.getTeams().stream()
                    .filter(team -> teamAliveCount(session, team) > 0)
                    .count();
            // Also count players without teams as solo teams
            long soloAlive = session.getPlayers().values().stream()
                    .filter(PlayerState::isAlive)
                    .filter(state -> state.getTeam() == null)
                    .count();
            return livingTeams + soloAlive <= 1;
        }
        return session.aliveCount() <= 1;
    }

    private void endRound(GameSession session, boolean survivedTime) {
        if (session.getState() == GameSession.State.ENDING) {
            return;
        }
        session.setState(GameSession.State.ENDING);
        session.cancelTasks();

        if (survivedTime) {
            int bonus = plugin.getConfig().getInt("coins.survive-round", 75);
            for (PlayerState state : session.getPlayers().values()) {
                if (state.isAlive() && state.getTeam() != null) {
                    state.getTeam().addCoins(bonus);
                    state.addPersonalCoins(bonus);
                    Player player = Bukkit.getPlayer(state.getUuid());
                    if (player != null) {
                        plugin.getMessageService().send(player, "coins-survive", Map.of("amount", String.valueOf(bonus)));
                    }
                } else if (state.isAlive()) {
                    state.addPersonalCoins(bonus);
                    Player player = Bukkit.getPlayer(state.getUuid());
                    if (player != null) {
                        plugin.getMessageService().send(player, "coins-survive", Map.of("amount", String.valueOf(bonus)));
                    }
                }
            }
        }

        clearWalls(session);

        Team standingTeam = session.getTeams().stream()
                .filter(team -> teamAliveCount(session, team) > 0)
                .findFirst()
                .orElse(null);
        String standingName = standingTeam != null ? standingTeam.coloredName() : session.getPlayers().values().stream()
                .filter(PlayerState::isAlive)
                .map(PlayerState::getName)
                .findFirst()
                .orElse("Nobody");

        Team coinsWinner = session.getTeams().stream()
                .max(Comparator.comparingInt(Team::getTeamCoins))
                .orElse(null);
        if (coinsWinner == null) {
            // FFA: highest personal coins
            PlayerState best = session.getPlayers().values().stream()
                    .max(Comparator.comparingInt(PlayerState::getPersonalCoins))
                    .orElse(null);
            if (best != null) {
                standingName = best.getName();
            }
        }

        String coinsWinnerName = coinsWinner != null ? coinsWinner.coloredName() : standingName;
        int coinsWinnerAmount = coinsWinner != null ? coinsWinner.getTeamCoins()
                : session.getPlayers().values().stream().mapToInt(PlayerState::getPersonalCoins).max().orElse(0);

        if (standingTeam != null) {
            broadcast(session, "win-standing", Map.of("team", standingTeam.coloredName()), null);
        }
        broadcast(session, "win-coins", Map.of(
                "team", coinsWinnerName,
                "coins", String.valueOf(coinsWinnerAmount)
        ), null);
        broadcast(session, "game-over", Map.of(
                "standing", standingName,
                "coins-winner", coinsWinnerName
        ), null);

        payout(session);
        restoreEveryone(session);
        byArena.remove(session.getArenaName());
        for (UUID uuid : new ArrayList<>(session.getPlayers().keySet())) {
            byPlayer.remove(uuid);
        }
        session.getPlayers().clear();
    }

    private void endRoundImmediate(GameSession session) {
        session.cancelTasks();
        clearWalls(session);
        String arenaName = session.getArenaName();
        for (UUID uuid : new ArrayList<>(session.getPlayers().keySet())) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                plugin.getMessageService().send(player, "force-stopped", Map.of("arena", arenaName));
            }
        }
        restoreEveryone(session);
        byArena.remove(arenaName);
        for (UUID uuid : new ArrayList<>(session.getPlayers().keySet())) {
            byPlayer.remove(uuid);
        }
        session.getPlayers().clear();
    }

    private void payout(GameSession session) {
        boolean awardPoints = plugin.getConfig().getBoolean("coins.award-arcade-points", true);
        boolean vault = plugin.getConfig().getBoolean("reward.deposit-to-vault", false);
        List<String> commands = plugin.getConfig().getStringList("reward.commands");

        if (plugin.getConfig().getBoolean("team-mode", true) && !session.getTeams().isEmpty()) {
            for (Team team : session.getTeams()) {
                List<PlayerState> members = session.getPlayers().values().stream()
                        .filter(state -> team.equals(state.getTeam()))
                        .toList();
                if (members.isEmpty() || team.getTeamCoins() <= 0) {
                    continue;
                }
                int share = team.getTeamCoins() / members.size();
                for (PlayerState state : members) {
                    giveRewards(state, share, team.getTeamCoins(), commands, awardPoints, vault);
                }
            }
        } else {
            for (PlayerState state : session.getPlayers().values()) {
                giveRewards(state, state.getPersonalCoins(), state.getPersonalCoins(), commands, awardPoints, vault);
            }
        }
    }

    private void giveRewards(
            PlayerState state,
            int share,
            int teamCoins,
            List<String> commands,
            boolean awardPoints,
            boolean vault
    ) {
        Player player = Bukkit.getPlayer(state.getUuid());
        if (share > 0 && awardPoints) {
            plugin.getPointsService().addPoints(Bukkit.getOfflinePlayer(state.getUuid()), share);
        }
        if (share > 0 && vault) {
            plugin.getEconomyService().deposit(Bukkit.getOfflinePlayer(state.getUuid()), share);
        }
        if (player != null) {
            plugin.getMessageService().send(player, "payout", Map.of(
                    "coins", String.valueOf(share),
                    "share", String.valueOf(share),
                    "team-coins", String.valueOf(teamCoins)
            ));
        }
        for (String command : commands) {
            String parsed = command
                    .replace("{player}", state.getName())
                    .replace("{uuid}", state.getUuid().toString())
                    .replace("{coins}", String.valueOf(share))
                    .replace("{arena}", "")
                    .replace("{place}", "0")
                    .replace("{team}", state.getTeam() == null ? "solo" : state.getTeam().getDisplayName());
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), parsed);
        }
    }

    private void awardFallCoins(GameSession session, PlayerState fallen) {
        int amount = plugin.getConfig().getInt("coins.player-fall", 4);
        // Once per living opposing team (MineClub team pot)
        for (Team team : session.getTeams()) {
            if (fallen.getTeam() != null && fallen.getTeam().equals(team)) {
                continue;
            }
            if (teamAliveCount(session, team) > 0) {
                team.addCoins(amount);
            }
        }
        for (PlayerState state : session.getPlayers().values()) {
            if (!state.isAlive() || state.getUuid().equals(fallen.getUuid())) {
                continue;
            }
            if (fallen.getTeam() != null && fallen.getTeam().equals(state.getTeam())) {
                continue;
            }
            state.addPersonalCoins(amount);
            Player player = Bukkit.getPlayer(state.getUuid());
            if (player != null) {
                plugin.getMessageService().send(player, "coins-fall", Map.of("amount", String.valueOf(amount)));
            }
        }
    }

    private void awardAliveTeamCoins(GameSession session, int amount, String messageKey) {
        for (Team team : session.getTeams()) {
            if (teamAliveCount(session, team) > 0) {
                team.addCoins(amount);
            }
        }
        for (PlayerState state : session.getPlayers().values()) {
            if (!state.isAlive()) {
                continue;
            }
            state.addPersonalCoins(amount);
            Player player = Bukkit.getPlayer(state.getUuid());
            if (player != null) {
                plugin.getMessageService().send(player, messageKey, Map.of("amount", String.valueOf(amount)));
            }
        }
    }

    private void shrinkPlatform(GameSession session, Arena arena) {
        int blocks = plugin.getConfig().getInt("platform-shrink-blocks", 1);
        session.setPlayMinX(session.getPlayMinX() + blocks);
        session.setPlayMaxX(session.getPlayMaxX() - blocks);
        session.setPlayMinZ(session.getPlayMinZ() + blocks);
        session.setPlayMaxZ(session.getPlayMaxZ() - blocks);

        if (session.getPlayMaxX() <= session.getPlayMinX()) {
            double mid = (session.getPlayMinX() + session.getPlayMaxX()) / 2.0;
            session.setPlayMinX(mid);
            session.setPlayMaxX(mid);
        }
        if (session.getPlayMaxZ() <= session.getPlayMinZ()) {
            double mid = (session.getPlayMinZ() + session.getPlayMaxZ()) / 2.0;
            session.setPlayMinZ(mid);
            session.setPlayMaxZ(mid);
        }

        if (!plugin.getConfig().getBoolean("platform-break-on-shrink", true)) {
            return;
        }
        Material replace = Material.matchMaterial(plugin.getConfig().getString("platform-break-material", "AIR"));
        if (replace == null) {
            replace = Material.AIR;
        }
        World world = arena.getWorld();
        if (world == null) {
            return;
        }
        int floor = (int) Math.floor(session.getFloorY());
        int minX = (int) Math.floor(arena.getMinX());
        int maxX = (int) Math.floor(arena.getMaxX());
        int minZ = (int) Math.floor(arena.getMinZ());
        int maxZ = (int) Math.floor(arena.getMaxZ());
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                boolean inside = x >= session.getPlayMinX() && x <= session.getPlayMaxX()
                        && z >= session.getPlayMinZ() && z <= session.getPlayMaxZ();
                if (!inside) {
                    world.getBlockAt(x, floor, z).setType(replace, false);
                }
            }
        }
    }

    private void resetPlayBounds(GameSession session, Arena arena) {
        session.setPlayMinX(arena.getMinX());
        session.setPlayMaxX(arena.getMaxX());
        session.setPlayMinZ(arena.getMinZ());
        session.setPlayMaxZ(arena.getMaxZ());
        session.setFloorY(arena.getFloorY());
        session.setCeilingY(arena.getCeilingY());
    }

    private void teleportToPlatform(GameSession session, Arena arena) {
        boolean clear = plugin.getConfig().getBoolean("clear-inventory-on-join", true);
        boolean adventure = plugin.getConfig().getBoolean("adventure-mode-during-game", true);
        Location center = arena.getCenterSpawn();
        List<PlayerState> alive = new ArrayList<>(session.getPlayers().values());
        int i = 0;
        for (PlayerState state : alive) {
            Player player = Bukkit.getPlayer(state.getUuid());
            if (player == null) {
                continue;
            }
            double angle = (Math.PI * 2 * i) / Math.max(1, alive.size());
            Location spawn = center.clone().add(Math.cos(angle) * 1.5, 0, Math.sin(angle) * 1.5);
            player.teleport(spawn);
            if (clear) {
                player.getInventory().clear();
            }
            if (adventure) {
                player.setGameMode(GameMode.ADVENTURE);
            }
            player.setAllowFlight(false);
            player.setFlying(false);
            player.setHealth(player.getAttribute(Attribute.MAX_HEALTH).getValue());
            player.setFoodLevel(20);
            if (state.getTeam() != null) {
                plugin.getMessageService().send(player, "team-assigned", Map.of("team", state.getTeam().coloredName()));
            }
            i++;
        }
    }

    private void assignTeams(GameSession session) {
        session.getTeams().clear();
        List<PlayerState> states = new ArrayList<>(session.getPlayers().values());
        for (PlayerState state : states) {
            state.setTeam(null);
            state.setAlive(true);
            state.setEliminated(false);
            state.setPersonalCoins(0);
        }

        if (!plugin.getConfig().getBoolean("team-mode", true)) {
            return;
        }

        int teamSize = Math.max(1, plugin.getConfig().getInt("team-size", 2));
        List<String> colorNames = plugin.getConfig().getStringList("team-colors");
        if (colorNames.isEmpty()) {
            colorNames = List.of("RED", "BLUE", "GREEN", "YELLOW");
        }

        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = states.size() - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            PlayerState tmp = states.get(i);
            states.set(i, states.get(j));
            states.set(j, tmp);
        }

        int teamIndex = 0;
        for (int i = 0; i < states.size(); i += teamSize) {
            String colorName = colorNames.get(teamIndex % colorNames.size());
            Team team = new Team("team-" + (teamIndex + 1), "Team " + (teamIndex + 1), Team.colorCodeFor(colorName));
            for (int m = i; m < Math.min(i + teamSize, states.size()); m++) {
                PlayerState state = states.get(m);
                state.setTeam(team);
                team.addMember(state.getUuid());
            }
            session.getTeams().add(team);
            teamIndex++;
        }
    }

    private void updateActionBars(GameSession session) {
        String template = plugin.getConfig().getString("action-bar",
                "&aSlime Walls &8| &e{alive} alive &8| &b{speed} b/s &8| &6{coins} coins &8| &f{time}s");
        for (Map.Entry<UUID, PlayerState> entry : session.getPlayers().entrySet()) {
            PlayerState state = entry.getValue();
            if (!state.isAlive()) {
                continue;
            }
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player == null) {
                continue;
            }
            int coins = state.getTeam() != null ? state.getTeam().getTeamCoins() : state.getPersonalCoins();
            String message = plugin.getMessageService().apply(template, Map.of(
                    "alive", String.valueOf(session.aliveCount()),
                    "speed", String.format(Locale.US, "%.1f", session.getCurrentSpeed()),
                    "coins", String.valueOf(coins),
                    "time", String.valueOf(session.getSecondsRemaining())
            ));
            plugin.getMessageService().actionBar(player, message);
        }
    }

    private void clearWalls(GameSession session) {
        for (ActiveWall wall : new ArrayList<>(session.getWalls())) {
            wall.remove();
        }
        session.getWalls().clear();
    }

    private void restoreEveryone(GameSession session) {
        boolean teleport = plugin.getConfig().getBoolean("teleport-on-end", true);
        Optional<Arena> arena = plugin.getArenaManager().get(session.getArenaName());
        Location lobby = arena.map(Arena::getLobby).orElse(null);
        for (Map.Entry<UUID, PlayerState> entry : session.getPlayers().entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player != null) {
                restorePlayer(player, entry.getValue());
                if (teleport && lobby != null) {
                    player.teleport(lobby);
                }
            }
        }
    }

    private void cleanupIfEmpty(GameSession session) {
        if (session.playerCount() == 0) {
            session.cancelTasks();
            clearWalls(session);
            byArena.remove(session.getArenaName());
        }
    }

    private void snapshotPlayer(Player player, PlayerState state) {
        state.setReturnLocation(player.getLocation());
        state.setPreviousGameMode(player.getGameMode());
        state.setPreviousAllowFlight(player.getAllowFlight());
        state.setPreviousFlying(player.isFlying());
        state.setPreviousHealth(player.getHealth());
        state.setPreviousFood(player.getFoodLevel());
        state.setPreviousSaturation(player.getSaturation());
        state.setInventory(player.getInventory().getContents().clone());
        state.setArmor(player.getInventory().getArmorContents().clone());
        state.setOffhand(player.getInventory().getItemInOffHand().clone());
        state.setEffects(new ArrayList<>(player.getActivePotionEffects()));
        state.setPreviousExp(player.getExp());
        state.setPreviousLevel(player.getLevel());
    }

    private void restorePlayer(Player player, PlayerState state) {
        if (player == null || state == null) {
            return;
        }
        player.getActivePotionEffects().forEach(effect -> player.removePotionEffect(effect.getType()));
        if (state.getInventory() != null) {
            player.getInventory().setContents(state.getInventory());
        }
        if (state.getArmor() != null) {
            player.getInventory().setArmorContents(state.getArmor());
        }
        if (state.getOffhand() != null) {
            player.getInventory().setItemInOffHand(state.getOffhand());
        }
        for (PotionEffect effect : state.getEffects()) {
            player.addPotionEffect(effect);
        }
        if (state.getPreviousGameMode() != null) {
            player.setGameMode(state.getPreviousGameMode());
        }
        player.setAllowFlight(state.isPreviousAllowFlight());
        player.setFlying(state.isPreviousFlying() && state.isPreviousAllowFlight());
        double max = player.getAttribute(Attribute.MAX_HEALTH).getValue();
        player.setHealth(Math.min(Math.max(1.0, state.getPreviousHealth()), max));
        player.setFoodLevel(state.getPreviousFood());
        player.setSaturation(state.getPreviousSaturation());
        player.setExp(state.getPreviousExp());
        player.setLevel(state.getPreviousLevel());
        if (state.getReturnLocation() != null) {
            player.teleport(state.getReturnLocation());
        }
    }

    private void broadcast(GameSession session, String key, Map<String, String> placeholders, UUID except) {
        for (UUID uuid : session.getPlayers().keySet()) {
            if (except != null && except.equals(uuid)) {
                continue;
            }
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                plugin.getMessageService().send(player, key, placeholders);
            }
        }
    }

    private static Color parseColor(String name) {
        return switch (name.toUpperCase(Locale.ROOT)) {
            case "RED" -> Color.RED;
            case "BLUE" -> Color.BLUE;
            case "GREEN" -> Color.GREEN;
            case "LIME" -> Color.LIME;
            case "AQUA" -> Color.AQUA;
            case "YELLOW" -> Color.YELLOW;
            case "ORANGE" -> Color.ORANGE;
            case "PURPLE" -> Color.PURPLE;
            case "WHITE" -> Color.WHITE;
            default -> Color.LIME;
        };
    }
}
