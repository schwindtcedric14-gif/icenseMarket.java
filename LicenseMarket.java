LicenseMarket/
 ├─ src/main/java/de/meinserver/lizensystem/
 │     ├─ LicenseMarket.java
 │     ├─ DataManager.java
 │     ├─ LicenseCommand.java
 │     ├─ LicenseAcceptCommand.java
 │     ├─ LicenseDismissCommand.java
 │     ├─ ShopCommand.java
 │     └─ MyLicenseCommand.java
 └─ src/main/resources/
       └─ plugin.yml
name: LicenseMarket
version: 1.0
main: de.meinserver.lizensystem.LicenseMarket
api-version: 1.21.8
commands:
  license:
    description: Send a license offer
  licenseaccept:
    description: Accept a license offer
  licensedismiss:
    description: Dismiss a license offer
  shop:
    description: Open shop GUI
  mylizenz:
    description: Show your rights and licenses
package de.meinserver.lizensystem;

import org.bukkit.plugin.java.JavaPlugin;

public class LicenseMarket extends JavaPlugin {

    private DataManager dataManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        dataManager = new DataManager(this);

        getCommand("license").setExecutor(new LicenseCommand(this));
        getCommand("licenseaccept").setExecutor(new LicenseAcceptCommand(this));
        getCommand("licensedismiss").setExecutor(new LicenseDismissCommand(this));
        getCommand("shop").setExecutor(new ShopCommand(this));
        getCommand("mylizenz").setExecutor(new MyLicenseCommand(this));

        getLogger().info("LicenseMarket enabled");
    }

    public DataManager getData() { return dataManager; }
}
package de.meinserver.lizensystem;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import java.io.File;
import java.io.IOException;

public class DataManager {
    private final JavaPlugin plugin;
    private File dataFile;
    private FileConfiguration cfg;

    public DataManager(JavaPlugin plugin){
        this.plugin = plugin;
        dataFile = new File(plugin.getDataFolder(), "data.yml");
        if(!dataFile.exists()){ plugin.saveResource("data.yml", false); }
        cfg = YamlConfiguration.loadConfiguration(dataFile);
    }

    public FileConfiguration getData(){ return cfg; }

    public void saveData() {
        try { cfg.save(dataFile); } 
        catch(IOException e){ e.printStackTrace(); }
    }

    // Geld
    public double getBalance(String player){ return cfg.getDouble("balances."+player.toLowerCase(),0); }
    public void addBalance(String player, double amount){
        String p = player.toLowerCase();
        cfg.set("balances."+p,getBalance(p)+amount);
        saveData();
    }
    public boolean withdraw(String player,double amount){
        if(getBalance(player)<amount) return false;
        addBalance(player,-amount);
        return true;
    }

    // Rechte/Lizenzen
    public boolean isOwner(String item,String player){
        return cfg.getStringList("rights."+item.toLowerCase()).contains(player.toLowerCase());
    }
    public void addLicense(String item,String buyer,String licensor,double provision){
        cfg.set("licenses."+item.toLowerCase()+"."+buyer.toLowerCase()+"."+licensor, provision);
        saveData();
    }
}
package de.meinserver.lizensystem;

import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class LicenseCommand implements CommandExecutor {
    private final LicenseMarket plugin;
    public LicenseCommand(LicenseMarket plugin){ this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args){
        if(!(sender instanceof Player)) return true;
        Player licensor = (Player) sender;
        if(args.length<4){ licensor.sendMessage("Usage: /license <player> <item> <provision> <price>"); return true; }

        Player target = Bukkit.getPlayerExact(args[0]);
        if(target==null){ licensor.sendMessage("Player not online"); return true; }

        Material mat = Material.matchMaterial(args[1]);
        if(mat==null){ licensor.sendMessage("Invalid item"); return true; }

        double percent, price;
        try{ percent = Double.parseDouble(args[2]); price = Double.parseDouble(args[3]); }
        catch(Exception e){ licensor.sendMessage("Provision and price must be numbers"); return true; }

        if(!plugin.getData().isOwner(mat.name(), licensor.getName())){
            licensor.sendMessage("You are not owner of this item");
            return true;
        }

        TextComponent msg = new TextComponent("§a"+licensor.getName()+" offers you a license for §e"+mat.name()+" §awith "+percent+"% provision for $"+price+" ");
        TextComponent accept = new TextComponent("[ACCEPT]");
        accept.setColor(net.md_5.bungee.api.ChatColor.GREEN);
        accept.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,"/licenseaccept "+licensor.getName()+" "+mat.name()+" "+percent+" "+price));
        TextComponent dismiss = new TextComponent("[DISMISS]");
        dismiss.setColor(net.md_5.bungee.api.ChatColor.RED);
        dismiss.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,"/licensedismiss "+licensor.getName()+" "+mat.name()));

        msg.addExtra(accept); msg.addExtra(new TextComponent(" ")); msg.addExtra(dismiss);
        target.spigot().sendMessage(msg);
        licensor.sendMessage("License request sent to "+target.getName());
        return true;
    }
}
package de.meinserver.lizensystem;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class LicenseAcceptCommand implements CommandExecutor {

    private final LicenseMarket plugin;
    public LicenseAcceptCommand(LicenseMarket plugin){ this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args){
        if(!(sender instanceof Player)) return true;
        Player buyer = (Player) sender;
        if(args.length<4) return true;

        String licensorName=args[0];
        String item=args[1];
        double percent=Double.parseDouble(args[2]);
        double price=Double.parseDouble(args[3]);

        if(!plugin.getData().withdraw(buyer.getName(),price)){ buyer.sendMessage("Not enough money"); return true; }

        plugin.getData().addBalance(licensorName,price);
        plugin.getData().addLicense(item,buyer.getName(),licensorName,percent);

        buyer.sendMessage("You accepted the license for "+item+" from "+licensorName);
        Player licensor = Bukkit.getPlayerExact(licensorName);
        if(licensor!=null) licensor.sendMessage(buyer.getName()+" accepted your license offer for "+item);
        return true;
    }
}
package de.meinserver.lizensystem;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class LicenseDismissCommand implements CommandExecutor {

    private final LicenseMarket plugin;
    public LicenseDismissCommand(LicenseMarket plugin){ this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args){
        if(!(sender instanceof Player)) return true;
        Player player = (Player) sender;
        if(args.length<2) return true;

        player.sendMessage("You dismissed the license offer for "+args[1]);
        return true;
    }
}
package de.meinserver.lizensystem;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class ShopCommand implements CommandExecutor {

    private final LicenseMarket plugin;
    public ShopCommand(LicenseMarket plugin){ this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args){
        if(!(sender instanceof Player)) return true;
        Player player = (Player) sender;
        player.sendMessage("Shop GUI would open here (implement inventory GUI as next step)");
        return true;
    }
}
package de.meinserver.lizensystem;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class MyLicenseCommand implements CommandExecutor {

    private final LicenseMarket plugin;
    public MyLicenseCommand(LicenseMarket plugin){ this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args){
        if(!(sender instanceof Player)) return true;
        Player player = (Player) sender;

        player.sendMessage("Your licenses:");
        player.sendMessage(plugin.getData().getData().getConfigurationSection("licenses").getKeys(false).toString());
        return true;
    }
}
