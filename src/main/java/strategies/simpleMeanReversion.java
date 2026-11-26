package strategies;

import java.awt.Color;
import java.util.Arrays;
import java.util.List;

import org.ta4j.core.BarSeries;
import org.ta4j.core.BaseStrategy;
import org.ta4j.core.Indicator;
import org.ta4j.core.Rule;
import org.ta4j.core.indicators.averages.EMAIndicator;
import org.ta4j.core.indicators.averages.SMAIndicator;
import org.ta4j.core.indicators.bollinger.BollingerBandFacade;
import org.ta4j.core.indicators.helpers.ClosePriceIndicator;
import org.ta4j.core.indicators.helpers.VolumeIndicator;
import org.ta4j.core.indicators.numeric.BinaryOperationIndicator;
import org.ta4j.core.indicators.numeric.NumericIndicator;
import org.ta4j.core.indicators.statistics.SimpleLinearRegressionIndicator;
import org.ta4j.core.num.Num;
import org.ta4j.core.rules.CrossedDownIndicatorRule;
import org.ta4j.core.rules.CrossedUpIndicatorRule;
import org.ta4j.core.rules.InPipeRule;
import org.ta4j.core.rules.StopLossRule;

import lib.Strategy;
import lib.StrategyIndicator;

/**
 * A placeholder mean-reversion strategy.
 *
 * <p>
 * The strategy buys when the close price crosses below the lower Bollinger band
 * and exits when it crosses back above the middle band or when a 5% stop loss
 * is hit. The dashboard overlays the moving average and the Bollinger bands on
 * the price chart and adds a volume panel below it.
 * </p>
 */
