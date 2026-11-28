package com.codigosintetico.llmport.runtime.infrastructure;

import com.codigosintetico.llmport.runtime.domain.MemoryGauge;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

final class CgroupMemory {

    static final Path CGROUP_V2 = Path.of("/sys/fs/cgroup");

    private static final String NO_LIMIT = "max";
    private static final String RECLAIMABLE_CACHE = "inactive_file ";

    private final Path root;

    CgroupMemory(Path root) {
        this.root = root;
    }

    MemoryGauge read() {
        long charged = bytesIn("memory.current");
        if (charged < 0) {
            return MemoryGauge.unknown();
        }
        long workingSet = charged - Math.min(charged, reclaimableCache());
        return new MemoryGauge(workingSet, charged, bytesIn("memory.max"));
    }

    private long bytesIn(String file) {
        try {
            String value = Files.readString(root.resolve(file)).strip();
            return NO_LIMIT.equals(value) ? MemoryGauge.UNKNOWN : Long.parseLong(value);
        } catch (IOException | NumberFormatException _) {
            return MemoryGauge.UNKNOWN;
        }
    }

    private long reclaimableCache() {
        try (Stream<String> stat = Files.lines(root.resolve("memory.stat"))) {
            return stat.filter(line -> line.startsWith(RECLAIMABLE_CACHE))
                    .mapToLong(line -> Long.parseLong(line.substring(RECLAIMABLE_CACHE.length()).strip()))
                    .findFirst().orElse(0);
        } catch (IOException | NumberFormatException _) {
            return 0;
        }
    }
}
