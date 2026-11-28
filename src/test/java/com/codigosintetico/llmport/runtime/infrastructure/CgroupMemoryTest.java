package com.codigosintetico.llmport.runtime.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.codigosintetico.llmport.runtime.domain.MemoryGauge;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CgroupMemoryTest {

    private static final long MB = 1024L * 1024L;

    @TempDir
    Path cgroup;

    @Test
    void run1_insideAContainerTheUsageAndTheLimitComeFromTheCgroup() throws IOException {
        Files.writeString(cgroup.resolve("memory.current"), (300 * MB) + "\n");
        Files.writeString(cgroup.resolve("memory.max"), (768 * MB) + "\n");

        MemoryGauge container = new CgroupMemory(cgroup).read();

        assertThat(container.usedMb()).isEqualTo(300);
        assertThat(container.maxMb()).isEqualTo(768);
        assertThat(container.percentOfMax()).isEqualTo(39);
    }

    @Test
    void run1_thePageCacheTheKernelCanReclaimIsNotCountedAsUsed() throws IOException {
        Files.writeString(cgroup.resolve("memory.current"), String.valueOf(255 * MB));
        Files.writeString(cgroup.resolve("memory.max"), String.valueOf(256 * MB));
        Files.writeString(cgroup.resolve("memory.stat"), "anon " + (180 * MB) + "\ninactive_file " + (60 * MB) + "\n");

        MemoryGauge container = new CgroupMemory(cgroup).read();

        assertThat(container.usedMb()).isEqualTo(195);
        assertThat(container.committedMb()).isEqualTo(255);
        assertThat(container.fullerThan(0.9)).isFalse();
    }

    @Test
    void run1_aContainerWithoutALimitIsMeasuredButUnbounded() throws IOException {
        Files.writeString(cgroup.resolve("memory.current"), String.valueOf(300 * MB));
        Files.writeString(cgroup.resolve("memory.max"), "max\n");

        MemoryGauge container = new CgroupMemory(cgroup).read();

        assertThat(container.measured()).isTrue();
        assertThat(container.bounded()).isFalse();
        assertThat(container.fullerThan(0.1)).isFalse();
    }

    @Test
    void run1_outsideAContainerNothingIsMeasured() {
        MemoryGauge container = new CgroupMemory(cgroup.resolve("absent")).read();

        assertThat(container.measured()).isFalse();
        assertThat(container.maxMb()).isEqualTo(MemoryGauge.UNKNOWN);
    }
}
