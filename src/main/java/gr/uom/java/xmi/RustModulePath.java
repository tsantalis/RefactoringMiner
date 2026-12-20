package gr.uom.java.xmi;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The package of a Rust file: its crate name and module path, from the Cargo layout of its path (decision D4 of the Rust model spike).
 * Cargo.toml is not among the files of a commit, so the crate is found from the folders:
 * <ul>
 * <li>the crate folder is the parent of the leftmost src folder, i.e., crates/hir in crates/hir/src/a/b.rs, or else of the leftmost
 * tests, benches or examples folder, i.e., crates/hir in crates/hir/tests/x.rs;</li>
 * <li>the crate name is the name of the crate folder with - as _, as Cargo names crates, i.e., tokio_util for tokio-util; a crate at the
 * root of the repository has no name;</li>
 * <li>the module path is the path below src, or below the crate folder for the other targets, without the extension:
 * lib.rs at the top of src is the crate root, a mod.rs file is the module of its folder, and main.rs is the module of its
 * folder in a binary target, i.e., a.b for src/a/b.rs and src/a/b/mod.rs, bin.x for src/bin/x.rs and src/bin/x/main.rs,
 * tests.common for tests/common/mod.rs; src/main.rs, the root of the default binary, is the module main, so that it does not share
 * the package of a lib.rs next to it, which a single path cannot tell;</li>
 * <li>a file outside these folders is a module named by its path.</li>
 * </ul>
 * The package is the crate name and the module path joined with dots, i.e., hir.a.b.
 */
public class RustModulePath {
	private final String crateName;
	private final List<String> modulePath;

	private RustModulePath(String crateName, List<String> modulePath) {
		this.crateName = crateName;
		this.modulePath = modulePath;
	}

	public static RustModulePath of(String filePath) {
		List<String> segments = new ArrayList<>(Arrays.asList(filePath.split("/")));
		String fileName = segments.remove(segments.size() - 1);
		String stem = fileName.endsWith(".rs") ? fileName.substring(0, fileName.length() - 3) : fileName;
		int crateFolder = segments.indexOf("src");
		boolean inSrc = crateFolder >= 0;
		if (!inSrc) {
			for (int i = 0; i < segments.size(); i++) {
				String segment = segments.get(i);
				if (segment.equals("tests") || segment.equals("benches") || segment.equals("examples")) {
					crateFolder = i;
					break;
				}
			}
		}
		String crateName = crateFolder > 0 ? segments.get(crateFolder - 1).replace('-', '_') : "";
		List<String> modulePath = new ArrayList<>(crateFolder >= 0 ? segments.subList(inSrc ? crateFolder + 1 : crateFolder, segments.size()) : segments);
		boolean crateRoot = inSrc && modulePath.isEmpty() && stem.equals("lib");
		//src/bin/x/main.rs is the binary x
		boolean binaryRoot = inSrc && stem.equals("main") && modulePath.size() == 2 && modulePath.get(0).equals("bin");
		//a mod.rs file is the module of its folder
		if (!stem.equals("mod") && !crateRoot && !binaryRoot) {
			modulePath.add(stem);
		}
		return new RustModulePath(crateName, modulePath);
	}

	public String getCrateName() {
		return crateName;
	}

	public List<String> getModulePath() {
		return modulePath;
	}

	/** The package of the file, i.e., hir.a.b; empty for the root of a crate at the root of the repository. */
	public String getPackageName() {
		List<String> parts = new ArrayList<>();
		if (!crateName.isEmpty()) {
			parts.add(crateName);
		}
		parts.addAll(modulePath);
		return String.join(".", parts);
	}

	@Override
	public String toString() {
		return getPackageName();
	}
}
