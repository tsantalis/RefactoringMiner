package gr.uom.java.xmi;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.regex.Pattern;

import org.eclipse.cdt.core.dom.ast.IASTDeclaration;
import org.eclipse.cdt.core.dom.ast.IASTDeclarationListOwner;
import org.eclipse.cdt.core.dom.ast.IASTFileLocation;
import org.eclipse.cdt.core.dom.ast.IASTInitializerClause;
import org.eclipse.cdt.core.dom.ast.IASTStatement;
import org.eclipse.cdt.core.dom.ast.IASTBinaryExpression;
import org.eclipse.cdt.core.dom.ast.IASTDeclarator;
import org.eclipse.cdt.core.dom.ast.IASTExpression;
import org.eclipse.cdt.core.dom.ast.IASTInitializer;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTLinkageSpecification;
import org.eclipse.cdt.core.dom.ast.gnu.cpp.GPPLanguage;
import org.eclipse.cdt.core.dom.parser.IScannerExtensionConfiguration;
import org.eclipse.cdt.core.dom.parser.ISourceCodeParser;
import org.eclipse.cdt.core.dom.parser.cpp.GPPScannerExtensionConfiguration;
import org.eclipse.cdt.core.dom.parser.cpp.ICPPParserExtensionConfiguration;
import org.eclipse.cdt.core.index.IIndex;
import org.eclipse.cdt.core.parser.EndOfFileException;
import org.eclipse.cdt.core.parser.IInactiveCodeToken;
import org.eclipse.cdt.core.parser.IParserLogService;
import org.eclipse.cdt.core.parser.IParserSettings;
import org.eclipse.cdt.core.parser.IProblem;
import org.eclipse.cdt.core.parser.IScanner;
import org.eclipse.cdt.core.parser.IScannerInfo;
import org.eclipse.cdt.core.parser.IToken;
import org.eclipse.cdt.core.parser.OffsetLimitReachedException;
import org.eclipse.cdt.core.parser.ParserMode;
import org.eclipse.cdt.internal.core.dom.parser.ASTNode;
import org.eclipse.cdt.internal.core.dom.parser.AbstractGNUSourceCodeParser;
import org.eclipse.cdt.internal.core.dom.parser.BacktrackException;
import org.eclipse.cdt.internal.core.dom.parser.DeclarationOptions;
import org.eclipse.cdt.internal.core.dom.parser.cpp.GNUCPPSourceParser;
import org.eclipse.cdt.internal.core.parser.scanner.ILocationResolver;

//the GNU C++ language with the C++20 features of CDT, i.e., concepts and operator<=>, which CDT enables only when their feature-test macros are defined,
//with C++20 designated initializers in return statements and braced initializers, i.e., return {.x = 1, .y = 2}; and P p{.x = 1, .y = 2};
//and with the constraints of concepts and requires clauses as the standard defines them, i.e., concept C = sizeof(T) > 1; and requires C<T> int f();
public class CppLanguage extends GPPLanguage {
	private static final CppLanguage DEFAULT = new CppLanguage();
	private static final IScannerExtensionConfiguration CPP20_SCANNER_CONFIGURATION = new GPPScannerExtensionConfiguration() {
		{
			addMacro("__cpp_concepts", "201907L");
			addMacro("__cpp_impl_three_way_comparison", "201907L");
		}
	};

	public static CppLanguage getDefault() {
		return DEFAULT;
	}

	@Override
	protected IScannerExtensionConfiguration getScannerExtensionConfiguration(IScannerInfo info) {
		return CPP20_SCANNER_CONFIGURATION;
	}

	@Override
	protected ISourceCodeParser createParser(IScanner scanner, ParserMode parserMode, IParserLogService logService, IIndex index) {
		return new Parser(scanner, parserMode, logService, getParserExtensionConfiguration(), index);
	}

	@Override
	protected ISourceCodeParser createParser(IScanner scanner, ParserMode parserMode, IParserLogService logService, IIndex index, int options, IParserSettings settings) {
		Parser parser = new Parser(scanner, parserMode, logService, getParserExtensionConfiguration(), index);
		if(settings != null) {
			int maximumTrivialExpressions = settings.getMaximumTrivialExpressionsInAggregateInitializers();
			if(maximumTrivialExpressions >= 0 && (options & OPTION_SKIP_TRIVIAL_EXPRESSIONS_IN_AGGREGATE_INITIALIZERS) != 0) {
				parser.setMaximumTrivialExpressionsInAggregateInitializers(maximumTrivialExpressions);
			}
		}
		return parser;
	}

