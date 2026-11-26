package lib;

import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import org.ta4j.core.AnalysisCriterion;
import org.ta4j.core.Bar;
import org.ta4j.core.BarSeries;
import org.ta4j.core.TradingRecord;
import org.ta4j.core.analysis.frequency.SamplingFrequency;
import org.ta4j.core.criteria.Annualization;
import org.ta4j.core.criteria.EnterAndHoldCriterion;
import org.ta4j.core.criteria.ExpectancyCriterion;
import org.ta4j.core.criteria.InPositionPercentageCriterion;
import org.ta4j.core.criteria.NumberOfBarsCriterion;
import org.ta4j.core.criteria.NumberOfBreakEvenPositionsCriterion;
import org.ta4j.core.criteria.NumberOfLosingPositionsCriterion;
import org.ta4j.core.criteria.NumberOfPositionsCriterion;
import org.ta4j.core.criteria.NumberOfWinningPositionsCriterion;
import org.ta4j.core.criteria.PositionsRatioCriterion;
import org.ta4j.core.criteria.ReturnRepresentation;
import org.ta4j.core.criteria.SharpeRatioCriterion;
import org.ta4j.core.criteria.commissions.TotalFeesCriterion;
import org.ta4j.core.criteria.drawdown.MaximumDrawdownCriterion;
import org.ta4j.core.criteria.pnl.GrossLossCriterion;
import org.ta4j.core.criteria.pnl.GrossProfitCriterion;
import org.ta4j.core.criteria.pnl.GrossProfitLossRatioCriterion;
import org.ta4j.core.criteria.pnl.NetProfitLossCriterion;
import org.ta4j.core.criteria.pnl.NetReturnCriterion;
import org.ta4j.core.num.Num;

/**
 * Calculates performance statistics for a strategy's {@link TradingRecord}.
 *
 * <p>
 * Values are computed with ta4j's {@link AnalysisCriterion} implementations.
 * The same instance can be reused; no state is kept between calculations.
 * </p>
 */
public final class Analysis {

	/** Name of the net profit/loss metric. */
	public static final String NET_PROFIT_LOSS = "Net profit / loss";

	/** Name of the net return metric. */
	public static final String NET_RETURN = "Net return";

	/** Name of the win-rate metric. */
	public static final String WIN_RATE = "Win rate";

	/** Name of the Sharpe-ratio metric. */
	public static final String SHARPE_RATIO = "Sharpe ratio";

	/** Name of the maximum-drawdown metric. */
	public static final String MAX_DRAWDOWN = "Max drawdown";

	/** Name of the position-count metric. */
	public static final String POSITIONS = "Positions";

	private final BarSeries series;
	private final TradingRecord tradingRecord;

	/**
	 * Creates an analysis for a loaded strategy.
	 *
	 * @param strategy the strategy to analyse
	 */
	public Analysis(Strategy strategy) {
		this(strategy.getBarSeries(),
				strategy.getTradingRecord());
	}

	/**
	 * Creates an analysis for a bar series and its trading record.
	 *
	 * @param series        the bar series
	 * @param tradingRecord the trading record
	 */
	public Analysis(BarSeries series,
			TradingRecord tradingRecord) {
		this.series = Objects.requireNonNull(series,
				"series must not be null");
		this.tradingRecord = Objects.requireNonNull(
				tradingRecord,
				"tradingRecord must not be null");
	}

	/**
	 * Creates an analysis from explicitly supplied strategy data.
	 *
	 * <p>
	 * Retained for callers that already hold the series and record. Prefer
	 * {@link #Analysis(Strategy)} or {@link #Analysis(BarSeries, TradingRecord)}
	 * so the series and record are guaranteed to belong together.
	 * </p>
	 *
	 * @param strategy      the strategy the data belongs to
	 * @param series        the bar series
	 * @param tradingRecord the trading record
	 */
	public Analysis(Strategy strategy,
			BarSeries series,
			TradingRecord tradingRecord) {
		this(series, tradingRecord);
	}

	/**
	 * Calculates the Sharpe ratio for the recorded trades.
	 *
	 * <p>
	 * A risk-free rate of 5% is used. The sampling frequency is derived from
	 * the bar period so that hourly and daily data are annualized correctly.
	 * </p>
	 *
	 * @return the Sharpe ratio, or {@link Double#NaN} if it cannot be calculated
	 */
	public double sharpeRatio() {
		SharpeRatioCriterion criterion = new SharpeRatioCriterion(
				0.05, samplingFrequency(),
				Annualization.ANNUALIZED,
				ZoneOffset.UTC);
		return calculate(criterion);
	}

