package com.cockroachlabs.data.metrics;

import java.util.concurrent.TimeUnit;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

class MicrometerCockroachDBMetricsTest {

	private final SimpleMeterRegistry registry = new SimpleMeterRegistry();

	private final MicrometerCockroachDBMetrics metrics = new MicrometerCockroachDBMetrics(registry);

	@Test
	void recordsFollowerReads() {
		long start = System.nanoTime() - TimeUnit.MILLISECONDS.toNanos(5);

		metrics.recordFollowerRead(start, true);
		metrics.recordFollowerRead(start, false);

		assertThat(registry.get("cockroachdb.follower.reads").counter().count()).isEqualTo(2);
		assertThat(registry.get("cockroachdb.follower.reads.failure").counter().count()).isEqualTo(1);
		assertThat(registry.get("cockroachdb.follower.reads.duration").timer().count()).isEqualTo(2);
		assertThat(registry.get("cockroachdb.follower.reads.duration").timer().totalTime(TimeUnit.MILLISECONDS))
			.isGreaterThanOrEqualTo(10);
		assertThat(metrics.getFollowerReadCount()).isEqualTo(2);
	}

	@Test
	void followerReadsAreNotCountedAsTransactions() {
		metrics.recordFollowerRead(System.nanoTime(), true);

		assertThat(metrics.getTransactionCount()).isZero();
		assertThat(registry.get("cockroachdb.transactions.total").counter().count()).isZero();
	}

}
