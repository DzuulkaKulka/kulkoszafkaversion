package xyz.kulka;

import org.bukkit.command.Command;
import org.bukkit.command.CommandMap;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;
import xyz.kulka.command.AdminSzafkaCommand;
import xyz.kulka.command.SzafkaCommand;
import xyz.kulka.config.ConfigManager;
import xyz.kulka.equipment.EquipmentService;
import xyz.kulka.gui.AdminPanelGui;
import xyz.kulka.gui.AdminWardrobeGui;
import xyz.kulka.gui.WardrobeGui;
import xyz.kulka.listener.AdminWardrobeGuiListener;
import xyz.kulka.listener.CosmeticEffectListener;
import xyz.kulka.listener.CosmeticGameplayListener;
import xyz.kulka.listener.CosmeticUseListener;
import xyz.kulka.listener.WardrobeGuiListener;
import xyz.kulka.registry.CosmeticRegistry;
import xyz.kulka.service.CosmeticItemService;
import xyz.kulka.service.CostumeAbilityService;
import xyz.kulka.service.CostumeVisualService;
import xyz.kulka.service.CosmeticPowerService;
import xyz.kulka.service.AdminPanelService;
import xyz.kulka.service.ArmorDurabilityPreviewService;
import xyz.kulka.service.EconomyService;
import xyz.kulka.service.MessageService;
import xyz.kulka.service.PetVisualService;
import xyz.kulka.service.SantaSnowService;
import xyz.kulka.service.VersionCheckService;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public final class KulkoSzafka extends JavaPlugin {

    private ConfigManager configManager;
    private CosmeticRegistry cosmeticRegistry;
    private AdminPanelGui adminPanelGui;
    private AdminWardrobeGui adminWardrobeGui;
    private WardrobeGui wardrobeGui;
    private CosmeticItemService cosmeticItemService;
    private EquipmentService equipmentService;
    private CosmeticPowerService cosmeticPowerService;
    private MessageService messageService;
    private EconomyService economyService;
    private CostumeAbilityService costumeAbilityService;
    private AdminPanelService adminPanelService;
    private SantaSnowService santaSnowService;
    private VersionCheckService versionCheckService;
    private PetVisualService petVisualService;
    private CostumeVisualService costumeVisualService;
    private ArmorDurabilityPreviewService armorDurabilityPreviewService;
    private SzafkaCommand szafkaCommand;
    private AdminSzafkaCommand adminSzafkaCommand;

    @Override
    public void onEnable() {

        int pluginId = 30652;
        Metrics metrics = new Metrics(this, pluginId);

        this.configManager = new ConfigManager(this);
        this.configManager.saveDefaults();

        this.cosmeticRegistry = new CosmeticRegistry(this, this.configManager);
        this.cosmeticRegistry.reload();

        this.adminPanelGui = new AdminPanelGui(this);
        this.adminWardrobeGui = new AdminWardrobeGui(this, this.configManager);
        this.wardrobeGui = new WardrobeGui(this, this.configManager);
        this.cosmeticItemService = new CosmeticItemService(this, this.configManager, this.cosmeticRegistry);
        this.equipmentService = new EquipmentService(this, this.cosmeticRegistry);
        this.cosmeticPowerService = new CosmeticPowerService(this, this.configManager);
        this.messageService = new MessageService(this, this.configManager);
        this.economyService = new EconomyService(this);
        this.costumeAbilityService = new CostumeAbilityService(this);
        this.adminPanelService = new AdminPanelService(this);
        this.santaSnowService = new SantaSnowService(this);
        this.versionCheckService = new VersionCheckService(this);
        this.petVisualService = new PetVisualService(this);
        this.costumeVisualService = new CostumeVisualService(this);
        this.armorDurabilityPreviewService = new ArmorDurabilityPreviewService(this);
        this.cosmeticPowerService.start();
        this.costumeAbilityService.start();
        this.santaSnowService.start();
        this.versionCheckService.start();
        this.petVisualService.start();
        this.costumeVisualService.start();
        this.armorDurabilityPreviewService.start();
        registerCommands();
        registerListeners();
    }

    @Override
    public void onDisable() {
        if (this.santaSnowService != null) {
            this.santaSnowService.stop();
        }
        if (this.costumeAbilityService != null) {
            this.costumeAbilityService.stop();
        }
        if (this.petVisualService != null) {
            this.petVisualService.stop();
        }
        if (this.costumeVisualService != null) {
            this.costumeVisualService.stop();
        }
        if (this.armorDurabilityPreviewService != null) {
            this.armorDurabilityPreviewService.stop();
        }
    }

    public ConfigManager getConfigManager() {
        return this.configManager;
    }

    public CosmeticRegistry getCosmeticRegistry() {
        return this.cosmeticRegistry;
    }

    public WardrobeGui getWardrobeGui() {
        return this.wardrobeGui;
    }

    public AdminPanelGui getAdminPanelGui() {
        return this.adminPanelGui;
    }

    public AdminWardrobeGui getAdminWardrobeGui() {
        return this.adminWardrobeGui;
    }

    public CosmeticItemService getCosmeticItemService() {
        return this.cosmeticItemService;
    }

    public EquipmentService getEquipmentService() {
        return this.equipmentService;
    }

    public CosmeticPowerService getCosmeticPowerService() {
        return this.cosmeticPowerService;
    }

    public MessageService getMessageService() {
        return this.messageService;
    }

    public EconomyService getEconomyService() {
        return this.economyService;
    }

    public CostumeAbilityService getCostumeAbilityService() {
        return this.costumeAbilityService;
    }

    public AdminPanelService getAdminPanelService() {
        return this.adminPanelService;
    }

    public SantaSnowService getSantaSnowService() {
        return this.santaSnowService;
    }

    public VersionCheckService getVersionCheckService() {
        return this.versionCheckService;
    }

    public CostumeVisualService getCostumeVisualService() {
        return this.costumeVisualService;
    }

    private void registerCommands() {
        this.szafkaCommand = new SzafkaCommand(this);
        this.adminSzafkaCommand = new AdminSzafkaCommand(this);
        registerBukkitCommand(new BukkitCommandAdapter(
                "szafka",
                "Otwiera szafkę gracza.",
                List.of(),
                (sender, args) -> this.szafkaCommand.execute(sender, args),
                args -> this.szafkaCommand.suggest(args)
        ));
        registerBukkitCommand(new BukkitCommandAdapter(
                "aszafka",
                "Komendy administracyjne szafki.",
                List.of("aszafa"),
                (sender, args) -> this.adminSzafkaCommand.execute(sender, args),
                args -> this.adminSzafkaCommand.suggest(args)
        ));
    }

    private void registerBukkitCommand(Command command) {
        try {
            Method getCommandMapMethod = getServer().getClass().getMethod("getCommandMap");
            CommandMap commandMap = (CommandMap) getCommandMapMethod.invoke(getServer());
            commandMap.register(getName().toLowerCase(java.util.Locale.ROOT), command);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Nie udało się zarejestrować komendy " + command.getName(), exception);
        }
    }

    private void registerListeners() {
        getServer().getPluginManager().registerEvents(new CosmeticUseListener(this), this);
        getServer().getPluginManager().registerEvents(new CosmeticEffectListener(this), this);
        getServer().getPluginManager().registerEvents(new CosmeticGameplayListener(this), this);
        getServer().getPluginManager().registerEvents(this.costumeAbilityService, this);
        getServer().getPluginManager().registerEvents(this.adminPanelService, this);
        getServer().getPluginManager().registerEvents(this.santaSnowService, this);
        getServer().getPluginManager().registerEvents(this.versionCheckService, this);
        getServer().getPluginManager().registerEvents(this.petVisualService, this);
        getServer().getPluginManager().registerEvents(this.costumeVisualService, this);
        getServer().getPluginManager().registerEvents(new WardrobeGuiListener(this), this);
        getServer().getPluginManager().registerEvents(new AdminWardrobeGuiListener(this), this);
    }

    private static final class BukkitCommandAdapter extends Command {

        private final CommandExecutor executor;
        private final TabSuggester tabSuggester;

        private BukkitCommandAdapter(String name, String description, List<String> aliases, CommandExecutor executor, TabSuggester tabSuggester) {
            super(name, description, "/" + name, aliases);
            this.executor = executor;
            this.tabSuggester = tabSuggester;
        }

        @Override
        public boolean execute(CommandSender sender, String commandLabel, String[] args) {
            this.executor.execute(sender, args);
            return true;
        }

        @Override
        public List<String> tabComplete(CommandSender sender, String alias, String[] args) {
            return new ArrayList<>(this.tabSuggester.suggest(args));
        }
    }

    @FunctionalInterface
    private interface CommandExecutor {

        void execute(CommandSender sender, String[] args);
    }

    @FunctionalInterface
    private interface TabSuggester {

        Collection<String> suggest(String[] args);
    }
}
