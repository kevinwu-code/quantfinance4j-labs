package lib;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.Objects;

/**
 * One value produced by {@link Analysis}, together with enough formatting
 * information to be displayed in the GUI.
 */
public final class Metric {

	/** How a metric value should be formatted. */
	public enum Format {
		/** A plain number, for example a profit/loss amount. */
		CURRENCY,
		/** A decimal fraction such as {@code 0.052} displayed as {@code 5.20%}. */
		PERCENT,
		/** A plain ratio or score. */
		RATIO,
		/** A whole number, for example a position count. */
		COUNT
	}

	private final String category;
	private final String name;
	private final double value;
	private final Format format;
	private final String formattedValue;

	/**
	 * Creates a metric.
	 *
	 * @param category the display category, for example {@code "Performance"}
	 * @param name     the metric name
	 * @param value    the numeric value
	 * @param format   how the value should be formatted
	 */
	public Metric(String category, String name,
			double value, Format format) {
		Objects.requireNonNull(category,
				"category must not be null");
		Objects.requireNonNull(name,
				"name must not be null");
		Objects.requireNonNull(format,
				"format must not be null");

		this.category = category;
		this.name = name;
		this.value = value;
		this.format = format;
		this.formattedValue = formatValue(value,
				format);
	}

	private static String formatValue(double value,
			Format format) {
		if (Double.isNaN(value)
				|| Double.isInfinite(value)) {
			return "n/a";
		}

		String pattern;
		switch (format) {
		case PERCENT:
			pattern = "0.00%";
			break;
		case RATIO:
			pattern = "0.00";
			break;
		case COUNT:
			pattern = "#,##0";
			break;
		case CURRENCY:
		default:
			pattern = "#,##0.00";
			break;
		}

		DecimalFormat formatter = new DecimalFormat(
				pattern,
				DecimalFormatSymbols
						.getInstance(Locale.US));
		formatter.setGroupingUsed(true);
		return formatter.format(value);
	}

	/**
	 * Returns the display category.
	 *
	 * @return the category
	 */
	public String getCategory() {
		return category;
	}

	/**
	 * Returns the metric name.
	 *
	 * @return the name
	 */
	public String getName() {
		return name;
	}

	/**
	 * Returns the raw numeric value.
	 *
	 * @return the value
	 */
	public double getValue() {
		return value;
	}

	/**
	 * Returns how the value should be formatted.
	 *
	 * @return the format
	 */
	public Format getFormat() {
		return format;
	}

	/**
	 * Returns the pre-formatted value, or {@code "n/a"} if the value is not a
	 * finite number.
	 *
	 * @return the formatted value
	 */
	public String getFormattedValue() {
		return formattedValue;
	}
}
