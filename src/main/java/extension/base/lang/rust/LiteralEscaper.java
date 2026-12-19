package extension.base.lang.rust;

import java.util.List;

/**
 * The escape checks of string, character and byte literals, ported from the crate rustc-literal-escaper 0.0.8 (MIT OR Apache-2.0).
 * Only the errors are computed, since the lexer reports them and does not need the values.
 */
final class LiteralEscaper {
	enum Mode {
		CHAR, BYTE, STR, BYTE_STR, C_STR
	}

	enum EscapeError {
		ZERO_CHARS, MORE_THAN_ONE_CHAR, LONE_SLASH, INVALID_ESCAPE, BARE_CARRIAGE_RETURN, BARE_CARRIAGE_RETURN_IN_RAW_STRING, ESCAPE_ONLY_CHAR,
		TOO_SHORT_HEX_ESCAPE, INVALID_CHAR_IN_HEX_ESCAPE, OUT_OF_RANGE_HEX_ESCAPE, NO_BRACE_IN_UNICODE_ESCAPE, INVALID_CHAR_IN_UNICODE_ESCAPE,
		EMPTY_UNICODE_ESCAPE, UNCLOSED_UNICODE_ESCAPE, LEADING_UNDERSCORE_UNICODE_ESCAPE, OVERLONG_UNICODE_ESCAPE, LONE_SURROGATE_UNICODE_ESCAPE,
		OUT_OF_RANGE_UNICODE_ESCAPE, UNICODE_ESCAPE_IN_BYTE, NON_ASCII_CHAR_IN_BYTE, NUL_IN_C_STR, UNSKIPPED_WHITESPACE_WARNING,
		MULTIPLE_SKIPPED_LINES_WARNING
	}

	/** Thrown internally for the error of an escape. */
	private static final class Failure extends Exception {
		private static final long serialVersionUID = 1L;
		final EscapeError error;

		Failure(EscapeError error) {
			super(null, null, false, false);
			this.error = error;
		}
	}

	/** A cursor over the code points of the contents of a literal. */
	private static final class Chars {
		final String text;
		int position;

		Chars(String text) {
			this.text = text;
		}

		/** The next code point, or -1. */
		int next() {
			if(position >= text.length()) {
				return -1;
			}
			int c = text.codePointAt(position);
			position += Character.charCount(c);
			return c;
		}

		int peek() {
			return position < text.length() ? text.codePointAt(position) : -1;
		}
	}

	private LiteralEscaper() {
	}

	/** The error of a character or byte literal (single quotes) without its quotes, or null: unescape_char and unescape_byte. */
	static EscapeError unescapeSingle(String text, Mode mode) {
		Chars chars = new Chars(text);
		try {
			int c = chars.next();
			if(c < 0) {
				return EscapeError.ZERO_CHARS;
			}
			if(c == '\\') {
				unescape1(chars, mode);
			}
			else if(c == '\n' || c == '\t' || c == '\'') {
				return EscapeError.ESCAPE_ONLY_CHAR;
			}
			else if(c == '\r') {
				return EscapeError.BARE_CARRIAGE_RETURN;
			}
			else {
				char2unit(c, mode);
			}
			if(chars.next() >= 0) {
				return EscapeError.MORE_THAN_ONE_CHAR;
			}
			return null;
		}
		catch(Failure failure) {
			return failure.error;
		}
	}

	/** The errors of a string literal (double quotes) without its quotes, warnings included: unescape_str, unescape_byte_str and unescape_c_str. */
	static void unescape(String text, Mode mode, List<EscapeError> errors) {
		Chars chars = new Chars(text);
		int c;
		while((c = chars.next()) >= 0) {
			try {
				if(c == '\\') {
					if(chars.peek() == '\n') {
						chars.next();
						//whitespace after a backslash and a newline is skipped
						skipAsciiWhitespace(chars, errors);
						continue;
					}
					unescape1(chars, mode);
				}
				else if(c == '"') {
					throw new Failure(EscapeError.ESCAPE_ONLY_CHAR);
				}
				else if(c == '\r') {
					throw new Failure(EscapeError.BARE_CARRIAGE_RETURN);
				}
				else {
					char2unit(c, mode);
				}
			}
			catch(Failure failure) {
				errors.add(failure.error);
			}
		}
	}

