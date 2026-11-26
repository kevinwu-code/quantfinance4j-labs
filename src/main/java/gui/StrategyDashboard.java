package gui;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Frame;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.JScrollPane;
import javax.swing.JToggleButton;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.WindowConstants;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;

import de.sjwimmer.ta4jchart.chartbuilder.renderer.DarkTacChartTheme;
import de.sjwimmer.ta4jchart.chartbuilder.renderer.LightTacChartTheme;
import de.sjwimmer.ta4jchart.chartbuilder.renderer.TacChartTheme;
import lib.Analysis;
import lib.Metric;
import lib.Strategy;

/**
 * The main window of the strategy dashboard.
 *
 * <p>
 * The window keeps a list of strategies on the left and shows the selected
 * strategy's chart, data, trades, statistics, and rules on the right. Charts are
 * rendered with JFreeChart/ta4j-charting components, while the surrounding UI
 * uses FlatLaf so the dashboard can switch between a light and a dark theme.
 * </p>
 *
 * <p>
 * {@link lib.Strategy#run()} calls {@link #show(Strategy...)}, which makes this
 * window a singleton: running another strategy reuses the open dashboard and
 * simply adds the strategy to the sidebar.
 * </p>
 */
public final class StrategyDashboard extends JFrame {

	private static final long serialVersionUID = 1L;

	private static final String CARD_EMPTY = "empty";
	private static final String CARD_DETAIL = "detail";

	private static StrategyDashboard instance;

	private final DefaultListModel<Strategy> model = new DefaultListModel<>();
	private final JList<Strategy> strategyList = new JList<>(model);
	private final JPanel detailHost = new JPanel(
			new CardLayout());
	private final Map<Strategy, StrategyDetailPanel> detailPanels = new LinkedHashMap<>();
	private final Map<Strategy, StrategySnapshot> snapshots = new LinkedHashMap<>();

	private final JLabel sidebarCountLabel = new JLabel();
	private final JLabel statusLabel = new JLabel("Ready");
	private final JLabel infoLabel = new JLabel();
	private final JToggleButton themeToggle = new JToggleButton(
			"Dark mode");

	private JRadioButtonMenuItem lightThemeItem;
	private JRadioButtonMenuItem darkThemeItem;
	private TacChartTheme chartTheme = new LightTacChartTheme();
	private boolean darkMode;
	private boolean selecting;

	private final StrategyDetailPanel.Listener detailListener = new StrategyDetailPanel.Listener() {

		@Override
		public void strategyLoaded(Strategy strategy,
				StrategySnapshot snapshot) {
			snapshots.put(strategy,
					snapshot);
			strategyList.repaint();
			updateStatus();
			if (strategy == strategyList
					.getSelectedValue()) {
				updateTitle(strategy);
			}
		}
	};

	private StrategyDashboard() {
		super("Strategy Dashboard");

		setDefaultCloseOperation(
				WindowConstants.DISPOSE_ON_CLOSE);
		setMinimumSize(new Dimension(1100,
				720));
		setSize(new Dimension(1440, 900));
		setLocationRelativeTo(null);
		setIconImage(createWindowIcon());

		JPanel header = createHeader();
		JPanel sidebar = createSidebar();
		createDetailHost();
		JPanel statusBar = createStatusBar();

		JPanel body = new JPanel(
				new BorderLayout());
		body.add(sidebar, BorderLayout.WEST);
		body.add(detailHost, BorderLayout.CENTER);

		setLayout(new BorderLayout());
		add(header, BorderLayout.NORTH);
		add(body, BorderLayout.CENTER);
		add(statusBar, BorderLayout.SOUTH);
		setJMenuBar(createMenuBar());

		strategyList.addListSelectionListener(
				event -> {
					if (!event.getValueIsAdjusting()
							&& !selecting) {
						showSelectedStrategy(
								false);
					}
				});

		addWindowListener(new WindowAdapter() {

			@Override
			public void windowClosed(
					WindowEvent event) {
				if (instance == StrategyDashboard.this) {
					instance = null;
				}
			}
		});

		updateStatus();
	}

