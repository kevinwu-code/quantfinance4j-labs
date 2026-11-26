package gui;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutionException;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;
import javax.swing.SwingWorker;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;

import org.ta4j.core.BarSeries;
import org.ta4j.core.BaseStrategy;
import org.ta4j.core.TradingRecord;

import de.sjwimmer.ta4jchart.chartbuilder.renderer.TacChartTheme;
import de.sjwimmer.ta4jchart.chartbuilder.tradingrecord.TradingRecordPanel;
import lib.Analysis;
import lib.Metric;
import lib.Strategy;
import lib.StrategyIndicator;

/**
 * The detail view for one strategy: KPI cards plus the chart, raw data,
 * positions/trades, statistics, and rule descriptions.
 */
final class StrategyDetailPanel extends JPanel {

	private static final long serialVersionUID = 1L;

	private static final Color PROFIT_COLOR = new Color(
			0x26A69A);
	private static final Color LOSS_COLOR = new Color(
			0xEF5350);

	private static final int TONE_NEUTRAL = 0;
	private static final int TONE_PROFIT_IF_POSITIVE = 1;
	private static final int TONE_LOSS_IF_POSITIVE = 2;

	private static final DateTimeFormatter DATE_TIME_FORMAT = DateTimeFormatter
			.ofPattern("yyyy-MM-dd HH:mm")
			.withZone(ZoneId.systemDefault());

	private final Strategy strategy;
	private final Listener listener;
	private final CardLayout cards = new CardLayout();
	private final JPanel cardHost = new JPanel(cards);
	private final JLabel loadingLabel = new JLabel();
	private final JLabel errorLabel = new JLabel();
	private final JLabel statusLabel = new JLabel(" ");

	private TacChartTheme chartTheme;
	private StrategySnapshot snapshot;
	private JPanel contentPanel;
	private JPanel chartTab;
	private StrategyChartPanel chartPanel;
	private boolean loading;
	private boolean reloadRequested;

	StrategyDetailPanel(Strategy strategy,
			TacChartTheme chartTheme,
			Listener listener) {
		super(new BorderLayout());

		this.strategy = strategy;
		this.chartTheme = chartTheme;
		this.listener = listener;

		setBorder(new EmptyBorder(12, 12, 12,
				12));
		cardHost.add(createLoadingPanel(),
				"loading");
		cardHost.add(createErrorPanel(), "error");
		add(cardHost, BorderLayout.CENTER);
		load();
	}

	private JPanel createLoadingPanel() {
		JPanel panel = new JPanel(
				new GridBagLayout());
		JPanel inner = new JPanel();
		inner.setLayout(new BoxLayout(inner,
				BoxLayout.Y_AXIS));

		loadingLabel.setText(
				"Loading " + strategy.getName()
						+ "...");
		loadingLabel.setFont(loadingLabel
				.getFont()
				.deriveFont(Font.BOLD, 16f));
		loadingLabel.setAlignmentX(
				Component.CENTER_ALIGNMENT);

		JLabel subtitle = new JLabel(
				strategy.getTicker() + "  |  "
						+ strategy.getDays()
						+ " days of hourly bars");
		subtitle.setForeground(UIManager
				.getColor("Label.disabledForeground"));
		subtitle.setAlignmentX(
				Component.CENTER_ALIGNMENT);

		JProgressBar progress = new JProgressBar();
		progress.setIndeterminate(true);
		progress.setPreferredSize(
				new Dimension(260, 8));
		progress.setMaximumSize(
				new Dimension(260, 8));
		progress.setAlignmentX(
				Component.CENTER_ALIGNMENT);

		inner.add(loadingLabel);
		inner.add(Box.createVerticalStrut(6));
		inner.add(subtitle);
		inner.add(Box.createVerticalStrut(16));
		inner.add(progress);
		panel.add(inner);
		return panel;
	}

