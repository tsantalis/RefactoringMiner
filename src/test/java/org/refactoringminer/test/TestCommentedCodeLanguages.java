package org.refactoringminer.test;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.refactoringminer.rm1.GitHistoryRefactoringMinerImpl;

import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.UMLComment;
import gr.uom.java.xmi.UMLModel;
import gr.uom.java.xmi.UMLOperation;
import gr.uom.java.xmi.decomposition.UMLOperationBodyMapper;
import gr.uom.java.xmi.diff.UMLClassBaseDiff;

//commented code is detected for all the languages, each parsed by the parser of its language (PR #1233)
public class TestCommentedCodeLanguages {
	//JSDoc from third-culture-software/bhima server/lib/errors/NotFound.js, which made the statement recovery of JDT throw IllegalArgumentException (negative length)
	private static final String JSDOC = """
			/**
			 * @class NotFound
			 *
			 * @description
			 * A custom error to wrap the 404 HTTP status code within the server.  This
			 * should only be thrown in a context where it can be caught by ExpressJS's
			 * {@link http://expressjs.com/en/guide/routing.html|next()} function and
			 * returned to the client.
			 *
			 * @param {String} description - a custom description to be sent to the client
			 *
			 * @example
			 * // import the error into a controller
			 * const NotFound = require('lib/errors/NotFound');
			 *
			 * // use by directly throwing ...
			 * throw new NotFound('An authentication error occurred!');
			 *
			 * // or by calling next in the server context
			 * next(new NotFound('Some description...'));
			 *
			 * // or by combining both in a promise chain!
			 * Promise.then(() => {
			 *   throw new NotFound('This will be caught in Promise.catch()');
			 * })
			 * .catch(next);
			 *
			 * @requires util
			 */""";

	@Test
	public void testCodeStatementAllLanguages() {
		assertEquals(Optional.of("x=y;\n"), comment("A.java", "// x = y;", CodeElementType.LINE_COMMENT).getCodeStatement());
		assertEquals(Optional.of("x=y\n"), comment("a.py", "# x = y", CodeElementType.LINE_COMMENT).getCodeStatement());
		assertEquals(Optional.of("x = y\n"), comment("a.kt", "// x = y;", CodeElementType.LINE_COMMENT).getCodeStatement());
		for(String filePath : List.of("a.ts", "a.tsx", "a.js", "a.c", "a.cpp", "a.h", "a.cs", "a.rs")) {
			assertEquals(Optional.of("x = y;\n"), comment(filePath, "// x = y;", CodeElementType.LINE_COMMENT).getCodeStatement(), filePath);
		}
		//not code
		for(String filePath : List.of("a.ts", "a.js", "a.kt", "a.c", "a.cpp", "a.h", "a.cs", "a.rs")) {
			assertEquals(Optional.empty(), comment(filePath, "// this may be a short option (single char),", CodeElementType.LINE_COMMENT).getCodeStatement(), filePath);
		}
	}

	@Test
	public void testCommentedOperations() {
		assertEquals(List.of("close"), names(UMLComment.commentedOperations("A.java", "public void close() {\n  socket.close();\n}\n")));
		assertEquals(List.of("counts"), names(UMLComment.commentedOperations("A.java", "Map<String, Integer> counts() {\n  return map;\n}\n")));
		assertEquals(List.of("close"), names(UMLComment.commentedOperations("a.py", "def close(self):\n    self.socket.close()\n")));
		//a method is parsed in a class
		assertEquals(List.of("getLoss"), names(UMLComment.commentedOperations("a.ts", "getLoss(): number {\n  return this.loss;\n}\n")));
		assertEquals(List.of("close"), names(UMLComment.commentedOperations("a.js", "function close() {\n  socket.close();\n}\n")));
		assertEquals(List.of("close"), names(UMLComment.commentedOperations("a.kt", "override fun close() {\n  socket.close()\n}\n")));
		assertEquals(List.of("Close"), names(UMLComment.commentedOperations("a.cpp", "void Close() {\n  socket_.Close();\n}\n")));
		assertEquals(List.of("Close"), names(UMLComment.commentedOperations("a.cs", "public void Close() {\n  socket.Close();\n}\n")));
		assertEquals(List.of("close"), names(UMLComment.commentedOperations("a.rs", "fn close() {\n  flush();\n}\n")));
		//a method with self is parsed without its impl
		assertEquals(List.of("close"), names(UMLComment.commentedOperations("a.rs", "pub fn close(&mut self) -> io::Result<()> {\n  self.socket.flush()?;\n  self.socket.close()\n}\n")));
		//not code
		assertEquals(List.of(), names(UMLComment.commentedOperations("A.java", "this is not code at all")));
	}

