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

//issue #1278: this.x = x; statements in two constructors have the same shape for every field,
//so when several fields are removed and added at once, unrelated pairs get reported as Rename Attribute
public class TestAmbiguousConstructorFieldInitialization {
	private static final Set<String> DIRECTORIES = Set.of("src", "src/org", "src/org/example");

	private static final String SERVICES = """
			package org.example;
			public class Services {
				public static class Listener {}
				public static class MapperService {}
				public static class IndexCache {}
				public static class IndexFieldDataService {}
				public static class SimilarityService {}
				public static class Factory {}
				public static class IndicesFieldDataCache {}
				public static class CircuitBreakerService {}
				public static class Common {}
			}
			""";

	private static final String BEFORE = """
			package org.example;
			public class Provider {
				private Services.Listener listener;
				private Services.MapperService mapperService;
				private Services.IndexCache indexCache;
				private Services.IndexFieldDataService indexFieldDataService;
				private Services.SimilarityService similarityService;
				private Services.Factory factory;
				private Services.Common c1;
				private Services.Common c2;
				private Services.Common c3;
				private Services.Common c4;
				private Services.Common c5;
				private Services.Common c6;
				private Services.Common c7;
				private Services.Common c8;
				private Services.Common c9;
				public Provider(Services.Listener listener, Services.MapperService mapperService,
						Services.IndexCache indexCache, Services.IndexFieldDataService indexFieldDataService,
						Services.SimilarityService similarityService, Services.Factory factory,
						Services.Common c1, Services.Common c2, Services.Common c3, Services.Common c4,
						Services.Common c5, Services.Common c6, Services.Common c7, Services.Common c8,
						Services.Common c9) {
					this.listener = listener;
					this.mapperService = mapperService;
					this.indexCache = indexCache;
					this.indexFieldDataService = indexFieldDataService;
					this.similarityService = similarityService;
					this.factory = factory;
					this.c1 = c1;
					this.c2 = c2;
					this.c3 = c3;
					this.c4 = c4;
					this.c5 = c5;
					this.c6 = c6;
					this.c7 = c7;
					this.c8 = c8;
					this.c9 = c9;
				}
				public Services.Listener getListener() { return listener; }
				public Services.MapperService getMapperService() { return mapperService; }
				public Services.IndexCache getIndexCache() { return indexCache; }
				public Services.IndexFieldDataService getIndexFieldDataService() { return indexFieldDataService; }
				public Services.SimilarityService getSimilarityService() { return similarityService; }
				public Services.Factory getFactory() { return factory; }
				public Services.Common getC1() { return c1; }
				public Services.Common getC2() { return c2; }
				public Services.Common getC3() { return c3; }
				public Services.Common getC4() { return c4; }
				public Services.Common getC5() { return c5; }
				public Services.Common getC6() { return c6; }
				public Services.Common getC7() { return c7; }
				public Services.Common getC8() { return c8; }
				public Services.Common getC9() { return c9; }
			}
			""";

	private static String providerAfter(String addedFieldName) {
		return """
				package org.example;
				public class Provider {
					private Services.IndicesFieldDataCache ADDED_FIELD;
					private Services.CircuitBreakerService circuitBreakerService;
					private Services.Common c1;
					private Services.Common c2;
					private Services.Common c3;
					private Services.Common c4;
					private Services.Common c5;
					private Services.Common c6;
					private Services.Common c7;
					private Services.Common c8;
					private Services.Common c9;
					public Provider(Services.IndicesFieldDataCache ADDED_FIELD,
							Services.CircuitBreakerService circuitBreakerService,
							Services.Common c1, Services.Common c2, Services.Common c3, Services.Common c4,
							Services.Common c5, Services.Common c6, Services.Common c7, Services.Common c8,
							Services.Common c9) {
						this.ADDED_FIELD = ADDED_FIELD;
						this.circuitBreakerService = circuitBreakerService;
						this.c1 = c1;
						this.c2 = c2;
						this.c3 = c3;
						this.c4 = c4;
						this.c5 = c5;
						this.c6 = c6;
						this.c7 = c7;
						this.c8 = c8;
						this.c9 = c9;
					}
					public Services.IndicesFieldDataCache getADDED_FIELD() { return ADDED_FIELD; }
					public Services.CircuitBreakerService getCircuitBreakerService() { return circuitBreakerService; }
					public Services.Common getC1() { return c1; }
					public Services.Common getC2() { return c2; }
					public Services.Common getC3() { return c3; }
					public Services.Common getC4() { return c4; }
					public Services.Common getC5() { return c5; }
					public Services.Common getC6() { return c6; }
					public Services.Common getC7() { return c7; }
					public Services.Common getC8() { return c8; }
					public Services.Common getC9() { return c9; }
				}
				""".replace("ADDED_FIELD", addedFieldName);
	}