	private static void char2unit(int c, Mode mode) throws Failure {
		if(mode == Mode.BYTE || mode == Mode.BYTE_STR) {
			if(c >= 0x80) {
				throw new Failure(EscapeError.NON_ASCII_CHAR_IN_BYTE);
			}
		}
		else if(mode == Mode.C_STR && c == 0) {
			throw new Failure(EscapeError.NUL_IN_C_STR);
		}
	}

	/** The escape after a backslash. */
	private static void unescape1(Chars chars, Mode mode) throws Failure {
		int c = chars.next();
		if(c < 0) {
			throw new Failure(EscapeError.LONE_SLASH);
		}
		if(c == '0') {
			if(mode == Mode.C_STR) {
				throw new Failure(EscapeError.NUL_IN_C_STR);
			}
			return;
		}
		switch(c) {
		case '"': case 'n': case 'r': case 't': case '\\': case '\'':
			return;
		case 'x': {
			int value = hexEscape(chars);
			if(mode == Mode.CHAR || mode == Mode.STR) {
				if(value >= 0x80) {
					throw new Failure(EscapeError.OUT_OF_RANGE_HEX_ESCAPE);
				}
			}
			else if(mode == Mode.C_STR && value == 0) {
				throw new Failure(EscapeError.NUL_IN_C_STR);
			}
			return;
		}
		case 'u': {
			long value = unicodeEscape(chars);
			EscapeError error = null;
			if(value > 0x10FFFF) {
				error = EscapeError.OUT_OF_RANGE_UNICODE_ESCAPE;
			}
			else if(value >= 0xD800 && value <= 0xDFFF) {
				error = EscapeError.LONE_SURROGATE_UNICODE_ESCAPE;
			}
			if(mode == Mode.BYTE || mode == Mode.BYTE_STR) {
				throw new Failure(EscapeError.UNICODE_ESCAPE_IN_BYTE);
			}
			if(error != null) {
				throw new Failure(error);
			}
			if(mode == Mode.C_STR && value == 0) {
				throw new Failure(EscapeError.NUL_IN_C_STR);
			}
			return;
		}
		default:
			throw new Failure(EscapeError.INVALID_ESCAPE);
		}
	}

	private static int hexEscape(Chars chars) throws Failure {
		int hi = chars.next();
		if(hi < 0) {
			throw new Failure(EscapeError.TOO_SHORT_HEX_ESCAPE);
		}
		int hiDigit = Character.digit(hi, 16);
		if(hiDigit < 0 || hi >= 0x80) {
			throw new Failure(EscapeError.INVALID_CHAR_IN_HEX_ESCAPE);
		}
		int lo = chars.next();
		if(lo < 0) {
			throw new Failure(EscapeError.TOO_SHORT_HEX_ESCAPE);
		}
		int loDigit = Character.digit(lo, 16);
		if(loDigit < 0 || lo >= 0x80) {
			throw new Failure(EscapeError.INVALID_CHAR_IN_HEX_ESCAPE);
		}
		return hiDigit * 16 + loDigit;
	}

	private static long unicodeEscape(Chars chars) throws Failure {
		if(chars.next() != '{') {
			throw new Failure(EscapeError.NO_BRACE_IN_UNICODE_ESCAPE);
		}
		int first = chars.next();
		if(first < 0) {
			throw new Failure(EscapeError.UNCLOSED_UNICODE_ESCAPE);
		}
		if(first == '_') {
			throw new Failure(EscapeError.LEADING_UNDERSCORE_UNICODE_ESCAPE);
		}
		if(first == '}') {
			throw new Failure(EscapeError.EMPTY_UNICODE_ESCAPE);
		}
		long value = hexDigit(first);
		int digits = 1;
		while(true) {
			int c = chars.next();
			if(c < 0) {
				throw new Failure(EscapeError.UNCLOSED_UNICODE_ESCAPE);
			}
			if(c == '_') {
				continue;
			}
			if(c == '}') {
				//incorrect syntax is reported before a value out of range
				if(digits > 6) {
					throw new Failure(EscapeError.OVERLONG_UNICODE_ESCAPE);
				}
				return value;
			}
			int digit = hexDigit(c);
			digits++;
			if(digits > 6) {
				continue;
			}
			value = value * 16 + digit;
		}
	}

