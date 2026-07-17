package dev.genesi.slimewalls;

import dev.genesi.slimewalls.command.SlimeWallsAdminCommand;
import dev.genesi.slimewalls.command.SlimeWallsCommand;
import dev.genesi.slimewalls.economy.EconomyService;
import dev.genesi.slimewalls.listener.GameListener;
import dev.genesi.slimewalls.manager.ArenaManager;
import dev.genesi.slimewalls.manager.GameManager;
import dev.genesi.slimewalls.manager.MessageService;
import dev.genesi.slimewalls.manager.PointsService;
import dev.genesi.slimewalls.manager.WallPatternManager;
import org.bukkit.plugin.java.JavaPlugin;

public final class SlimeWallsPlugin extends JavaPlugin {

    private ArenaManager arenaManager;
    private GameManager gameManager;
    private PointsService pointsService;
    private EconomyService economyService;
    private MessageService messageService;
    private WallPatternManager wallPatternManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        this.messageService = new MessageService(this);
        this.economyService = new EconomyService(this);
        this.pointsService = new PointsService(this);
        this.wallPatternManager = new WallPatternManager(this);
        this.arenaManager = new ArenaManager(this);
        this.gameManager = new GameManager(this);

        wallPatternManager.load();
        arenaManager.load();
        pointsService.load();
        economyService.hook();

        SlimeWallsCommand playerCommand = new SlimeWallsCommand(this);
        SlimeWallsAdminCommand adminCommand = new SlimeWallsAdminCommand(this);
        getCommand("slimewalls").setExecutor(playerCommand);
        getCommand("slimewalls").setTabCompleter(playerCommand);
        getCommand("slimewallsadmin").setExecutor(adminCommand);
        getCommand("slimewallsadmin").setTabCompleter(adminCommand);

        getServer().getPluginManager().registerEvents(new GameListener(this), this);

        getLogger().info("SlimeWalls enabled. Patterns: " + wallPatternManager.getPatterns().size()
                + " | Economy: " + economyService.describe());
    }

    @Override
    public void onDisable() {
        if (gameManager != null) {
            gameManager.shutdown();
        }
        if (arenaManager != null) {
            arenaManager.save();
        }
        if (pointsService != null) {
            pointsService.save();
        }
    }

    public void reloadPlugin() {
        reloadConfig();
        messageService.reload();
        wallPatternManager.load();
        arenaManager.load();
        pointsService.load();
        economyService.hook();
    }

    public ArenaManager getArenaManager() {
        return arenaManager;
    }

    public GameManager getGameManager() {
        return gameManager;
    }

    public PointsService getPointsService() {
        return pointsService;
    }

    public EconomyService getEconomyService() {
        return economyService;
    }

    public MessageService getMessageService() {
        return messageService;
    }

    public WallPatternManager getWallPatternManager() {
        return wallPatternManager;
    }
}
