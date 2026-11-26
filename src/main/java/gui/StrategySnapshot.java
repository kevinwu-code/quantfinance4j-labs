package gui;

import java.util.List;

import org.ta4j.core.BarSeries;
import org.ta4j.core.TradingRecord;

import lib.Analysis;
import lib.Metric;
import lib.StrategyIndicator;

/**
 * An immutable snapshot of everything the dashboard needs to display one
 * strategy.
 */
final class StrategySnapshot {

	private final BarSeries series;
	private final TradingRecord record;
	private final List<StrategyIndicator> indicators;
	private final StrategyDataTableModel dataModel;
	private final List<Metric> metrics;

	StrategySnapshot(BarSeries series,
			TradingRecord record,
			List<StrategyIndicator> indicators,
			StrategyDataTableModel dataModel,
			List<Metric> metrics) {
		this.series = series;
		this.record = record;
		this.indicators = indicators;
		this.dataModel = dataModel;
		this.metrics = metrics;
	}

	BarSeries getSeries() {
		return series;
	}

	TradingRecord getRecord() {
		return record;
	}

	List<StrategyIndicator> getIndicators() {
		return indicators;
	}

	StrategyDataTableModel getDataModel() {
		return dataModel;
	}

	List<Metric> getMetrics() {
		return metrics;
	}

	/**
	 * Finds a metric by its exact display name.
	 *
	 * @param name the metric name
	 * @return the metric, or {@code null} if it is absent
	 */
	Metric metric(String name) {
		for (Metric metric : metrics) {
			if (name.equals(metric.getName())) {
				return metric;
			}
		}
		return null;
	}

	/**
	 * Builds the one-line summary shown under a strategy in the sidebar.
	 *
	 * @return the summary text
	 */
	String summaryLine() {
		Metric net = metric(Analysis.NET_PROFIT_LOSS);
		Metric win = metric(Analysis.WIN_RATE);
		Metric sharpe = metric(Analysis.SHARPE_RATIO);
		return "P/L "
				+ (net == null ? "n/a"
						: net.getFormattedValue())
				+ "  |  Win "
				+ (win == null ? "n/a"
						: win.getFormattedValue())
				+ "  |  SR "
				+ (sharpe == null ? "n/a"
						: sharpe.getFormattedValue());
	}
}