	private JPanel createErrorPanel() {
		JPanel panel = new JPanel(
				new GridBagLayout());
		JPanel inner = new JPanel();
		inner.setLayout(new BoxLayout(inner,
				BoxLayout.Y_AXIS));

		JLabel title = new JLabel(
				"Could not load this strategy");
		title.setFont(title.getFont()
				.deriveFont(Font.BOLD, 16f));
		title.setAlignmentX(
				Component.CENTER_ALIGNMENT);
		title.setForeground(LOSS_COLOR);

		errorLabel.setAlignmentX(
				Component.CENTER_ALIGNMENT);
		errorLabel.setBorder(new EmptyBorder(8,
				8, 8, 8));

		JButton retry = new JButton("Retry");
		retry.setAlignmentX(
				Component.CENTER_ALIGNMENT);
		retry.addActionListener(e -> load());

		inner.add(title);
		inner.add(Box.createVerticalStrut(4));
		inner.add(errorLabel);
		inner.add(Box.createVerticalStrut(8));
		inner.add(retry);
		panel.add(inner);
		return panel;
	}

	void reload() {
		strategy.reload();
		snapshot = null;
		if (loading) {
			reloadRequested = true;
			return;
		}
		load();
	}

	void load() {
		if (loading) {
			return;
		}
		loading = true;
		cards.show(cardHost, "loading");
		loadingLabel.setText("Loading "
				+ strategy.getName() + "...");
		setCursor(Cursor
				.getPredefinedCursor(
						Cursor.WAIT_CURSOR));

		new SwingWorker<StrategySnapshot, Void>() {

			@Override
			protected StrategySnapshot doInBackground() {
				BarSeries series = strategy
						.getBarSeries();
				TradingRecord record = strategy
						.getTradingRecord();
				List<StrategyIndicator> indicators = strategy
						.getChartIndicators();
				StrategyDataTableModel dataModel = new StrategyDataTableModel(
						series, indicators);
				List<Metric> metrics = new Analysis(
						series, record)
						.metrics();
				return new StrategySnapshot(
						series, record,
						indicators, dataModel,
						metrics);
			}

			@Override
			protected void done() {
				loading = false;
				setCursor(Cursor
						.getDefaultCursor());
				try {
					snapshot = get();
					buildContent();
					cards.show(cardHost,
							"content");
					listener.strategyLoaded(
							strategy,
							snapshot);
					statusLabel.setText(
							formatCount(snapshot
									.getSeries()
									.getBarCount())
									+ " bars  |  "
									+ formatCount(
											snapshot
													.getRecord()
													.getPositionCount())
									+ " positions  |  chart and statistics ready");
				} catch (InterruptedException ex) {
					Thread.currentThread()
							.interrupt();
					showError(ex);
				} catch (ExecutionException ex) {
					showError(ex.getCause() == null
							? ex
							: ex.getCause());
				} catch (RuntimeException ex) {
					showError(ex);
				}
				if (reloadRequested) {
					reloadRequested = false;
					load();
				}
			}
		}.execute();
	}

	private void showError(Throwable error) {
		error.printStackTrace(System.err);
		String message = error.getMessage();
		if (message == null
				|| message.trim().isEmpty()) {
			message = error.getClass()
					.getSimpleName();
		}
		errorLabel.setText(
				"<html><div style='text-align:center;'>"
						+ escapeHtml(message)
						+ "</div></html>");
		cards.show(cardHost, "error");
	}

	private static String escapeHtml(
			String value) {
		return value.replace("&", "&amp;")
				.replace("<", "&lt;")
				.replace(">", "&gt;");
	}