	private static List<String> names(List<UMLOperation> operations) {
		return operations.stream().map(UMLOperation::getName).toList();
	}

	@Test
	public void testJsDocDoesNotCrashJavaParser() {
		assertEquals(Optional.empty(), comment("server/lib/errors/NotFound.js", JSDOC, CodeElementType.BLOCK_COMMENT).getCodeStatement());
		//the same comment within a Java method body
		assertEquals(Optional.empty(), comment("NotFound.java", JSDOC, CodeElementType.BLOCK_COMMENT).getCodeStatement());
	}

	@Test
	public void testTypeScriptCodeStatement() {
		assertEquals(Optional.of("this.status = 400;\n"), UMLComment.typeScriptCodeStatement("a.js", "this.status = 400;"));
		assertEquals(Optional.of("this.status = 400;\n"), comment("a.js", "// this.status = 400;", CodeElementType.LINE_COMMENT).getCodeStatement());
		assertEquals(Optional.of("const x: number = await f(a, b);\n"), UMLComment.typeScriptCodeStatement("a.ts", "const x: number = await f(a, b);"));
		assertEquals(Optional.of("return <div>{x}</div>;\n"), UMLComment.typeScriptCodeStatement("a.tsx", "return <div>{x}</div>;"));
		//not code, several statements, unbalanced braces
		assertEquals(Optional.empty(), UMLComment.typeScriptCodeStatement("a.js", "TODO remove this when the server is fixed"));
		assertEquals(Optional.empty(), UMLComment.typeScriptCodeStatement("a.js", "a = 1; b = 2;"));
		assertEquals(Optional.empty(), UMLComment.typeScriptCodeStatement("a.js", "} function g() {"));
		assertEquals(Optional.empty(), UMLComment.typeScriptCodeStatement("a.js", "if (x) {"));
	}

	@Test
	public void testCSharpCodeStatement() {
		assertEquals(Optional.of("socket.Close();\n"), comment("a.cs", "// socket.Close();", CodeElementType.LINE_COMMENT).getCodeStatement());
		assertEquals(Optional.of("await Task.Delay(1);\n"), UMLComment.cSharpCodeStatement("a.cs", "await Task.Delay(1);"));
		assertEquals(Optional.of("var list = new List<int>();\n"), UMLComment.cSharpCodeStatement("a.cs", "var list = new List<int>();"));
		//not code, several statements, unbalanced braces
		assertEquals(Optional.empty(), UMLComment.cSharpCodeStatement("a.cs", "TODO remove this when the server is fixed"));
		assertEquals(Optional.empty(), UMLComment.cSharpCodeStatement("a.cs", "a = 1; b = 2;"));
		assertEquals(Optional.empty(), UMLComment.cSharpCodeStatement("a.cs", "if (x) {"));
		//a documentation comment is never code
		assertEquals(Optional.empty(), comment("a.cs", "/// socket.Close();", CodeElementType.LINE_COMMENT).getCodeStatement());
		assertEquals(Optional.of("socket.Close();\n"), comment("a.cs", "//// socket.Close();", CodeElementType.LINE_COMMENT).getCodeStatement());
	}

	private static final String CS_STATEMENT = """
			public class Server
			{
			    public int Configure(Options opts)
			    {
			        var mode = opts.Mode;
			        this.status = 400;
			        return mode;
			    }
			}
			""";

	private static final String CS_COMMENTED = """
			public class Server
			{
			    public int Configure(Options opts)
			    {
			        var mode = opts.Mode;
			        // this.status = 400;
			        return mode;
			    }
			}
			""";

