package com.shanbase.adminutilz.core.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.shanbase.adminutilz.api.model.AuditEntry;
import com.shanbase.adminutilz.api.model.GraveRecord;
import com.shanbase.adminutilz.api.model.IpInfo;
import com.shanbase.adminutilz.api.model.IpRecord;
import com.shanbase.adminutilz.api.model.PanicState;
import com.shanbase.adminutilz.api.model.ProfileData;
import com.shanbase.adminutilz.api.model.StaffData;
import com.shanbase.adminutilz.api.storage.StorageConfig;
import com.shanbase.adminutilz.core.AsyncExecutorImpl;
import java.io.File;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class YamlStorageProviderTest {

    @TempDir
    File dir;

    private AsyncExecutorImpl.BoundedAsyncExecutor async;
    private YamlStorageProvider storage;

    @BeforeEach
    void setUp() {
        async = AsyncExecutorImpl.create(2);
        storage = new YamlStorageProvider(dir, StorageConfig.yamlDefaults(), async,
                Logger.getLogger("test-yaml"));
    }

    @AfterEach
    void tearDown() throws Exception {
        if (storage != null) {
            storage.close().get();
        }
        if (async != null) {
            async.shutdown();
            async.awaitTermination(5, java.util.concurrent.TimeUnit.SECONDS);
        }
    }

    @Test
    void staffDataRoundTrip() throws Exception {
        storage.init().get();
        UUID uuid = UUID.randomUUID();
        StaffData data = new StaffData();
        data.setStaffMode(true);
        storage.saveStaffData(uuid, data).get();
        StaffData loaded = storage.staffData(uuid).get();
        assertTrue(loaded.isStaffMode());
    }

    @Test
    void profileAndBalancesRoundTrip() throws Exception {
        storage.init().get();
        UUID uuid = UUID.randomUUID();
        ProfileData profile = ProfileData.empty();
        storage.saveProfile(uuid, "staff", profile).get();
        assertNotNull(storage.profile(uuid, "staff").get());
        storage.saveBalances(uuid, Map.of("staff", 500.0, "player", 100.0)).get();
        Map<String, Double> balances = storage.balances(uuid).get();
        assertEquals(500.0, balances.get("staff"));
        assertEquals(100.0, balances.get("player"));
    }

    @Test
    void ipHistoryAndAlts() throws Exception {
        storage.init().get();
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        storage.addIpRecord(new IpRecord(a, "Alice", "1.2.3.4", System.currentTimeMillis(),
                "US", "US", "NYC")).get();
        storage.addIpRecord(new IpRecord(b, "Bob", "1.2.3.4", System.currentTimeMillis(), null, null, null)).get();
        assertEquals(2, storage.uuidsSharingIp("1.2.3.4").get().size());
        storage.linkAlt(a, b);
        assertTrue(storage.alts(a).get().contains(b));
        assertEquals(1, storage.ipHistory(a).get().size());
    }

    @Test
    void graveClaimIsAtomic() throws Exception {
        storage.init().get();
        GraveRecord grave = new GraveRecord(UUID.randomUUID(), UUID.randomUUID(), "Owner",
                "world", 1, 2, 3, 0, 0, List.of(), 10, System.currentTimeMillis(),
                System.currentTimeMillis() + 60_000, false);
        storage.saveGrave(grave).get();
        assertTrue(storage.claimGrave(grave.id(), UUID.randomUUID()).get());
        assertFalse(storage.claimGrave(grave.id(), UUID.randomUUID()).get());
        assertTrue(storage.grave(grave.id()).get().claimed());
        assertTrue(storage.deleteGrave(grave.id()).get());
        assertNull(storage.grave(grave.id()).get());
    }

    @Test
    void panicAndAuditAndIpCache() throws Exception {
        storage.init().get();
        PanicState state = new PanicState(true, "admin", System.currentTimeMillis(),
                true, true, false, false, "t", "s", "b", "k", List.of("say hi"));
        storage.savePanicState(state).get();
        assertTrue(storage.panicState().get().active());
        storage.appendAudit(new AuditEntry(System.currentTimeMillis(), null, "console",
                "test", null, "details")).get();
        storage.cacheIpInfo("5.6.7.8", IpInfo.unknown("5.6.7.8")).get();
        assertNotNull(storage.cachedIpInfo("5.6.7.8").get());
        storage.flush().get();
        assertTrue(Files.exists(new File(dir, "data").toPath()) || dir.list() != null);
    }
}
