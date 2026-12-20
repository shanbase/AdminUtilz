package com.shanbase.adminutilz.api.integration;

import java.util.UUID;

public interface EconomyProvider {
    boolean available();

    double balance(UUID player);

    void setBalance(UUID player, double amount);
}
