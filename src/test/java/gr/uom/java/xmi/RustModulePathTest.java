package gr.uom.java.xmi;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

public class RustModulePathTest {

	private static void assertPackage(String expected, String filePath) {
		assertEquals(expected, RustModulePath.of(filePath).getPackageName(), filePath);
	}

	@Test
	public void crateAtTheRootOfTheRepository() {
		assertPackage("", "src/lib.rs");
		assertPackage("main", "src/main.rs");
		assertPackage("searcher", "src/searcher.rs");
		assertPackage("searcher.glue", "src/searcher/glue.rs");
		assertPackage("searcher", "src/searcher/mod.rs");
	}

	@Test
	public void crateInAFolder() {
		assertPackage("hir", "crates/hir/src/lib.rs");
		//a package with a library and a binary
		assertPackage("proc_macro_srv_cli", "crates/proc-macro-srv-cli/src/lib.rs");
		assertPackage("proc_macro_srv_cli.main", "crates/proc-macro-srv-cli/src/main.rs");
		assertPackage("hir.semantics.source_to_def", "crates/hir/src/semantics/source_to_def.rs");
		assertPackage("tokio_util", "tokio-util/src/lib.rs");
		assertPackage("tokio_util.codec", "tokio-util/src/codec/mod.rs");
		//a module named tests below src
		assertPackage("hir_ty.tests.simple", "crates/hir-ty/src/tests/simple.rs");
	}

	@Test
	public void otherTargets() {
		assertPackage("bin.rg", "src/bin/rg.rs");
		assertPackage("bin.rg", "src/bin/rg/main.rs");
		assertPackage("bin.rg.flags", "src/bin/rg/flags.rs");
		assertPackage("tests.feature", "tests/feature.rs");
		assertPackage("tests.util", "tests/util/mod.rs");
		assertPackage("tokio.tests.io_read", "tokio/tests/io_read.rs");
		assertPackage("benches.bench", "benches/bench.rs");
		assertPackage("clap.examples.git", "clap/examples/git.rs");
		assertPackage("build", "build.rs");
		assertPackage("serde.build", "serde/build.rs");
	}
}
