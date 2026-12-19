package extension.base.lang.rust;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import extension.base.lang.rust.LiteralEscaper.EscapeError;
import extension.base.lang.rust.LiteralEscaper.Mode;
import extension.base.lang.rust.RustcLexer.Token;

/**
 * The tokens of a Rust text, trivia included, with their errors: ported from rust-analyzer crates/parser/src/lexed_str.rs
 * (MIT OR Apache-2.0). Offsets are UTF-16 offsets of the text.
 */
public final class LexedStr {
	private final String text;
	private SyntaxKind[] kinds;
	private int[] starts;
	private int size;
	private final List<int[]> errorTokens = new ArrayList<>();
	private final List<String> errorMessages = new ArrayList<>();

	private LexedStr(String text) {
		this.text = text;
		int capacity = Math.max(16, text.length() / 3);
		this.kinds = new SyntaxKind[capacity];
		this.starts = new int[capacity];
	}

	public static LexedStr lex(String text, Edition edition) {
		Converter converter = new Converter(edition, text);
		Frontmatter script = Frontmatter.parse(text);
		if(script != null) {
			if(script.shebangEnd >= 0) {
				converter.push(SyntaxKind.SHEBANG, script.shebangEnd, null);
			}
			if(script.hasFrontmatter) {
				converter.push(SyntaxKind.FRONTMATTER, script.contentStart - converter.offset, null);
			}
		}
		else {
			int shebangLength = RustcLexer.stripShebang(text);
			if(shebangLength >= 0) {
				//the errors are reported by the lexer
				converter.push(SyntaxKind.SHEBANG, shebangLength, null);
			}
		}
		//a new lexer for each token, since a guarded string prefix is one token in the lexer, but two before edition 2024
		while(converter.offset < text.length()) {
			Token token = new RustcLexer(text, converter.offset, false).advanceToken();
			converter.extendToken(token, converter.offset, converter.offset + token.length);
		}
		converter.result.push(SyntaxKind.EOF, converter.offset);
		return converter.result;
	}

	/** The kind of the text, and its error or null, if the text is a single token; otherwise null. */
	public static Object[] singleToken(String text, Edition edition) {
		if(text.isEmpty()) {
			return null;
		}
		Token token = new RustcLexer(text, 0, false).advanceToken();
		if(token.length != text.length()) {
			return null;
		}
		Converter converter = new Converter(edition, text);
		converter.extendToken(token, 0, text.length());
		if(converter.result.size != 1) {
			return null;
		}
		List<String> messages = converter.result.errorMessages;
		return new Object[] {converter.result.kinds[0], messages.isEmpty() ? null : messages.get(messages.size() - 1)};
	}

	public String text() {
		return text;
	}

	/** The number of tokens, without the final EOF. */
	public int length() {
		return size - 1;
	}

	public SyntaxKind kind(int i) {
		check(i < length());
		return kinds[i];
	}

	public String text(int i) {
		return rangeText(i, i + 1);
	}

	public String rangeText(int start, int end) {
		check(start < end && end <= length());
		return text.substring(starts[start], starts[end]);
	}

	public int textStart(int i) {
		check(i <= length());
		return starts[i];
	}

	public int textLength(int i) {
		check(i < length());
		return starts[i + 1] - starts[i];
	}

	/** The error of a token, or null. */
	public String error(int i) {
		check(i < length());
		for(int k = 0; k < errorTokens.size(); k++) {
			if(errorTokens.get(k)[0] == i) {
				return errorMessages.get(k);
			}
		}
		return null;
	}

	/** The number of errors. */
	public int errorCount() {
		return errorMessages.size();
	}

	/** The token of an error. */
	public int errorToken(int k) {
		return errorTokens.get(k)[0];
	}

	public String errorMessage(int k) {
		return errorMessages.get(k);
	}

	private static void check(boolean condition) {
		if(!condition) {
			throw new IndexOutOfBoundsException();
		}
	}

	private void push(SyntaxKind kind, int offset) {
		if(size == kinds.length) {
			kinds = Arrays.copyOf(kinds, size * 2);
			starts = Arrays.copyOf(starts, size * 2);
		}
		kinds[size] = kind;
		starts[size] = offset;
		size++;
	}

	private static final class Converter {
		final LexedStr result;
		int offset;
		final Edition edition;

		Converter(Edition edition, String text) {
			this.result = new LexedStr(text);
			this.edition = edition;
		}

		void push(SyntaxKind kind, int length, List<String> errors) {
			result.push(kind, offset);
			offset += length;
			if(errors != null) {
				for(String message : errors) {
					if(!message.isEmpty()) {
						result.errorTokens.add(new int[] {result.size - 1});
						result.errorMessages.add(message);
					}
				}
			}
		}