	private static class Parser extends GNUCPPSourceParser {
		private static final Method BRACED_INIT_LIST;
		private static final Method LOOKAHEAD_TOKEN;
		private static final Method ADD_DECLARATION;
		//an opening brace whose conditional branch ends right after it, i.e., { #endif of #ifdef __cplusplus extern "C" { #endif
		private static final Pattern BRACE_BEFORE_ENDIF = Pattern.compile("\\{(?:\\s|/\\*.*?\\*/|//[^\\n]*)*#\\s*endif\\b", Pattern.DOTALL);
		static {
			try {
				BRACED_INIT_LIST = GNUCPPSourceParser.class.getDeclaredMethod("bracedInitList", boolean.class, boolean.class);
				BRACED_INIT_LIST.setAccessible(true);
				LOOKAHEAD_TOKEN = AbstractGNUSourceCodeParser.class.getDeclaredMethod("lookaheadToken", int.class, boolean.class);
				LOOKAHEAD_TOKEN.setAccessible(true);
				ADD_DECLARATION = AbstractGNUSourceCodeParser.class.getDeclaredMethod("addDeclaration", IASTDeclarationListOwner.class, IASTDeclaration.class, boolean.class);
				ADD_DECLARATION.setAccessible(true);
			} catch (NoSuchMethodException e) {
				throw new IllegalStateException(e);
			}
		}

		private Parser(IScanner scanner, ParserMode parserMode, IParserLogService logService, ICPPParserExtensionConfiguration config, IIndex index) {
			super(scanner, parserMode, logService, config, index);
		}

		//the same as GNUCPPSourceParser.parseReturnStatement, except that the braced initializer list allows designators
		@Override
		protected IASTStatement parseReturnStatement() throws EndOfFileException, BacktrackException {
			final int offset = consume(IToken.t_return).getOffset();
			IASTInitializerClause expr = null;
			final int lt1 = LT(1);
			if (lt1 == IToken.tLBRACE) {
				expr = bracedInitList(true, designatedInitializerList());
			} else if (lt1 != IToken.tSEMI) {
				expr = expression();
			}
			final int endOffset = consumeOrEOC(IToken.tSEMI).getEndOffset();
			return setRange(getNodeFactory().newReturnStatement(expr), offset, endOffset);
		}

		//the same as GNUCPPSourceParser.optionalInitializer, except that the braced initializer allows designators, i.e., P p{.x = 1};
		@Override
		protected IASTInitializer optionalInitializer(IASTDeclarator declarator, DeclarationOptions options) throws EndOfFileException, BacktrackException {
			if (options.fAllowBracedInitializer && LTcatchEOF(1) == IToken.tLBRACE && designatedInitializerList()) {
				return (IASTInitializer) bracedInitList(false, true);
			}
			return super.optionalInitializer(declarator, options);
		}

		//a C++20 braced initializer list is designated when its first clause is, since its clauses are either all designated or none,
		//and its designators are only fields, i.e., {.x = 1}, while the GNU array designators of CDT would take the lambda in {[a](int b) { ... }} for one
		private boolean designatedInitializerList() {
			return LTcatchEOF(1) == IToken.tLBRACE && LTcatchEOF(2) == IToken.tDOT;
		}

		//the constraint of a concept is a logical-or-expression, i.e., concept C = sizeof(T) > 1;, while CDT allows only the primary expressions of requires clauses
		@Override
		protected IASTExpression constraintExpression() throws EndOfFileException, BacktrackException {
			if (LTcatchEOF(1) == IToken.t_requires) {
				return super.constraintExpression();
			}
			return constantExpression();
		}

		//a requires clause is a conjunction or disjunction of primary expressions, i.e., C<T> in requires C<T> int f();,
		//which CDT parses as an expression continuing into the declaration, i.e., C < T > int(...)
		@Override
		protected IASTExpression requiresClause() throws EndOfFileException, BacktrackException {
			if (LTcatchEOF(1) != IToken.t_requires) {
				return null;
			}
			consume();
			IASTExpression disjunction = constraintConjunction();
			while (LT(1) == IToken.tOR) {
				consume();
				IASTExpression conjunction = constraintConjunction();
				disjunction = buildBinaryExpression(IASTBinaryExpression.op_logicalOr, disjunction, conjunction, calculateEndOffset(conjunction));
			}
			return disjunction;
		}

