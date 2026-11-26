package gui;

import java.util.List;

import javax.swing.table.AbstractTableModel;

import lib.Metric;

/**
 * Table model for the strategy statistics tab.
 */
final class MetricTableModel extends AbstractTableModel {

	private static final long serialVersionUID = 1L;

	private static final String[] COLUMNS = { "Category",
			"Metric", "Value" };

	private final List<Metric> metrics;

	MetricTableModel(List<Metric> metrics) {
		this.metrics = metrics;
	}

	@Override
	public int getRowCount() {
		return metrics.size();
	}

	@Override
	public int getColumnCount() {
		return COLUMNS.length;
	}

	@Override
	public String getColumnName(int column) {
		return COLUMNS[column];
	}

	@Override
	public Class<?> getColumnClass(int columnIndex) {
		return String.class;
	}

	@Override
	public Object getValueAt(int rowIndex,
			int columnIndex) {
		Metric metric = metrics.get(rowIndex);
		switch (columnIndex) {
		case 0:
			if (rowIndex > 0 && metrics
					.get(rowIndex - 1)
					.getCategory()
					.equals(metric
							.getCategory())) {
				return "";
			}
			return metric.getCategory();
		case 1:
			return metric.getName();
		case 2:
			return metric.getFormattedValue();
		default:
			return null;
		}
	}

	@Override
	public boolean isCellEditable(int rowIndex,
			int columnIndex) {
		return false;
	}

	Metric getMetricAt(int rowIndex) {
		return metrics.get(rowIndex);
	}
}
