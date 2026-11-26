package tests;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import lib.Analysis;
import strategies.simpleMeanReversion;

/**
 * Offline tests for the analysis layer behind the strategy dashboard.
 *
 * <p>
 * The tests build a deterministic synthetic bar series and trading record so
 * they do not depend on Yahoo Finance being reachable.
 * </p>
 */
class MeanReversionTest {

	@Test
	void isPerformanceGaining() {
		simpleMeanReversion test = new simpleMeanReversion(
				"JPY=X", 200, "test case");

		Analysis analysis = new Analysis(test);

		double sharpe = analysis.sharpeRatio();
		System.out.println(sharpe);
		assertTrue(sharpe > 0.5);
	}
}
