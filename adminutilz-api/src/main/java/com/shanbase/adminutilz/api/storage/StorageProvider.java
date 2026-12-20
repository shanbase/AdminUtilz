package com.shanbase.adminutilz.api.storage;

import com.shanbase.adminutilz.api.model.AuditEntry;
import com.shanbase.adminutilz.api.model.GraveRecord;
import com.shanbase.adminutilz.api.model.IpInfo;
import com.shanbase.adminutilz.api.model.IpRecord;
import com.shanbase.adminutilz.api.model.PanicState;
import com.shanbase.adminutilz.api.model.ProfileData;
import com.shanbase.adminutilz.api.model.StaffData;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.bukkit.inventory.ItemStack;

public interface StorageProvider {
    String type();

    StorageConfig config();

    CompletableFuture<Void> init();

    CompletableFuture<StaffData> staffData(UUID uuid);

    CompletableFuture<Void> saveStaffData(UUID uuid, StaffData data);

    CompletableFuture<ProfileData> profile(UUID uuid, String profile);

    CompletableFuture<Void> saveProfile(UUID uuid, String profile, ProfileData data);

    CompletableFuture<Map<String, Double>> balances(UUID uuid);

    CompletableFuture<Void> saveBalances(UUID uuid, Map<String, Double> balances);

    CompletableFuture<Map<String, String>> flags(UUID uuid);

    CompletableFuture<Void> putFlags(UUID uuid, Map<String, String> flags);

    CompletableFuture<Void> removeFlag(UUID uuid, String key);

    CompletableFuture<List<IpRecord>> ipHistory(UUID uuid);

    CompletableFuture<Void> addIpRecord(IpRecord record);

    CompletableFuture<List<UUID>> uuidsSharingIp(String ip);

    CompletableFuture<Set<UUID>> alts(UUID uuid);

    CompletableFuture<Void> linkAlt(UUID uuid, UUID alt);

    CompletableFuture<List<GraveRecord>> graves(UUID owner);

    CompletableFuture<List<GraveRecord>> allGraves();

    CompletableFuture<GraveRecord> grave(UUID graveId);

    CompletableFuture<Boolean> claimGrave(UUID graveId, UUID claimer);

    CompletableFuture<Void> saveGrave(GraveRecord grave);

    CompletableFuture<Boolean> deleteGrave(UUID graveId);

    CompletableFuture<PanicState> panicState();

    CompletableFuture<Void> savePanicState(PanicState state);

    CompletableFuture<Void> appendAudit(AuditEntry entry);

    CompletableFuture<IpInfo> cachedIpInfo(String ip);

    CompletableFuture<Void> cacheIpInfo(String ip, IpInfo info);

    CompletableFuture<List<ItemStack>> combatLog(UUID uuid);

    CompletableFuture<Void> saveCombatLog(UUID uuid, List<ItemStack> items);

    CompletableFuture<Void> flush();

    CompletableFuture<Void> close();
}