	private void buildContent() {
		if (contentPanel != null) {
			cardHost.remove(contentPanel);
		}

		contentPanel = new JPanel(
				new BorderLayout(0, 10));

		JPanel top = new JPanel();
		top.setLayout(new BoxLayout(top,
				BoxLayout.Y_AXIS));
		JPanel header = createHeader();
		JPanel kpis = createKpiPanel();
		header.setAlignmentX(
				Component.LEFT_ALIGNMENT);
		kpis.setAlignmentX(
				Component.LEFT_ALIGNMENT);
		top.add(header);
		top.add(Box.createVerticalStrut(10));
		top.add(kpis);

		contentPanel.add(top, BorderLayout.NORTH);
		contentPanel.add(createTabs(),
				BorderLayout.CENTER);
		contentPanel.add(statusLabel,
				BorderLayout.SOUTH);

		cardHost.add(contentPanel, "content");
		cardHost.revalidate();
		cardHost.repaint();
	}

	private JPanel createHeader() {
		JPanel panel = new JPanel(
				new BorderLayout(12, 0));

		JPanel text = new JPanel();
		text.setLayout(new BoxLayout(text,
				BoxLayout.Y_AXIS));

		JLabel name = new JLabel(
				strategy.getName());
		name.setFont(name.getFont()
				.deriveFont(Font.BOLD, 24f));

		JLabel subtitle = new JLabel(
				formatSubtitle());
		subtitle.setForeground(UIManager
				.getColor("Label.disabledForeground"));

		text.add(name);
		text.add(Box.createVerticalStrut(2));
		text.add(subtitle);
		panel.add(text, BorderLayout.CENTER);

		JPanel actions = new JPanel(
				new FlowLayout(FlowLayout.RIGHT,
						8, 0));
		JButton reload = new JButton(
				"Reload data");
		reload.addActionListener(e -> reload());
		JButton save = new JButton("Save PNG");
		save.addActionListener(
				e -> saveChart(this));
		actions.add(reload);
		actions.add(save);
		panel.add(actions, BorderLayout.EAST);
		return panel;
	}

	private String formatSubtitle() {
		BarSeries series = snapshot.getSeries();
		int bars = series.getBarCount();
		String range = "";
		if (bars > 0) {
			range = "  |  "
					+ formatInstant(series
							.getFirstBar()
							.getEndTime())
					+ " to "
					+ formatInstant(series
							.getLastBar()
							.getEndTime());
		}
		return strategy.getTicker() + "  |  "
				+ strategy.getDays()
				+ " days  |  "
				+ formatCount(bars) + " "
				+ describePeriod(series) + range;
	}

	private static String formatInstant(
			Instant instant) {
		return instant == null ? "-"
				: DATE_TIME_FORMAT.format(instant);
	}

	private static String describePeriod(
			BarSeries series) {
		if (series.getBarCount() == 0) {
			return "bars";
		}
		Duration period = series.getFirstBar()
				.getTimePeriod();
		if (period == null) {
			return "bars";
		}
		long minutes = period.toMinutes();
		if (minutes < 60) {
			return minutes + "-minute bars";
		}
		if (minutes == 60) {
			return "hourly bars";
		}
		if (minutes % 1440 == 0) {
			return (minutes / 1440)
					+ "-day bars";
		}
		return "bars (" + period + ")";
	}

	private static String formatCount(
			long value) {
		DecimalFormat formatter = new DecimalFormat(
				"#,##0",
				DecimalFormatSymbols
						.getInstance(Locale.US));
		return formatter.format(value);
	}

	private JPanel createKpiPanel() {
		JPanel panel = new JPanel(
				new GridLayout(1, 6, 8, 0));
		panel.add(createKpiCard("Net P/L",
				snapshot.metric(
						Analysis.NET_PROFIT_LOSS),
				true, TONE_PROFIT_IF_POSITIVE));
		panel.add(createKpiCard("Return",
				snapshot.metric(
						Analysis.NET_RETURN),
				true, TONE_PROFIT_IF_POSITIVE));
		panel.add(createKpiCard("Win rate",
				snapshot.metric(
						Analysis.WIN_RATE),
				false, TONE_NEUTRAL));
		panel.add(createKpiCard("Sharpe",
				snapshot.metric(
						Analysis.SHARPE_RATIO),
				false, TONE_PROFIT_IF_POSITIVE));
		panel.add(createKpiCard("Max drawdown",
				snapshot.metric(
						Analysis.MAX_DRAWDOWN),
				false, TONE_LOSS_IF_POSITIVE));
		panel.add(createKpiCard("Positions",
				snapshot.metric(
						Analysis.POSITIONS),
				false, TONE_NEUTRAL));
		return panel;
	}

