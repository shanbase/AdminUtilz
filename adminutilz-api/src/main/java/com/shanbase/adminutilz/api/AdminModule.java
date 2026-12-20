package com.shanbase.adminutilz.api;

public interface AdminModule {
    String id();

    default String displayName() {
        return id();
    }

    void onEnable(AdminContext context) throws Exception;

    void onDisable() throws Exception;
}