	/**
	 * Opens the dashboard and displays the supplied strategies.
	 *
	 * <p>
	 * The call is safe from any thread. The first invocation creates the window;
	 * later invocations reuse it and add any strategies that are not already
	 * listed.
	 * </p>
	 *
	 * @param strategies the strategies to display; must not be {@code null}
	 */
	public static void show(
			final Strategy... strategies) {
		Objects.requireNonNull(strategies,
				"strategies must not be null");

		Runnable task = () -> {
			if (instance == null
					|| !instance.isDisplayable()) {
				installLookAndFeel(false);
				applyUiDefaults();
				StrategyDashboard dashboard = new StrategyDashboard();
				instance = dashboard;
				dashboard.register(strategies);
				dashboard.setVisible(true);
				dashboard.toFront();
			} else {
				instance.register(strategies);
				instance.setVisible(true);
				instance.setState(Frame.NORMAL);
				instance.toFront();
			}
		};

		if (SwingUtilities
				.isEventDispatchThread()) {
			task.run();
		} else {
			SwingUtilities.invokeLater(task);
		}
	}

	private void register(
			Strategy... strategies) {
		Strategy toSelect = strategies.length == 0
				? strategyList.getSelectedValue()
				: strategies[0];

		for (Strategy strategy : strategies) {
			Objects.requireNonNull(strategy,
					"strategy must not be null");
			if (!model.contains(strategy)) {
				model.addElement(strategy);
			}
		}

		updateSidebarCount();
		updateInfo();

		if (toSelect != null) {
			selecting = true;
			try {
				strategyList
						.setSelectedValue(toSelect,
								true);
			} finally {
				selecting = false;
			}
			showSelectedStrategy(false);
		} else if (model.isEmpty()) {
			showCard(CARD_EMPTY);
		}
	}

	private JPanel createHeader() {
		JPanel header = new JPanel(
				new BorderLayout(18, 0));
		header.setBorder(new EmptyBorder(16, 20,
				14, 20));

		JPanel brand = new JPanel();
		brand.setLayout(new BoxLayout(brand,
				BoxLayout.Y_AXIS));

		JLabel title = new JLabel(
				"Backtesting Studio");
		title.setFont(title.getFont()
				.deriveFont(Font.BOLD, 22f));

		JLabel subtitle = new JLabel(
				"Explore ta4j strategies: price action, trades, indicators, and performance statistics.");
		subtitle.setFont(subtitle.getFont()
				.deriveFont(Font.PLAIN, 12f));
		subtitle.setForeground(UIManager
				.getColor("Label.disabledForeground"));

		brand.add(title);
		brand.add(Box.createVerticalStrut(3));
		brand.add(subtitle);
		header.add(brand, BorderLayout.CENTER);

		JPanel actions = new JPanel(
				new FlowLayout(FlowLayout.RIGHT,
						8, 0));
		JButton reloadAll = new JButton(
				"Reload all");
		reloadAll.addActionListener(
				event -> reloadAll());
		themeToggle.setToolTipText(
				"Switch the dashboard and chart colors");
		themeToggle.addActionListener(
				event -> setDarkMode(
						themeToggle
								.isSelected()));
		actions.add(reloadAll);
		actions.add(themeToggle);
		header.add(actions, BorderLayout.EAST);
		return header;
	}

	private JPanel createSidebar() {
		JPanel sidebar = new JPanel(
				new BorderLayout());
		sidebar.setPreferredSize(
				new Dimension(304, 0));
		sidebar.setBorder(
				new MatteBorder(0, 0, 0, 1,
						chromeBorderColor()));

		JPanel heading = new JPanel(
				new BorderLayout(8, 0));
		heading.setBorder(
				new EmptyBorder(14, 16, 10, 16));

		JLabel title = new JLabel("STRATEGIES");
		title.setFont(title.getFont()
				.deriveFont(Font.BOLD, 11f));
		title.setForeground(UIManager
				.getColor("Label.disabledForeground"));

		sidebarCountLabel.setFont(sidebarCountLabel
				.getFont()
				.deriveFont(Font.PLAIN, 11f));
		sidebarCountLabel
				.setHorizontalAlignment(
						SwingConstants.RIGHT);
		sidebarCountLabel.setForeground(UIManager
				.getColor("Label.disabledForeground"));

		heading.add(title, BorderLayout.WEST);
		heading.add(sidebarCountLabel,
				BorderLayout.CENTER);
		sidebar.add(heading, BorderLayout.NORTH);

		strategyList.setSelectionMode(
				ListSelectionModel.SINGLE_SELECTION);
		strategyList.setCellRenderer(
				new StrategyListRenderer());
		strategyList.setFixedCellHeight(82);
		strategyList
				.setBorder(new EmptyBorder(4,
						8, 8, 8));

		JScrollPane scroll = new JScrollPane(
				strategyList);
		scroll.setBorder(
				BorderFactory.createEmptyBorder());
		sidebar.add(scroll, BorderLayout.CENTER);

		JLabel hint = new JLabel(
				"<html>Select a strategy to inspect its backtest.<br>Charts are interactive: scroll to zoom, drag to pan.</html>");
		hint.setFont(hint.getFont()
				.deriveFont(Font.PLAIN, 11f));
		hint.setForeground(UIManager
				.getColor("Label.disabledForeground"));
		hint.setBorder(new EmptyBorder(10, 16,
				12, 16));
		sidebar.add(hint, BorderLayout.SOUTH);
		return sidebar;
	}

