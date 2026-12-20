package com.shanbase.adminutilz.core.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.shanbase.adminutilz.api.model.GraveRecord;
import com.shanbase.adminutilz.api.model.IpRecord;
import com.shanbase.adminutilz.api.model.PanicState;
import com.shanbase.adminutilz.api.model.ProfileData;
import com.shanbase.adminutilz.api.model.StaffData;
import com.shanbase.adminutilz.api.storage.StorageConfig;
import com.shanbase.adminutilz.api.storage.StorageType;
import com.shanbase.adminutilz.core.AsyncExecutorImpl;
import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JdbcStorageProviderTest {

    @TempDir
    File dir;

    private AsyncExecutorImpl.BoundedAsyncExecutor async;
    private JdbcStorageProvider storage;

    @BeforeEach
    void setUp() {
        async = AsyncExecutorImpl.create(2);
        StorageConfig config = new StorageConfig(StorageType.SQLITE,
                new File(dir, "test.db").getAbsolutePath(), null, 0, null, null, null,
                "au_", false, 5, null, false, 30, Map.of());
        storage = new JdbcStorageProvider(config, dir, async, Logger.getLogger("test-jdbc"));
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
    void initRunsMigrations() throws Exception {
        storage.init().get();
        assertEquals("sqlite", storage.type());
    }

    @Test
    void staffProfileAndFlagsRoundTrip() throws Exception {
        storage.init().get();
        UUID uuid = UUID.randomUUID();
        StaffData data = new StaffData();
        data.setStaffMode(true);
        storage.saveStaffData(uuid, data).get();
        assertTrue(storage.staffData(uuid).get().isStaffMode());
        storage.saveProfile(uuid, "staff", ProfileData.empty()).get();
        assertNotNull(storage.profile(uuid, "staff").get());
        storage.putFlags(uuid, Map.of("vanish", "true", "freeze", "false")).get();
        Map<String, String> flags = storage.flags(uuid).get();
        assertEquals("true", flags.get("vanish"));
        storage.removeFlag(uuid, "vanish").get();
        assertFalse(storage.flags(uuid).get().containsKey("vanish"));
    }

    @Test
    void ipAltsAndGraveAtomicClaim() throws Exception {
        storage.init().get();
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        storage.addIpRecord(new IpRecord(a, "Alice", "9.9.9.9", System.currentTimeMillis(),
                "DE", "DE", "Berlin")).get();
        storage.linkAlt(a, b);
        assertTrue(storage.alts(a).get().contains(b));
        GraveRecord grave = new GraveRecord(UUID.randomUUID(), a, "Alice",
                "world", 0, 64, 0, 0, 0, List.of(), 5, System.currentTimeMillis(),
                System.currentTimeMillis() + 60_000, false);
        storage.saveGrave(grave).get();
        assertTrue(storage.allGraves().get().stream().anyMatch(g -> g.id().equals(grave.id())));
        assertTrue(storage.claimGrave(grave.id(), b).get());
        assertFalse(storage.claimGrave(grave.id(), a).get());
    }

    @Test
    void panicStateRoundTrip() throws Exception {
        storage.init().get();
        PanicState state = new PanicState(true, "console", System.currentTimeMillis(),
                true, false, true, false, null, null, null, null, List.of());
        storage.savePanicState(state).get();
        PanicState loaded = storage.panicState().get();
        assertTrue(loaded.active());
        assertTrue(loaded.blockJoins());
        assertTrue(loaded.blockCommands());
    }
}
