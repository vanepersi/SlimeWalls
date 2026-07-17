package dev.genesi.slimewalls.manager;

import dev.genesi.slimewalls.SlimeWallsPlugin;
import dev.genesi.slimewalls.model.WallPattern;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;

public final class WallPatternManager {

    private final SlimeWallsPlugin plugin;
    private final List<WallPattern> patterns = new ArrayList<>();
    private File file;

    public WallPatternManager(SlimeWallsPlugin plugin) {
        this.plugin = plugin;
    }

    public void load() {
        patterns.clear();
        file = new File(plugin.getDataFolder(), "walls.yml");
        if (!file.exists()) {
            plugin.saveResource("walls.yml", false);
        }
        FileConfiguration config = YamlConfiguration.loadConfiguration(file);
        try (InputStream in = plugin.getResource("walls.yml")) {
            if (in != null) {
                YamlConfiguration defaults = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
                config.setDefaults(defaults);
                config.options().copyDefaults(true);
                config.save(file);
            }
        } catch (IOException e) {
            plugin.getLogger().log(Level.WARNING, "Could not merge walls.yml defaults", e);
        }

        ConfigurationSection section = config.getConfigurationSection("patterns");
        if (section != null) {
            for (String key : section.getKeys(false)) {
                ConfigurationSection pattern = section.getConfigurationSection(key);
                if (pattern == null) {
                    continue;
                }
                int weight = pattern.getInt("weight", 1);
                List<String> tags = WallPattern.normalizeTags(pattern.getStringList("tags"));
                List<String> rows = pattern.getStringList("rows");
                patterns.add(WallPattern.fromRows(key, weight, tags, rows));
            }
        }

        if (patterns.isEmpty()) {
            patterns.add(WallPattern.fromRows("fallback", 1, List.of("stand"), List.of(
                    "#####",
                    "#   #",
                    "#   #",
                    "#####"
            )));
            plugin.getLogger().warning("No wall patterns loaded — using a fallback pattern.");
        } else {
            plugin.getLogger().info("Loaded " + patterns.size() + " wall patterns.");
        }
    }

    public WallPattern random() {
        int total = 0;
        for (WallPattern pattern : patterns) {
            total += pattern.getWeight();
        }
        int roll = ThreadLocalRandom.current().nextInt(Math.max(1, total));
        int cursor = 0;
        for (WallPattern pattern : patterns) {
            cursor += pattern.getWeight();
            if (roll < cursor) {
                return pattern;
            }
        }
        return patterns.getFirst();
    }

    public List<WallPattern> getPatterns() {
        return List.copyOf(patterns);
    }
}
