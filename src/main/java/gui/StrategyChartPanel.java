package gui;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.io.File;
import java.io.IOException;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JToolBar;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;

import org.jfree.chart.ChartPanel;
import org.jfree.chart.ChartUtils;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.axis.DateAxis;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.axis.ValueAxis;
import org.jfree.chart.plot.CombinedDomainXYPlot;
import org.jfree.chart.plot.IntervalMarker;
import org.jfree.chart.plot.ValueMarker;
import org.jfree.chart.plot.XYPlot;
import org.jfree.chart.renderer.xy.CandlestickRenderer;
import org.jfree.chart.renderer.xy.XYLineAndShapeRenderer;
import org.jfree.chart.ui.Layer;
import org.jfree.chart.ui.RectangleAnchor;
import org.jfree.chart.ui.RectangleEdge;
import org.jfree.chart.ui.TextAnchor;
import org.jfree.data.xy.DefaultHighLowDataset;
import org.jfree.data.xy.XYBarDataset;
import org.jfree.data.xy.XYSeries;
import org.jfree.data.xy.XYSeriesCollection;
import org.ta4j.core.Bar;
import org.ta4j.core.BarSeries;
import org.ta4j.core.Position;
import org.ta4j.core.Trade;
import org.ta4j.core.TradingRecord;
import org.ta4j.core.num.Num;

import de.sjwimmer.ta4jchart.chartbuilder.crosshair.TacChartMouseHandler;
import de.sjwimmer.ta4jchart.chartbuilder.renderer.TacBarRenderer;
import de.sjwimmer.ta4jchart.chartbuilder.renderer.TacCandlestickRenderer;
import de.sjwimmer.ta4jchart.chartbuilder.renderer.TacChartTheme;
import de.sjwimmer.ta4jchart.chartbuilder.toolbar.TacStickyCrossHairButton;
import lib.Strategy;
import lib.StrategyIndicator;

/**
 * The interactive price chart for one strategy.
 *
 * <p>
 * The visual components (candlestick renderer, bar renderer, theme and cross
 * hair) come from ta4j-charting. Its {@code TacChartBuilder} cannot be used
 * directly with ta4j 0.29 because the 0.1 release was compiled against ta4j
 * 0.15, where {@code Bar.getEndTime()} returned a {@link java.time.ZonedDateTime}
 * instead of an {@link java.time.Instant}. This class therefore builds the
 * chart with the same JFreeChart layout while using ta4j 0.29 compatible data
 * adapters.
 * </p>
 */
final class StrategyChartPanel extends JPanel {

	private static final long serialVersionUID = 1L;

	private static final Color PROFIT_COLOR = new Color(
			0x26A69A);
	private static final Color LOSS_COLOR = new Color(
			0xEF5350);
	private static final Color ENTRY_COLOR = new Color(
			0x1565C0);
	private static final Color EXIT_COLOR = new Color(
			0x6A1B9A);

	private static final Font MARKER_FONT = new Font(
			Font.SANS_SERIF, Font.BOLD, 10);

	private final Strategy strategy;
	private final JFreeChart chart;
	private final ChartPanel chartPanel;

	StrategyChartPanel(Strategy strategy,
			StrategySnapshot snapshot,
			TacChartTheme theme) {
		super(new BorderLayout());

		this.strategy = strategy;
		this.chart = createChart(strategy,
				snapshot, theme);
		this.chartPanel = new ChartPanel(chart);
		chartPanel.setMouseWheelEnabled(true);
		chartPanel.setDomainZoomable(true);
		chartPanel.setRangeZoomable(true);
		chartPanel.setDisplayToolTips(true);
		chartPanel.setPreferredSize(
				new Dimension(1120, 640));
		chartPanel.setMinimumSize(
				new Dimension(400, 300));
		chartPanel.setBorder(
				BorderFactory.createEmptyBorder());

		add(createToolbar(), BorderLayout.NORTH);
		add(chartPanel, BorderLayout.CENTER);
		add(createLegend(), BorderLayout.SOUTH);
	}