	private void createDetailHost() {
		detailHost.add(createEmptyCard(), CARD_EMPTY);
		showCard(CARD_EMPTY);
	}

	private JPanel createEmptyCard() {
		JPanel outer = new JPanel(
				new GridBagLayout());
		JPanel inner = new JPanel();
		inner.setLayout(new BoxLayout(inner,
				BoxLayout.Y_AXIS));

		JLabel title = new JLabel(
				"Pick a strategy to begin");
		title.setFont(title.getFont()
				.deriveFont(Font.BOLD, 20f));
		title.setAlignmentX(
				Component.CENTER_ALIGNMENT);

		JLabel text = new JLabel(
				"<html><div style='text-align:center;width:420px;'>"
						+ "The dashboard downloads hourly bars, runs the strategy, and renders the result as an interactive chart."
						+ "<br><br>"
						+ "Use the sidebar to switch strategies, reload data, or save a chart as a PNG image."
						+ "</div></html>");
		text.setForeground(UIManager
				.getColor("Label.disabledForeground"));
		text.setAlignmentX(
				Component.CENTER_ALIGNMENT);

		inner.add(title);
		inner.add(Box.createVerticalStrut(10));
		inner.add(text);
		outer.add(inner);
		return outer;
	}

	private JPanel createStatusBar() {
		JPanel status = new JPanel(
				new BorderLayout(12, 0));
		status.setBorder(
				BorderFactory.createCompoundBorder(
						new MatteBorder(1, 0, 0, 0,
								chromeBorderColor()),
						new EmptyBorder(6, 14,
								6, 14)));

		statusLabel.setFont(statusLabel.getFont()
				.deriveFont(Font.PLAIN, 11f));
		status.add(statusLabel,
				BorderLayout.WEST);

		infoLabel.setHorizontalAlignment(
				SwingConstants.RIGHT);
		infoLabel.setFont(infoLabel.getFont()
				.deriveFont(Font.PLAIN, 11f));
		infoLabel.setForeground(UIManager
				.getColor("Label.disabledForeground"));
		status.add(infoLabel, BorderLayout.EAST);
		return status;
	}

	private JMenuBar createMenuBar() {
		int shortcut = Toolkit.getDefaultToolkit()
				.getMenuShortcutKeyMask();

		JMenuBar menuBar = new JMenuBar();

		JMenu file = new JMenu("File");
		file.setMnemonic(KeyEvent.VK_F);

		JMenuItem save = new JMenuItem(
				"Save chart as PNG...");
		save.setAccelerator(
				javax.swing.KeyStroke.getKeyStroke(
						KeyEvent.VK_S, shortcut));
		save.addActionListener(
				event -> saveCurrentChart());
		file.add(save);

		JMenuItem reload = new JMenuItem(
				"Reload current data");
		reload.setAccelerator(
				javax.swing.KeyStroke.getKeyStroke(
						KeyEvent.VK_R, shortcut));
		reload.addActionListener(
				event -> reloadCurrent());
		file.add(reload);

		JMenuItem reloadAll = new JMenuItem(
				"Reload all data");
		reloadAll.addActionListener(
				event -> reloadAll());
		file.add(reloadAll);
		file.addSeparator();

		JMenuItem exit = new JMenuItem("Exit");
		exit.setAccelerator(
				javax.swing.KeyStroke.getKeyStroke(
						KeyEvent.VK_Q, shortcut));
		exit.addActionListener(event -> {
			Window window = SwingUtilities
					.getWindowAncestor(
							StrategyDashboard.this);
			window.dispose();
		});
		file.add(exit);
		menuBar.add(file);

		JMenu view = new JMenu("View");
		view.setMnemonic(KeyEvent.VK_V);
		ButtonGroup themeGroup = new ButtonGroup();

		lightThemeItem = new JRadioButtonMenuItem(
				"Light theme", true);
		lightThemeItem.addActionListener(
				event -> setDarkMode(false));
		themeGroup.add(lightThemeItem);
		view.add(lightThemeItem);

		darkThemeItem = new JRadioButtonMenuItem(
				"Dark theme");
		darkThemeItem.addActionListener(
				event -> setDarkMode(true));
		themeGroup.add(darkThemeItem);
		view.add(darkThemeItem);
		menuBar.add(view);

		JMenu help = new JMenu("Help");
		help.setMnemonic(KeyEvent.VK_H);
		JMenuItem about = new JMenuItem(
				"About the dashboard");
		about.addActionListener(
				event -> showAbout());
		help.add(about);
		menuBar.add(help);

		return menuBar;
	}

