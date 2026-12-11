package org.refactoringminer.test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.refactoringminer.api.Refactoring;
import org.refactoringminer.rm1.GitHistoryRefactoringMinerImpl;

import gr.uom.java.xmi.UMLModel;

//the arguments added to the call of a variable holding a function are not split from the variable, i.e., callback(); -> resolve(snapshot);
//was a split of callback into resolve and snapshot, whose check for a variable renamed with the same initializer threw IndexOutOfBoundsException
//on the lambda parameter callback (webpack 07d61d99, PR #1258)
public class TestSplitVariableOfInvokedVariable {
	private static final String BEFORE = """
			class Plugin {
				apply(compiler) {
					const definePlugin = new DefinePlugin({});
					let fileDependenciesCache;
					compiler.hooks.beforeCompile.tapAsync(PLUGIN_NAME, (_params, callback) => {
						const inputFileSystem = compiler.inputFileSystem;
						const context = compiler.context;
						this.loadEnv(inputFileSystem, context, (err, env, fileDependencies) => {
							if (err) return callback(err);
							definePlugin.definitions = envToDefinitions(env || {});
							fileDependenciesCache = fileDependencies;
							callback();
						});
					});
				}
			}
			""";
	private static final String AFTER = """
			class Plugin {
				apply(compiler) {
					const definePlugin = new DefinePlugin({});
					let snapshot;
					compiler.hooks.beforeCompile.tapPromise(PLUGIN_NAME, async () => {
						const { parsed, snapshot: newSnapshot } = await this._loadEnv(compiler);
						definePlugin.definitions = envToDefinitions(parsed || {});
						snapshot = newSnapshot;
					});
				}

				async _loadEnv(compiler) {
					const fileSystemInfo = new FileSystemInfo(compiler.inputFileSystem);
					const context = compiler.context;
					const { parsed, fileDependencies } = await this.loadEnv(compiler.inputFileSystem, context);
					const newSnapshot = await new Promise((resolve, reject) => {
						fileSystemInfo.createSnapshot(Date.now(), fileDependencies, (err, snapshot) => {
							if (err) return reject(err);
							resolve(snapshot);
						});
					});
					return { parsed, snapshot: newSnapshot };
				}
			}
			""";

	@Test
	public void testCallbackIsNotSplitIntoTheArgumentsOfItsCall() throws Exception {
		UMLModel before = GitHistoryRefactoringMinerImpl.createModel(Map.of("lib/Plugin.js", BEFORE), Set.of("lib"));
		UMLModel after = GitHistoryRefactoringMinerImpl.createModel(Map.of("lib/Plugin.js", AFTER), Set.of("lib"));
		List<String> refactorings = new ArrayList<>();
		assertDoesNotThrow(() -> {
			for(Refactoring refactoring : before.diff(after).getRefactorings()) {
				refactorings.add(refactoring.toString());
			}
		});
		assertTrue(refactorings.stream().anyMatch(r -> r.startsWith("Extract Method")), refactorings.toString());
		assertFalse(refactorings.stream().anyMatch(r -> r.startsWith("Split Variable")), refactorings.toString());
	}
}
