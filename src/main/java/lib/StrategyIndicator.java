package lib;

import java.awt.Color;
import java.util.Objects;

import org.ta4j.core.Indicator;

/**
 * Describes one indicator that a strategy wants to display in the strategy
 * dashboard.
 *
 * <p>
 * Panel {@code 0} is drawn directly over the price chart. Panels greater than
 * {@code 0} are rendered as separate charts below the price chart, in ascending
 * panel order. This mirrors the way charting tools such as Samurai let a
 * strategy group its indicators.
 * </p>
 *
 * <p>
 * Example:
 * </p>
 *
 * <pre>{@code
 * return Arrays.asList(
 * 		StrategyIndicator.overlayLine("SMA(20)", sma, Color.BLUE),
 * 		StrategyIndicator.subplotBar("Volume", volume, 1, Color.GRAY));
 * }</pre>
 */
public final class StrategyIndicator {

	/** How the indicator values are drawn. */
	public enum Style {
		/** A continuous line. */
		LINE,
		/** Bars. */
		BAR
	}

	/** The display name used for the legend, data table, and chart axis. */
	private final String name;

	/** The indicator whose values are plotted. */
	private final Indicator<?> indicator;

	/** The target panel. {@code 0} overlays the price chart. */
	private final int panel;

	/** The drawing style. */
	private final Style style;

	/** The color used to draw the indicator. */
	private final Color color;

	private StrategyIndicator(String name,
			Indicator<?> indicator, int panel,
			Style style, Color color) {
		Objects.requireNonNull(name,
				"name must not be null");
		Objects.requireNonNull(indicator,
				"indicator must not be null");
		Objects.requireNonNull(style,
				"style must not be null");
		Objects.requireNonNull(color,
				"color must not be null");

		if (name.trim().isEmpty()) {
			throw new IllegalArgumentException(
					"name must not be blank");
		}
		if (panel < 0) {
			throw new IllegalArgumentException(
					"panel must not be negative");
		}

		this.name = name;
		this.indicator = indicator;
		this.panel = panel;
		this.style = style;
		this.color = color;
	}

	/**
	 * Creates a line indicator drawn over the price chart.
	 *
	 * @param name      the display name
	 * @param indicator the indicator to plot
	 * @param color     the line color
	 * @return the indicator description
	 */
	public static StrategyIndicator overlayLine(
			String name, Indicator<?> indicator,
			Color color) {
		return new StrategyIndicator(name,
				indicator, 0, Style.LINE, color);
	}

	/**
	 * Creates a bar indicator drawn over the price chart.
	 *
	 * @param name      the display name
	 * @param indicator the indicator to plot
	 * @param color     the bar color
	 * @return the indicator description
	 */
	public static StrategyIndicator overlayBar(
			String name, Indicator<?> indicator,
			Color color) {
		return new StrategyIndicator(name,
				indicator, 0, Style.BAR, color);
	}

	/**
	 * Creates a line indicator in a separate panel below the price chart.
	 *
	 * @param name      the display name
	 * @param indicator the indicator to plot
	 * @param panel     the panel index; must be at least {@code 1}
	 * @param color     the line color
	 * @return the indicator description
	 */
	public static StrategyIndicator subplotLine(
			String name, Indicator<?> indicator,
			int panel, Color color) {
		requireSubplot(panel);
		return new StrategyIndicator(name,
				indicator, panel, Style.LINE,
				color);
	}

	/**
	 * Creates a bar indicator in a separate panel below the price chart.
	 *
	 * @param name      the display name
	 * @param indicator the indicator to plot
	 * @param panel     the panel index; must be at least {@code 1}
	 * @param color     the bar color
	 * @return the indicator description
	 */
	public static StrategyIndicator subplotBar(
			String name, Indicator<?> indicator,
			int panel, Color color) {
		requireSubplot(panel);
		return new StrategyIndicator(name,
				indicator, panel, Style.BAR,
				color);
	}

	private static void requireSubplot(int panel) {
		if (panel < 1) {
			throw new IllegalArgumentException(
					"subplot panel must be at least 1");
		}
	}

	/**
	 * Returns the display name.
	 *
	 * @return the display name
	 */
	public String getName() {
		return name;
	}

	/**
	 * Returns the indicator whose values are plotted.
	 *
	 * @return the indicator
	 */
	public Indicator<?> getIndicator() {
		return indicator;
	}

	/**
	 * Returns the target panel. {@code 0} means the price chart.
	 *
	 * @return the panel index
	 */
	public int getPanel() {
		return panel;
	}

	/**
	 * Returns how the indicator is drawn.
	 *
	 * @return the drawing style
	 */
	public Style getStyle() {
		return style;
	}

	/**
	 * Returns the color used to draw the indicator.
	 *
	 * @return the indicator color
	 */
	public Color getColor() {
		return color;
	}
}