	private void showSelectedStrategy(
			boolean forceNewPanel) {
		Strategy strategy = strategyList
				.getSelectedValue();
		if (strategy == null) {
			showCard(CARD_EMPTY);
			updateStatus();
			return;
		}

		StrategyDetailPanel panel = detailPanels
				.get(strategy);
		if (panel == null || forceNewPanel) {
			if (panel != null) {
				detailHost.remove(panel);
			}
			panel = new StrategyDetailPanel(
					strategy, chartTheme,
					detailListener);
			detailPanels.put(strategy, panel);
			detailHost.add(panel,
					CARD_DETAIL);
		}

		((CardLayout) detailHost.getLayout())
				.show(detailHost, CARD_DETAIL);
		updateTitle(strategy);
		updateStatus();
		detailHost.revalidate();
		detailHost.repaint();
	}

	private void showCard(String card) {
		((CardLayout) detailHost.getLayout())
				.show(detailHost, card);
	}

	private void updateTitle(Strategy strategy) {
		if (strategy == null) {
			setTitle("Strategy Dashboard");
		} else {
			setTitle("Strategy Dashboard  -  "
					+ strategy.getName() + " ("
					+ strategy.getTicker() + ")");
		}
	}

	private void updateStatus() {
		Strategy selected = strategyList
				.getSelectedValue();
		StrategySnapshot snapshot = selected == null
				? null
				: snapshots.get(selected);

		if (selected == null) {
			statusLabel.setText("Ready");
		} else if (snapshot == null) {
			statusLabel.setText("Loading "
					+ selected.getName() + "...");
		} else {
			Metric net = snapshot.metric(
					Analysis.NET_PROFIT_LOSS);
			statusLabel.setText(
					selected.getName() + "  |  "
							+ formatCount(snapshot
									.getSeries()
									.getBarCount())
							+ " bars  |  "
							+ formatCount(snapshot
									.getRecord()
									.getPositionCount())
							+ " positions  |  P/L "
							+ (net == null ? "n/a"
									: net.getFormattedValue()));
		}

		updateInfo();
	}

	private void updateInfo() {
		int loaded = snapshots.size();
		int total = model.size();
		infoLabel.setText(total + " strateg"
				+ (total == 1 ? "y" : "ies")
				+ "  |  " + loaded
				+ " loaded  |  ta4j 0.29  |  "
				+ UIManager.getLookAndFeel()
						.getName());
		updateSidebarCount();
	}

	private void updateSidebarCount() {
		int size = model.size();
		sidebarCountLabel.setText(
				size + " total");
	}

	private void reloadCurrent() {
		Strategy strategy = strategyList
				.getSelectedValue();
		if (strategy == null) {
			return;
		}
		StrategyDetailPanel panel = detailPanels
				.get(strategy);
		if (panel == null) {
			return;
		}
		snapshots.remove(strategy);
		strategyList.repaint();
		statusLabel.setText("Reloading "
				+ strategy.getName() + "...");
		panel.reload();
	}

	private void reloadAll() {
		if (model.isEmpty()) {
			return;
		}
		List<Strategy> strategies = new ArrayList<>();
		for (int i = 0; i < model.size(); i++) {
			strategies.add(model.get(i));
		}
		for (Strategy strategy : strategies) {
			strategy.reload();
		}

		snapshots.clear();
		detailPanels.clear();
		detailHost.removeAll();
		detailHost.add(createEmptyCard(),
				CARD_EMPTY);

		Strategy selected = strategyList
				.getSelectedValue();
		strategyList.repaint();
		showSelectedStrategy(true);
		statusLabel.setText(selected == null
				? "Ready"
				: "Reloading "
						+ selected.getName()
						+ "...");
		updateInfo();
	}

