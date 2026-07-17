package dev.genesi.slimewalls.listener;

import dev.genesi.slimewalls.SlimeWallsPlugin;
import dev.genesi.slimewalls.model.GameSession;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;

public final class GameListener implements Listener {

    private final SlimeWallsPlugin plugin;

    public GameListener(SlimeWallsPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.getGameManager().leave(event.getPlayer(), false);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        plugin.getGameManager().getByPlayer(player.getUniqueId()).ifPresent(session -> {
            if (session.getState() == GameSession.State.RUNNING
                    || session.getState() == GameSession.State.STARTING
                    || session.getState() == GameSession.State.LOBBY_COUNTDOWN) {
                event.setCancelled(true);
            }
        });
    }

    @EventHandler
    public void onFood(FoodLevelChangeEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        plugin.getGameManager().getByPlayer(player.getUniqueId()).ifPresent(session -> {
            if (session.getState() == GameSession.State.RUNNING || session.getState() == GameSession.State.STARTING) {
                event.setCancelled(true);
            }
        });
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        plugin.getGameManager().getByPlayer(event.getPlayer().getUniqueId()).ifPresent(session -> {
            if (session.getState() != GameSession.State.WAITING) {
                event.setCancelled(true);
            }
        });
    }

    @EventHandler
    public void onSwap(PlayerSwapHandItemsEvent event) {
        plugin.getGameManager().getByPlayer(event.getPlayer().getUniqueId()).ifPresent(session -> {
            if (session.getState() == GameSession.State.RUNNING || session.getState() == GameSession.State.STARTING) {
                event.setCancelled(true);
            }
        });
    }
}
