package com.shanbase.adminutilz.paper.integrations;

import com.shanbase.adminutilz.api.integration.RankProvider;
import java.util.UUID;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.user.User;

public class LuckPermsRankProvider implements RankProvider {
    private final LuckPerms luckPerms;

    public LuckPermsRankProvider() {
        this.luckPerms = LuckPermsProvider.get();
    }

    @Override
    public boolean available() {
        return luckPerms != null;
    }

    @Override
    public int weight(UUID player) {
        if (!available()) {
            return -1;
        }
        User user = luckPerms.getUserManager().getUser(player);
        if (user == null) {
            user = luckPerms.getUserManager().loadUser(player).join();
        }
        String groupName = user == null ? null : user.getPrimaryGroup();
        if (groupName == null) {
            return -1;
        }
        var group = luckPerms.getGroupManager().getGroup(groupName);
        return group == null ? -1 : group.getWeight().orElse(-1);
    }

    @Override
    public String group(UUID player) {
        if (!available()) {
            return "default";
        }
        User user = luckPerms.getUserManager().getUser(player);
        if (user == null) {
            return "default";
        }
        var primary = user.getPrimaryGroup();
        return primary == null ? "default" : primary;
    }
}