		/** A likely unterminated string, from the contents of the last string tokens. */
		private boolean hasLikelyUnterminatedString() {
			int last = result.size - 1;
			for(int i = last; i >= 0 && i > last - 5; i--) {
				if(result.kinds[i] == SyntaxKind.STRING) {
					int start = result.starts[i];
					int end = i + 1 < result.size ? result.starts[i + 1] : offset;
					String content = result.text.substring(start, end);
					if(content.contains("(") && (content.contains("//") || content.contains(";\n"))) {
						return true;
					}
				}
			}
			return false;
		}

		private static SyntaxKind commentKind(RustcLexer.DocStyle docStyle) {
			if(docStyle == RustcLexer.DocStyle.OUTER) {
				return SyntaxKind.OUTER_DOC_COMMENT;
			}
			if(docStyle == RustcLexer.DocStyle.INNER) {
				return SyntaxKind.INNER_DOC_COMMENT;
			}
			return SyntaxKind.COMMENT;
		}

		void extendToken(Token token, int start, int end) {
			String tokenText = result.text.substring(start, end);
			List<String> errors = new ArrayList<>(1);
			SyntaxKind kind;
			switch(token.kind) {
			case LINE_COMMENT:
				kind = commentKind(token.docStyle);
				break;
			case BLOCK_COMMENT:
				if(!token.terminated) {
					errors.add("Missing trailing `*/` symbols to terminate the block comment");
				}
				kind = commentKind(token.docStyle);
				break;
			case FRONTMATTER:
				if(token.hasInvalidPrecedingWhitespace) {
					errors.add("invalid preceding whitespace for frontmatter opening");
				}
				else if(token.invalidInfostring) {
					errors.add("invalid infostring for frontmatter");
				}
				kind = SyntaxKind.FRONTMATTER;
				break;
			case WHITESPACE:
				kind = SyntaxKind.WHITESPACE;
				break;
			case IDENT:
				if(tokenText.equals("_")) {
					kind = SyntaxKind.UNDERSCORE;
				}
				else {
					SyntaxKind keyword = SyntaxKind.fromKeyword(tokenText, edition);
					kind = keyword != null ? keyword : SyntaxKind.IDENT;
				}
				break;
			case INVALID_IDENT:
				errors.add("Ident contains invalid characters");
				kind = SyntaxKind.IDENT;
				break;
			case RAW_IDENT:
				kind = SyntaxKind.IDENT;
				break;
			case FORCED_KEYWORD_IDENT:
				if(edition.compareTo(Edition.EDITION_2021) < 0) {
					//split the token
					tokenText = "k";
					kind = SyntaxKind.IDENT;
				}
				else if(tokenText.equals("k#_")) {
					kind = SyntaxKind.UNDERSCORE;
				}
				else {
					SyntaxKind keyword = SyntaxKind.fromAnyKeyword(tokenText.substring(2));
					if(keyword != null) {
						kind = keyword;
					}
					else {
						errors.add("invalid forced keyword");
						kind = SyntaxKind.ERROR;
					}
				}
				break;
			case GUARDED_STR_PREFIX:
				if(edition.atLeast2024()) {
					errors.add("Invalid string literal (reserved syntax)");
					kind = SyntaxKind.ERROR;
				}
				else {
					//the token is #" or ##, split it into two
					tokenText = tokenText.substring(1);
					kind = SyntaxKind.POUND;
				}
				break;
			case LITERAL:
				extendLiteral(tokenText.length(), token);
				return;
			case LIFETIME:
				if(token.startsWithNumber) {
					errors.add("Lifetime name contains invalid characters");
				}
				kind = SyntaxKind.LIFETIME_IDENT;
				break;
			case UNKNOWN_PREFIX_LIFETIME:
				errors.add("Unknown lifetime prefix");
				kind = SyntaxKind.LIFETIME_IDENT;
				break;
			case RAW_LIFETIME:
				kind = SyntaxKind.LIFETIME_IDENT;
				break;
			case SEMI: kind = SyntaxKind.SEMICOLON; break;
			case COMMA: kind = SyntaxKind.COMMA; break;
			case DOT: kind = SyntaxKind.DOT; break;
			case OPEN_PAREN: kind = SyntaxKind.L_PAREN; break;
			case CLOSE_PAREN: kind = SyntaxKind.R_PAREN; break;
			case OPEN_BRACE: kind = SyntaxKind.L_CURLY; break;
			case CLOSE_BRACE: kind = SyntaxKind.R_CURLY; break;
			case OPEN_BRACKET: kind = SyntaxKind.L_BRACK; break;
			case CLOSE_BRACKET: kind = SyntaxKind.R_BRACK; break;
			case AT: kind = SyntaxKind.AT; break;
			case POUND: kind = SyntaxKind.POUND; break;
			case TILDE: kind = SyntaxKind.TILDE; break;
			case QUESTION: kind = SyntaxKind.QUESTION; break;
			case COLON: kind = SyntaxKind.COLON; break;
			case DOLLAR: kind = SyntaxKind.DOLLAR; break;
			case EQ: kind = SyntaxKind.EQ; break;
			case BANG: kind = SyntaxKind.BANG; break;
			case LT: kind = SyntaxKind.L_ANGLE; break;
			case GT: kind = SyntaxKind.R_ANGLE; break;
			case MINUS: kind = SyntaxKind.MINUS; break;
			case AND: kind = SyntaxKind.AMP; break;
			case OR: kind = SyntaxKind.PIPE; break;
			case PLUS: kind = SyntaxKind.PLUS; break;
			case STAR: kind = SyntaxKind.STAR; break;
			case SLASH: kind = SyntaxKind.SLASH; break;
			case CARET: kind = SyntaxKind.CARET; break;
			case PERCENT: kind = SyntaxKind.PERCENT; break;
			case UNKNOWN:
				kind = SyntaxKind.ERROR;
				break;
			case UNKNOWN_PREFIX:
				if(tokenText.equals("builtin")) {
					kind = SyntaxKind.IDENT;
					break;
				}
				if(hasLikelyUnterminatedString()) {
					errors.add("unknown literal prefix `" + tokenText + "` (note: check for unterminated string literal)");
				}
				else {
					errors.add("unknown literal prefix");
				}
				kind = SyntaxKind.IDENT;
				break;
			default:
				kind = SyntaxKind.EOF;
				break;
			}
			push(kind, tokenText.length(), errors);
		}

