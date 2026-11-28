package com.codigosintetico.llmport.runtime.domain;

public record MemoryGauge(long usedBytes, long committedBytes, long maxBytes) {

    public static final long UNKNOWN = -1;

    private static final long MEGABYTE = 1024L * 1024L;
    private static final int PERCENT = 100;

    public static MemoryGauge unknown() {
        return new MemoryGauge(UNKNOWN, UNKNOWN, UNKNOWN);
    }

    public boolean measured() {
        return usedBytes >= 0;
    }

    public boolean bounded() {
        return maxBytes > 0;
    }

    public boolean fullerThan(double fraction) {
        return measured() && bounded() && usedBytes > maxBytes * fraction;
    }

    public int percentOfMax() {
        return bounded() ? (int) (usedBytes * PERCENT / maxBytes) : 0;
    }

    public long usedMb() {
        return inMegabytes(usedBytes);
    }

    public long committedMb() {
        return inMegabytes(committedBytes);
    }

    public long maxMb() {
        return inMegabytes(maxBytes);
    }

    private static long inMegabytes(long bytes) {
        return bytes < 0 ? UNKNOWN : bytes / MEGABYTE;
    }
}
