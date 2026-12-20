package com.shanbase.adminutilz.paper.integrations;

import com.shanbase.adminutilz.api.integration.EconomyProvider;
import java.util.UUID;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.RegisteredServiceProvider;

public class VaultEconomyProvider implements EconomyProvider {
    private Economy economy;

    @Override
    public boolean available() {
        if (economy == null) {
            RegisteredServiceProvider<Economy> rsp = Bukkit.getServicesManager()
                    .getRegistration(Economy.class);
            if (rsp != null) {
                economy = rsp.getProvider();
            }
        }
        return economy != null;
    }

    @Override
    public double balance(UUID player) {
        if (!available()) {
            return 0;
        }
        return economy.getBalance(Bukkit.getOfflinePlayer(player));
    }

    @Override
    public void setBalance(UUID player, double amount) {
        if (!available()) {
            return;
        }
        OfflinePlayer op = Bukkit.getOfflinePlayer(player);
        economy.withdrawPlayer(op, economy.getBalance(op));
        economy.depositPlayer(op, amount);
    }
}