	private JPanel createKpiCard(String title,
			Metric metric, boolean signed,
			int tone) {
		JPanel card = new JPanel();
		card.setLayout(new BoxLayout(card,
				BoxLayout.Y_AXIS));
		card.setBackground(UIManager
				.getColor("Panel.background"));
		card.setBorder(
				BorderFactory.createCompoundBorder(
						BorderFactory
								.createLineBorder(
										borderColor()),
						new EmptyBorder(8, 10,
								8, 10)));

		JLabel titleLabel = new JLabel(title);
		titleLabel.setFont(titleLabel.getFont()
				.deriveFont(Font.PLAIN, 11f));
		titleLabel.setForeground(UIManager
				.getColor("Label.disabledForeground"));

		String value = metric == null ? "-"
				: metric.getFormattedValue();
		if (signed && metric != null
				&& metric.getValue() > 0) {
			value = "+" + value;
		}

		JLabel valueLabel = new JLabel(value);
		valueLabel.setFont(valueLabel.getFont()
				.deriveFont(Font.BOLD, 18f));
		valueLabel.setForeground(
				toneColor(metric, tone));

		card.add(titleLabel);
		card.add(Box.createVerticalStrut(4));
		card.add(valueLabel);
		return card;
	}

	private Color toneColor(Metric metric,
			int tone) {
		if (metric == null
				|| tone == TONE_NEUTRAL) {
			return UIManager
					.getColor("Label.foreground");
		}
		double value = metric.getValue();
		if (value == 0 || Double.isNaN(value)) {
			return UIManager
					.getColor("Label.foreground");
		}
		boolean negative = tone == TONE_LOSS_IF_POSITIVE
				? value > 0
				: value < 0;
		return negative ? LOSS_COLOR
				: PROFIT_COLOR;
	}

	private static Color borderColor() {
		Color color = UIManager
				.getColor("Separator.foreground");
		if (color == null) {
			return new Color(0, 0, 0, 30);
		}
		return new Color(color.getRed(),
				color.getGreen(), color.getBlue(),
				70);
	}

	private JTabbedPane createTabs() {
		JTabbedPane tabs = new JTabbedPane();
		tabs.addTab("Chart", createChartTab());
		tabs.addTab("Data", createDataTab());
		tabs.addTab("Trades", createTradesTab());
		tabs.addTab("Statistics",
				createStatisticsTab());
		tabs.addTab("Rules", createRulesTab());
		return tabs;
	}

	private JPanel createChartTab() {
		chartTab = new JPanel(
				new BorderLayout());
		chartPanel = new StrategyChartPanel(
				strategy, snapshot, chartTheme);
		chartTab.add(chartPanel,
				BorderLayout.CENTER);
		return chartTab;
	}

	private JPanel createDataTab() {
		final JTable table = new JTable(
				snapshot.getDataModel());
		table.setAutoResizeMode(
				JTable.AUTO_RESIZE_OFF);
		table.setAutoCreateRowSorter(true);
		table.setRowHeight(20);
		table.setDefaultRenderer(Double.class,
				new NumberRenderer());
		table.getTableHeader()
				.setReorderingAllowed(false);

		table.getColumnModel().getColumn(0)
				.setPreferredWidth(140);
		for (int i = 1; i < table
				.getColumnCount(); i++) {
			table.getColumnModel().getColumn(i)
					.setPreferredWidth(100);
		}

		JPanel panel = new JPanel(
				new BorderLayout());
		panel.add(new JScrollPane(table),
				BorderLayout.CENTER);

		JLabel footer = new JLabel("  "
				+ formatCount(table.getRowCount())
				+ " bars, "
				+ snapshot.getIndicators()
						.size()
				+ " plotted indicators");
		footer.setForeground(UIManager
				.getColor("Label.disabledForeground"));
		panel.add(footer, BorderLayout.SOUTH);
		return panel;
	}

