package dev.genesi.slimewalls.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class Team {

    private final String id;
    private final String displayName;
    private final String colorCode;
    private final List<UUID> members = new ArrayList<>();
    private int teamCoins;

    public Team(String id, String displayName, String colorCode) {
        this.id = id;
        this.displayName = displayName;
        this.colorCode = colorCode == null ? "&f" : colorCode;
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getColorCode() {
        return colorCode;
    }

    public List<UUID> getMembers() {
        return members;
    }

    public void addMember(UUID uuid) {
        if (!members.contains(uuid)) {
            members.add(uuid);
        }
    }

    public int getTeamCoins() {
        return teamCoins;
    }

    public void addCoins(int amount) {
        if (amount > 0) {
            teamCoins += amount;
        }
    }

    public String coloredName() {
        return colorCode + displayName;
    }

    public static String colorCodeFor(String name) {
        return switch (name.toUpperCase(Locale.ROOT)) {
            case "RED" -> "&c";
            case "BLUE" -> "&9";
            case "GREEN" -> "&a";
            case "YELLOW" -> "&e";
            case "AQUA" -> "&b";
            case "LIGHT_PURPLE", "PURPLE" -> "&d";
            case "GOLD" -> "&6";
            case "WHITE" -> "&f";
            case "GRAY", "GREY" -> "&7";
            default -> "&f";
        };
    }
}