	private void saveCurrentChart() {
		Strategy strategy = strategyList
				.getSelectedValue();
		StrategyDetailPanel panel = strategy == null
				? null
				: detailPanels.get(strategy);
		if (panel == null) {
			JOptionPane.showMessageDialog(this,
					"Select a strategy first.",
					"Save chart",
					JOptionPane.INFORMATION_MESSAGE);
			return;
		}
		panel.saveChart(this);
	}

	private void setDarkMode(boolean dark) {
		if (darkMode == dark) {
			return;
		}
		darkMode = dark;

		installLookAndFeel(dark);
		applyUiDefaults();
		SwingUtilities
				.updateComponentTreeUI(this);
		chartTheme = dark
				? new DarkTacChartTheme()
				: new LightTacChartTheme();

		themeToggle.setSelected(dark);
		themeToggle.setText(dark
				? "Light mode" : "Dark mode");
		if (lightThemeItem != null) {
			lightThemeItem.setSelected(!dark);
		}
		if (darkThemeItem != null) {
			darkThemeItem.setSelected(dark);
		}

		rebuildDetailPanels();
		updateInfo();
	}

	private void rebuildDetailPanels() {
		Strategy selected = strategyList
				.getSelectedValue();
		detailPanels.clear();
		detailHost.removeAll();
		detailHost.add(createEmptyCard(),
				CARD_EMPTY);
		if (selected != null) {
			showSelectedStrategy(true);
		} else {
			showCard(CARD_EMPTY);
		}
		detailHost.revalidate();
		detailHost.repaint();
	}

	private void showAbout() {
		JOptionPane.showMessageDialog(this,
				"<html><div style='width:420px;'>"
						+ "<b>Backtesting Studio</b><br>"
						+ "A visual dashboard for ta4j strategies."
						+ "<br><br>"
						+ "Charts are built with JFreeChart and the ta4j-charting renderers. "
						+ "Trade entries and exits are marked on the price chart, and profitable or losing positions are shaded."
						+ "<br><br>"
						+ "Use the Chart, Data, Trades, Statistics and Rules tabs to inspect the backtest. "
						+ "Switch between light and dark themes from the View menu."
						+ "<br><br>"
						+ "ta4j 0.29  |  ta4j-charting 0.1  |  JFreeChart 1.5.6  |  FlatLaf 2.6"
						+ "</div></html>",
				"About the dashboard",
				JOptionPane.INFORMATION_MESSAGE);
	}

	private static void installLookAndFeel(
			boolean dark) {
		try {
			if (dark) {
				FlatDarkLaf.setup();
			} else {
				FlatLightLaf.setup();
			}
		} catch (Throwable ex) {
			// FlatLaf may be missing at runtime; fall back to the platform UI.
			try {
				UIManager.setLookAndFeel(
						UIManager
								.getSystemLookAndFeelClassName());
			} catch (Exception ignored) {
				// Keep whatever look and feel is already installed.
			}
			System.err.println(
					"FlatLaf is unavailable: "
							+ ex.getMessage());
		}
	}

	private static void applyUiDefaults() {
		UIManager.put("Component.arc",
				Integer.valueOf(10));
		UIManager.put("Button.arc",
				Integer.valueOf(10));
		UIManager.put("TextComponent.arc",
				Integer.valueOf(8));
		UIManager.put("ScrollBar.width",
				Integer.valueOf(12));
		UIManager.put("TabbedPane.tabHeight",
				Integer.valueOf(34));
		UIManager.put("TabbedPane.showTabSeparators",
				Boolean.TRUE);
		UIManager.put("Table.showHorizontalLines",
				Boolean.TRUE);
		UIManager.put("Table.showVerticalLines",
				Boolean.FALSE);
		UIManager.put("Table.intercellSpacing",
				new Dimension(0, 1));
		FlatLaf.setUseNativeWindowDecorations(
				true);
	}

	private static Color chromeBorderColor() {
		Color color = UIManager
				.getColor("Component.borderColor");
		if (color == null) {
			color = UIManager
					.getColor("Separator.foreground");
		}
		if (color == null) {
			return new Color(0, 0, 0, 40);
		}
		return color;
	}

	private static String formatCount(long value) {
		return NumberFormat
				.getIntegerInstance(Locale.US)
				.format(value);
	}

