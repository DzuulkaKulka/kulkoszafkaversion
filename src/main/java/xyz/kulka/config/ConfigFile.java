package xyz.kulka.config;

import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;

public record ConfigFile(File file, YamlConfiguration configuration) {
}