	private static JFreeChart createChart(
			Strategy strategy,
			StrategySnapshot snapshot,
			TacChartTheme theme) {
		BarSeries series = snapshot.getSeries();
		if (series.getBarCount() == 0) {
			throw new IllegalStateException(
					"The bar series for '"
							+ strategy.getTicker()
							+ "' is empty.");
		}

		DateAxis timeAxis = new DateAxis("Time");
		NumberAxis priceAxis = new NumberAxis(
				"Price");
		priceAxis.setAutoRangeIncludesZero(false);

		TacCandlestickRenderer candleRenderer = new TacCandlestickRenderer();
		candleRenderer.setDrawVolume(false);
		candleRenderer.setDefaultItemLabelsVisible(
				false);
		candleRenderer.setUpPaint(PROFIT_COLOR);
		candleRenderer.setDownPaint(LOSS_COLOR);
		candleRenderer.setAutoWidthMethod(
				CandlestickRenderer.WIDTHMETHOD_SMALLEST);

		XYPlot pricePlot = new XYPlot(
				createOhlcDataset(strategy,
						series),
				null, priceAxis, candleRenderer);

		CombinedDomainXYPlot combinedPlot = new CombinedDomainXYPlot(
				timeAxis);
		combinedPlot.add(pricePlot, 10);

		Map<Integer, List<StrategyIndicator>> panels = groupByPanel(
				snapshot.getIndicators());

		int datasetIndex = 1;
		List<StrategyIndicator> overlayIndicators = panels
				.get(Integer.valueOf(0));
		if (overlayIndicators != null) {
			for (StrategyIndicator indicator : overlayIndicators) {
				addIndicator(pricePlot,
						datasetIndex,
						indicator, series);
				datasetIndex++;
			}
		}

		for (Map.Entry<Integer, List<StrategyIndicator>> entry : panels
				.entrySet()) {
			int panel = entry.getKey()
					.intValue();
			if (panel <= 0) {
				continue;
			}
			List<StrategyIndicator> panelIndicators = entry
					.getValue();
			XYPlot subplot = createSubplot(
					panelIndicators, series);
			combinedPlot.add(subplot, 1);
		}

		addTradeMarkers(pricePlot, series,
				snapshot.getRecord());

		String title = strategy.getName() + "  ("
				+ strategy.getTicker() + ")";
		JFreeChart chart = new JFreeChart(title,
				JFreeChart.DEFAULT_TITLE_FONT,
				combinedPlot, true);
		chart.getLegend()
				.setPosition(RectangleEdge.BOTTOM);
		chart.setAntiAlias(true);
		chart.setTextAntiAlias(true);
		theme.apply(chart);
		applyThemeColors(chart, combinedPlot,
				pricePlot);
		return chart;
	}

	private static Map<Integer, List<StrategyIndicator>> groupByPanel(
			List<StrategyIndicator> indicators) {
		Map<Integer, List<StrategyIndicator>> panels = new TreeMap<>();
		for (StrategyIndicator indicator : indicators) {
			Integer key = Integer
					.valueOf(indicator.getPanel());
			List<StrategyIndicator> list = panels
					.get(key);
			if (list == null) {
				list = new ArrayList<>();
				panels.put(key, list);
			}
			list.add(indicator);
		}
		return panels;
	}

	private static XYPlot createSubplot(
			List<StrategyIndicator> indicators,
			BarSeries series) {
		NumberAxis rangeAxis = new NumberAxis(
				panelLabel(indicators));
		rangeAxis.setAutoRangeIncludesZero(
				containsBars(indicators));

		XYPlot subplot = null;
		int datasetIndex = 0;
		for (StrategyIndicator indicator : indicators) {
			if (subplot == null) {
				subplot = new XYPlot(
						createDataset(indicator,
								series),
						null, rangeAxis,
						createRenderer(
								indicator,
								series));
			} else {
				subplot.setDataset(datasetIndex,
						createDataset(indicator,
								series));
				subplot.setRenderer(datasetIndex,
						createRenderer(
								indicator,
								series));
			}
			datasetIndex++;
		}
		return subplot;
	}

	private static String panelLabel(
			List<StrategyIndicator> indicators) {
		if (indicators.size() == 1) {
			return indicators.get(0).getName();
		}
		return indicators.get(0).getName()
				+ " +" + (indicators.size() - 1);
	}

	private static boolean containsBars(
			List<StrategyIndicator> indicators) {
		for (StrategyIndicator indicator : indicators) {
			if (indicator
					.getStyle() == StrategyIndicator.Style.BAR) {
				return true;
			}
		}
		return false;
	}

	private static void addIndicator(XYPlot plot,
			int datasetIndex,
			StrategyIndicator indicator,
			BarSeries series) {
		plot.setDataset(datasetIndex,
				createDataset(indicator, series));
		plot.setRenderer(datasetIndex,
				createRenderer(indicator, series));
	}

