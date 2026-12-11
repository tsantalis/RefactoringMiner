package org.refactoringminer.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.junit.jupiter.api.Test;
import org.refactoringminer.rm1.GitHistoryRefactoringMinerImpl;

import gr.uom.java.xmi.UMLModel;
import gr.uom.java.xmi.decomposition.LeafMapping;
import gr.uom.java.xmi.diff.ReplaceConditionalWithTernaryRefactoring;
import org.refactoringminer.api.Refactoring;
import gr.uom.java.xmi.decomposition.AbstractCodeMapping;
import gr.uom.java.xmi.decomposition.UMLOperationBodyMapper;
import gr.uom.java.xmi.diff.UMLClassBaseDiff;
import gr.uom.java.xmi.diff.UMLModelDiff;

//the attribute assignments of an ES5 constructor migrated to a TypeScript class (matrix-js-sdk 17dc1bda event-timeline-set.js and DeviceList.js):
//this._filter = opts.filter || null; is this.filter = opts.filter; for _filter whose leading underscore became a modifier, while
//this.room = room; and this._cryptoStore = cryptoStore; are the parameter properties room and cryptoStore, not other assignments
public class TestJavaScriptConstructorAttributeAssignments {
	private static final String BEFORE = """
			export function EventTimelineSet(room, cryptoStore, opts) {
			    this.room = room;
			    this._cryptoStore = cryptoStore;
			    this._timelineSupport = Boolean(opts.timelineSupport);
			    this._serialiser = new DeviceListUpdateSerialiser(opts.baseApis, opts.olmDevice, this);
			    this._filter = opts.filter || null;
			}
			EventTimelineSet.prototype.getFilter = function() {
			    return this._filter;
			};
			""";
	private static final String AFTER = """
			export class EventTimelineSet {
			    private readonly timelineSupport: boolean;
			    private readonly serialiser: DeviceListUpdateSerialiser;
			    private filter?: Filter;
			    constructor(public readonly room: Room, private readonly cryptoStore: CryptoStore, opts: IOpts) {
			        this.timelineSupport = Boolean(opts.timelineSupport);
			        this.serialiser = new DeviceListUpdateSerialiser(opts.baseApis, opts.olmDevice, this);
			        this.filter = opts.filter;
			    }
			    public getFilter(): Filter | undefined {
			        return this.filter;
			    }
			}
			""";

	@Test
	public void testConstructorAssignmentsPairWithTheirAttributes() throws Exception {
		UMLModel before = GitHistoryRefactoringMinerImpl.createModel(Map.of("src/event-timeline-set.js", BEFORE), Set.of("src"));
		UMLModel after = GitHistoryRefactoringMinerImpl.createModel(Map.of("src/event-timeline-set.ts", AFTER), Set.of("src"));
		UMLModelDiff modelDiff = before.diff(after);
		Map<String, String> mappings = new TreeMap<>();
		UMLOperationBodyMapper constructorMapper = null;
		List<UMLClassBaseDiff> classDiffs = new ArrayList<>();
		classDiffs.addAll(modelDiff.getCommonClassDiffList());
		classDiffs.addAll(modelDiff.getClassMoveDiffList());
		classDiffs.addAll(modelDiff.getClassRenameDiffList());
		for(UMLClassBaseDiff classDiff : classDiffs) {
			for(UMLOperationBodyMapper mapper : classDiff.getOperationBodyMapperList()) {
				if(mapper.getContainer2().isConstructor()) {
					constructorMapper = mapper;
					for(AbstractCodeMapping mapping : mapper.getMappings()) {
						mappings.put(mapping.getFragment1().getString().strip(), mapping.getFragment2().getString().strip());
					}
				}
			}
		}
		assertNotNull(constructorMapper);
		Map<String, String> expected = new TreeMap<>();
		expected.put("this._timelineSupport = Boolean(opts.timelineSupport);", "this.timelineSupport = Boolean(opts.timelineSupport);");
		expected.put("this._serialiser = new DeviceListUpdateSerialiser(opts.baseApis, opts.olmDevice, this);", "this.serialiser = new DeviceListUpdateSerialiser(opts.baseApis, opts.olmDevice, this);");
		expected.put("this._filter = opts.filter || null;", "this.filter = opts.filter;");
		assertEquals(expected, mappings);
	}

	//the default value assigned before the if statement overriding it is the default operand of the nullish coalescing that replaces both (matrix-js-sdk 17dc1bda megolm.js)
	private static final String DEFAULT_BEFORE = """
			function MegolmEncryption(params) {
			    this._sessionRotationPeriodMs = 7 * 24 * 3600 * 1000;
			    if (params.config.rotation_period_ms !== undefined) {
			        this._sessionRotationPeriodMs = params.config.rotation_period_ms;
			    }
			}
			MegolmEncryption.prototype.getPeriod = function() {
			    return this._sessionRotationPeriodMs;
			};
			""";
	private static final String DEFAULT_AFTER = """
			class MegolmEncryption {
			    private readonly sessionRotationPeriodMs: number;
			    constructor(params) {
			        this.sessionRotationPeriodMs = params.config?.rotation_period_ms ?? 7 * 24 * 3600 * 1000;
			    }
			    public getPeriod(): number {
			        return this.sessionRotationPeriodMs;
			    }
			}
			""";

	@Test
	public void testDefaultValueOverriddenByConditionalIsMergedIntoNullishCoalescing() throws Exception {
		UMLModel before = GitHistoryRefactoringMinerImpl.createModel(Map.of("src/megolm.js", DEFAULT_BEFORE), Set.of("src"));
		UMLModel after = GitHistoryRefactoringMinerImpl.createModel(Map.of("src/megolm.ts", DEFAULT_AFTER), Set.of("src"));
		List<String> subExpressionMappings = new ArrayList<>();
		for(Refactoring refactoring : before.diff(after).getRefactorings()) {
			if(refactoring instanceof ReplaceConditionalWithTernaryRefactoring replace) {
				assertEquals("if(params.config.rotation_period_ms !== undefined)", replace.getOriginalConditional().getString().strip());
				for(LeafMapping mapping : replace.getSubExpressionMappings()) {
					subExpressionMappings.add(mapping.getFragment1().getLocationInfo().getStartLine() + ": " + mapping.getFragment1().getString() + " -> " +
							mapping.getFragment2().getLocationInfo().getStartLine() + ": " + mapping.getFragment2().getString());
				}
			}
		}
		assertEquals(List.of("2: 7 * 24 * 3600 * 1000 -> 4: 7 * 24 * 3600 * 1000"), subExpressionMappings);
	}
}