		private IASTExpression constraintConjunction() throws EndOfFileException, BacktrackException {
			IASTExpression conjunction = primaryExpression(CastExprCtx.eNotInBExpr, null);
			while (LT(1) == IToken.tAND) {
				consume();
				IASTExpression primary = primaryExpression(CastExprCtx.eNotInBExpr, null);
				conjunction = buildBinaryExpression(IASTBinaryExpression.op_logicalAnd, conjunction, primary, calculateEndOffset(primary));
			}
			return conjunction;
		}

		//the same as AbstractGNUSourceCodeParser.skipOverCompoundStatement, except that the braces of a body in a branch that is not taken are counted
		//only in the first branch of the conditional groups inside it, as the preprocessor takes it when their conditions hold, instead of in all their branches,
		//i.e., else if((lib == ERR_LIB_SSL) && #ifndef HAVE_BORINGSSL_LIKE (reason == SSL_R_ECH_REQUIRED)) { #else (reason == SSL_R_ECH_REJECTED)) { #endif
		//in ossl_connect_step2 of curl lib/vtls/openssl.c, all inside #ifdef USE_OPENSSL, whose two opening braces made the body continue to the end of the file
		@Override
		protected IToken skipOverCompoundStatement(boolean hasSkippedNodes) throws BacktrackException, EndOfFileException {
			if (isActiveCode()) {
				return super.skipOverCompoundStatement(hasSkippedNodes);
			}
			if (hasSkippedNodes) {
				getTranslationUnit().setHasNodesOmitted(true);
			}
			final int codeBranchNesting = getCodeBranchNesting();
			IToken result = consume(IToken.tLBRACE);
			int depth = 1;
			//the nesting of the group whose next branches are skipped, or 0 when the tokens are counted
			int skippedNesting = 0;
			while (depth > 0) {
				//the boundaries between the branches before the next token, which acceptInactiveCodeBoundary consumes together
				for (int i = 1; ; i++) {
					IToken token = lookaheadToken(i);
					if (!(token instanceof IInactiveCodeToken boundary)) {
						break;
					}
					if (skippedNesting > 0 && boundary.getNewNesting() < skippedNesting) {
						skippedNesting = 0;
					}
					if (skippedNesting == 0 && boundary.getOldNesting() == boundary.getNewNesting() && boundary.getNewNesting() > codeBranchNesting) {
						skippedNesting = boundary.getNewNesting();
					}
				}
				IToken next = lookaheadToken(1);
				if (next instanceof IInactiveCodeToken && !acceptInactiveCodeBoundary(codeBranchNesting)) {
					throw new EndOfFileException(next.getOffset(), true);
				}
				result = consume();
				if (result.getType() == IToken.tEOC) {
					throw new EndOfFileException(result.getOffset());
				}
				if (skippedNesting == 0) {
					if (result.getType() == IToken.tLBRACE) {
						depth++;
					}
					else if (result.getType() == IToken.tRBRACE) {
						depth--;
					}
				}
			}
			return result;
		}

		//the same as GNUCPPSourceParser.linkageSpecification with AbstractGNUSourceCodeParser.declarationListInBraces, except that the braces of extern "C"
		//in their own conditional branches, i.e., #ifdef __cplusplus extern "C" { #endif ... #ifdef __cplusplus } #endif, enclose the code at the nesting of the branches
		//outside them, as their branch ends right after the opening brace, so that the branches not taken of the groups inside them are parsed,
		//i.e., the prototypes in #else /* Z_SOLO */ of zlib.h, which CDT took for the sibling branches of #ifdef __cplusplus, and skipped
		@Override
		protected ICPPASTLinkageSpecification linkageSpecification() throws EndOfFileException, BacktrackException {
			if (LT(1) != IToken.t_extern || LT(2) != IToken.tSTRING || LT(3) != IToken.tLBRACE || !braceBeforeEndif(LA(3))) {
				return super.linkageSpecification();
			}
			final int offset = consume().getOffset();
			ICPPASTLinkageSpecification linkage = getNodeFactory().newLinkageSpecification(consume().getImage());
			final int codeBranchNesting = getCodeBranchNesting() - 1;
			consume(IToken.tLBRACE);
			declarationList(linkage, DeclarationOptions.GLOBAL, codeBranchNesting);
			final int lt1 = LTcatchEOF(1);
			if (lt1 == IToken.tRBRACE) {
				setRange(linkage, offset, consume().getEndOffset());
				return linkage;
			}
			final int endOffset = getEndOffset();
			setRange(linkage, offset, endOffset);
			if (lt1 != IToken.tEOC) {
				throwBacktrack(createProblem(IProblem.SYNTAX_ERROR, endOffset, 0), linkage);
			}
			return linkage;
		}