	private static org.jfree.data.xy.XYDataset createDataset(
			StrategyIndicator indicator,
			BarSeries series) {
		XYSeriesCollection collection = toSeriesCollection(
				indicator, series);
		if (indicator
				.getStyle() == StrategyIndicator.Style.BAR) {
			return new XYBarDataset(collection,
					estimateBarWidth(series));
		}
		return collection;
	}

	private static org.jfree.chart.renderer.xy.XYItemRenderer createRenderer(
			StrategyIndicator indicator,
			BarSeries series) {
		if (indicator
				.getStyle() == StrategyIndicator.Style.BAR) {
			return new TacBarRenderer(
					indicator.getColor());
		}

		XYLineAndShapeRenderer renderer = new XYLineAndShapeRenderer(
				true, false);
		renderer.setSeriesPaint(0,
				indicator.getColor());
		renderer.setSeriesStroke(0,
				new BasicStroke(1.6f,
						BasicStroke.CAP_ROUND,
						BasicStroke.JOIN_ROUND));
		renderer.setDrawSeriesLineAsPath(false);
		return renderer;
	}

	private static XYSeriesCollection toSeriesCollection(
			StrategyIndicator indicator,
			BarSeries series) {
		XYSeries xySeries = new XYSeries(
				indicator.getName(), false,
				true);
		int beginIndex = series.getBeginIndex();
		int endIndex = series.getEndIndex();
		for (int i = beginIndex; i <= endIndex; i++) {
			double x = series.getBar(i)
					.getEndTime()
					.toEpochMilli();
			double y = toDouble(
					indicator.getIndicator()
							.getValue(i));
			xySeries.add(x, y, false);
		}
		xySeries.fireSeriesChanged();
		return new XYSeriesCollection(xySeries);
	}

	private static double toDouble(Object value) {
		if (value instanceof Num) {
			return ((Num) value).doubleValue();
		}
		if (value instanceof Number) {
			return ((Number) value).doubleValue();
		}
		if (value instanceof Boolean) {
			return ((Boolean) value)
					.booleanValue() ? 1d : 0d;
		}
		return Double.NaN;
	}

	private static double estimateBarWidth(
			BarSeries series) {
		if (series.getBarCount() < 2) {
			return 1;
		}
		long first = series
				.getBar(series.getBeginIndex())
				.getEndTime().toEpochMilli();
		long second = series
				.getBar(series.getBeginIndex() + 1)
				.getEndTime().toEpochMilli();
		long difference = Math
				.abs(second - first);
		return difference <= 0 ? 1
				: difference * 0.7d;
	}

	private static DefaultHighLowDataset createOhlcDataset(
			Strategy strategy, BarSeries series) {
		int count = series.getBarCount();
		Date[] dates = new Date[count];
		double[] highs = new double[count];
		double[] lows = new double[count];
		double[] opens = new double[count];
		double[] closes = new double[count];
		double[] volumes = new double[count];

		int beginIndex = series.getBeginIndex();
		for (int i = 0; i < count; i++) {
			Bar bar = series.getBar(beginIndex
					+ i);
			dates[i] = Date
					.from(bar.getEndTime());
			opens[i] = bar.getOpenPrice()
					.doubleValue();
			highs[i] = bar.getHighPrice()
					.doubleValue();
			lows[i] = bar.getLowPrice()
					.doubleValue();
			closes[i] = bar.getClosePrice()
					.doubleValue();
			volumes[i] = bar.getVolume()
					.doubleValue();
		}

		String name = strategy.getName() + " ("
				+ strategy.getTicker() + ")";
		return new DefaultHighLowDataset(name,
				dates, highs, lows, opens, closes,
				volumes);
	}