	@Test
	public void testCSharpStatementCommentedAndUncommented() throws Exception {
		UMLModel withStatement = GitHistoryRefactoringMinerImpl.createModel(Map.of("src/Server.cs", CS_STATEMENT), Set.of("src"));
		UMLModel withComment = GitHistoryRefactoringMinerImpl.createModel(Map.of("src/Server.cs", CS_COMMENTED), Set.of("src"));
		UMLOperationBodyMapper commented = mapper(withStatement, withComment, "Configure");
		assertEquals(1, commented.getCommentedCode().size());
		assertEquals("this.status = 400;\n", commented.getCommentedCode().iterator().next().getLeft().getString());
		UMLOperationBodyMapper uncommented = mapper(withComment, withStatement, "Configure");
		assertEquals(1, uncommented.getUnCommentedCode().size());
		assertEquals("this.status = 400;\n", uncommented.getUnCommentedCode().iterator().next().getRight().getString());
	}

	private static final String CS_METHOD = """
			public class Server
			{
			    private Socket socket;

			    public void Close()
			    {
			        socket.Flush();
			        socket.Close();
			    }
			}
			""";

	private static final String CS_METHOD_COMMENTED = """
			public class Server
			{
			    private Socket socket;

			    //public void Close()
			    //{
			    //    socket.Flush();
			    //    socket.Close();
			    //}

			    public void Shutdown()
			    {
			        socket.Flush();
			        socket.Close();
			    }
			}
			""";

	//a removed method commented out in the next version is not renamed to an added method with the same body
	@Test
	public void testCSharpCommentedOutMethodIsNotRenamed() throws Exception {
		UMLModel withMethod = GitHistoryRefactoringMinerImpl.createModel(Map.of("src/Server.cs", CS_METHOD), Set.of("src"));
		UMLModel withComment = GitHistoryRefactoringMinerImpl.createModel(Map.of("src/Server.cs", CS_METHOD_COMMENTED), Set.of("src"));
		assertEquals(List.of(), withMethod.diff(withComment).getRefactorings().stream().map(Object::toString).toList());
	}

	@Test
	public void testRustCodeStatement() {
		assertEquals(Optional.of("self.flush()?;\n"), comment("a.rs", "// self.flush()?;", CodeElementType.LINE_COMMENT).getCodeStatement());
		assertEquals(Optional.of("self.flush()?;\n"), comment("a.rs", "/* self.flush()?; */", CodeElementType.BLOCK_COMMENT).getCodeStatement());
		assertEquals(Optional.of("task.await;\n"), UMLComment.rustCodeStatement("a.rs", "task.await;"));
		assertEquals(Optional.of("println!(\"{}\", x);\n"), UMLComment.rustCodeStatement("a.rs", "println!(\"{}\", x);"));
		//not code, several statements, unbalanced braces
		assertEquals(Optional.empty(), UMLComment.rustCodeStatement("a.rs", "TODO remove this when the server is fixed"));
		assertEquals(Optional.empty(), UMLComment.rustCodeStatement("a.rs", "a = 1; b = 2;"));
		assertEquals(Optional.empty(), UMLComment.rustCodeStatement("a.rs", "if x {"));
		//a documentation comment is never code
		for(String text : List.of("/// self.flush()?;", "//! self.flush()?;")) {
			assertEquals(Optional.empty(), comment("a.rs", text, CodeElementType.LINE_COMMENT).getCodeStatement(), text);
		}
		for(String text : List.of("/** self.flush()?; */", "/*! self.flush()?; */")) {
			assertEquals(Optional.empty(), comment("a.rs", text, CodeElementType.BLOCK_COMMENT).getCodeStatement(), text);
		}
		assertEquals(Optional.of("self.flush()?;\n"), comment("a.rs", "//// self.flush()?;", CodeElementType.LINE_COMMENT).getCodeStatement());
	}

	private static final String RUST_STATEMENT = """
			impl Server {
			    fn configure(&mut self, opts: &Options) -> Mode {
			        let mode = opts.mode();
			        self.status = 400;
			        mode
			    }
			}
			""";

	private static final String RUST_COMMENTED = """
			impl Server {
			    fn configure(&mut self, opts: &Options) -> Mode {
			        let mode = opts.mode();
			        // self.status = 400;
			        mode
			    }
			}
			""";