public class simpleMeanReversion
		extends Strategy {

	private int BOLLINGER_PERIOD = 20;

	private int BOLLINGER_DEVIATIONS = 2;
	private double STOP_LOSS_PERCENTAGE = 0.1;
	private int SMA_PERIOD = 20;
	private int SMOOTHED_PRICE_PERIOD = 14;

	private static final Color SMA_COLOR = new Color(
			0x42A5F5);
	private static final Color BOLLINGER_COLOR = new Color(
			0xAB47BC);
	private static final Color VOLUME_COLOR = new Color(
			0x78909C);

	/**
	 * Creates a mean-reversion strategy.
	 *
	 * @param ticker the Yahoo Finance ticker symbol to backtest
	 * @param days   the number of days of hourly bars to load; must be positive
	 * @param name   the display name used in the dashboard
	 */
	public simpleMeanReversion(String ticker,
			int days, String name) {
		super(ticker, days, name);
	}

	/**
	 * {@inheritDoc}
	 *
	 * @return the ta4j strategy to backtest; must not be {@code null}
	 */
	@Override
	protected BaseStrategy testStrategy() {
		BarSeries barSeries = getBarSeries();
		ClosePriceIndicator closePrice = new ClosePriceIndicator(
				barSeries);

		SMAIndicator sma = new SMAIndicator(
				closePrice, SMA_PERIOD);

		BollingerBandFacade bollinger = getBBF(
				barSeries);

		NumericIndicator middle = bollinger
				.middle();
		NumericIndicator upper = bollinger
				.upper();
		NumericIndicator lower = bollinger
				.lower();

		Rule deriviativeRule = PriceDeriativeAndMotion(
				closePrice, barSeries);

		Rule entryRule = deriviativeRule
				.and(new CrossedDownIndicatorRule(
						closePrice, lower));

		Rule exitRule = new CrossedUpIndicatorRule(
				closePrice, middle)
				.or(new StopLossRule(closePrice,
						STOP_LOSS_PERCENTAGE));

		return new BaseStrategy(this.getName(),
				entryRule, exitRule);
	}

	public Rule PriceDeriativeAndMotion(
			ClosePriceIndicator close,
			BarSeries series) {

		EMAIndicator smoothedPrice = new EMAIndicator(
				close, SMOOTHED_PRICE_PERIOD);

		/*
		 * Research have shown that linear regression *DO* out perform derivatives due
		 * to the nature of noisier time series data and chunks
		 */
		SimpleLinearRegressionIndicator regressionSlope = new SimpleLinearRegressionIndicator(
				smoothedPrice, 10,
				SimpleLinearRegressionIndicator.SimpleLinearRegressionType.SLOPE);

		Indicator<Num> ratio = BinaryOperationIndicator
				.quotient(regressionSlope,
						smoothedPrice);
		Indicator<Num> pctSlope = BinaryOperationIndicator
				.product(ratio, 100);
		// Flat / Ranging regime: slope stays inside [-0.05%, +0.05%] per bar
		return new InPipeRule(pctSlope,
				series.numFactory().numOf(0.05), // Upper bound
				series.numFactory().numOf(-0.05) // Lower bound
		);

	}

	/**
	 * {@inheritDoc}
	 *
	 * <p>
	 * The SMA and Bollinger bands are drawn over the candles; volume gets its own
	 * panel below the price chart.
	 * </p>
	 */
	@Override
	public List<StrategyIndicator> getChartIndicators() {
		BarSeries barSeries = getBarSeries();
		ClosePriceIndicator closePrice = new ClosePriceIndicator(
				barSeries);
		BollingerBandFacade bollinger = getBBF(
				barSeries);
		VolumeIndicator volume = new VolumeIndicator(
				barSeries);

		return Arrays.asList(
				StrategyIndicator.overlayLine(
						"SMA(" + SMA_PERIOD + ")",
						new SMAIndicator(
								closePrice,
								SMA_PERIOD),
						SMA_COLOR),
				StrategyIndicator.overlayLine(
						"BB upper ("
								+ BOLLINGER_PERIOD
								+ ", "
								+ BOLLINGER_DEVIATIONS
								+ ")",
						bollinger.upper(),
						BOLLINGER_COLOR),
				StrategyIndicator.overlayLine(
						"BB lower ("
								+ BOLLINGER_PERIOD
								+ ", "
								+ BOLLINGER_DEVIATIONS
								+ ")",
						bollinger.lower(),
						BOLLINGER_COLOR),
				StrategyIndicator.subplotBar(
						"Volume", volume, 1,
						VOLUME_COLOR));
	}

	/**
	 * Builds the Bollinger band facade used by the rules and the chart.
	 *
	 * @param series the bar series
	 * @return the Bollinger band facade
	 */
	public BollingerBandFacade getBBF(
			BarSeries series) {
		return new BollingerBandFacade(series,
				BOLLINGER_PERIOD,
				BOLLINGER_DEVIATIONS);
	}

	public int getBOLLINGER_PERIOD() {
		return BOLLINGER_PERIOD;
	}

	public void setBOLLINGER_PERIOD(
			int bOLLINGER_PERIOD) {
		BOLLINGER_PERIOD = bOLLINGER_PERIOD;
	}

	public int getBOLLINGER_DEVIATIONS() {
		return BOLLINGER_DEVIATIONS;
	}

	public void setBOLLINGER_DEVIATIONS(
			int bOLLINGER_DEVIATIONS) {
		BOLLINGER_DEVIATIONS = bOLLINGER_DEVIATIONS;
	}

	public double getSTOP_LOSS_PERCENTAGE() {
		return STOP_LOSS_PERCENTAGE;
	}

	public void setSTOP_LOSS_PERCENTAGE(
			double sTOP_LOSS_PERCENTAGE) {
		STOP_LOSS_PERCENTAGE = sTOP_LOSS_PERCENTAGE;
	}

	public int getSMA_PERIOD() {
		return SMA_PERIOD;
	}

	public void setSMA_PERIOD(int sMA_PERIOD) {
		SMA_PERIOD = sMA_PERIOD;
	}

	public int getSMOOTHED_PRICE_PERIOD() {
		return SMOOTHED_PRICE_PERIOD;
	}

	public void setSMOOTHED_PRICE_PERIOD(
			int sMOOTHED_PRICE_PERIOD) {
		SMOOTHED_PRICE_PERIOD = sMOOTHED_PRICE_PERIOD;
	}
}