	private static void addTradeMarkers(
			XYPlot pricePlot, BarSeries series,
			TradingRecord record) {
		if (record == null) {
			return;
		}

		List<Position> positions = record
				.getPositions();
		boolean showLabels = positions.size() <= 60;

		for (Position position : positions) {
			Trade entry = position.getEntry();
			if (entry == null
					|| !inRange(series,
							entry.getIndex())) {
				continue;
			}

			double entryX = series
					.getBar(entry.getIndex())
					.getEndTime().toEpochMilli();
			addMarker(pricePlot, entryX,
					ENTRY_COLOR,
					entry.isBuy() ? "B" : "S");

			if (!position.isClosed()
					|| position.getExit() == null) {
				continue;
			}

			Trade exit = position.getExit();
			if (!inRange(series,
					exit.getIndex())) {
				continue;
			}

			double exitX = series
					.getBar(exit.getIndex())
					.getEndTime().toEpochMilli();
			addMarker(pricePlot, exitX, EXIT_COLOR,
					exit.isBuy() ? "B" : "S");

			double profit = position.getProfit()
					.doubleValue();
			Color profitColor = profit >= 0
					? PROFIT_COLOR
					: LOSS_COLOR;

			IntervalMarker span = new IntervalMarker(
					entryX, exitX, profitColor);
			span.setAlpha(0.10f);
			pricePlot.addDomainMarker(span,
					Layer.BACKGROUND);

			if (showLabels) {
				IntervalMarker label = new IntervalMarker(
						entryX, exitX,
						new Color(0, 0, 0, 0));
				label.setLabel(formatProfit(
						profit));
				label.setLabelFont(MARKER_FONT);
				label.setLabelPaint(Color.WHITE);
				label.setLabelBackgroundColor(
						new Color(
								profitColor
										.getRed(),
								profitColor
										.getGreen(),
								profitColor
										.getBlue(),
								220));
				label.setLabelAnchor(
						RectangleAnchor.BOTTOM);
				label.setLabelTextAnchor(
						TextAnchor.BOTTOM_CENTER);
				pricePlot.addDomainMarker(label,
						Layer.FOREGROUND);
			}
		}
	}

	private static boolean inRange(
			BarSeries series, int index) {
		return index >= series.getBeginIndex()
				&& index <= series.getEndIndex();
	}

	private static void addMarker(XYPlot plot,
			double x, Color color, String label) {
		ValueMarker marker = new ValueMarker(x);
		marker.setPaint(color);
		marker.setStroke(new BasicStroke(1f,
				BasicStroke.CAP_BUTT,
				BasicStroke.JOIN_MITER, 1f,
				new float[] { 4f, 4f }, 0f));
		marker.setLabel(label);
		marker.setLabelFont(MARKER_FONT);
		marker.setLabelPaint(Color.WHITE);
		marker.setLabelBackgroundColor(color);
		marker.setLabelAnchor(
				RectangleAnchor.TOP_LEFT);
		marker.setLabelTextAnchor(
				TextAnchor.TOP_RIGHT);
		plot.addDomainMarker(marker);
	}

	private static String formatProfit(
			double profit) {
		DecimalFormat formatter = new DecimalFormat(
				"+#,##0.00;-#,##0.00",
				DecimalFormatSymbols
						.getInstance(Locale.US));
		return formatter.format(profit);
	}

	private static void applyThemeColors(
			JFreeChart chart,
			CombinedDomainXYPlot combinedPlot,
			XYPlot pricePlot) {
		Color background = UIManager
				.getColor("Panel.background");
		if (background == null) {
			background = Color.WHITE;
		}
		Color foreground = UIManager
				.getColor("Label.foreground");
		if (foreground == null) {
			foreground = Color.BLACK;
		}
		boolean dark = background.getRed()
				+ background.getGreen()
				+ background.getBlue() < 384;
		Color gridline = dark
				? new Color(255, 255, 255, 28)
				: new Color(0, 0, 0, 28);

		chart.setBackgroundPaint(background);
		if (chart.getTitle() != null) {
			chart.getTitle().setPaint(foreground);
		}
		if (chart.getLegend() != null) {
			chart.getLegend()
					.setBackgroundPaint(background);
			chart.getLegend()
					.setItemPaint(foreground);
		}

		List<?> subplots = combinedPlot
				.getSubplots();
		for (Object object : subplots) {
			if (!(object instanceof XYPlot)) {
				continue;
			}
			XYPlot plot = (XYPlot) object;
			plot.setBackgroundPaint(background);
			plot.setDomainGridlinePaint(gridline);
			plot.setRangeGridlinePaint(gridline);
			plot.setOutlinePaint(gridline);
			styleAxis(plot.getDomainAxis(),
					foreground);
			styleAxis(plot.getRangeAxis(),
					foreground);
		}
		styleAxis(combinedPlot.getDomainAxis(),
				foreground);
	}

	private static void styleAxis(
			ValueAxis axis, Color foreground) {
		if (axis == null) {
			return;
		}
		axis.setTickLabelPaint(foreground);
		axis.setLabelPaint(foreground);
		axis.setAxisLinePaint(foreground);
	}