	private static BufferedImage createWindowIcon() {
		BufferedImage image = new BufferedImage(64,
				64, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g2 = image.createGraphics();
		g2.setRenderingHint(
				RenderingHints.KEY_ANTIALIASING,
				RenderingHints.VALUE_ANTIALIAS_ON);
		g2.setColor(new Color(0x1E1E2E));
		g2.fillRoundRect(0, 0, 64, 64, 16, 16);
		g2.setColor(new Color(0x26A69A));
		g2.fillRoundRect(14, 16, 9, 32, 3, 3);
		g2.drawLine(18, 12, 18, 16);
		g2.drawLine(18, 48, 18, 54);
		g2.setColor(new Color(0xEF5350));
		g2.fillRoundRect(30, 22, 9, 26, 3, 3);
		g2.drawLine(34, 16, 34, 22);
		g2.drawLine(34, 48, 34, 52);
		g2.setColor(new Color(0xFFC107));
		g2.fillRoundRect(46, 14, 5, 20, 2, 2);
		g2.dispose();
		return image;
	}

	/**
	 * Renders one strategy in the sidebar: name, ticker/lookback, and a
	 * performance summary once the backtest has finished loading.
	 */
	private final class StrategyListRenderer
			extends JPanel
			implements ListCellRenderer<Strategy> {

		private static final long serialVersionUID = 1L;

		private final JLabel nameLabel = new JLabel();
		private final JLabel detailLabel = new JLabel();
		private final JLabel metricsLabel = new JLabel();

		StrategyListRenderer() {
			setLayout(new BoxLayout(this,
					BoxLayout.Y_AXIS));
			setOpaque(true);
			setBorder(new EmptyBorder(10, 10,
					10, 10));

			nameLabel.setFont(nameLabel.getFont()
					.deriveFont(Font.BOLD, 14f));
			detailLabel.setFont(detailLabel.getFont()
					.deriveFont(Font.PLAIN, 11f));
			metricsLabel.setFont(metricsLabel
					.getFont()
					.deriveFont(Font.PLAIN, 11f));

			nameLabel.setAlignmentX(
					Component.LEFT_ALIGNMENT);
			detailLabel.setAlignmentX(
					Component.LEFT_ALIGNMENT);
			metricsLabel.setAlignmentX(
					Component.LEFT_ALIGNMENT);

			add(nameLabel);
			add(Box.createVerticalStrut(2));
			add(detailLabel);
			add(Box.createVerticalStrut(5));
			add(metricsLabel);
		}

		@Override
		public Component getListCellRendererComponent(
				JList<? extends Strategy> list,
				Strategy value, int index,
				boolean isSelected,
				boolean cellHasFocus) {
			nameLabel.setText(value.getName());
			detailLabel.setText(value.getTicker()
					+ "  |  " + value.getDays()
					+ " days of hourly bars");

			StrategySnapshot snapshot = snapshots
					.get(value);
			metricsLabel.setText(snapshot == null
					? "Loading backtest..."
					: snapshot.summaryLine());

			Color background = isSelected
					? list.getSelectionBackground()
					: list.getBackground();
			Color foreground = isSelected
					? list.getSelectionForeground()
					: list.getForeground();
			setBackground(background);
			nameLabel.setForeground(foreground);
			detailLabel.setForeground(new Color(
					foreground.getRed(),
					foreground.getGreen(),
					foreground.getBlue(), 165));
			metricsLabel.setForeground(
					metricColor(snapshot, foreground,
							isSelected));
			setBorder(BorderFactory
					.createCompoundBorder(
							new MatteBorder(0, 0, 1, 0,
									chromeBorderColor()),
							new EmptyBorder(10, 10,
									10, 10)));
			return this;
		}

		private Color metricColor(
				StrategySnapshot snapshot,
				Color fallback,
				boolean selected) {
			if (snapshot == null) {
				return new Color(fallback.getRed(),
						fallback.getGreen(),
						fallback.getBlue(), 165);
			}
			Metric net = snapshot.metric(
					Analysis.NET_PROFIT_LOSS);
			if (net == null || net.getValue() == 0) {
				return new Color(fallback.getRed(),
						fallback.getGreen(),
						fallback.getBlue(), 165);
			}
			Color base = net.getValue() > 0
					? new Color(0x26A69A)
					: new Color(0xEF5350);
			if (selected) {
				return base;
			}
			return base.darker();
		}
	}
}
