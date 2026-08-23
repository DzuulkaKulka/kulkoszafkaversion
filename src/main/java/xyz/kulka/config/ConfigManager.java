package xyz.kulka.config;

import xyz.kulka.KulkoSzafka;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;

public final class ConfigManager {

    private final KulkoSzafka plugin;

    public ConfigManager(KulkoSzafka plugin) {
        this.plugin = plugin;
    }

    public void saveDefaults() {
        saveIfMissing("config.yml");
        saveIfMissing("gui.yml");
        saveIfMissing("pets/aniolek.yml");
        saveIfMissing("pets/pancernik.yml");
        saveIfMissing("pets/pudzianek.yml");
        saveIfMissing("pets/pedziwiatr.yml");
        saveIfMissing("pets/glodomorek.yml");
        saveIfMissing("pets/skalniaczek.yml");
        saveIfMissing("pets/biznesmenik.yml");
        saveIfMissing("pets/discordzik.yml");
        saveIfMissing("pets/duszek.yml");
        saveIfMissing("pets/nietoperek.yml");
        saveIfMissing("pets/reniferek.yml");
        saveIfMissing("pets/balwanek.yml");
        saveIfMissing("pets/golemik.yml");
        saveIfMissing("pets/eustachy.yml");
        saveIfMissing("pets/enderman.yml");
        saveIfMissing("pets/zajaczek.yml");
        saveIfMissing("pets/pisklak.yml");
        saveIfMissing("pets/cukiereczek.yml");
        saveIfMissing("pets/rozdymek.yml");
        saveIfMissing("pets/pajak.yml");
        saveIfMissing("pets/sowa.yml");
        saveIfMissing("pets/drakula.yml");
        saveIfMissing("pets/elfik.yml");
        saveIfMissing("pets/pierniczek.yml");
        saveIfMissing("pets/paczus.yml");
        saveIfMissing("pets/telekrolik.yml");
        saveIfMissing("pets/bobas.yml");
        saveIfMissing("pets/cyber-obronca.yml");
        saveIfMissing("pets/torcik.yml");
        saveIfMissing("pets/szpieg.yml");
        saveIfMissing("costumes/mikolaja.yml");
        saveIfMissing("costumes/prezydenta.yml");
        saveIfMissing("costumes/walentynkowy.yml");
        saveIfMissing("costumes/wampira.yml");
        saveIfMissing("costumes/przeciwzakazeniowy.yml");
        saveIfMissing("costumes/zabojczegokrolika.yml");
        saveIfMissing("costumes/malegourwisa.yml");
        saveIfMissing("costumes/pirata.yml");
        saveIfMissing("costumes/nurkaglebinowego.yml");
        saveIfMissing("costumes/mima.yml");
        saveIfMissing("costumes/grincha.yml");
        saveIfMissing("messages.yml");
    }

    public ConfigFile load(String fileName) {
        File file = new File(this.plugin.getDataFolder(), fileName);
        return new ConfigFile(file, YamlConfiguration.loadConfiguration(file));
    }

    private void saveIfMissing(String fileName) {
        File file = new File(this.plugin.getDataFolder(), fileName);
        if (!file.exists()) {
            this.plugin.saveResource(fileName, false);
        }
    }
}
