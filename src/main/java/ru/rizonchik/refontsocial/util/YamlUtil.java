package ru.rizonchik.refontsocial.util;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;

public final class YamlUtil {

    private static YamlConfiguration MESSAGES;
    private static YamlConfiguration GUI;
    private static YamlConfiguration TAGS;

    private YamlUtil() {
    }

    public static void saveResourceIfNotExists(JavaPlugin plugin, String name) {
        File f = new File(plugin.getDataFolder(), name);
        if (!f.exists()) {
            plugin.saveResource(name, false);
        }
    }

    public static void migrateResource(JavaPlugin plugin, String name) {
        File file = new File(plugin.getDataFolder(), name);
        if (!file.exists()) {
            plugin.saveResource(name, false);
            return;
        }

        YamlConfiguration current = YamlConfiguration.loadConfiguration(file);
        YamlConfiguration defaults = loadResource(name);
        if (defaults == null || !hasMissingKeys(current, defaults)) {
            return;
        }

        backup(file);

        YamlConfiguration merged = loadResource(name);
        if (merged == null) {
            return;
        }

        for (String key : current.getKeys(true)) {
            if (current.isConfigurationSection(key)) {
                continue;
            }
            merged.set(key, current.get(key));
        }

        save(file, merged);
    }

    private static boolean hasMissingKeys(YamlConfiguration current, YamlConfiguration defaults) {
        for (String key : defaults.getKeys(true)) {
            if (defaults.isConfigurationSection(key)) {
                continue;
            }
            if (!current.contains(key)) {
                return true;
            }
        }
        return false;
    }

    private static void backup(File file) {
        try {
            File folder = new File(file.getParentFile(), "backups");
            if (!folder.exists()) {
                folder.mkdirs();
            }

            String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date());
            File backup = new File(folder, file.getName() + "." + stamp + ".bak");
            Files.copy(file.toPath(), backup.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public static void reloadMessages(JavaPlugin plugin) {
        File f = new File(plugin.getDataFolder(), "messages.yml");
        MESSAGES = load(f);
    }

    public static void reloadGui(JavaPlugin plugin) {
        File f = new File(plugin.getDataFolder(), "gui.yml");
        GUI = load(f);
    }

    public static void reloadTags(JavaPlugin plugin) {
        File f = new File(plugin.getDataFolder(), "tags.yml");
        TAGS = load(f);
    }

    public static YamlConfiguration messages(JavaPlugin plugin) {
        if (MESSAGES == null) reloadMessages(plugin);
        return MESSAGES;
    }

    public static YamlConfiguration gui(JavaPlugin plugin) {
        if (GUI == null) reloadGui(plugin);
        return GUI;
    }

    public static YamlConfiguration tags(JavaPlugin plugin) {
        if (TAGS == null) reloadTags(plugin);
        return TAGS;
    }

    public static YamlConfiguration load(File file) {
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);

        try {
            if (file.getName().equalsIgnoreCase("messages.yml")) {
                YamlConfiguration def = loadResource("messages.yml");
                if (def != null) cfg.setDefaults(def);
            }
            if (file.getName().equalsIgnoreCase("gui.yml")) {
                YamlConfiguration def = loadResource("gui.yml");
                if (def != null) cfg.setDefaults(def);
            }
            if (file.getName().equalsIgnoreCase("tags.yml")) {
                YamlConfiguration def = loadResource("tags.yml");
                if (def != null) cfg.setDefaults(def);
            }
        } catch (Exception ignored) {
        }

        return cfg;
    }

    private static YamlConfiguration loadResource(String name) {
        InputStream stream = YamlUtil.class.getClassLoader().getResourceAsStream(name);
        if (stream == null) {
            return null;
        }

        InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8);
        return YamlConfiguration.loadConfiguration(reader);
    }

    public static void save(File file, YamlConfiguration cfg) {
        try {
            if (!file.getParentFile().exists()) file.getParentFile().mkdirs();
            cfg.save(file);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
