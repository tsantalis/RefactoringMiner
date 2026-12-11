package org.refactoringminer.test;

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

//JavaScript has no access modifiers, and a leading underscore marks a member as private by convention,
//so SyncApi.prototype._sync -> private sync is not an access modifier change, but _onOnline -> public onOnline is (matrix-js-sdk 17dc1bda)
public class TestJavaScriptUnderscorePrivateMembers {
	private static final String BEFORE = """
			export function SyncApi(client) {
			    this._client = client;
			    this._running = false;
			}
			SyncApi.prototype._sync = function(syncOptions) {
			    this._running = true;
			    return this._client.doSync(syncOptions);
			};
			SyncApi.prototype._onOnline = function() {
			    this._running = true;
			    this._client.resume();
			};
			""";
	private static final String AFTER = """
			export class SyncApi {
			    private running = false;
			    constructor(public readonly client: MatrixClient) {
			    }
			    private sync(syncOptions: ISyncOptions): Promise<void> {
			        this.running = true;
			        return this.client.doSync(syncOptions);
			    }
			    public onOnline(): void {
			        this.running = true;
			        this.client.resume();
			    }
			}
			""";

	@Test
	public void testUnderscoreMembersArePrivate() throws Exception {
		UMLModel before = GitHistoryRefactoringMinerImpl.createModel(Map.of("src/sync.js", BEFORE), Set.of("src"));
		UMLModel after = GitHistoryRefactoringMinerImpl.createModel(Map.of("src/sync.ts", AFTER), Set.of("src"));
		List<String> refactorings = new ArrayList<>();
		for(Refactoring refactoring : before.diff(after).getRefactorings()) {
			refactorings.add(refactoring.toString());
		}
		assertFalse(refactorings.stream().anyMatch(r -> r.startsWith("Change Method Access Modifier") && r.contains(" sync(")), refactorings.toString());
		assertFalse(refactorings.stream().anyMatch(r -> r.startsWith("Change Attribute Access Modifier") && r.contains(" running ")), refactorings.toString());
		assertTrue(refactorings.stream().anyMatch(r -> r.startsWith("Change Method Access Modifier\tprivate to public") && r.contains(" onOnline(")), refactorings.toString());
	}
}
