package extension.base.lang.rust;

import java.util.Arrays;

/**
 * The low-level Rust lexer, ported from rustc's rustc_lexer (crate ra-ap-rustc_lexer 0.180.0, from rust-lang/rust commit
 * f01f1dda4a792e18fe1a2ae6a5f205cc2b9d3c97; MIT OR Apache-2.0). It cuts the text into raw tokens, which carry flags instead
 * of errors; {@link LexedStr} turns them into {@link SyntaxKind}s and error messages.
 * <p>
 * Unlike rustc_lexer, which counts lengths in UTF-8 bytes, lengths are in UTF-16 units, the offsets of Java strings.
 */
public final class RustcLexer {
	public enum TokenKind {
		LINE_COMMENT, BLOCK_COMMENT, WHITESPACE, FRONTMATTER, IDENT, INVALID_IDENT, RAW_IDENT, FORCED_KEYWORD_IDENT, UNKNOWN_PREFIX,
		UNKNOWN_PREFIX_LIFETIME, RAW_LIFETIME, GUARDED_STR_PREFIX, LITERAL, LIFETIME,
		SEMI, COMMA, DOT, OPEN_PAREN, CLOSE_PAREN, OPEN_BRACE, CLOSE_BRACE, OPEN_BRACKET, CLOSE_BRACKET, AT, POUND, TILDE, QUESTION,
		COLON, DOLLAR, EQ, BANG, LT, GT, MINUS, AND, OR, PLUS, STAR, SLASH, CARET, PERCENT, UNKNOWN, EOF
	}

	public enum DocStyle {
		OUTER, INNER
	}

	public enum LiteralKind {
		INT, FLOAT, CHAR, BYTE, STR, BYTE_STR, C_STR, RAW_STR, RAW_BYTE_STR, RAW_C_STR
	}

	/** A raw token: its kind, its length and the flags of its kind. */
	public static final class Token {
		public final TokenKind kind;
		public int length;
		/** The doc style of a comment, or null. */
		public DocStyle docStyle;
		/** Whether a block comment or a quoted literal is terminated. */
		public boolean terminated = true;
		/** The kind of a literal. */
		public LiteralKind literalKind;
		/** Whether an integer has no digits after its base prefix. */
		public boolean emptyInt;
		/** Whether a float has no digits after its exponent symbol. */
		public boolean emptyExponent;
		/** Whether a raw string is valid, i.e., n_hashes is not None in rustc_lexer. */
		public boolean validRaw = true;
		/** The offset of the suffix of a literal in the token. */
		public int suffixStart;
		/** Whether a lifetime starts with a number or contains emoji. */
		public boolean startsWithNumber;
		/** Whether whitespace that does not end a line precedes a frontmatter. */
		public boolean hasInvalidPrecedingWhitespace;
		/** Whether the infostring of a frontmatter is invalid. */
		public boolean invalidInfostring;

		Token(TokenKind kind) {
			this.kind = kind;
		}

		static Token literal(LiteralKind literalKind, int suffixStart) {
			Token token = new Token(TokenKind.LITERAL);
			token.literalKind = literalKind;
			token.suffixStart = suffixStart;
			return token;
		}
	}

	private static final int EOF_CHAR = 0;

	private final String input;
	/** The position of the cursor in the input. */
	private int position;
	/** The position where the current token starts. */
	private int tokenStart;
	private boolean frontmatterAllowed;

	public RustcLexer(String input, int start, boolean frontmatterAllowed) {
		this.input = input;
		this.position = start;
		this.tokenStart = start;
		this.frontmatterAllowed = frontmatterAllowed;
	}

	/** The position of the cursor in the input. */
	public int position() {
		return position;
	}

	/** Whether the text is whitespace according to the Rust language definition (Pattern_White_Space). */
	public static boolean isWhitespace(int c) {
		switch(c) {
		case '\n': case 0x0B: case 0x0C: case '\r': case 0x85: case 0x2028: case 0x2029:
		case 0x200E: case 0x200F:
		case '\t': case ' ':
			return true;
		default:
			return false;
		}
	}

