package extension.base.lang.rust;

/** The edition of the Rust language, which decides which identifiers are keywords. Ported from rust-analyzer crates/edition (MIT OR Apache-2.0). */
public enum Edition {
	EDITION_2015, EDITION_2018, EDITION_2021, EDITION_2024;

	public static final Edition DEFAULT = EDITION_2015;
	public static final Edition LATEST = EDITION_2024;
	public static final Edition CURRENT = EDITION_2024;

	public boolean atLeast2018() {
		return compareTo(EDITION_2018) >= 0;
	}

	public boolean atLeast2021() {
		return compareTo(EDITION_2021) >= 0;
	}

	public boolean atLeast2024() {
		return compareTo(EDITION_2024) >= 0;
	}

	public int number() {
		switch(this) {
		case EDITION_2015: return 2015;
		case EDITION_2018: return 2018;
		case EDITION_2021: return 2021;
		default: return 2024;
		}
	}

	/** The edition of its number, i.e., "2021", or null. */
	public static Edition of(String number) {
		switch(number) {
		case "2015": return EDITION_2015;
		case "2018": return EDITION_2018;
		case "2021": return EDITION_2021;
		case "2024": return EDITION_2024;
		default: return null;
		}
	}
}