	/**
	 * Calculates one criterion over this analysis' series and trading record.
	 *
	 * @param criterion the criterion to evaluate
	 * @return the criterion value, or {@link Double#NaN} if it cannot be
	 *         calculated
	 */
	public double calculate(
			AnalysisCriterion criterion) {
		Objects.requireNonNull(criterion,
				"criterion must not be null");
		try {
			Num value = criterion.calculate(series,
					tradingRecord);
			return value == null ? Double.NaN
					: value.doubleValue();
		} catch (RuntimeException ex) {
			return Double.NaN;
		}
	}

	/**
	 * Builds the full list of statistics displayed by the strategy dashboard.
	 *
	 * @return the metrics, grouped in display order
	 */
	public List<Metric> metrics() {
		List<Metric> metrics = new ArrayList<>();

		double netProfit = calculate(
				new NetProfitLossCriterion());
		int positions = tradingRecord
				.getPositionCount();
		double averageProfit = positions == 0 ? 0
				: netProfit / positions;

		metrics.add(new Metric("Performance",
				NET_PROFIT_LOSS, netProfit,
				Metric.Format.CURRENCY));
		metrics.add(new Metric("Performance",
				NET_RETURN,
				calculate(new NetReturnCriterion(
						ReturnRepresentation.DECIMAL)),
				Metric.Format.PERCENT));
		metrics.add(new Metric("Performance",
				"Buy & hold return",
				calculate(new EnterAndHoldCriterion(
						new NetReturnCriterion(
								ReturnRepresentation.DECIMAL))),
				Metric.Format.PERCENT));
		metrics.add(new Metric("Performance",
				"Gross profit",
				calculate(new GrossProfitCriterion()),
				Metric.Format.CURRENCY));
		metrics.add(new Metric("Performance",
				"Gross loss",
				calculate(new GrossLossCriterion()),
				Metric.Format.CURRENCY));
		metrics.add(new Metric("Performance",
				"Profit factor",
				calculate(
						new GrossProfitLossRatioCriterion()),
				Metric.Format.RATIO));
		metrics.add(new Metric("Performance",
				"Expectancy",
				calculate(new ExpectancyCriterion()),
				Metric.Format.RATIO));
		metrics.add(new Metric("Performance",
				"Average profit / position",
				averageProfit,
				Metric.Format.CURRENCY));

		metrics.add(new Metric("Risk", MAX_DRAWDOWN,
				calculate(
						new MaximumDrawdownCriterion()),
				Metric.Format.PERCENT));
		metrics.add(new Metric("Risk", SHARPE_RATIO,
				sharpeRatio(),
				Metric.Format.RATIO));
		metrics.add(new Metric("Risk", "Exposure",
				calculate(
						new InPositionPercentageCriterion()),
				Metric.Format.PERCENT));

		metrics.add(new Metric("Trades", POSITIONS,
				positions, Metric.Format.COUNT));
		metrics.add(new Metric("Trades",
				"Winning positions",
				calculate(
						new NumberOfWinningPositionsCriterion()),
				Metric.Format.COUNT));
		metrics.add(new Metric("Trades",
				"Losing positions",
				calculate(
						new NumberOfLosingPositionsCriterion()),
				Metric.Format.COUNT));
		metrics.add(new Metric("Trades",
				"Break-even positions",
				calculate(
						new NumberOfBreakEvenPositionsCriterion()),
				Metric.Format.COUNT));
		metrics.add(new Metric("Trades", WIN_RATE,
				calculate(PositionsRatioCriterion
						.winningPositionsRatioCriterion()),
				Metric.Format.PERCENT));
		metrics.add(new Metric("Trades",
				"Bars in positions",
				calculate(new NumberOfBarsCriterion()),
				Metric.Format.COUNT));
		metrics.add(new Metric("Trades", "Total fees",
				calculate(new TotalFeesCriterion()),
				Metric.Format.CURRENCY));

		metrics.add(new Metric("Data", "Bars",
				series.getBarCount(),
				Metric.Format.COUNT));

		return Collections
				.unmodifiableList(metrics);
	}

	private SamplingFrequency samplingFrequency() {
		if (series.getBarCount() == 0) {
			return SamplingFrequency.DAY;
		}
		Bar firstBar = series.getFirstBar();
		Duration period = firstBar.getTimePeriod();
		if (period == null) {
			return SamplingFrequency.DAY;
		}
		if (period.compareTo(
				Duration.ofMinutes(1)) <= 0) {
			return SamplingFrequency.MINUTE;
		}
		if (period.compareTo(
				Duration.ofHours(1)) <= 0) {
			return SamplingFrequency.HOUR;
		}
		if (period.compareTo(
				Duration.ofDays(1)) <= 0) {
			return SamplingFrequency.DAY;
		}
		if (period.compareTo(
				Duration.ofDays(7)) <= 0) {
			return SamplingFrequency.WEEK;
		}
		return SamplingFrequency.MONTH;
	}
}
