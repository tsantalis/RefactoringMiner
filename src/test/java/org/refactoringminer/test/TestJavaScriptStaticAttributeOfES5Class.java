package org.refactoringminer.test;

import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.refactoringminer.api.Refactoring;
import org.refactoringminer.rm1.GitHistoryRefactoringMinerImpl;

import gr.uom.java.xmi.UMLModel;

//the value assigned to an ES5 class itself is a static attribute of the class, so DeviceInfo.DeviceVerification = {...}
//pairs with the static class property, not with the module variable aliasing it (matrix-js-sdk 17dc1bda deviceinfo.js)
public class TestJavaScriptStaticAttributeOfES5Class {
	private static final String BEFORE = """
			export function DeviceInfo(deviceId) {
			    this.deviceId = deviceId;
			    this.verified = DeviceVerification.UNVERIFIED;
			}
			DeviceInfo.prototype.isVerified = function() {
			    return this.verified == DeviceVerification.VERIFIED;
			};
			DeviceInfo.DeviceVerification = {
			    VERIFIED: 1,
			    UNVERIFIED: 0,
			    BLOCKED: -1,
			};
			const DeviceVerification = DeviceInfo.DeviceVerification;
			""";
	private static final String AFTER = """
			enum DeviceVerification {
			    Blocked = -1,
			    Unverified = 0,
			    Verified = 1,
			}
			export class DeviceInfo {
			    public static DeviceVerification = {
			        VERIFIED: DeviceVerification.Verified,
			        UNVERIFIED: DeviceVerification.Unverified,
			        BLOCKED: DeviceVerification.Blocked,
			    };
			    public verified = DeviceVerification.Unverified;
			    constructor(public readonly deviceId: string) {}
			    public isVerified(): boolean {
			        return this.verified == DeviceVerification.Verified;
			    }
			}
			""";

	@Test
	public void testStaticAttributeIsNotPairedWithItsAlias() throws Exception {
		UMLModel before = GitHistoryRefactoringMinerImpl.createModel(Map.of("src/deviceinfo.js", BEFORE), Set.of("src"));
		UMLModel after = GitHistoryRefactoringMinerImpl.createModel(Map.of("src/deviceinfo.ts", AFTER), Set.of("src"));
		List<String> refactorings = new ArrayList<>();
		for(Refactoring refactoring : before.diff(after).getRefactorings()) {
			refactorings.add(refactoring.toString());
		}
		assertFalse(refactorings.stream().anyMatch(r -> r.contains("DeviceVerification") && (r.startsWith("Move Attribute") || r.startsWith("Change Attribute Access Modifier"))), refactorings.toString());
	}
}