	private JPanel createTradesTab() {
		JPanel panel = new JPanel(
				new BorderLayout(0, 8));
		TradingRecord record = snapshot
				.getRecord();

		JLabel summary = new JLabel(
				formatTradeSummary(record));
		panel.add(summary, BorderLayout.NORTH);

		if (record.getPositionCount() == 0) {
			JLabel empty = new JLabel(
					"This strategy did not generate any trades in the loaded period.");
			empty.setHorizontalAlignment(
					SwingConstants.CENTER);
			empty.setForeground(UIManager
					.getColor("Label.disabledForeground"));
			panel.add(empty, BorderLayout.CENTER);
		} else {
			panel.add(new TradingRecordPanel(
					record), BorderLayout.CENTER);
		}
		return panel;
	}

	private String formatTradeSummary(
			TradingRecord record) {
		Metric net = snapshot.metric(
				Analysis.NET_PROFIT_LOSS);
		Metric win = snapshot.metric(
				Analysis.WIN_RATE);
		return "Positions: "
				+ formatCount(
						record.getPositionCount())
				+ "   |   Net P/L: "
				+ (net == null ? "n/a"
						: net.getFormattedValue())
				+ "   |   Win rate: "
				+ (win == null ? "n/a"
						: win.getFormattedValue());
	}

	private JPanel createStatisticsTab() {
		final MetricTableModel model = new MetricTableModel(
				snapshot.getMetrics());
		JTable table = new JTable(model);
		table.setRowHeight(22);
		table.setFillsViewportHeight(true);
		table.setShowVerticalLines(false);
		table.getTableHeader()
				.setReorderingAllowed(false);
		table.getColumnModel().getColumn(0)
				.setPreferredWidth(110);
		table.getColumnModel().getColumn(1)
				.setPreferredWidth(270);
		table.getColumnModel().getColumn(2)
				.setPreferredWidth(120);
		table.getColumnModel().getColumn(2)
				.setCellRenderer(
						new MetricValueRenderer(
								model));

		JPanel panel = new JPanel(
				new BorderLayout(0, 8));
		panel.add(new JScrollPane(table),
				BorderLayout.CENTER);

		JLabel note = new JLabel(
				"Calculated with ta4j analysis criteria over "
						+ formatCount(snapshot
								.getSeries()
								.getBarCount())
						+ " bars.");
		note.setForeground(UIManager
				.getColor("Label.disabledForeground"));
		panel.add(note, BorderLayout.SOUTH);
		return panel;
	}

	private JPanel createRulesTab() {
		JTextArea rules = new JTextArea(
				buildRulesText());
		rules.setEditable(false);
		rules.setFont(new Font(
				Font.MONOSPACED, Font.PLAIN, 12));
		rules.setBorder(new EmptyBorder(12, 12,
				12, 12));
		rules.setCaretPosition(0);

		JPanel panel = new JPanel(
				new BorderLayout());
		panel.add(new JScrollPane(rules),
				BorderLayout.CENTER);
		return panel;
	}

