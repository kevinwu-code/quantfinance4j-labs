package lib;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

import org.ta4j.core.BarSeries;
import org.ta4j.core.BaseStrategy;
import org.ta4j.core.TradingRecord;
import org.ta4j.core.backtest.BarSeriesManager;

import gui.StrategyDashboard;
import ta4jexamples.datasources.YahooFinanceHttpBarSeriesDataSource;
import ta4jexamples.datasources.YahooFinanceHttpBarSeriesDataSource.YahooFinanceInterval;

/**
 * Base class for strategies that are backtested against historical Yahoo
 * Finance data and displayed in the strategy dashboard.
 *
 * <p>
 * Concrete strategies implement {@link #testStrategy()} to define their trading
 * rules and may override {@link #getChartIndicators()} to describe which
 * indicators should be plotted. The inherited {@link #run()} method opens the
 * shared dashboard, loading the bars and running the backtest on demand.
 * </p>
 *
 * <p>
 * Example subclass:
 * </p>
 *
 * <pre>{@code
 * public final class MyStrategy
 * 		extends Strategy {
 *
 * 	public MyStrategy() {
 * 		super("AAPL", 365, "My strategy");
 * 	} @Override
 * 	protected BaseStrategy testStrategy() {
 * 		// Build and return the ta4j strategy.
 * 	} @Override
 * 	public List<StrategyIndicator> getChartIndicators() {
 * 		// Describe the indicators to draw.
 * 	}
 * }
 * }</pre>
 */
public abstract class Strategy {

	/** The ticker symbol whose historical bars are backtested. */
	private final String ticker;

	/** The number of days of hourly bars to load. */
	private final int days;

	/** The display name used in the dashboard. */
	private final String name;

	/** Lazily loaded bars. */
	private BarSeries barSeries;

	/** Lazily built ta4j strategy. */
	private BaseStrategy strategy;

	/** Lazily calculated trading record. */
	private TradingRecord tradingRecord;

	/**
	 * Creates a strategy for the given ticker and lookback period.
	 *
	 * @param ticker the Yahoo Finance ticker symbol to backtest (for example
	 *               {@code "AAPL"})
	 * @param days   the number of days of hourly bars to load; must be positive
	 * @param name   the display name used in the dashboard
	 * @throws NullPointerException     if {@code ticker} or {@code name} is
	 *                                  {@code null}
	 * @throws IllegalArgumentException if {@code ticker} or {@code name} is blank,
	 *                                  or if {@code days} is not positive
	 */
	protected Strategy(String ticker, int days,
			String name) {
		Objects.requireNonNull(ticker,
				"ticker must not be null");
		Objects.requireNonNull(name,
				"name must not be null");

		if (ticker.trim().isEmpty()) {
			throw new IllegalArgumentException(
					"ticker must not be blank");
		}
		if (name.trim().isEmpty()) {
			throw new IllegalArgumentException(
					"name must not be blank");
		}
		if (days <= 0) {
			throw new IllegalArgumentException(
					"days must be greater than 0");
		}

		this.ticker = ticker;
		this.days = days;
		this.name = name;
	}

	/**
	 * Returns the ticker symbol whose historical bars are backtested.
	 *
	 * @return the ticker symbol
	 */
	public final String getTicker() {
		return ticker;
	}

	/**
	 * Returns the number of days of hourly bars to load.
	 *
	 * @return the lookback period in days
	 */
	public final int getDays() {
		return days;
	}

	/**
	 * Returns the display name used in the dashboard.
	 *
	 * @return the display name
	 */
	public final String getName() {
		return name;
	}

	/**
	 * Builds the ta4j strategy that defines this strategy's entry and exit rules.
	 *
	 * @return the strategy to backtest; must not be {@code null}
	 */
	protected abstract BaseStrategy testStrategy();

	/**
	 * Describes the indicators that should be drawn for this strategy.
	 *
	 * <p>
	 * The default implementation returns no indicators. Strategies that want a
	 * richer chart override this method and return the indicators that explain
	 * their entry and exit decisions.
	 * </p>
	 *
	 * @return the indicators to plot; never {@code null}
	 */
	public List<StrategyIndicator> getChartIndicators() {
		return Collections.emptyList();
	}

	/**
	 * Loads the hourly bar series for this strategy's ticker and lookback period.
	 *
	 * <p>
	 * The result is cached so that building indicators, running the backtest, and
	 * rendering the chart all use exactly the same bars. Call {@link #reload()} to
	 * discard the cache and download fresh data.
	 * </p>
	 *
	 * @return the loaded bar series; never {@code null}
	 * @throws IllegalStateException if the data source cannot provide a bar series
	 */
	public synchronized BarSeries getBarSeries() {
		if (barSeries == null) {
			BarSeries loaded = YahooFinanceHttpBarSeriesDataSource
					.loadSeries(getTicker(),
							YahooFinanceInterval.HOUR_4,
							getDays() * 6);
			if (loaded == null) {
				throw new IllegalStateException(
						"Unable to load bar series for ticker '"
								+ getTicker()
								+ "'");
			}
			barSeries = loaded;
		}
		return barSeries;
	}

	/**
	 * Builds and caches the ta4j strategy.
	 *
	 * @return the strategy to backtest; never {@code null}
	 * @throws IllegalStateException if {@link #testStrategy()} returns {@code null}
	 */
	public synchronized BaseStrategy getStrategy() {
		if (strategy == null) {
			BaseStrategy built = testStrategy();
			if (built == null) {
				throw new IllegalStateException(
						"testStrategy() must not return null");
			}
			strategy = built;
		}
		return strategy;
	}

	/**
	 * Runs the cached strategy over its cached bar series.
	 *
	 * @return the resulting trading record; never {@code null}
	 */
	public synchronized TradingRecord getTradingRecord() {
		if (tradingRecord == null) {
			tradingRecord = new BarSeriesManager(
					getBarSeries())
					.run(getStrategy());
		}
		return tradingRecord;
	}

	/**
	 * Discards all cached data so the next access downloads fresh bars and reruns
	 * the backtest.
	 */
	public synchronized void reload() {
		barSeries = null;
		strategy = null;
		tradingRecord = null;
	}

	/**
	 * Opens the strategy dashboard and displays this strategy.
	 *
	 * <p>
	 * This is a template method: the backtest workflow is shared by all strategies,
	 * while subclasses customize the trading rules through {@link #testStrategy()}
	 * and the plotted indicators through {@link #getChartIndicators()}.
	 * </p>
	 */
	public final void run() {
		StrategyDashboard.show(this);
	}
}
