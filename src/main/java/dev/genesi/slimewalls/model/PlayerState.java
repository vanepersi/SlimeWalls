package dev.genesi.slimewalls.model;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;

import java.util.ArrayList;
import java.util.Collection;
import java.util.UUID;

public final class PlayerState {

    private final UUID uuid;
    private final String name;
    private Team team;
    private boolean alive = true;
    private boolean eliminated;
    private int personalCoins;
    private Location returnLocation;
    private GameMode previousGameMode;
    private boolean previousAllowFlight;
    private boolean previousFlying;
    private double previousHealth;
    private int previousFood;
    private float previousSaturation;
    private ItemStack[] inventory;
    private ItemStack[] armor;
    private ItemStack offhand;
    private Collection<PotionEffect> effects = new ArrayList<>();
    private float previousExp;
    private int previousLevel;

    public PlayerState(Player player) {
        this.uuid = player.getUniqueId();
        this.name = player.getName();
    }

    public UUID getUuid() {
        return uuid;
    }

    public String getName() {
        return name;
    }

    public Team getTeam() {
        return team;
    }

    public void setTeam(Team team) {
        this.team = team;
    }

    public boolean isAlive() {
        return alive;
    }

    public void setAlive(boolean alive) {
        this.alive = alive;
    }

    public boolean isEliminated() {
        return eliminated;
    }

    public void setEliminated(boolean eliminated) {
        this.eliminated = eliminated;
    }

    public int getPersonalCoins() {
        return personalCoins;
    }

    public void addPersonalCoins(int amount) {
        if (amount > 0) {
            personalCoins += amount;
        }
    }

    public void setPersonalCoins(int personalCoins) {
        this.personalCoins = Math.max(0, personalCoins);
    }

    public Location getReturnLocation() {
        return returnLocation == null ? null : returnLocation.clone();
    }

    public void setReturnLocation(Location returnLocation) {
        this.returnLocation = returnLocation == null ? null : returnLocation.clone();
    }

    public GameMode getPreviousGameMode() {
        return previousGameMode;
    }

    public void setPreviousGameMode(GameMode previousGameMode) {
        this.previousGameMode = previousGameMode;
    }

    public boolean isPreviousAllowFlight() {
        return previousAllowFlight;
    }

    public void setPreviousAllowFlight(boolean previousAllowFlight) {
        this.previousAllowFlight = previousAllowFlight;
    }

    public boolean isPreviousFlying() {
        return previousFlying;
    }

    public void setPreviousFlying(boolean previousFlying) {
        this.previousFlying = previousFlying;
    }

    public double getPreviousHealth() {
        return previousHealth;
    }

    public void setPreviousHealth(double previousHealth) {
        this.previousHealth = previousHealth;
    }

    public int getPreviousFood() {
        return previousFood;
    }

    public void setPreviousFood(int previousFood) {
        this.previousFood = previousFood;
    }

    public float getPreviousSaturation() {
        return previousSaturation;
    }

    public void setPreviousSaturation(float previousSaturation) {
        this.previousSaturation = previousSaturation;
    }

    public ItemStack[] getInventory() {
        return inventory;
    }

    public void setInventory(ItemStack[] inventory) {
        this.inventory = inventory;
    }

    public ItemStack[] getArmor() {
        return armor;
    }

    public void setArmor(ItemStack[] armor) {
        this.armor = armor;
    }

    public ItemStack getOffhand() {
        return offhand;
    }

    public void setOffhand(ItemStack offhand) {
        this.offhand = offhand;
    }

    public Collection<PotionEffect> getEffects() {
        return effects;
    }

    public void setEffects(Collection<PotionEffect> effects) {
        this.effects = effects;
    }

    public float getPreviousExp() {
        return previousExp;
    }

    public void setPreviousExp(float previousExp) {
        this.previousExp = previousExp;
    }

    public int getPreviousLevel() {
        return previousLevel;
    }

    public void setPreviousLevel(int previousLevel) {
        this.previousLevel = previousLevel;
    }
}
