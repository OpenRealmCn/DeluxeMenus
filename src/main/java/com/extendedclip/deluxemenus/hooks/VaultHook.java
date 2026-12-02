package com.extendedclip.deluxemenus.hooks;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;

public class VaultHook {
   private Economy econ = null;

   public VaultHook() {
      RegisteredServiceProvider<Economy> rsp = Bukkit.getServer().getServicesManager().getRegistration(Economy.class);
      if (rsp != null) {
         this.econ = (Economy)rsp.getProvider();
      }
   }

   public boolean hooked() {
      return this.econ != null;
   }

   public boolean hasEnough(Player p, double amt) {
      return this.econ != null && this.econ.has(p, amt);
   }

   public void takeMoney(Player p, double amt) {
      if (this.econ != null) {
         this.econ.withdrawPlayer(p, amt);
      }
   }

   public void giveMoney(Player p, double amt) {
      if (this.econ != null) {
         this.econ.depositPlayer(p, amt);
      }
   }
}
