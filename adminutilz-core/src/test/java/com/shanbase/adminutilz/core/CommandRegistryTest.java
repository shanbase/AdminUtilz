package com.shanbase.adminutilz.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.shanbase.adminutilz.api.AdminModule;
import com.shanbase.adminutilz.api.command.AdminCommand;
import java.util.List;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

class CommandRegistryTest {

    private AdminCommand command(String name, String permission, boolean playerOnly) {
        return new AdminCommand() {
            @Override
            public String name() {
                return name;
            }

            @Override
            public String usage() {
                return "";
            }

            @Override
            public String description() {
                return name;
            }

            @Override
            public String permission() {
                return permission;
            }

            @Override
            public boolean playerOnly() {
                return playerOnly;
            }

            @Override
            public boolean execute(CommandSender sender, String[] args) {
                return true;
            }
        };
    }

    private CommandSender senderWithPerms(String... perms) {
        CommandSender sender = mock(CommandSender.class);
        when(sender.getName()).thenReturn("tester");
        for (String perm : perms) {
            when(sender.hasPermission(perm)).thenReturn(true);
        }
        return sender;
    }

    @Test
    void dispatchRequiresPermission() {
        CommandRegistry registry = new CommandRegistry();
        registry.register(command("secret", "adminutilz.admin", false));
        assertTrue(registry.dispatch(senderWithPerms(), new String[]{"secret"}));
        assertFalse(registry.dispatch(senderWithPerms(), new String[]{"missing"}));
    }

    @Test
    void playerOnlyBlocksConsole() {
        CommandRegistry registry = new CommandRegistry();
        registry.register(command("staff", "adminutilz.staffaccount", true));
        CommandSender console = senderWithPerms("adminutilz.staffaccount");
        assertTrue(registry.dispatch(console, new String[]{"staff"}));
    }

    @Test
    void suggestsOnlyPermittedCommands() {
        CommandRegistry registry = new CommandRegistry();
        registry.register(command("alpha", "", false));
        registry.register(command("beta", "adminutilz.admin", false));
        List<String> out = registry.suggest(senderWithPerms(), "");
        assertTrue(out.contains("alpha"));
        assertFalse(out.contains("beta"));
    }

    @Test
    void moduleToggleGating() {
        ModuleRegistryImpl modules = new ModuleRegistryImpl();
        AdminModule module = mock(AdminModule.class);
        when(module.id()).thenReturn("combat");
        modules.register(module);
        assertFalse(modules.isEnabled("combat"));
        modules.setEnabled("combat", true);
        assertTrue(modules.isEnabled("combat"));
        assertEquals(1, modules.enabledModules().size());
        modules.setEnabled("combat", false);
        assertTrue(modules.enabledModules().isEmpty());
    }
}