	private static final String SINGLE_BEFORE = """
			package org.example;
			public class Holder {
				private Services.IndexFieldDataService frozenDeletes;
				private Services.Common c1;
				public Holder(Services.IndexFieldDataService frozenDeletes, Services.Common c1) {
					this.frozenDeletes = frozenDeletes;
					this.c1 = c1;
				}
				public Services.IndexFieldDataService getFrozenDeletes() { return frozenDeletes; }
				public Services.Common getC1() { return c1; }
			}
			""";

	private static final String SINGLE_AFTER = """
			package org.example;
			public class Holder {
				private Services.CircuitBreakerService frozenUpdates;
				private Services.Common c1;
				public Holder(Services.CircuitBreakerService frozenUpdates, Services.Common c1) {
					this.frozenUpdates = frozenUpdates;
					this.c1 = c1;
				}
				public Services.CircuitBreakerService getFrozenUpdates() { return frozenUpdates; }
				public Services.Common getC1() { return c1; }
			}
			""";

	private static List<String> detect(String beforeFile, String before, String afterFile, String after) throws Exception {
		UMLModel beforeModel = GitHistoryRefactoringMinerImpl.createModel(Map.of(
				"src/org/example/Services.java", SERVICES,
				"src/org/example/" + beforeFile, before), DIRECTORIES);
		UMLModel afterModel = GitHistoryRefactoringMinerImpl.createModel(Map.of(
				"src/org/example/Services.java", SERVICES,
				"src/org/example/" + afterFile, after), DIRECTORIES);
		List<String> refactorings = new ArrayList<>();
		for(Refactoring refactoring : beforeModel.diff(afterModel).getRefactorings()) {
			refactorings.add(refactoring.toString());
		}
		return refactorings;
	}

	@Test
	public void testAmbiguousConstructorFieldInitializationsDoNotProduceFalseAttributeRenames() throws Exception {
		List<String> refactorings = detect("Provider.java", BEFORE, "Provider.java", providerAfter("indicesFieldDataCache"));
		assertFalse(refactorings.stream().anyMatch(r -> r.startsWith("Rename Attribute") || r.startsWith("Change Attribute Type")),
				refactorings.toString());
		assertTrue(refactorings.stream().anyMatch(r -> r.startsWith("Remove Parameter\tindexFieldDataService")), refactorings.toString());
		assertTrue(refactorings.stream().anyMatch(r -> r.startsWith("Add Parameter\tindicesFieldDataCache")), refactorings.toString());
	}

	@Test
	public void testSingleFieldInitializationRenameWithTypeChangeIsStillReported() throws Exception {
		List<String> refactorings = detect("Holder.java", SINGLE_BEFORE, "Holder.java", SINGLE_AFTER);
		assertTrue(refactorings.contains("Rename Attribute\tfrozenDeletes : Services.IndexFieldDataService to frozenUpdates : Services.CircuitBreakerService in class org.example.Holder"),
				refactorings.toString());
		assertTrue(refactorings.contains("Change Attribute Type\tfrozenDeletes : Services.IndexFieldDataService to frozenUpdates : Services.CircuitBreakerService in class org.example.Holder"),
				refactorings.toString());
	}

	@Test
	public void testAmbiguousCaseStillReportsRenameWithMajorityOfNameTokensInCommon() throws Exception {
		List<String> refactorings = detect("Provider.java", BEFORE, "Provider.java", providerAfter("indexFieldDataCache"));
		assertTrue(refactorings.contains("Rename Attribute\tindexFieldDataService : Services.IndexFieldDataService to indexFieldDataCache : Services.IndicesFieldDataCache in class org.example.Provider"),
				refactorings.toString());
		assertFalse(refactorings.stream().anyMatch(r -> r.contains("similarityService") && r.contains("circuitBreakerService")
				&& (r.startsWith("Rename Attribute") || r.startsWith("Change Attribute Type"))), refactorings.toString());
	}
}