	private JToolBar createToolbar() {
		JToolBar toolbar = new JToolBar();
		toolbar.setFloatable(false);
		toolbar.setBorder(new EmptyBorder(2, 4, 2,
				4));

		TacChartMouseHandler mouseHandler = null;
		try {
			mouseHandler = new TacChartMouseHandler(
					chartPanel);
		} catch (RuntimeException ex) {
			ex.printStackTrace(System.err);
		}
		if (mouseHandler != null) {
			toolbar.add(
					new TacStickyCrossHairButton(
							mouseHandler));
			toolbar.addSeparator();
		}

		JButton reset = new JButton("Reset zoom");
		reset.addActionListener(e -> chartPanel
				.restoreAutoBounds());
		toolbar.add(reset);

		JButton save = new JButton("Save PNG...");
		save.addActionListener(
				e -> saveChartAsPng(this));
		toolbar.add(save);

		toolbar.addSeparator();
		JLabel hint = new JLabel(
				"Mouse wheel zooms, drag pans. Hover for OHLC.");
		hint.setForeground(UIManager
				.getColor("Label.disabledForeground"));
		toolbar.add(hint);
		return toolbar;
	}

	private static JPanel createLegend() {
		JPanel legend = new JPanel(
				new FlowLayout(FlowLayout.LEFT,
						14, 4));
		legend.setBorder(new EmptyBorder(2, 6,
				2, 6));
		legend.add(legendItem(PROFIT_COLOR,
				"Winning trade"));
		legend.add(legendItem(LOSS_COLOR,
				"Losing trade"));
		legend.add(legendItem(ENTRY_COLOR,
				"Entry"));
		legend.add(legendItem(EXIT_COLOR,
				"Exit"));
		JLabel note = new JLabel(
				"Shaded spans show trade duration; labels show realised P/L.");
		note.setForeground(UIManager
				.getColor("Label.disabledForeground"));
		legend.add(note);
		return legend;
	}

	private static JLabel legendItem(Color color,
			String text) {
		JLabel label = new JLabel(text);
		label.setIcon(new ColorIcon(color));
		return label;
	}

	/**
	 * Returns the underlying JFreeChart instance.
	 *
	 * @return the chart
	 */
	JFreeChart getChart() {
		return chart;
	}

	void saveChartAsPng(Component parent) {
		JFileChooser chooser = new JFileChooser();
		chooser.setDialogTitle(
				"Save chart as PNG");
		chooser.setSelectedFile(new File(
				safeFileName(strategy
						.getName()) + "-backtest.png"));

		if (chooser.showSaveDialog(parent) != JFileChooser.APPROVE_OPTION) {
			return;
		}

		File file = chooser.getSelectedFile();
		if (!file.getName().toLowerCase(
				Locale.US).endsWith(".png")) {
			file = new File(file.getParentFile(),
					file.getName() + ".png");
		}

		try {
			File directory = file
					.getParentFile();
			if (directory != null) {
				directory.mkdirs();
			}
			int width = Math.max(1200,
					chartPanel.getWidth());
			int height = Math.max(800,
					chartPanel.getHeight());
			ChartUtils.saveChartAsPNG(file, chart,
					width, height);
			JOptionPane.showMessageDialog(parent,
					"Chart saved to:\n"
							+ file.getAbsolutePath(),
					"Chart saved",
					JOptionPane.INFORMATION_MESSAGE);
		} catch (IOException ex) {
			JOptionPane.showMessageDialog(parent,
					"Could not save chart:\n"
							+ ex.getMessage(),
					"Save failed",
					JOptionPane.ERROR_MESSAGE);
		}
	}

	private static String safeFileName(
			String name) {
		String safe = name.toLowerCase(Locale.US)
				.replaceAll("[^a-z0-9]+", "-");
		while (safe.startsWith("-")) {
			safe = safe.substring(1);
		}
		while (safe.endsWith("-")) {
			safe = safe.substring(0,
					safe.length() - 1);
		}
		return safe.isEmpty() ? "strategy"
				: safe;
	}

	private static final class ColorIcon
			implements Icon {

		private final Color color;

		ColorIcon(Color color) {
			this.color = color;
		}

		@Override
		public int getIconWidth() {
			return 10;
		}

		@Override
		public int getIconHeight() {
			return 10;
		}

		@Override
		public void paintIcon(Component c,
				Graphics g, int x, int y) {
			Graphics2D g2 = (Graphics2D) g
					.create();
			g2.setRenderingHint(
					RenderingHints.KEY_ANTIALIASING,
					RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setColor(color);
			g2.fillRoundRect(x, y, 10, 10, 3, 3);
			g2.dispose();
		}
	}
}