		private boolean braceBeforeEndif(IToken brace) {
			try {
				ILocationResolver resolver = scanner.getLocationResolver();
				//the text after the brace, whose length is reduced near the end of the file, where the resolver gives no text
				for (int length = 256; length > 0; length /= 2) {
					IASTFileLocation location = resolver.getMappedFileLocation(brace.getOffset(), length);
					char[] text = location != null ? resolver.getUnpreprocessedSignature(location) : null;
					if (text != null && text.length > 0) {
						return BRACE_BEFORE_ENDIF.matcher(new String(text)).lookingAt();
					}
				}
				return false;
			} catch (RuntimeException e) {
				return false;
			}
		}

		//the same as AbstractGNUSourceCodeParser.declarationList up to the closing brace
		private void declarationList(IASTDeclarationListOwner owner, DeclarationOptions options, int codeBranchNesting) {
			final boolean wasActive = isActiveCode();
			while (true) {
				if (!acceptInactiveCodeBoundary(codeBranchNesting)) {
					if (!wasActive) {
						return;
					}
					try {
						skipInactiveCode();
					} catch (OffsetLimitReachedException e) {
						return;
					}
					codeBranchNesting = Math.min(getCodeBranchNesting() + 1, codeBranchNesting);
					continue;
				}
				final boolean active = isActiveCode();
				IToken next = LAcatchEOF(1);
				if (next == null || next.getType() == IToken.tEOC || (next.getType() == IToken.tRBRACE && active == wasActive)) {
					return;
				}
				final int offset = next.getOffset();
				declarationMark = next;
				try {
					IASTDeclaration declaration = declaration(options);
					if (((ASTNode) declaration).getLength() == 0 && LTcatchEOF(1) != IToken.tEOC) {
						declaration = skipProblemDeclaration(offset);
					}
					addDeclaration(owner, declaration, active);
				} catch (BacktrackException backtrack) {
					for (IASTDeclaration declaration : problemDeclaration(offset, backtrack, options)) {
						addDeclaration(owner, declaration, active);
					}
				} catch (EndOfFileException eof) {
					addDeclaration(owner, skipProblemDeclaration(offset), active);
					if (!eof.endsInactiveCode()) {
						return;
					}
				} finally {
					declarationMark = null;
				}
			}
		}

		private void addDeclaration(IASTDeclarationListOwner owner, IASTDeclaration declaration, boolean active) {
			try {
				ADD_DECLARATION.invoke(this, owner, declaration, active);
			} catch (InvocationTargetException e) {
				throw new IllegalStateException(e.getCause());
			} catch (IllegalAccessException e) {
				throw new IllegalStateException(e);
			}
		}

		private IToken lookaheadToken(int i) throws EndOfFileException {
			try {
				return (IToken) LOOKAHEAD_TOKEN.invoke(this, i, false);
			} catch (InvocationTargetException e) {
				if (e.getCause() instanceof EndOfFileException eof)
					throw eof;
				throw new IllegalStateException(e.getCause());
			} catch (IllegalAccessException e) {
				throw new IllegalStateException(e);
			}
		}

		private IASTInitializerClause bracedInitList(boolean allowSkipping, boolean allowDesignators) throws EndOfFileException, BacktrackException {
			try {
				return (IASTInitializerClause) BRACED_INIT_LIST.invoke(this, allowSkipping, allowDesignators);
			} catch (InvocationTargetException e) {
				if (e.getCause() instanceof EndOfFileException eof)
					throw eof;
				if (e.getCause() instanceof BacktrackException backtrack)
					throw backtrack;
				throw new IllegalStateException(e.getCause());
			} catch (IllegalAccessException e) {
				throw new IllegalStateException(e);
			}
		}
	}
}