		private void extendLiteral(int length, Token token) {
			List<String> errors = new ArrayList<>(1);
			SyntaxKind kind;
			switch(token.literalKind) {
			case INT:
				if(token.emptyInt) {
					errors.add("Missing digits after the integer base prefix");
				}
				kind = SyntaxKind.INT_NUMBER;
				break;
			case FLOAT:
				if(token.emptyExponent) {
					errors.add("Missing digits after the exponent symbol");
				}
				kind = SyntaxKind.FLOAT_NUMBER;
				break;
			case CHAR:
				if(!token.terminated) {
					errors.add(noEndQuote('\'', "character"));
				}
				else {
					checkSingle(contents(1, length, '\''), Mode.CHAR, errors);
				}
				kind = SyntaxKind.CHAR;
				break;
			case BYTE:
				if(!token.terminated) {
					errors.add(noEndQuote('\'', "byte"));
				}
				else {
					checkSingle(contents(2, length, '\''), Mode.BYTE, errors);
				}
				kind = SyntaxKind.BYTE;
				break;
			case STR:
				if(!token.terminated) {
					errors.add(noEndQuote('"', "string"));
				}
				else {
					check(contents(1, length, '"'), Mode.STR, errors);
				}
				kind = SyntaxKind.STRING;
				break;
			case BYTE_STR:
				if(!token.terminated) {
					errors.add(noEndQuote('"', "byte string"));
				}
				else {
					check(contents(2, length, '"'), Mode.BYTE_STR, errors);
				}
				kind = SyntaxKind.BYTE_STRING;
				break;
			case C_STR:
				if(!token.terminated) {
					errors.add(noEndQuote('"', "C string"));
				}
				else {
					check(contents(2, length, '"'), Mode.C_STR, errors);
				}
				kind = SyntaxKind.C_STRING;
				break;
			case RAW_STR:
				if(!token.validRaw) {
					errors.add("Invalid raw string literal");
				}
				kind = SyntaxKind.STRING;
				break;
			case RAW_BYTE_STR:
				if(!token.validRaw) {
					errors.add("Invalid raw string literal");
				}
				kind = SyntaxKind.BYTE_STRING;
				break;
			default:
				if(!token.validRaw) {
					errors.add("Invalid raw string literal");
				}
				kind = SyntaxKind.C_STRING;
				break;
			}
			push(kind, length, errors);
		}

		/** The contents of a quoted literal: after its prefix and opening quote, up to its last quote. */
		private String contents(int prefixLength, int length, char quote) {
			String text = result.text.substring(offset + prefixLength, offset + length);
			return text.substring(0, text.lastIndexOf(quote));
		}

		private static String noEndQuote(char c, String kind) {
			return "Missing trailing `" + c + "` symbol to terminate the " + kind + " literal";
		}

		private static void checkSingle(String text, Mode mode, List<String> errors) {
			EscapeError error = LiteralEscaper.unescapeSingle(text, mode);
			if(error != null) {
				errors.add(LiteralEscaper.message(error, mode));
			}
		}

