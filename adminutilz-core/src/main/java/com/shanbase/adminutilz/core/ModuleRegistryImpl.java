package com.shanbase.adminutilz.core;

import com.shanbase.adminutilz.api.AdminModule;
import com.shanbase.adminutilz.api.ModuleRegistry;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class ModuleRegistryImpl implements ModuleRegistry {
    private final Map<String, AdminModule> modules = new LinkedHashMap<>();
    private final Set<String> enabled = ConcurrentHashMap.newKeySet();

    @Override
    public void register(AdminModule module) {
        modules.put(module.id(), module);
    }

    @Override
    public void unregister(String id) {
        modules.remove(id);
        enabled.remove(id);
    }

    @Override
    public AdminModule get(String id) {
        return modules.get(id);
    }

    @Override
    public Collection<AdminModule> modules() {
        return modules.values();
    }

    @Override
    public Collection<AdminModule> enabledModules() {
        return modules.values().stream().filter(m -> enabled.contains(m.id())).toList();
    }

    @Override
    public boolean isEnabled(String id) {
        return enabled.contains(id);
    }

    public Set<String> enabledIds() {
        return Set.copyOf(enabled);
    }

    @Override
    public void setEnabled(String id, boolean on) {
        if (on) {
            enabled.add(id);
        } else {
            enabled.remove(id);
        }
    }
}