	@Test
	public void testRustStatementCommentedAndUncommented() throws Exception {
		UMLModel withStatement = GitHistoryRefactoringMinerImpl.createModel(Map.of("src/server.rs", RUST_STATEMENT), Set.of("src"));
		UMLModel withComment = GitHistoryRefactoringMinerImpl.createModel(Map.of("src/server.rs", RUST_COMMENTED), Set.of("src"));
		UMLOperationBodyMapper commented = mapper(withStatement, withComment, "configure");
		assertEquals(1, commented.getCommentedCode().size());
		assertEquals("self.status = 400;\n", commented.getCommentedCode().iterator().next().getLeft().getString());
		UMLOperationBodyMapper uncommented = mapper(withComment, withStatement, "configure");
		assertEquals(1, uncommented.getUnCommentedCode().size());
		assertEquals("self.status = 400;\n", uncommented.getUnCommentedCode().iterator().next().getRight().getString());
	}

	private static final String RUST_METHOD = """
			struct Server {
			    socket: Socket,
			}

			impl Server {
			    pub fn close(&mut self) -> Result<()> {
			        self.socket.flush()?;
			        self.socket.close()
			    }
			}
			""";

	private static final String RUST_METHOD_COMMENTED = """
			struct Server {
			    socket: Socket,
			}

			impl Server {
			    // pub fn close(&mut self) -> Result<()> {
			    //     self.socket.flush()?;
			    //     self.socket.close()
			    // }

			    pub fn shutdown(&mut self) -> Result<()> {
			        self.socket.flush()?;
			        self.socket.close()
			    }
			}
			""";

	@Test
	public void testRustCommentedOutMethodIsNotRenamed() throws Exception {
		UMLModel withMethod = GitHistoryRefactoringMinerImpl.createModel(Map.of("src/server.rs", RUST_METHOD), Set.of("src"));
		UMLModel withComment = GitHistoryRefactoringMinerImpl.createModel(Map.of("src/server.rs", RUST_METHOD_COMMENTED), Set.of("src"));
		assertEquals(List.of(), withMethod.diff(withComment).getRefactorings().stream().map(Object::toString).toList());
	}

	private static final String JS_STATEMENT = """
			function configure(opts) {
			  const mode = opts.mode;
			  this.status = 400;
			  return mode;
			}
			""";

	private static final String JS_COMMENTED = """
			function configure(opts) {
			  const mode = opts.mode;
			  // this.status = 400;
			  return mode;
			}
			""";

	@Test
	public void testJavaScriptStatementCommentedAndUncommented() throws Exception {
		UMLModel withStatement = GitHistoryRefactoringMinerImpl.createModel(Map.of("src/app.js", JS_STATEMENT), Set.of("src"));
		UMLModel withComment = GitHistoryRefactoringMinerImpl.createModel(Map.of("src/app.js", JS_COMMENTED), Set.of("src"));
		UMLOperationBodyMapper commented = mapper(withStatement, withComment, "configure");
		assertEquals(1, commented.getCommentedCode().size());
		assertEquals("this.status = 400;\n", commented.getCommentedCode().iterator().next().getLeft().getString());
		UMLOperationBodyMapper uncommented = mapper(withComment, withStatement, "configure");
		assertEquals(1, uncommented.getUnCommentedCode().size());
		assertEquals("this.status = 400;\n", uncommented.getUnCommentedCode().iterator().next().getRight().getString());
	}

	private static UMLOperationBodyMapper mapper(UMLModel parent, UMLModel child, String name) throws Exception {
		List<UMLOperationBodyMapper> mappers = parent.diff(child).getCommonClassDiffList().stream()
				.map(UMLClassBaseDiff::getOperationBodyMapperList)
				.flatMap(List::stream)
				.filter(m -> m.getContainer1().getName().equals(name))
				.toList();
		assertEquals(1, mappers.size());
		return mappers.get(0);
	}

	private static UMLComment comment(String filePath, String text, CodeElementType type) {
		return new UMLComment(text, new LocationInfo("", filePath, 0, text.length(), text.length(), type, text));
	}
}
