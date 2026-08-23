package xyz.kulka.service;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredServiceProvider;
import xyz.kulka.KulkoSzafka;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class EconomyService {

    private final KulkoSzafka plugin;
    private EconomyProvider provider;

    public EconomyService(KulkoSzafka plugin) {
        this.plugin = plugin;
        hook();
    }

    public boolean isAvailable() {
        if (this.provider == null) {
            hook();
        }
        return this.provider != null;
    }

    public String providerName() {
        return this.provider == null ? "brak" : this.provider.name();
    }

    public double transfer(OfflinePlayer from, OfflinePlayer to, double amount) {
        if (!isAvailable() || amount <= 0.0D) {
            return 0.0D;
        }

        try {
            double balance = getBalance(from);
            double finalAmount = Math.min(balance, amount);
            if (finalAmount <= 0.0D || !withdraw(from, finalAmount)) {
                return 0.0D;
            }
            if (!deposit(to, finalAmount)) {
                deposit(from, finalAmount);
                return 0.0D;
            }
            return finalAmount;
        } catch (ReflectiveOperationException exception) {
            return 0.0D;
        }
    }

    public double getBalance(OfflinePlayer player) throws ReflectiveOperationException {
        if (!isAvailable()) {
            return 0.0D;
        }
        try {
            return this.provider.getBalance(player);
        } catch (Exception exception) {
            throw new ReflectiveOperationException(exception);
        }
    }

    public boolean withdraw(OfflinePlayer player, double amount) {
        if (!isAvailable() || amount <= 0.0D) {
            return false;
        }
        try {
            return this.provider.withdraw(player, amount);
        } catch (Exception exception) {
            return false;
        }
    }

    public boolean deposit(OfflinePlayer player, double amount) {
        if (!isAvailable() || amount <= 0.0D) {
            return false;
        }
        try {
            return this.provider.deposit(player, amount);
        } catch (Exception exception) {
            return false;
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private void hook() {
        this.provider = null;

        try {
            Class economyClass = Class.forName("net.milkbowl.vault.economy.Economy");
            RegisteredServiceProvider registration = Bukkit.getServicesManager().getRegistration(economyClass);
            if (registration != null) {
                this.provider = new VaultEconomyProvider(economyClass, registration.getProvider());
                this.plugin.getLogger().info("Podłączono ekonomię: " + this.provider.name());
                return;
            }
        } catch (ReflectiveOperationException ignored) {
        }

        this.provider = tryEssentialsX();
        if (this.provider == null) {
            this.provider = tryCmi();
        }
        if (this.provider == null) {
            this.provider = tryPluginProvider(List.of("Kulka-Economy", "KulkaEconomy", "EssentialsLite"));
        }
        if (this.provider == null) {
            this.provider = tryRegisteredEconomyService();
        }

        if (this.provider != null) {
            this.plugin.getLogger().info("Podłączono ekonomię: " + this.provider.name());
        } else {
            this.plugin.getLogger().warning("Nie znaleziono ekonomii. Obsługiwane: Vault, EssentialsX, EssentialsLite, CMI, Kulka-Economy.");
        }
    }

    private EconomyProvider tryEssentialsX() {
        try {
            Class<?> economyClass = Class.forName("com.earth2me.essentials.api.Economy");
            Method getMoney = economyClass.getMethod("getMoneyExact", String.class);
            Method subtract = economyClass.getMethod("subtract", String.class, BigDecimal.class);
            Method add = economyClass.getMethod("add", String.class, BigDecimal.class);
            return new EssentialsEconomyProvider("EssentialsX", getMoney, subtract, add);
        } catch (ReflectiveOperationException exception) {
            return null;
        }
    }

    private EconomyProvider tryCmi() {
        try {
            Class<?> cmiClass = Class.forName("com.Zrips.CMI.CMI");
            Object cmi = cmiClass.getMethod("getInstance").invoke(null);
            Object playerManager = invokeNoArgs(cmi, "getPlayerManager");
            return new CmiEconomyProvider(playerManager);
        } catch (ReflectiveOperationException exception) {
            return null;
        }
    }

    private EconomyProvider tryPluginProvider(List<String> pluginNames) {
        for (String pluginName : pluginNames) {
            Plugin economyPlugin = Bukkit.getPluginManager().getPlugin(pluginName);
            if (economyPlugin == null || !economyPlugin.isEnabled()) {
                continue;
            }

            Object candidate = findEconomyObject(economyPlugin);
            if (candidate != null) {
                return new GenericEconomyProvider(pluginName, candidate);
            }
        }
        return null;
    }

    private EconomyProvider tryRegisteredEconomyService() {
        for (Class<?> serviceClass : Bukkit.getServicesManager().getKnownServices()) {
            String normalizedName = serviceClass.getName().toLowerCase(Locale.ROOT);
            if (!normalizedName.contains("economy") && !normalizedName.contains("eco")) {
                continue;
            }

            RegisteredServiceProvider<?> registration = Bukkit.getServicesManager().getRegistration(serviceClass);
            if (registration == null || registration.getProvider() == null) {
                continue;
            }

            Object candidate = registration.getProvider();
            if (hasGenericEconomyMethods(candidate)) {
                return new GenericEconomyProvider(serviceClass.getSimpleName(), candidate);
            }
        }
        return null;
    }

    private Object findEconomyObject(Object pluginObject) {
        if (hasGenericEconomyMethods(pluginObject)) {
            return pluginObject;
        }

        for (String methodName : List.of("getEconomy", "getEconomyService", "economy", "economyService")) {
            try {
                Object result = invokeNoArgs(pluginObject, methodName);
                if (result != null && hasGenericEconomyMethods(result)) {
                    return result;
                }
            } catch (ReflectiveOperationException ignored) {
            }
        }
        return null;
    }

    private boolean hasGenericEconomyMethods(Object candidate) {
        return findMethod(candidate.getClass(), List.of("getBalance", "balance", "money"), true) != null
                && findMethod(candidate.getClass(), List.of("withdraw", "withdrawPlayer", "remove", "take", "subtract", "subtractMoney", "removeBalance"), true) != null
                && findMethod(candidate.getClass(), List.of("deposit", "depositPlayer", "add", "give", "addMoney", "addBalance"), true) != null;
    }

    private static Object invokeNoArgs(Object target, String methodName) throws ReflectiveOperationException {
        Method method = target.getClass().getMethod(methodName);
        return method.invoke(target);
    }

    private interface EconomyProvider {

        String name();

        double getBalance(OfflinePlayer player) throws Exception;

        boolean withdraw(OfflinePlayer player, double amount) throws Exception;

        boolean deposit(OfflinePlayer player, double amount) throws Exception;
    }

    private record VaultEconomyProvider(Class<?> economyClass, Object provider) implements EconomyProvider {

        @Override
        public String name() {
            return "Vault";
        }

        @Override
        public double getBalance(OfflinePlayer player) throws Exception {
            Object result = this.economyClass.getMethod("getBalance", OfflinePlayer.class).invoke(this.provider, player);
            return result instanceof Number number ? number.doubleValue() : 0.0D;
        }

        @Override
        public boolean withdraw(OfflinePlayer player, double amount) throws Exception {
            this.economyClass.getMethod("withdrawPlayer", OfflinePlayer.class, double.class).invoke(this.provider, player, amount);
            return true;
        }

        @Override
        public boolean deposit(OfflinePlayer player, double amount) throws Exception {
            this.economyClass.getMethod("depositPlayer", OfflinePlayer.class, double.class).invoke(this.provider, player, amount);
            return true;
        }
    }

    private record EssentialsEconomyProvider(String name, Method getMoney, Method subtract, Method add) implements EconomyProvider {

        @Override
        public double getBalance(OfflinePlayer player) throws Exception {
            Object result = this.getMoney.invoke(null, player.getName());
            if (result instanceof BigDecimal bigDecimal) {
                return bigDecimal.doubleValue();
            }
            return result instanceof Number number ? number.doubleValue() : 0.0D;
        }

        @Override
        public boolean withdraw(OfflinePlayer player, double amount) throws Exception {
            this.subtract.invoke(null, player.getName(), BigDecimal.valueOf(amount));
            return true;
        }

        @Override
        public boolean deposit(OfflinePlayer player, double amount) throws Exception {
            this.add.invoke(null, player.getName(), BigDecimal.valueOf(amount));
            return true;
        }
    }

    private static final class CmiEconomyProvider implements EconomyProvider {

        private final Object playerManager;

        private CmiEconomyProvider(Object playerManager) {
            this.playerManager = playerManager;
        }

        @Override
        public String name() {
            return "CMI";
        }

        @Override
        public double getBalance(OfflinePlayer player) throws Exception {
            Object user = getUser(player);
            Object result = invokeByName(user, List.of("getBalance", "getMoney"), List.of());
            return result instanceof Number number ? number.doubleValue() : 0.0D;
        }

        @Override
        public boolean withdraw(OfflinePlayer player, double amount) throws Exception {
            Object user = getUser(player);
            if (tryInvokeByName(user, List.of("withdraw", "takeMoney", "removeMoney"), List.of(amount))) {
                return true;
            }
            double balance = getBalance(player);
            invokeByName(user, List.of("setBalance", "setMoney"), List.of(balance - amount));
            return true;
        }

        @Override
        public boolean deposit(OfflinePlayer player, double amount) throws Exception {
            Object user = getUser(player);
            if (tryInvokeByName(user, List.of("deposit", "addMoney"), List.of(amount))) {
                return true;
            }
            double balance = getBalance(player);
            invokeByName(user, List.of("setBalance", "setMoney"), List.of(balance + amount));
            return true;
        }

        private Object getUser(OfflinePlayer player) throws Exception {
            Object user = invokeByName(this.playerManager, List.of("getUser"), List.of(player.getUniqueId()));
            if (user == null && player.getName() != null) {
                user = invokeByName(this.playerManager, List.of("getUser"), List.of(player.getName()));
            }
            if (user == null) {
                throw new ReflectiveOperationException("Nie znaleziono użytkownika CMI.");
            }
            return user;
        }
    }

    private record GenericEconomyProvider(String name, Object provider) implements EconomyProvider {

        @Override
        public double getBalance(OfflinePlayer player) throws Exception {
            Object result = invokePlayerAmountMethod(this.provider, List.of("getBalance", "balance", "money"), player, null);
            return result instanceof Number number ? number.doubleValue() : 0.0D;
        }

        @Override
        public boolean withdraw(OfflinePlayer player, double amount) throws Exception {
            invokePlayerAmountMethod(this.provider, List.of("withdraw", "withdrawPlayer", "remove", "take", "subtract", "subtractMoney", "removeBalance"), player, amount);
            return true;
        }

        @Override
        public boolean deposit(OfflinePlayer player, double amount) throws Exception {
            invokePlayerAmountMethod(this.provider, List.of("deposit", "depositPlayer", "add", "give", "addMoney", "addBalance"), player, amount);
            return true;
        }
    }

    private static Method findMethod(Class<?> type, List<String> names, boolean allowAnyParameters) {
        for (Method method : type.getMethods()) {
            if (!names.contains(method.getName())) {
                continue;
            }
            if (allowAnyParameters || method.getParameterCount() <= 2) {
                return method;
            }
        }
        return null;
    }

    private static Object invokePlayerAmountMethod(Object target, List<String> names, OfflinePlayer player, Double amount) throws Exception {
        for (Method method : target.getClass().getMethods()) {
            if (!names.contains(method.getName())) {
                continue;
            }

            Object[] arguments = buildArguments(method.getParameterTypes(), player, amount);
            if (arguments == null) {
                continue;
            }

            return method.invoke(target, arguments);
        }
        throw new NoSuchMethodException("Brak metody ekonomii: " + names);
    }

    private static Object invokeByName(Object target, List<String> names, List<Object> values) throws Exception {
        for (Method method : target.getClass().getMethods()) {
            if (!names.contains(method.getName()) || method.getParameterCount() != values.size()) {
                continue;
            }

            Object[] arguments = buildArguments(method.getParameterTypes(), values);
            if (arguments == null) {
                continue;
            }
            return method.invoke(target, arguments);
        }
        throw new NoSuchMethodException("Brak metody: " + names);
    }

    private static boolean tryInvokeByName(Object target, List<String> names, List<Object> values) {
        try {
            invokeByName(target, names, values);
            return true;
        } catch (Exception exception) {
            return false;
        }
    }

    private static Object[] buildArguments(Class<?>[] parameterTypes, OfflinePlayer player, Double amount) {
        if (parameterTypes.length == 0 || parameterTypes.length > 2) {
            return null;
        }

        Object[] arguments = new Object[parameterTypes.length];
        boolean usedPlayer = false;
        boolean usedAmount = amount == null;
        for (int index = 0; index < parameterTypes.length; index++) {
            Class<?> parameterType = parameterTypes[index];
            if (!usedPlayer && OfflinePlayer.class.isAssignableFrom(parameterType)) {
                arguments[index] = player;
                usedPlayer = true;
            } else if (!usedPlayer && UUID.class.isAssignableFrom(parameterType)) {
                arguments[index] = player.getUniqueId();
                usedPlayer = true;
            } else if (!usedPlayer && String.class.isAssignableFrom(parameterType) && player.getName() != null) {
                arguments[index] = player.getName();
                usedPlayer = true;
            } else if (!usedAmount && supportsDouble(parameterType)) {
                arguments[index] = castAmount(parameterType, amount);
                usedAmount = true;
            } else {
                return null;
            }
        }
        return usedPlayer && usedAmount ? arguments : null;
    }

    private static Object[] buildArguments(Class<?>[] parameterTypes, List<Object> values) {
        if (parameterTypes.length != values.size()) {
            return null;
        }

        Object[] arguments = new Object[parameterTypes.length];
        for (int index = 0; index < parameterTypes.length; index++) {
            Object value = values.get(index);
            Class<?> parameterType = parameterTypes[index];
            if (value instanceof Double doubleValue && supportsDouble(parameterType)) {
                arguments[index] = castAmount(parameterType, doubleValue);
            } else if (value != null && boxed(parameterType).isAssignableFrom(value.getClass())) {
                arguments[index] = value;
            } else {
                return null;
            }
        }
        return arguments;
    }

    private static boolean supportsDouble(Class<?> type) {
        Class<?> boxed = boxed(type);
        return boxed == Double.class || boxed == Float.class || boxed == BigDecimal.class || boxed == Integer.class || boxed == Long.class;
    }

    private static Object castAmount(Class<?> type, double amount) {
        Class<?> boxed = boxed(type);
        if (boxed == BigDecimal.class) {
            return BigDecimal.valueOf(amount);
        }
        if (boxed == Float.class) {
            return (float) amount;
        }
        if (boxed == Integer.class) {
            return (int) Math.round(amount);
        }
        if (boxed == Long.class) {
            return Math.round(amount);
        }
        return amount;
    }

    private static Class<?> boxed(Class<?> type) {
        if (!type.isPrimitive()) {
            return type;
        }
        if (type == double.class) {
            return Double.class;
        }
        if (type == float.class) {
            return Float.class;
        }
        if (type == int.class) {
            return Integer.class;
        }
        if (type == long.class) {
            return Long.class;
        }
        if (type == boolean.class) {
            return Boolean.class;
        }
        return type;
    }
}
