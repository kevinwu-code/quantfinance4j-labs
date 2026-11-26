package strategies;

import lib.Strategy;

/**
 * 
 */
public class test {

	public static void main(String[] args) {

		Strategy testStrat = new simpleMeanReversion(
				"EUR=X", 200,
				"Simple Mean Reversion");

		testStrat.run();
	}
}
