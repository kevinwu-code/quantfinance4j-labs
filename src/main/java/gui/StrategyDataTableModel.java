package gui;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

import javax.swing.table.AbstractTableModel;

import org.ta4j.core.Bar;
import org.ta4j.core.BarSeries;
import org.ta4j.core.Indicator;
import org.ta4j.core.num.Num;

import lib.StrategyIndicator;

/**
 * Table model for the raw OHLCV data and every plotted indicator value.
 *
 * <p>
 * All rows are prepared up front so the table can be sorted and scrolled
 * without recalculating indicators while the user interacts with it.
 * </p>
 */
final class StrategyDataTableModel
		extends AbstractTableModel {

	private static final long serialVersionUID = 1L;

	private final String[] columnNames;
	private final Object[][] rows;

	StrategyDataTableModel(BarSeries series,
			List<StrategyIndicator> indicators) {
		int barCount = series.getBarCount();
		int indicatorCount = indicators.size();

		columnNames = new String[6
				+ indicatorCount];
		columnNames[0] = "Date";
		columnNames[1] = "Open";
		columnNames[2] = "High";
		columnNames[3] = "Low";
		columnNames[4] = "Close";
		columnNames[5] = "Volume";
		for (int i = 0; i < indicatorCount; i++) {
			columnNames[6 + i] = indicators
					.get(i).getName();
		}

		rows = new Object[barCount][columnNames.length];

		DateTimeFormatter dateFormat = DateTimeFormatter
				.ofPattern("yyyy-MM-dd HH:mm")
				.withZone(ZoneId.systemDefault());
		int beginIndex = series.getBeginIndex();

		for (int i = 0; i < barCount; i++) {
			int index = beginIndex + i;
			Bar bar = series.getBar(index);
			rows[i][0] = dateFormat
					.format(bar.getEndTime());
			rows[i][1] = Double.valueOf(
					bar.getOpenPrice().doubleValue());
			rows[i][2] = Double.valueOf(
					bar.getHighPrice().doubleValue());
			rows[i][3] = Double.valueOf(
					bar.getLowPrice().doubleValue());
			rows[i][4] = Double.valueOf(
					bar.getClosePrice().doubleValue());
			rows[i][5] = Double.valueOf(
					bar.getVolume().doubleValue());

			for (int j = 0; j < indicatorCount; j++) {
				rows[i][6 + j] = Double.valueOf(
						indicatorValue(
								indicators.get(j)
										.getIndicator(),
								index));
			}
		}
	}

	private static double indicatorValue(
			Indicator<?> indicator, int index) {
		try {
			Object value = indicator.getValue(index);
			if (value instanceof Num) {
				return ((Num) value).doubleValue();
			}
			if (value instanceof Number) {
				return ((Number) value)
						.doubleValue();
			}
			if (value instanceof Boolean) {
				return ((Boolean) value)
						.booleanValue() ? 1d
								: 0d;
			}
			return Double.NaN;
		} catch (RuntimeException ex) {
			return Double.NaN;
		}
	}

	@Override
	public int getRowCount() {
		return rows.length;
	}

	@Override
	public int getColumnCount() {
		return columnNames.length;
	}

	@Override
	public String getColumnName(int column) {
		return columnNames[column];
	}

	@Override
	public Class<?> getColumnClass(int columnIndex) {
		return columnIndex == 0 ? String.class
				: Double.class;
	}

	@Override
	public Object getValueAt(int rowIndex,
			int columnIndex) {
		return rows[rowIndex][columnIndex];
	}

	@Override
	public boolean isCellEditable(int rowIndex,
			int columnIndex) {
		return false;
	}
}