	private String buildRulesText() {
		BaseStrategy baseStrategy = strategy
				.getStrategy();
		StringBuilder text = new StringBuilder();
		text.append("Strategy : ")
				.append(strategy.getName())
				.append('\n');
		text.append("Ticker   : ")
				.append(strategy.getTicker())
				.append('\n');
		text.append("Lookback : ")
				.append(strategy.getDays())
				.append(" days\n");
		text.append("Bars     : ")
				.append(formatCount(snapshot
						.getSeries()
						.getBarCount()))
				.append('\n');
		text.append("Unstable : ")
				.append(baseStrategy
						.getUnstableBars())
				.append(" bars\n");
		text.append('\n');
		text.append("ENTRY RULE\n");
		text.append("----------\n");
		text.append(baseStrategy.getEntryRule())
				.append('\n');
		text.append('\n');
		text.append("EXIT RULE\n");
		text.append("---------\n");
		text.append(baseStrategy.getExitRule())
				.append('\n');
		return text.toString();
	}

	void applyChartTheme(
			TacChartTheme chartTheme) {
		this.chartTheme = chartTheme;
		if (snapshot == null || chartTab == null) {
			return;
		}
		chartTab.removeAll();
		chartPanel = new StrategyChartPanel(
				strategy, snapshot, chartTheme);
		chartTab.add(chartPanel,
				BorderLayout.CENTER);
		chartTab.revalidate();
		chartTab.repaint();
	}

	void saveChart(Component parent) {
		if (chartPanel == null) {
			JOptionPane.showMessageDialog(parent,
					"The chart is not ready yet.",
					"Save chart",
					JOptionPane.INFORMATION_MESSAGE);
			return;
		}
		chartPanel.saveChartAsPng(parent);
	}

	StrategySnapshot getSnapshot() {
		return snapshot;
	}

	boolean isLoading() {
		return loading;
	}

	interface Listener {
		void strategyLoaded(Strategy strategy,
				StrategySnapshot snapshot);
	}

	private static final class NumberRenderer
			extends DefaultTableCellRenderer {

		private static final long serialVersionUID = 1L;

		private final DecimalFormat formatter = new DecimalFormat(
				"#,##0.0####",
				DecimalFormatSymbols
						.getInstance(Locale.US));

		NumberRenderer() {
			setHorizontalAlignment(
					SwingConstants.RIGHT);
		}

		@Override
		protected void setValue(Object value) {
			if (value instanceof Number) {
				double number = ((Number) value)
						.doubleValue();
				setText(Double.isNaN(number)
						|| Double.isInfinite(
								number)
								? "-"
								: formatter.format(
										number));
			} else {
				setText(value == null ? "-"
						: value.toString());
			}
		}
	}

	private static final class MetricValueRenderer
			extends DefaultTableCellRenderer {

		private static final long serialVersionUID = 1L;

		private final MetricTableModel model;

		MetricValueRenderer(
				MetricTableModel model) {
			this.model = model;
			setHorizontalAlignment(
					SwingConstants.RIGHT);
		}

		@Override
		public Component getTableCellRendererComponent(
				JTable table, Object value,
				boolean isSelected,
				boolean hasFocus, int row,
				int column) {
			Component component = super
					.getTableCellRendererComponent(
							table, value,
							isSelected, hasFocus,
							row, column);
			setHorizontalAlignment(
					SwingConstants.RIGHT);
			if (isSelected) {
				return component;
			}
			Metric metric = model.getMetricAt(
					table.convertRowIndexToModel(
							row));
			Color color = metricColor(metric);
			setForeground(color == null
					? table.getForeground()
					: color);
			return component;
		}

		private static Color metricColor(
				Metric metric) {
			if (metric == null) {
				return null;
			}
			String name = metric.getName()
					.toLowerCase(Locale.US);
			double value = metric.getValue();
			if (name.contains("drawdown")) {
				return value > 0 ? LOSS_COLOR
						: null;
			}
			if (name.contains("profit")
					|| name.contains("return")
					|| name.contains(
							"expectancy")) {
				if (value > 0) {
					return PROFIT_COLOR;
				}
				if (value < 0) {
					return LOSS_COLOR;
				}
			}
			return null;
		}
	}
}
