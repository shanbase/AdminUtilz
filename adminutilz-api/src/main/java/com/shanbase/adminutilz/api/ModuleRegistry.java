package com.shanbase.adminutilz.api;

import java.util.Collection;

public interface ModuleRegistry {
    void register(AdminModule module);

    void unregister(String id);

    AdminModule get(String id);

    Collection<AdminModule> modules();

    Collection<AdminModule> enabledModules();

    boolean isEnabled(String id);

    void setEnabled(String id, boolean enabled);
}