		private static void check(String text, Mode mode, List<String> errors) {
			List<EscapeError> escapeErrors = new ArrayList<>(0);
			LiteralEscaper.unescape(text, mode, escapeErrors);
			for(EscapeError error : escapeErrors) {
				errors.add(LiteralEscaper.message(error, mode));
			}
		}
	}

	/** The part of cargo's ScriptSource that rust-analyzer uses: the shebang and the start of the content after a frontmatter. */
	static final class Frontmatter {
		int shebangEnd = -1;
		boolean hasFrontmatter;
		int contentStart;

		/** The shebang and frontmatter of the text, or null if the frontmatter is invalid. */
		static Frontmatter parse(String raw) {
			Frontmatter source = new Frontmatter();
			int position = 0;
			int shebangEnd = stripShebang(raw);
			if(shebangEnd >= 0) {
				source.shebangEnd = shebangEnd;
				source.contentStart = shebangEnd;
				position = shebangEnd;
			}
			//whitespace may precede a frontmatter, but must end with a newline
			int newlineEnd = stripWhitespaceLines(raw, position);
			if(newlineEnd >= 0) {
				position = newlineEnd;
			}
			//opens with a line that starts with 3 or more -, followed by an optional identifier
			int fenceLength = dashes(raw, position);
			if(fenceLength == 0) {
				return source;
			}
			if(fenceLength < 3) {
				return null;
			}
			String fencePattern = raw.substring(position, position + fenceLength);
			position += fenceLength;
			int infoNewline = raw.indexOf('\n', position);
			if(infoNewline < 0) {
				return null;
			}
			position = infoNewline;
			//ends with a line that starts with as many - only followed by whitespace
			String newlineFencePattern = "\n" + fencePattern;
			int frontmatterNewline = raw.indexOf(newlineFencePattern, position);
			if(frontmatterNewline < 0) {
				//a closing fence with fewer dashes, or unclosed
				return null;
			}
			position = frontmatterNewline + 1 + fenceLength;
			int closeEnd = position;
			int newline = raw.indexOf('\n', position);
			int afterEnd = newline < 0 ? raw.length() : newline + 1;
			String afterClosingFence = raw.substring(position, afterEnd);
			position = afterEnd;
			if(afterClosingFence.startsWith("-")) {
				//more dashes than the opening fence
				return null;
			}
			String rest = afterClosingFence.endsWith("\r\n") ? afterClosingFence.substring(0, afterClosingFence.length() - 2)
					: afterClosingFence.endsWith("\n") ? afterClosingFence.substring(0, afterClosingFence.length() - 1) : afterClosingFence;
			for(int i = 0; i < rest.length(); i++) {
				if(rest.charAt(i) != ' ' && rest.charAt(i) != '\t') {
					//unexpected characters after the closing fence
					return null;
				}
			}
			source.hasFrontmatter = true;
			source.contentStart = position;
			newlineEnd = stripWhitespaceLines(raw, position);
			if(newlineEnd >= 0) {
				position = newlineEnd;
			}
			if(dashes(raw, position) > 0) {
				//only one frontmatter is supported
				return null;
			}
			return source;
		}

		private static int dashes(String raw, int position) {
			int end = position;
			while(end < raw.length() && raw.charAt(end) == '-') {
				end++;
			}
			return end - position;
		}

		/** cargo's strip_shebang, which includes the newline, unlike the one of rustc_lexer. */
		private static int stripShebang(String input) {
			if(input.startsWith("#!")) {
				int i = 2;
				while(i < input.length() && isRustWhitespace(input.charAt(i))) {
					i++;
				}
				if(!input.startsWith("[", i)) {
					int newline = input.indexOf('\n');
					return newline < 0 ? input.length() : newline + 1;
				}
			}
			return -1;
		}

		/** The White_Space property of str::trim_start. */
		private static boolean isRustWhitespace(char c) {
			switch(c) {
			case 0x85: case 0xA0: case 0x1680: case 0x2028: case 0x2029: case 0x202F: case 0x205F: case 0x3000:
				return true;
			default:
				return (c >= 0x09 && c <= 0x0D) || c == ' ' || (c >= 0x2000 && c <= 0x200A);
			}
		}

		/** The end of the last newline of the whitespace at the position, or -1. */
		private static int stripWhitespaceLines(String input, int position) {
			int end = position;
			while(end < input.length() && RustcLexer.isWhitespace(input.charAt(end))) {
				end++;
			}
			if(end == position) {
				return -1;
			}
			int newline = input.lastIndexOf('\n', end - 1);
			if(newline < position) {
				return -1;
			}
			return newline + 1;
		}
	}
}
