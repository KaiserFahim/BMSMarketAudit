/*
 * Decompiled with CFR 0.152.
 */
package bms.marketaudit;

import dev.lone.itemsadder.api.CustomStack;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.FileVisitOption;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.stream.Stream;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

public final class BMSMarketAudit
extends JavaPlugin
implements CommandExecutor {
    public void onEnable() {
        this.getCommand("bmsmarketaudit").setExecutor((CommandExecutor)this);
    }

    static void require(boolean bl, String string) {
        if (!bl) {
            throw new IllegalStateException(string);
        }
    }

    public boolean onCommand(CommandSender commandSender, Command command, String string, String[] stringArray) {
        if (!commandSender.hasPermission("bmsmarket.admin")) {
            return true;
        }
        try {
            if (stringArray.length > 0 && stringArray[0].equals("export")) {
                this.export(commandSender);
                return true;
            }
            this.audit(commandSender);
        }
        catch (Throwable throwable) {
            this.getLogger().log(Level.SEVERE, "Market audit failed", throwable);
            commandSender.sendMessage("BMS MARKET AUDIT FAILED: " + String.valueOf(throwable));
        }
        return true;
    }

    void export(CommandSender commandSender) throws Exception {
        Object object;
        Object object2;
        this.getDataFolder().mkdirs();
        YamlConfiguration yamlConfiguration = new YamlConfiguration();
        ArrayList<Object> arrayList = new ArrayList<Object>();
        for (Object object3 : CustomStack.getNamespacedIdsInRegistry()) {
            String string = object3.toString();
            object2 = CustomStack.getInstance((String)string);
            if (object2 == null) continue;
            object = object2.getItemStack().clone();
            object.setAmount(1);
            LinkedHashMap<String, String> linkedHashMap = new LinkedHashMap<String, String>();
            linkedHashMap.put("id", string);
            linkedHashMap.put("material", object.getType().name());
            String object4 = object.hasItemMeta() && object.getItemMeta().hasDisplayName() ? object.getItemMeta().getDisplayName() : string;
            linkedHashMap.put("name", object4);
            if (string.startsWith("playbox_custom_crops:") || (string + object4).toLowerCase().matches(".*(lost.?soul|pink.?mushroom|teal.?mushroom|ashen.?bloom).*")) {
                linkedHashMap.put("item_bytes", Base64.getEncoder().encodeToString(object.serializeAsBytes()));
            }
            arrayList.add(linkedHashMap);
        }
        yamlConfiguration.set("entries", arrayList);
        yamlConfiguration.save(new File(this.getDataFolder(), "registry.yml"));
        ArrayList arrayList2 = new ArrayList();
        for (String string : List.of("MythicMobs/items", "MythicMobs/packs", "MMOItems/item", "EcoItems/items", "EcoMobs/mobs")) {
            object2 = this.getDataFolder().getParentFile().toPath().resolve(string);
            if (!Files.exists((Path)object2, new LinkOption[0])) continue;
            object = Files.walk((Path)object2, new FileVisitOption[0]);
            try {
                for (Path path2 : object.filter(path -> path.toString().endsWith(".yml")).toList()) {
                    int n = 0;
                    for (String string2 : Files.readAllLines(path2)) {
                        ++n;
                        if (!string2.toLowerCase().matches(".*(lost[_ -]?soul|pink[_ -]?mushroom|teal[_ -]?mushroom|ashen[_ -]?bloom).*")) continue;
                        arrayList2.add(String.valueOf(path2) + ":" + n + ":" + string2);
                    }
                }
            }
            finally {
                if (object == null) continue;
                object.close();
            }
        }
        Files.write(new File(this.getDataFolder(), "custom-drop-search.txt").toPath(), (Iterable<? extends CharSequence>)arrayList2, new OpenOption[0]);
        commandSender.sendMessage("BMS MARKET EXPORT PASS: items=" + arrayList.size() + " customDropDefinitionMatches=" + arrayList2.size());
    }

    void audit(CommandSender commandSender) throws Exception {
        Material material;
        YamlConfiguration yamlConfiguration;
        File file = new File(this.getDataFolder().getParentFile(), "PixelProfiler");
        int n = 0;
        int n2 = 0;
        int n3 = 0;
        Plugin plugin = Bukkit.getPluginManager().getPlugin("PixelProfiler");
        Field field = plugin.getClass().getDeclaredField("shopManager");
        field.setAccessible(true);
        Object object3 = field.get(plugin);
        Field field2 = object3.getClass().getDeclaredField("customItems");
        field2.setAccessible(true);
        Object object4 = field2.get(object3);
        Method method = object4.getClass().getMethod("getItem", String.class);
        Field field3 = object3.getClass().getDeclaredField("stockedKeys");
        field3.setAccessible(true);
        BMSMarketAudit.require(((Set)field3.get(object3)).isEmpty(), "Native stocked item registry is not empty");
        ArrayList arrayList = new ArrayList();
        try (Stream<Path> stream = Files.walk(new File(file, "shops").toPath(), new FileVisitOption[0]);){
            for (Path object22 : stream.filter(path -> path.toString().endsWith(".yml")).toList()) {
                String string;
                yamlConfiguration = YamlConfiguration.loadConfiguration((File)object22.toFile());
                ConfigurationSection configurationSection = yamlConfiguration.getConfigurationSection("items");
                if (configurationSection == null || (string = new File(file, "shops").toPath().relativize(object22).toString().replace('\\', '/')).equals("example.yml") || string.startsWith("market/premiums/")) continue;
                ++n;
                material = new HashSet();
                for (String string2 : configurationSection.getKeys(false)) {
                    String string3;
                    ConfigurationSection configurationSection2 = configurationSection.getConfigurationSection(string2);
                    if (configurationSection2 == null || !configurationSection2.contains("trade")) continue;
                    ++n2;
                    BMSMarketAudit.require(!configurationSection2.getBoolean("trade.stocked") && !configurationSection2.getBoolean("trade.stock"), "Stock still enabled " + String.valueOf(object22) + " " + string2);
                    String string4 = configurationSection2.getString("trade.mode", "");
                    BMSMarketAudit.require(Set.of("BUY", "SELL", "BOTH").contains(string4), "Bad trade mode");
                    if (!string4.equals("SELL")) {
                        BMSMarketAudit.require(configurationSection2.getConfigurationSection("trade.buy") != null && configurationSection2.getConfigurationSection("trade.buy").getValues(false).values().stream().anyMatch(object -> {
                            Number number;
                            return object instanceof Number && (number = (Number)object).doubleValue() > 0.0;
                        }), "Missing buy price " + string2);
                    }
                    if (!string4.equals("BUY")) {
                        BMSMarketAudit.require(configurationSection2.getConfigurationSection("trade.sell") != null && configurationSection2.getConfigurationSection("trade.sell").getValues(false).values().stream().anyMatch(object -> {
                            Number number;
                            return object instanceof Number && (number = (Number)object).doubleValue() > 0.0;
                        }), "Missing sell price " + string2);
                    }
                    if ((string3 = configurationSection2.getString("customid", configurationSection2.getString("custom-id", configurationSection2.getString("custom_id", configurationSection2.getString("customId"))))) != null) {
                        ItemStack itemStack = (ItemStack)method.invoke(object4, string3);
                        BMSMarketAudit.require(itemStack != null && !itemStack.getType().isAir(), "Missing custom item " + string3);
                        CustomStack customStack = CustomStack.byItemStack((ItemStack)itemStack);
                        if (string3.startsWith("bms_farm_")) {
                            BMSMarketAudit.require(customStack != null && customStack.getNamespacedID().startsWith("playbox_custom_crops:"), "Lost crop identity " + string3);
                        }
                        ++n3;
                    } else {
                        BMSMarketAudit.require(Material.matchMaterial((String)configurationSection2.getString("material", "")) != null || configurationSection2.getString("material", "").startsWith("eco:") || configurationSection2.getString("material", "").startsWith("mi:"), "Invalid material " + string2);
                    }
                    int itemStack = configurationSection2.getInt("slot", -1);
                    BMSMarketAudit.require(itemStack >= 0 && itemStack < yamlConfiguration.getInt("size", 54) && material.add(itemStack), "Invalid/duplicate trade slot " + String.valueOf(object22) + " " + string2);
                }
            }
        }
        int n5 = 0;
        Class<?> clazz = plugin.getClass().getClassLoader().loadClass("org.illustro.pixelprofile.pricing.PriceBook");
        Method method2 = clazz.getMethod("sellPrice", Material.class);
        yamlConfiguration = YamlConfiguration.loadConfiguration((File)new File(this.getDataFolder(), "sale-policy.yml"));
        for (String string : yamlConfiguration.getStringList("buy-only")) {
            material = Material.matchMaterial((String)string);
            if (material == null) continue;
            double d = ((Number)method2.invoke(null, material)).doubleValue();
            BMSMarketAudit.require(Double.isNaN(d) || d <= 0.0, "Buy-only item still sellable through shared pricing: " + string);
            ++n5;
        }
        commandSender.sendMessage("BMS MARKET AUDIT PASS: sharedSellRestrictions=" + n5 + "  menus=" + n + " trades=" + n2 + " customTrades=" + n3 + " stockLimitsOff=true positivePrices=true materialsValid=true cropIdentityPreserved=true noRealPlayerItemsOrMoneyUsed=true");
    }
}