	public static boolean isHorizontalWhitespace(int c) {
		return c == '\t' || c == ' ';
	}

	/** XID_Start or '_'. Java's identifier start is ID_Start, which differs from XID_Start only for a few characters not used in code. */
	public static boolean isIdStart(int c) {
		if(c < 0x80) {
			return c == '_' || (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z');
		}
		return Character.isUnicodeIdentifierStart(c);
	}

	/** XID_Continue. Java's identifier part also accepts the ignorable control characters, which XID_Continue does not. */
	public static boolean isIdContinue(int c) {
		if(c < 0x80) {
			return c == '_' || (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9');
		}
		return Character.isUnicodeIdentifierPart(c) && !Character.isIdentifierIgnorable(c);
	}

	/** Whether the text is lexically an identifier. */
	public static boolean isIdent(String text) {
		if(text.isEmpty() || !isIdStart(text.codePointAt(0))) {
			return false;
		}
		for(int i = Character.charCount(text.codePointAt(0)); i < text.length(); i += Character.charCount(text.codePointAt(i))) {
			if(!isIdContinue(text.codePointAt(i))) {
				return false;
			}
		}
		return true;
	}

	/** The length of the shebang line at the start of the text, or -1: rustc_lexer::strip_shebang. */
	public static int stripShebang(String input) {
		if(input.startsWith("#!")) {
			//this is a shebang, but if the next token that is not whitespace is [, it may be valid Rust code
			RustcLexer lexer = new RustcLexer(input, 2, false);
			TokenKind next = null;
			while(true) {
				Token token = lexer.advanceToken();
				if(token.kind == TokenKind.EOF) {
					break;
				}
				boolean trivia = token.kind == TokenKind.WHITESPACE || (token.kind == TokenKind.LINE_COMMENT || token.kind == TokenKind.BLOCK_COMMENT) && token.docStyle == null;
				if(!trivia) {
					next = token.kind;
					break;
				}
			}
			if(next != TokenKind.OPEN_BRACKET) {
				//the first line without its line ending, as str::lines gives it
				int lineEnd = input.indexOf('\n', 2);
				if(lineEnd < 0) {
					return input.length();
				}
				return input.charAt(lineEnd - 1) == '\r' ? lineEnd - 1 : lineEnd;
			}
		}
		return -1;
	}

	// cursor

	private int first() {
		return position < input.length() ? input.codePointAt(position) : EOF_CHAR;
	}

	private int second() {
		if(position >= input.length()) {
			return EOF_CHAR;
		}
		int next = position + Character.charCount(input.codePointAt(position));
		return next < input.length() ? input.codePointAt(next) : EOF_CHAR;
	}

	private int third() {
		if(position >= input.length()) {
			return EOF_CHAR;
		}
		int next = position + Character.charCount(input.codePointAt(position));
		if(next >= input.length()) {
			return EOF_CHAR;
		}
		next += Character.charCount(input.codePointAt(next));
		return next < input.length() ? input.codePointAt(next) : EOF_CHAR;
	}

	private boolean isEof() {
		return position >= input.length();
	}

	private int positionWithinToken() {
		return position - tokenStart;
	}

	/** Moves to the next character, and returns it, or -1 at the end. */
	private int bump() {
		if(position >= input.length()) {
			return -1;
		}
		int c = input.codePointAt(position);
		position += Character.charCount(c);
		return c;
	}

	private interface CharPredicate {
		boolean test(int c);
	}

	private void eatWhile(CharPredicate predicate) {
		while(predicate.test(first()) && !isEof()) {
			bump();
		}
	}

	private void eatUntil(char c) {
		int index = input.indexOf(c, position);
		position = index < 0 ? input.length() : index;
	}

	/** Parses a token from the input: Cursor::advance_token. */
	public Token advanceToken() {
		int firstChar = bump();
		if(firstChar < 0) {
			Token eof = new Token(TokenKind.EOF);
			eof.length = 0;
			return eof;
		}
		Token token;
		if(frontmatterAllowed && isWhitespace(firstChar)) {
			int last = firstChar;
			while(isWhitespace(first())) {
				int c = bump();
				if(c < 0) {
					break;
				}
				last = c;
			}
			//an invalid frontmatter opening, as the whitespace before it is not a newline, is one token with the whitespace, an error later
			if(last != '\n' && input.startsWith("---", position)) {
				bump();
				token = frontmatter(true);
			}
			else {
				token = new Token(TokenKind.WHITESPACE);
			}
		}
		else if(firstChar == '-' && frontmatterAllowed && input.startsWith("--", position)) {
			token = frontmatter(false);
		}
		else if(firstChar == '/') {
			int c = first();
			token = c == '/' ? lineComment() : c == '*' ? blockComment() : new Token(TokenKind.SLASH);
		}
		else if(isWhitespace(firstChar)) {
			eatWhile(RustcLexer::isWhitespace);
			token = new Token(TokenKind.WHITESPACE);
		}
		else if(firstChar == 'r') {
			int c1 = first(), c2 = second();
			if(c1 == '#' && isIdStart(c2)) {
				bump();
				eatIdentifier();
				token = new Token(TokenKind.RAW_IDENT);
			}
			else if(c1 == '#' || c1 == '"') {
				boolean valid = rawDoubleQuotedString(1);
				int suffixStart = positionWithinToken();
				if(valid) {
					eatIdentifier();
				}
				token = Token.literal(LiteralKind.RAW_STR, suffixStart);
				token.validRaw = valid;
			}
			else {
				token = identOrUnknownPrefix(false);
			}
		}
		else if(firstChar == 'k') {
			if(first() == '#' && isIdStart(second())) {
				bump();
				eatIdentifier();
				token = new Token(TokenKind.FORCED_KEYWORD_IDENT);
			}
			else {
				token = identOrUnknownPrefix(false);
			}
		}
		else if(firstChar == 'b') {
			token = cOrByteString(LiteralKind.BYTE_STR, LiteralKind.RAW_BYTE_STR, LiteralKind.BYTE);
		}
		else if(firstChar == 'c') {
			token = cOrByteString(LiteralKind.C_STR, LiteralKind.RAW_C_STR, null);
		}
		else if(isIdStart(firstChar)) {
			token = identOrUnknownPrefix(false);
		}
		else if(firstChar >= '0' && firstChar <= '9') {
			Token literal = number(firstChar);
			literal.suffixStart = positionWithinToken();
			eatIdentifier();
			token = literal;
		}
		else if(firstChar == '#' && (first() == '"' || first() == '#')) {
			bump();
			token = new Token(TokenKind.GUARDED_STR_PREFIX);
		}
		else if(firstChar == '\'') {
			token = lifetimeOrChar();
		}
		else if(firstChar == '"') {
			boolean terminated = doubleQuotedString();
			int suffixStart = positionWithinToken();
			if(terminated) {
				eatIdentifier();
			}
			token = Token.literal(LiteralKind.STR, suffixStart);
			token.terminated = terminated;
		}
		else {
			TokenKind kind = singleCharKind(firstChar);
			if(kind != null) {
				token = new Token(kind);
			}
			else if(isEmoji(firstChar)) {
				//an identifier starting with an emoji, only lexed for error recovery
				token = invalidIdent();
			}
			else {
				token = new Token(TokenKind.UNKNOWN);
			}
		}
		if(frontmatterAllowed && token.kind != TokenKind.WHITESPACE) {
			//frontmatters are not allowed after the first token that is not whitespace
			frontmatterAllowed = false;
		}
		token.length = positionWithinToken();
		tokenStart = position;
		return token;
	}

	private static TokenKind singleCharKind(int c) {
		switch(c) {
		case ';': return TokenKind.SEMI;
		case ',': return TokenKind.COMMA;
		case '.': return TokenKind.DOT;
		case '(': return TokenKind.OPEN_PAREN;
		case ')': return TokenKind.CLOSE_PAREN;
		case '{': return TokenKind.OPEN_BRACE;
		case '}': return TokenKind.CLOSE_BRACE;
		case '[': return TokenKind.OPEN_BRACKET;
		case ']': return TokenKind.CLOSE_BRACKET;
		case '@': return TokenKind.AT;
		case '#': return TokenKind.POUND;
		case '~': return TokenKind.TILDE;
		case '?': return TokenKind.QUESTION;
		case ':': return TokenKind.COLON;
		case '$': return TokenKind.DOLLAR;
		case '=': return TokenKind.EQ;
		case '!': return TokenKind.BANG;
		case '<': return TokenKind.LT;
		case '>': return TokenKind.GT;
		case '-': return TokenKind.MINUS;
		case '&': return TokenKind.AND;
		case '|': return TokenKind.OR;
		case '+': return TokenKind.PLUS;
		case '*': return TokenKind.STAR;
		case '^': return TokenKind.CARET;
		case '%': return TokenKind.PERCENT;
		default: return null;
		}
	}

	/** Given that one - was eaten, eats the rest of the frontmatter. */
	private Token frontmatter(boolean hasInvalidPrecedingWhitespace) {
		int pos = positionWithinToken();
		eatWhile(c -> c == '-');
		//one - is eaten by the caller
		int lengthOpening = positionWithinToken() - pos + 1;
		//whitespace between the opening and the infostring
		eatWhile(c -> c != '\n' && isHorizontalWhitespace(c));
		//like eat_identifier, but - and . are allowed in the infostring, i.e., ---Cargo.toml
		if(isIdStart(first())) {
			bump();
			eatWhile(c -> isIdContinue(c) || c == '-' || c == '.');
		}
		eatWhile(c -> c != '\n' && isHorizontalWhitespace(c));
		boolean invalidInfostring = first() != '\n';

		boolean found = false;
		String nlFencePattern = "\n" + "-".repeat(lengthOpening);
		int closing = input.indexOf(nlFencePattern, position);
		if(closing >= 0) {
			position = closing + nlFencePattern.length();
			//the rest of the line of the closing fence is part of the frontmatter, so that it is reported later
			eatUntil('\n');
			found = true;
		}
		if(!found) {
			//recovery: a closing fence may have whitespace before it or fewer dashes, eat until there and report a mismatch in the parser
			int potentialClosing = -1;
			int index = input.indexOf("\n---", position);
			if(index >= 0) {
				//only with dashes, the line where they start is eaten
				potentialClosing = index + 1;
			}
			else {
				for(String marker : new String[] {"\nuse ", "\n//!", "\n#!["}) {
					index = input.indexOf(marker, position);
					if(index >= 0) {
						potentialClosing = index;
						break;
					}
				}
			}
			if(potentialClosing < 0) {
				//a less fortunate recovery: any dashes preceded by whitespace on a line of their own
				int from = position;
				while(true) {
					int dashes = input.indexOf("---", from);
					if(dashes < 0) {
						break;
					}
					int lineStart = input.lastIndexOf('\n', dashes - 1) + 1;
					lineStart = Math.max(lineStart, from);
					boolean blank = true;
					for(int k = lineStart; k < dashes; k++) {
						if(!isHorizontalWhitespace(input.charAt(k))) {
							blank = false;
							break;
						}
					}
					if(blank) {
						potentialClosing = dashes;
						break;
					}
					from = dashes + 3;
				}
			}
			if(potentialClosing >= 0) {
				position = potentialClosing;
				eatUntil('\n');
			}
			else {
				//everything, reported as an unclosed frontmatter
				position = input.length();
			}
		}
		Token token = new Token(TokenKind.FRONTMATTER);
		token.hasInvalidPrecedingWhitespace = hasInvalidPrecedingWhitespace;
		token.invalidInfostring = invalidInfostring;
		return token;
	}

	private Token lineComment() {
		bump();
		DocStyle docStyle = null;
		int c = first();
		if(c == '!') {
			//an inner line doc comment
			docStyle = DocStyle.INNER;
		}
		else if(c == '/' && second() != '/') {
			//more than 3 slashes is not a doc comment
			docStyle = DocStyle.OUTER;
		}
		eatUntil('\n');
		Token token = new Token(TokenKind.LINE_COMMENT);
		token.docStyle = docStyle;
		return token;
	}

	private Token blockComment() {
		bump();
		DocStyle docStyle = null;
		int c = first();
		if(c == '!') {
			docStyle = DocStyle.INNER;
		}
		else if(c == '*' && second() != '*' && second() != '/') {
			//more than 2 stars, and /**/, are not doc comments
			docStyle = DocStyle.OUTER;
		}
		int depth = 1;
		int next;
		while((next = bump()) >= 0) {
			if(next == '/' && first() == '*') {
				bump();
				depth++;
			}
			else if(next == '*' && first() == '/') {
				bump();
				depth--;
				if(depth == 0) {
					//closed, so that in /* */ */ the comment is /* */
					break;
				}
			}
		}
		Token token = new Token(TokenKind.BLOCK_COMMENT);
		token.docStyle = docStyle;
		token.terminated = depth == 0;
		return token;
	}

	private Token identOrUnknownPrefix(boolean alreadyInvalid) {
		//the start is already eaten
		eatWhile(RustcLexer::isIdContinue);
		//known prefixes are handled before, so a prefix here is unknown
		int c = first();
		if(c == '#' || c == '"' || c == '\'') {
			return new Token(TokenKind.UNKNOWN_PREFIX);
		}
		if(isEmoji(c)) {
			return invalidIdent();
		}
		return new Token(TokenKind.IDENT);
	}

	private Token invalidIdent() {
		eatWhile(c -> isIdContinue(c) || isEmoji(c));
		return new Token(TokenKind.INVALID_IDENT);
	}

	private Token cOrByteString(LiteralKind kind, LiteralKind rawKind, LiteralKind singleQuoted) {
		int c1 = first(), c2 = second();
		if(c1 == '\'' && singleQuoted != null) {
			bump();
			boolean terminated = singleQuotedString();
			int suffixStart = positionWithinToken();
			if(terminated) {
				eatIdentifier();
			}
			Token token = Token.literal(singleQuoted, suffixStart);
			token.terminated = terminated;
			return token;
		}
		if(c1 == '"') {
			bump();
			boolean terminated = doubleQuotedString();
			int suffixStart = positionWithinToken();
			if(terminated) {
				eatIdentifier();
			}
			Token token = Token.literal(kind, suffixStart);
			token.terminated = terminated;
			return token;
		}
		if(c1 == 'r' && (c2 == '"' || c2 == '#')) {
			bump();
			boolean valid = rawDoubleQuotedString(2);
			int suffixStart = positionWithinToken();
			if(valid) {
				eatIdentifier();
			}
			Token token = Token.literal(rawKind, suffixStart);
			token.validRaw = valid;
			return token;
		}
		return identOrUnknownPrefix(false);
	}

	private Token number(int firstDigit) {
		if(firstDigit == '0') {
			//the base
			int c = first();
			if(c == 'b' || c == 'o') {
				bump();
				if(!eatDecimalDigits()) {
					return emptyInt();
				}
			}
			else if(c == 'x') {
				bump();
				if(!eatHexadecimalDigits()) {
					return emptyInt();
				}
			}
			else if((c >= '0' && c <= '9') || c == '_') {
				eatDecimalDigits();
			}
			else if(c != '.' && c != 'e' && c != 'E') {
				//just a 0
				return Token.literal(LiteralKind.INT, 0);
			}
		}
		else {
			eatDecimalDigits();
		}
		int c = first();
		//not greedy when the integer is followed by a field or method access or a range, i.e., 0..2 and 12.foo()
		if(c == '.' && second() != '.' && !isIdStart(second())) {
			bump();
			boolean emptyExponent = false;
			if(first() >= '0' && first() <= '9') {
				eatDecimalDigits();
				if(first() == 'e' || first() == 'E') {
					bump();
					emptyExponent = !eatFloatExponent();
				}
			}
			Token token = Token.literal(LiteralKind.FLOAT, 0);
			token.emptyExponent = emptyExponent;
			return token;
		}
		if(c == 'e' || c == 'E') {
			bump();
			Token token = Token.literal(LiteralKind.FLOAT, 0);
			token.emptyExponent = !eatFloatExponent();
			return token;
		}
		return Token.literal(LiteralKind.INT, 0);
	}

	private static Token emptyInt() {
		Token token = Token.literal(LiteralKind.INT, 0);
		token.emptyInt = true;
		return token;
	}

	private Token lifetimeOrChar() {
		boolean invalid = false;
		boolean canBeALifetime;
		if(second() == '\'') {
			//surely not a lifetime
			canBeALifetime = false;
		}
		else {
			//a character that can start an identifier can start a lifetime; a digit too, for a better error ('0 is an invalid lifetime)
			int c = first();
			invalid |= c >= '0' && c <= '9';
			invalid |= isEmoji(c);
			canBeALifetime = isIdStart(c) || invalid;
		}
		if(!canBeALifetime) {
			boolean terminated = singleQuotedString();
			int suffixStart = positionWithinToken();
			if(terminated) {
				eatIdentifier();
			}
			Token token = Token.literal(LiteralKind.CHAR, suffixStart);
			token.terminated = terminated;
			return token;
		}
		if(first() == 'r' && second() == '#' && isIdStart(third())) {
			bump();
			bump();
			bump();
			eatWhile(RustcLexer::isIdContinue);
			return new Token(TokenKind.RAW_LIFETIME);
		}
		//a lifetime or a character literal longer than 1
		boolean startsWithNumber = first() >= '0' && first() <= '9';
		//the first character can be a number, which cannot start an identifier, so it is skipped without checks
		bump();
		invalid |= identOrUnknownPrefix(invalid).kind == TokenKind.INVALID_IDENT;
		int c = first();
		if(c == '\'') {
			//a string in single quotes
			bump();
			return Token.literal(LiteralKind.CHAR, positionWithinToken());
		}
		if(c == '#' && !startsWithNumber) {
			return new Token(TokenKind.UNKNOWN_PREFIX_LIFETIME);
		}
		Token token = new Token(TokenKind.LIFETIME);
		token.startsWithNumber = invalid;
		return token;
	}

	private boolean singleQuotedString() {
		//a literal of one character
		if(second() == '\'' && first() != '\\') {
			bump();
			bump();
			return true;
		}
		while(true) {
			int c = first();
			if(c == '\'') {
				bump();
				return true;
			}
			else if(c == '/') {
				//probably the start of a comment, not part of the error
				break;
			}
			else if(c == '\n' && second() != '\'') {
				break;
			}
			else if(c == EOF_CHAR && isEof()) {
				break;
			}
			else if(c == '\\') {
				//an escaped character is one character
				bump();
				bump();
			}
			else {
				bump();
			}
		}
		return false;
	}

	/** Eats a string in double quotes, and returns whether it is terminated. */
	private boolean doubleQuotedString() {
		int c;
		while((c = bump()) >= 0) {
			if(c == '"') {
				return true;
			}
			if(c == '\\' && (first() == '\\' || first() == '"')) {
				bump();
			}
		}
		return false;
	}

	/** Eats a raw string, and returns whether it is valid (rustc_lexer returns the number of hashes or an error). */
	private boolean rawDoubleQuotedString(int prefixLength) {
		int hashes = rawStringUnvalidated();
		//only up to 255 # are allowed
		return hashes >= 0 && hashes <= 255;
	}

	private int rawStringUnvalidated() {
		int startHashes = 0;
		while(first() == '#') {
			startHashes++;
			bump();
		}
		if(bump() != '"') {
			//an invalid starter
			return -1;
		}
		while(true) {
			eatUntil('"');
			if(isEof()) {
				//no terminator
				return -1;
			}
			bump();
			//the closing hashes, but not more than the opening ones: r###"abcde"#### is a raw string and a #
			int endHashes = 0;
			while(first() == '#' && endHashes < startHashes) {
				endHashes++;
				bump();
			}
			if(endHashes == startHashes) {
				return startHashes;
			}
		}
	}

	private boolean eatDecimalDigits() {
		boolean hasDigits = false;
		while(true) {
			int c = first();
			if(c == '_') {
				bump();
			}
			else if(c >= '0' && c <= '9') {
				hasDigits = true;
				bump();
			}
			else {
				break;
			}
		}
		return hasDigits;
	}

	private boolean eatHexadecimalDigits() {
		boolean hasDigits = false;
		while(true) {
			int c = first();
			if(c == '_') {
				bump();
			}
			else if((c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F')) {
				hasDigits = true;
				bump();
			}
			else {
				break;
			}
		}
		return hasDigits;
	}

	/** Eats the exponent of a float, and returns whether it has a digit. */
	private boolean eatFloatExponent() {
		if(first() == '-' || first() == '+') {
			bump();
		}
		return eatDecimalDigits();
	}

	/** Eats an identifier, or the suffix of a literal; succeeds on _, which is not a valid identifier. */
	private void eatIdentifier() {
		if(!isIdStart(first())) {
			return;
		}
		bump();
		eatWhile(RustcLexer::isIdContinue);
	}

	/**
	 * The non-ASCII characters with the Unicode Emoji property (crate unicode-properties), as ranges of first and last code points.
	 * Generated with Character.isEmoji of JDK 25, since Java 17 does not have it.
	 */
	private static final int[] EMOJI = {
		0xA9, 0xA9, 0xAE, 0xAE, 0x203C, 0x203C, 0x2049, 0x2049, 0x2122, 0x2122, 0x2139, 0x2139,
		0x2194, 0x2199, 0x21A9, 0x21AA, 0x231A, 0x231B, 0x2328, 0x2328, 0x23CF, 0x23CF, 0x23E9, 0x23F3,
		0x23F8, 0x23FA, 0x24C2, 0x24C2, 0x25AA, 0x25AB, 0x25B6, 0x25B6, 0x25C0, 0x25C0, 0x25FB, 0x25FE,
		0x2600, 0x2604, 0x260E, 0x260E, 0x2611, 0x2611, 0x2614, 0x2615, 0x2618, 0x2618, 0x261D, 0x261D,
		0x2620, 0x2620, 0x2622, 0x2623, 0x2626, 0x2626, 0x262A, 0x262A, 0x262E, 0x262F, 0x2638, 0x263A,
		0x2640, 0x2640, 0x2642, 0x2642, 0x2648, 0x2653, 0x265F, 0x2660, 0x2663, 0x2663, 0x2665, 0x2666,
		0x2668, 0x2668, 0x267B, 0x267B, 0x267E, 0x267F, 0x2692, 0x2697, 0x2699, 0x2699, 0x269B, 0x269C,
		0x26A0, 0x26A1, 0x26A7, 0x26A7, 0x26AA, 0x26AB, 0x26B0, 0x26B1, 0x26BD, 0x26BE, 0x26C4, 0x26C5,
		0x26C8, 0x26C8, 0x26CE, 0x26CF, 0x26D1, 0x26D1, 0x26D3, 0x26D4, 0x26E9, 0x26EA, 0x26F0, 0x26F5,
		0x26F7, 0x26FA, 0x26FD, 0x26FD, 0x2702, 0x2702, 0x2705, 0x2705, 0x2708, 0x270D, 0x270F, 0x270F,
		0x2712, 0x2712, 0x2714, 0x2714, 0x2716, 0x2716, 0x271D, 0x271D, 0x2721, 0x2721, 0x2728, 0x2728,
		0x2733, 0x2734, 0x2744, 0x2744, 0x2747, 0x2747, 0x274C, 0x274C, 0x274E, 0x274E, 0x2753, 0x2755,
		0x2757, 0x2757, 0x2763, 0x2764, 0x2795, 0x2797, 0x27A1, 0x27A1, 0x27B0, 0x27B0, 0x27BF, 0x27BF,
		0x2934, 0x2935, 0x2B05, 0x2B07, 0x2B1B, 0x2B1C, 0x2B50, 0x2B50, 0x2B55, 0x2B55, 0x3030, 0x3030,
		0x303D, 0x303D, 0x3297, 0x3297, 0x3299, 0x3299, 0x1F004, 0x1F004, 0x1F0CF, 0x1F0CF, 0x1F170, 0x1F171,
		0x1F17E, 0x1F17F, 0x1F18E, 0x1F18E, 0x1F191, 0x1F19A, 0x1F1E6, 0x1F1FF, 0x1F201, 0x1F202, 0x1F21A, 0x1F21A,
		0x1F22F, 0x1F22F, 0x1F232, 0x1F23A, 0x1F250, 0x1F251, 0x1F300, 0x1F321, 0x1F324, 0x1F393, 0x1F396, 0x1F397,
		0x1F399, 0x1F39B, 0x1F39E, 0x1F3F0, 0x1F3F3, 0x1F3F5, 0x1F3F7, 0x1F4FD, 0x1F4FF, 0x1F53D, 0x1F549, 0x1F54E,
		0x1F550, 0x1F567, 0x1F56F, 0x1F570, 0x1F573, 0x1F57A, 0x1F587, 0x1F587, 0x1F58A, 0x1F58D, 0x1F590, 0x1F590,
		0x1F595, 0x1F596, 0x1F5A4, 0x1F5A5, 0x1F5A8, 0x1F5A8, 0x1F5B1, 0x1F5B2, 0x1F5BC, 0x1F5BC, 0x1F5C2, 0x1F5C4,
		0x1F5D1, 0x1F5D3, 0x1F5DC, 0x1F5DE, 0x1F5E1, 0x1F5E1, 0x1F5E3, 0x1F5E3, 0x1F5E8, 0x1F5E8, 0x1F5EF, 0x1F5EF,
		0x1F5F3, 0x1F5F3, 0x1F5FA, 0x1F64F, 0x1F680, 0x1F6C5, 0x1F6CB, 0x1F6D2, 0x1F6D5, 0x1F6D7, 0x1F6DC, 0x1F6E5,
		0x1F6E9, 0x1F6E9, 0x1F6EB, 0x1F6EC, 0x1F6F0, 0x1F6F0, 0x1F6F3, 0x1F6FC, 0x1F7E0, 0x1F7EB, 0x1F7F0, 0x1F7F0,
		0x1F90C, 0x1F93A, 0x1F93C, 0x1F945, 0x1F947, 0x1F9FF, 0x1FA70, 0x1FA7C, 0x1FA80, 0x1FA89, 0x1FA8F, 0x1FAC6,
		0x1FACE, 0x1FADC, 0x1FADF, 0x1FAE9, 0x1FAF0, 0x1FAF8
	};

	static boolean isEmoji(int c) {
		if(c < 0x80) {
			return false;
		}
		int index = Arrays.binarySearch(EMOJI, c);
		//an exact match is a first or last code point; otherwise the insertion point is odd inside a range
		return index >= 0 || (-index - 1) % 2 == 1;
	}
}