	private static int hexDigit(int c) throws Failure {
		int digit = c < 0x80 ? Character.digit(c, 16) : -1;
		if(digit < 0) {
			throw new Failure(EscapeError.INVALID_CHAR_IN_UNICODE_ESCAPE);
		}
		return digit;
	}

	/** Skips ASCII whitespace after a backslash and a newline, except the form feed, with the warnings of skip_ascii_whitespace. */
	private static void skipAsciiWhitespace(Chars chars, List<EscapeError> errors) {
		boolean newline = false;
		while(chars.position < chars.text.length()) {
			char c = chars.text.charAt(chars.position);
			if(c != ' ' && c != '\t' && c != '\n' && c != '\r') {
				break;
			}
			if(c == '\n') {
				newline = true;
			}
			chars.position++;
		}
		if(newline) {
			errors.add(EscapeError.MULTIPLE_SKIPPED_LINES_WARNING);
		}
		int next = chars.peek();
		if(next >= 0 && isRustWhitespace(next)) {
			errors.add(EscapeError.UNSKIPPED_WHITESPACE_WARNING);
		}
	}

	/** char::is_whitespace of Rust: the White_Space property. */
	private static boolean isRustWhitespace(int c) {
		switch(c) {
		case 0x09: case 0x0A: case 0x0B: case 0x0C: case 0x0D: case 0x20: case 0x85: case 0xA0: case 0x1680:
		case 0x2028: case 0x2029: case 0x202F: case 0x205F: case 0x3000:
			return true;
		default:
			return c >= 0x2000 && c <= 0x200A;
		}
	}

	/** The message of an error, as rust-analyzer's err_to_msg; an empty message is not reported. */
	static String message(EscapeError error, Mode mode) {
		switch(error) {
		case ZERO_CHARS: return "empty character literal";
		case MORE_THAN_ONE_CHAR: return "character literal may only contain one codepoint";
		case INVALID_ESCAPE: return mode == Mode.BYTE || mode == Mode.BYTE_STR ? "unknown byte escape" : "unknown character escape";
		case ESCAPE_ONLY_CHAR: return mode == Mode.BYTE ? "byte constant must be escaped" : "character constant must be escaped";
		case TOO_SHORT_HEX_ESCAPE: return "numeric character escape is too short";
		case INVALID_CHAR_IN_HEX_ESCAPE: return "invalid character in numeric character escape";
		case OUT_OF_RANGE_HEX_ESCAPE: return "out of range hex escape";
		case NO_BRACE_IN_UNICODE_ESCAPE: return "incorrect unicode escape sequence";
		case INVALID_CHAR_IN_UNICODE_ESCAPE: return "invalid character in unicode escape";
		case EMPTY_UNICODE_ESCAPE: return "empty unicode escape";
		case UNCLOSED_UNICODE_ESCAPE: return "unterminated unicode escape";
		case LEADING_UNDERSCORE_UNICODE_ESCAPE: return "invalid start of unicode escape";
		case OVERLONG_UNICODE_ESCAPE: return "overlong unicode escape";
		case LONE_SURROGATE_UNICODE_ESCAPE: case OUT_OF_RANGE_UNICODE_ESCAPE: return "invalid unicode character escape";
		case UNICODE_ESCAPE_IN_BYTE: return "unicode escape in byte string";
		case NON_ASCII_CHAR_IN_BYTE:
			return mode == Mode.BYTE ? "non-ASCII character in byte literal" : mode == Mode.BYTE_STR ? "non-ASCII character in byte string literal"
					: "non-ASCII character in raw byte string literal";
		case NUL_IN_C_STR: return "null character in C string literal";
		default: return "";
		}
	}
}
