package com.donutshop.economy;

import java.util.Locale;

/** Money is stored as whole cents (long) to avoid floating point drift. */
public final class Money {
	private Money() {}

	public static long toCents(double dollars) {
		return Math.round(dollars * 100.0);
	}

	public static String format(long cents) {
		boolean negative = cents < 0;
		long abs = Math.abs(cents);
		double d = abs / 100.0;
		String s;
		if (d >= 1_000_000_000_000.0) s = trim(d / 1_000_000_000_000.0) + "T";
		else if (d >= 1_000_000_000.0) s = trim(d / 1_000_000_000.0) + "B";
		else if (d >= 1_000_000.0) s = trim(d / 1_000_000.0) + "M";
		else if (d >= 1_000.0) s = trim(d / 1_000.0) + "K";
		else if (abs % 100 == 0) s = Long.toString(abs / 100);
		else s = String.format(Locale.ROOT, "%.2f", d);
		return (negative ? "-$" : "$") + s;
	}

	/** Parses "5000", "850k", "1.5m", "2b" ... Returns -1 if invalid. */
	public static double parse(String raw) {
		if (raw == null) return -1;
		String s = raw.trim().toLowerCase(Locale.ROOT).replace(",", "").replace("$", "");
		if (s.isEmpty()) return -1;
		double mult = 1;
		char last = s.charAt(s.length() - 1);
		if (last == 'k') mult = 1e3;
		else if (last == 'm') mult = 1e6;
		else if (last == 'b') mult = 1e9;
		else if (last == 't') mult = 1e12;
		if (mult != 1) s = s.substring(0, s.length() - 1);
		try {
			double v = Double.parseDouble(s) * mult;
			if (Double.isNaN(v) || Double.isInfinite(v) || v <= 0 || v > 1e13) return -1;
			return v;
		} catch (NumberFormatException e) {
			return -1;
		}
	}

	/** Full precision with thousands separators, e.g. $12,345.67 */
	public static String exact(long cents) {
		return (cents < 0 ? "-$" : "$") + String.format(Locale.US, "%,.2f", Math.abs(cents) / 100.0);
	}

	private static String trim(double v) {
		String s = String.format(Locale.ROOT, "%.2f", v);
		if (s.contains(".")) {
			s = s.replaceAll("0+$", "");
			s = s.replaceAll("\\.$", "");
		}
		return s;
	}
}
