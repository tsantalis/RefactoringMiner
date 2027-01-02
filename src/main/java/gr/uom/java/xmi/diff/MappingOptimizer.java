package gr.uom.java.xmi.diff;

import java.util.ArrayList;
import gr.uom.java.xmi.decomposition.JsxElement;
import gr.uom.java.xmi.decomposition.StatementObject;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Collection;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.refactoringminer.api.Refactoring;

import gr.uom.java.xmi.Constants;
import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.VariableDeclarationContainer;
import gr.uom.java.xmi.decomposition.AbstractCall;
import gr.uom.java.xmi.decomposition.AbstractCodeFragment;
import gr.uom.java.xmi.decomposition.AbstractCodeMapping;
import gr.uom.java.xmi.decomposition.AbstractExpression;
import gr.uom.java.xmi.decomposition.CompositeStatementObject;
import gr.uom.java.xmi.decomposition.CompositeStatementObjectMapping;
import gr.uom.java.xmi.decomposition.LeafExpression;
import gr.uom.java.xmi.decomposition.LeafMapping;
import gr.uom.java.xmi.decomposition.StringBasedHeuristics;
import gr.uom.java.xmi.decomposition.TryStatementObject;
import gr.uom.java.xmi.decomposition.UMLOperationBodyMapper;
import gr.uom.java.xmi.decomposition.VariableDeclaration;
import gr.uom.java.xmi.decomposition.AbstractCall.StatementCoverageType;
import gr.uom.java.xmi.decomposition.replacement.MethodInvocationReplacement;
import gr.uom.java.xmi.decomposition.replacement.Replacement;
import gr.uom.java.xmi.decomposition.replacement.Replacement.ReplacementType;

public class MappingOptimizer {
	private UMLAbstractClassDiff classDiff;
	private final Constants LANG1;
	private final Constants LANG2;
	private Set<Refactoring> refactoringsToBeRemoved = new LinkedHashSet<Refactoring>();
	
	public MappingOptimizer(UMLAbstractClassDiff classDiff) {
		this.classDiff = classDiff;
		this.LANG1 = classDiff.LANG1;
		this.LANG2 = classDiff.LANG2;
	}

	public MappingOptimizer(UMLOperationBodyMapper mapper) {
		this.classDiff = mapper.getClassDiff();
		this.LANG1 = mapper.LANG1;
		this.LANG2 = mapper.LANG2;
	}

	public void optimizeDuplicateMappingsForMoveCode(List<UMLOperationBodyMapper> moveCodeAndSourceMappers, Collection<Refactoring> refactorings) {
		//the mappers of the methods extracted from the source methods compete for the moved statements too,
		//i.e., await apply_migrations(connection) moved from database_url to empty_database_url, but extracted unchanged to _build_template
		List<UMLOperationBodyMapper> moveCodeMappers = new ArrayList<>(moveCodeAndSourceMappers);
		for(UMLOperationBodyMapper mapper : moveCodeAndSourceMappers) {
			for(UMLOperationBodyMapper childMapper : mapper.getChildMappers()) {
				if(!moveCodeMappers.contains(childMapper)) {
					moveCodeMappers.add(childMapper);
				}
			}
		}
		if(moveCodeMappers.size() > 1) {
			Map<AbstractCodeFragment, List<AbstractCodeMapping>> oneToManyMappings = new LinkedHashMap<>();
			Map<AbstractCodeFragment, List<UMLOperationBodyMapper>> oneToManyMappers = new LinkedHashMap<>();
			for(UMLOperationBodyMapper moveCodeMapper : moveCodeMappers) {
				for(AbstractCodeMapping mapping : moveCodeMapper.getMappings()) {
					AbstractCodeFragment fragmentContainingExpression = null;
					if(oneToManyMappings.containsKey(mapping.getFragment2())) {
						oneToManyMappings.get(mapping.getFragment2()).add(mapping);
						oneToManyMappers.get(mapping.getFragment2()).add(moveCodeMapper);
					}
					else if(mapping.getFragment2() instanceof AbstractExpression &&
							(fragmentContainingExpression = findFragmentContainingExpression(oneToManyMappings.keySet(), (AbstractExpression)mapping.getFragment2())) != null) {
						oneToManyMappings.get(fragmentContainingExpression).add(mapping);
						oneToManyMappers.get(fragmentContainingExpression).add(moveCodeMapper);
					}
					else {
						List<AbstractCodeMapping> mappings = new ArrayList<>();
						List<UMLOperationBodyMapper> mappers = new ArrayList<>();
						mappings.add(mapping);
						mappers.add(moveCodeMapper);
						oneToManyMappings.put(mapping.getFragment2(), mappings);
						oneToManyMappers.put(mapping.getFragment2(), mappers);
					}
				}
			}
			skipGroupsOfSingleMapper(oneToManyMappings, oneToManyMappers);
			optimizeDuplicateMappings(oneToManyMappings, oneToManyMappers, refactorings);
			oneToManyMappings = new LinkedHashMap<>();
			oneToManyMappers = new LinkedHashMap<>();
			for(UMLOperationBodyMapper moveCodeMapper : moveCodeMappers) {
				for(AbstractCodeMapping mapping : moveCodeMapper.getMappings()) {
					AbstractCodeFragment fragmentContainingExpression = null;
					if(oneToManyMappings.containsKey(mapping.getFragment1())) {
						oneToManyMappings.get(mapping.getFragment1()).add(mapping);
						oneToManyMappers.get(mapping.getFragment1()).add(moveCodeMapper);
					}
					else if(mapping.getFragment1() instanceof AbstractExpression &&
							(fragmentContainingExpression = findFragmentContainingExpression(oneToManyMappings.keySet(), (AbstractExpression)mapping.getFragment1())) != null) {
						oneToManyMappings.get(fragmentContainingExpression).add(mapping);
						oneToManyMappers.get(fragmentContainingExpression).add(moveCodeMapper);
					}
					else {
						List<AbstractCodeMapping> mappings = new ArrayList<>();
						List<UMLOperationBodyMapper> mappers = new ArrayList<>();
						mappings.add(mapping);
						mappers.add(moveCodeMapper);
						oneToManyMappings.put(mapping.getFragment1(), mappings);
						oneToManyMappers.put(mapping.getFragment1(), mappers);
					}
				}
			}
			skipGroupsOfSingleMapper(oneToManyMappings, oneToManyMappers);
			optimizeDuplicateMappings(oneToManyMappings, oneToManyMappers, refactorings);
		}
	}

	//the mappings of the same mapper do not compete with moved code, i.e., var simpleName = element.classSimpleName and simpleName = simpleName.replace("[]", "[ ]")
	//merged into val simpleName = classSimpleName.replace("[]", "[ ]") of the extracted method styledClassSimpleName() (leakcanary 50b3d175)
	private static void skipGroupsOfSingleMapper(Map<AbstractCodeFragment, List<AbstractCodeMapping>> oneToManyMappings,
			Map<AbstractCodeFragment, List<UMLOperationBodyMapper>> oneToManyMappers) {
		for(Iterator<Map.Entry<AbstractCodeFragment, List<UMLOperationBodyMapper>>> it = oneToManyMappers.entrySet().iterator(); it.hasNext();) {
			Map.Entry<AbstractCodeFragment, List<UMLOperationBodyMapper>> entry = it.next();
			List<UMLOperationBodyMapper> mappers = entry.getValue();
			if(mappers.size() > 1 && mappers.stream().allMatch(mapper -> mapper == mappers.get(0))) {
				oneToManyMappings.remove(entry.getKey());
				it.remove();
			}
		}
	}

	private boolean callsExtractedMethod(AbstractCodeFragment fragment, Set<UMLOperationBodyMapper> childMappers) {
		for(UMLOperationBodyMapper childMapper : childMappers) {
			AbstractCall call = childMapper.getOperationInvocation();
			//the text of the call may be formatted differently from the statement, i.e., imc.Escape(GetKeyboardLayout(0),IME_ESC_HANJA_MODE,uniChar.data()) for
			//if(imc.Escape(GetKeyboardLayout(0), IME_ESC_HANJA_MODE, uniChar.data())) (notepad-plus-plus e85c3541), so the location of the call is checked too
			if(call == null || fragment.getString().contains(call.actualString()) || ExtractOperationRefactoring.containsCall(fragment, call)) {
				return true;
			}
		}
		return false;
	}

	//a parent mapping whose statement calls the extracted method, but made the same call with the same receiver before the extraction, which the extracted method does not make,
	//is not the call site of the extracted code, i.e., return thisType...getReferencedType().isSubtype(thatType); -> return thisType...getReferencedType().isSubtype(thatType, implicitImplCache);
	//and not return isSubtypeHelper(this, that, implicitImplCache); in the extracted method (closure-compiler 545a7d02),
	//but not callback.renamed(ent); -> callback.renamed(ent, commit); with renamed(entry); in the extracted method (jgit ec3d919a),
	//and not this._model.ProcessSongList(); -> ProcessSongList(); calling the extracted delegator (BeatSaberSongBrowser 66fbe371)
	private boolean callExistedBeforeExtraction(AbstractCodeMapping mapping, UMLOperationBodyMapper mapper, List<UMLOperationBodyMapper> mappers) {
		if(mapper.getParentMapper() != null) {
			return false;
		}
		for(UMLOperationBodyMapper childMapper : mappers) {
			AbstractCall call = childMapper.getOperationInvocation();
			if(childMapper.getParentMapper() == mapper && !inlineMapper(childMapper) && call != null && mapping.getFragment2().getMethodInvocations().contains(call)) {
				for(AbstractCall call1 : mapping.getFragment1().getMethodInvocations()) {
					if(call1.getName().equals(call.getName()) && call1.getExpression() != null && call1.getExpression().equals(call.getExpression()) &&
							!childMappingMakesCall(mapping.getFragment1(), childMapper, call1.getName())) {
						return true;
					}
				}
			}
		}
		return false;
	}

	//the mapper of an extracted or inlined method keeps only one of the same calls to it, and the statement is another one, i.e., decoder.push(0); -> push(0); in case OK of status(),
	//while the mapper of the extracted push(length) keeps the call push(0) in case NEEDS_MORE_INPUT (netty 07153e95)
	private static boolean repeatsCall(AbstractCodeMapping mapping, UMLOperationBodyMapper mapper, List<UMLOperationBodyMapper> mappers) {
		for(UMLOperationBodyMapper childMapper : mappers) {
			AbstractCall call = childMapper.getOperationInvocation();
			if(childMapper.getParentMapper() == mapper && call != null) {
				AbstractCodeFragment caller = inlineMapper(childMapper) ? mapping.getFragment1() : mapping.getFragment2();
				AbstractCall repeated = caller.invocationCoveringEntireFragment();
				if(repeated == null) {
					repeated = caller.assignmentInvocationCoveringEntireStatement();
				}
				if(repeated != null && repeated.actualString().equals(call.actualString())) {
					return true;
				}
			}
		}
		return false;
	}

	private static boolean childMappingMakesCall(AbstractCodeFragment fragment1, UMLOperationBodyMapper childMapper, String name) {
		for(AbstractCodeMapping childMapping : childMapper.getMappings()) {
			if(childMapping.getFragment1() == fragment1) {
				for(AbstractCall call2 : childMapping.getFragment2().getMethodInvocations()) {
					if(call2.getName().equals(name)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private AbstractExpression findExpressionOfComposite(Set<AbstractCodeFragment> fragments, CompositeStatementObject composite) {
		for(AbstractExpression expression : composite.getExpressions()) {
			if(fragments.contains(expression)) {
				return expression;
			}
		}
		return null;
	}

	private AbstractCodeFragment findFragmentContainingExpression(Set<AbstractCodeFragment> fragments, AbstractExpression expression) {
		for(AbstractCodeFragment fragment : fragments) {
			if(fragment instanceof CompositeStatementObject) {
				CompositeStatementObject comp = (CompositeStatementObject)fragment;
				if(comp.getExpressions().contains(expression)) {
					return fragment;
				}
			}
		}
		return null;
	}

	public void optimizeDuplicateMappingsForInline(UMLOperationBodyMapper parentMapper, Collection<Refactoring> refactorings) {
		if(parentMapper.getChildMappers().size() > 0) {
			Map<AbstractCodeFragment, List<AbstractCodeMapping>> oneToManyMappings = new LinkedHashMap<>();
			Map<AbstractCodeFragment, List<UMLOperationBodyMapper>> oneToManyMappers = new LinkedHashMap<>();
			for(UMLOperationBodyMapper childMapper : parentMapper.getChildMappers()) {
				for(AbstractCodeMapping mapping : childMapper.getMappings()) {
					AbstractCodeFragment fragmentContainingExpression = null;
					if(oneToManyMappings.containsKey(mapping.getFragment2())) {
						oneToManyMappings.get(mapping.getFragment2()).add(mapping);
						oneToManyMappers.get(mapping.getFragment2()).add(childMapper);
					}
					else if(mapping.getFragment2() instanceof AbstractExpression &&
							(fragmentContainingExpression = findFragmentContainingExpression(oneToManyMappings.keySet(), (AbstractExpression)mapping.getFragment2())) != null) {
						oneToManyMappings.get(fragmentContainingExpression).add(mapping);
						oneToManyMappers.get(fragmentContainingExpression).add(childMapper);
					}
					else {
						List<AbstractCodeMapping> mappings = new ArrayList<>();
						List<UMLOperationBodyMapper> mappers = new ArrayList<>();
						mappings.add(mapping);
						mappers.add(childMapper);
						oneToManyMappings.put(mapping.getFragment2(), mappings);
						oneToManyMappers.put(mapping.getFragment2(), mappers);
					}
				}
			}
			//the mappings of the parent mapper, and of the mappers of the test callbacks below it, which match the statements of the tests of a module
			Map<AbstractCodeMapping, UMLOperationBodyMapper> parentMappings = new LinkedHashMap<>();
			for(AbstractCodeMapping mapping : parentMapper.getMappings()) {
				parentMappings.put(mapping, parentMapper);
			}
			List<AbstractCodeMapping> identicalStatementMappings = new ArrayList<>();
			collectTestCallbackMappings(parentMapper, parentMappings, identicalStatementMappings, Collections.newSetFromMap(new IdentityHashMap<>()));
			Set<AbstractCodeFragment> childKeys = new LinkedHashSet<>(oneToManyMappings.keySet());
			for(Map.Entry<AbstractCodeMapping, UMLOperationBodyMapper> entry : parentMappings.entrySet()) {
				AbstractCodeMapping mapping = entry.getKey();
				UMLOperationBodyMapper mapper = entry.getValue();
				if(oneToManyMappings.containsKey(mapping.getFragment2())) {
					oneToManyMappings.get(mapping.getFragment2()).add(mapping);
					oneToManyMappers.get(mapping.getFragment2()).add(mapper);
				}
				else {
					//the child mappings within a statement mapped identically below the parent mapper, which contains no inlined code,
					//i.e., new Observable((o) => o.error(e)) in an unchanged jest.fn(() => ...), or the statements of an unchanged it(...) test
					boolean containsChildFragment = false;
					if(identicalStatementMappings.contains(mapping)) {
						for(AbstractCodeFragment key : childKeys) {
							if(!key.equals(mapping.getFragment2()) && mapping.getFragment2().getLocationInfo().subsumes(key.getLocationInfo())) {
								oneToManyMappings.get(key).add(mapping);
								oneToManyMappers.get(key).add(mapper);
								containsChildFragment = true;
							}
						}
					}
					if(!containsChildFragment) {
						List<AbstractCodeMapping> mappings = new ArrayList<>();
						List<UMLOperationBodyMapper> mappers = new ArrayList<>();
						mappings.add(mapping);
						mappers.add(mapper);
						oneToManyMappings.put(mapping.getFragment2(), mappings);
						oneToManyMappers.put(mapping.getFragment2(), mappers);
					}
				}
			}
			optimizeDuplicateMappings(oneToManyMappings, oneToManyMappers, refactorings);
		}
	}

	//the mappings of the test callback mappers below the mapper, and the identical statement mappings of the mapper and of all lambda mappers below it
	private static void collectTestCallbackMappings(UMLOperationBodyMapper mapper, Map<AbstractCodeMapping, UMLOperationBodyMapper> mappings,
			List<AbstractCodeMapping> identicalStatementMappings, Set<UMLOperationBodyMapper> visited) {
		List<UMLOperationBodyMapper> lambdaMappers = new ArrayList<>(mapper.getLambdaMappers());
		for(AbstractCodeMapping mapping : mapper.getMappings()) {
			lambdaMappers.addAll(mapping.getLambdaMappers());
			if(mapping.getFragment2() instanceof StatementObject && mapping.getFragment1().getString().equals(mapping.getFragment2().getString())) {
				identicalStatementMappings.add(mapping);
				mappings.putIfAbsent(mapping, mapper);
			}
		}
		for(UMLOperationBodyMapper lambdaMapper : lambdaMappers) {
			if(visited.add(lambdaMapper)) {
				if(lambdaMapper.isTestCallbackMapper()) {
					for(AbstractCodeMapping mapping : lambdaMapper.getMappings()) {
						mappings.putIfAbsent(mapping, lambdaMapper);
					}
				}
				collectTestCallbackMappings(lambdaMapper, mappings, identicalStatementMappings, visited);
			}
		}
	}

	private boolean subexpressionOverlap(List<AbstractCodeMapping> mappings, AbstractCodeMapping newMapping) {
		for(AbstractCodeMapping previousMapping : mappings) {
			AbstractCodeFragment previousFragment2 = previousMapping.getFragment2();
			AbstractCodeFragment newFragment2 = newMapping.getFragment2();
			if(previousFragment2.getString().startsWith(LANG2.RETURN_SPACE) && previousFragment2.getString().endsWith(LANG2.STATEMENT_TERMINATION) &&
					newFragment2.getString().startsWith(LANG2.RETURN_SPACE) && newFragment2.getString().endsWith(LANG2.STATEMENT_TERMINATION)) {
				String previousReturnExpression = previousFragment2.getString().substring(LANG2.RETURN_SPACE.length(), previousFragment2.getString().length()-LANG2.STATEMENT_TERMINATION.length());
				String newReturnExpression = newFragment2.getString().substring(LANG2.RETURN_SPACE.length(), newFragment2.getString().length()-LANG2.STATEMENT_TERMINATION.length());
				if(previousReturnExpression.contains("(" + newReturnExpression + ")") || newReturnExpression.contains("(" + previousReturnExpression + ")")) {
					return true;
				}
			}
		}
		return false;
	}

	public void optimizeDuplicateMappingsForExtract(UMLOperationBodyMapper parentMapper, Collection<Refactoring> refactorings) {
		if(parentMapper.getChildMappers().size() > 0) {
			Map<AbstractCodeFragment, List<AbstractCodeMapping>> oneToManyMappings = new LinkedHashMap<>();
			Map<AbstractCodeFragment, List<UMLOperationBodyMapper>> oneToManyMappers = new LinkedHashMap<>();
			for(UMLOperationBodyMapper childMapper : parentMapper.getChildMappers()) {
				for(AbstractCodeMapping mapping : childMapper.getMappings()) {
					AbstractCodeFragment fragmentContainingExpression = null;
					if(oneToManyMappings.containsKey(mapping.getFragment1())) {
						if(!subexpressionOverlap(oneToManyMappings.get(mapping.getFragment1()), mapping)) {
							oneToManyMappings.get(mapping.getFragment1()).add(mapping);
							oneToManyMappers.get(mapping.getFragment1()).add(childMapper);
						}
					}
					else if(mapping.getFragment1() instanceof AbstractExpression &&
							(fragmentContainingExpression = findFragmentContainingExpression(oneToManyMappings.keySet(), (AbstractExpression)mapping.getFragment1())) != null) {
						oneToManyMappings.get(fragmentContainingExpression).add(mapping);
						oneToManyMappers.get(fragmentContainingExpression).add(childMapper);
					}
					else {
						List<AbstractCodeMapping> mappings = new ArrayList<>();
						List<UMLOperationBodyMapper> mappers = new ArrayList<>();
						mappings.add(mapping);
						mappers.add(childMapper);
						oneToManyMappings.put(mapping.getFragment1(), mappings);
						oneToManyMappers.put(mapping.getFragment1(), mappers);
					}
				}
			}
			Set<AbstractCodeFragment> childKeys = new LinkedHashSet<>(oneToManyMappings.keySet());
			for(AbstractCodeMapping mapping : parentMapper.getMappings()) {
				AbstractExpression expressionOfComposite = null;
				if(oneToManyMappings.containsKey(mapping.getFragment1())) {
					oneToManyMappings.get(mapping.getFragment1()).add(mapping);
					oneToManyMappers.get(mapping.getFragment1()).add(parentMapper);
				}
				//a child mapper mapped the expression of a composite mapped in the parent mapper, although the expression was not replaced with a call,
				//i.e., if(repository is None) -> if(repository_id is None) duplicated as return None if row is None else ..., but not if(pool == null || pool.isClosed()) -> if(poolInactive())
				//or if(!acquireEquipment(shoppingItem)) -> if(!acquireEquipment(shoppingItem, person)) calling the extracted method
				else if(mapping.getFragment1() instanceof CompositeStatementObject &&
						(expressionOfComposite = findExpressionOfComposite(oneToManyMappings.keySet(), (CompositeStatementObject)mapping.getFragment1())) != null &&
						!callsExtractedMethod(mapping.getFragment2(), parentMapper.getChildMappers())) {
					oneToManyMappings.get(expressionOfComposite).add(mapping);
					oneToManyMappers.get(expressionOfComposite).add(parentMapper);
				}
				else {
					List<AbstractCodeMapping> mappings = new ArrayList<>();
					List<UMLOperationBodyMapper> mappers = new ArrayList<>();
					mappings.add(mapping);
					mappers.add(parentMapper);
					oneToManyMappings.put(mapping.getFragment1(), mappings);
					oneToManyMappers.put(mapping.getFragment1(), mappers);
				}
			}
			//the mappings of the test callback mappers below the parent mapper, which match the statements of the tests of a module,
			//and the statements mapped identically below it, which contain no extracted code, i.e., const defaultContext = {}; of a test
			Map<AbstractCodeMapping, UMLOperationBodyMapper> nestedMappings = new LinkedHashMap<>();
			List<AbstractCodeMapping> identicalStatementMappings = new ArrayList<>();
			collectTestCallbackMappings(parentMapper, nestedMappings, identicalStatementMappings, Collections.newSetFromMap(new IdentityHashMap<>()));
			for(Map.Entry<AbstractCodeMapping, UMLOperationBodyMapper> entry : nestedMappings.entrySet()) {
				AbstractCodeMapping mapping = entry.getKey();
				UMLOperationBodyMapper mapper = entry.getValue();
				if(mapper == parentMapper) {
					continue;
				}
				if(childKeys.contains(mapping.getFragment1())) {
					oneToManyMappings.get(mapping.getFragment1()).add(mapping);
					oneToManyMappers.get(mapping.getFragment1()).add(mapper);
				}
				else if(identicalStatementMappings.contains(mapping)) {
					for(AbstractCodeFragment key : childKeys) {
						if(mapping.getFragment1().getLocationInfo().subsumes(key.getLocationInfo())) {
							oneToManyMappings.get(key).add(mapping);
							oneToManyMappers.get(key).add(mapper);
						}
					}
				}
			}
			optimizeDuplicateMappings(oneToManyMappings, oneToManyMappers, refactorings);
		}
	}

	//a composite moved to the extracted method returning instead of its body, which stayed in the caller,
	//i.e., if(cond) { await mark_published(...); return True } -> if(cond) { return comment } in the extracted method,
	//so the parent mapper mapping the composite to if(comment is not None) { ... } through its body is removed
	private static int parentMappingOfCompositeMovedToExtractedMethod(List<AbstractCodeMapping> mappings, List<UMLOperationBodyMapper> mappers) {
		if(mappings.size() != 2)
			return -1;
		for(int i=0; i<2; i++) {
			UMLOperationBodyMapper childMapper = mappers.get(i);
			if(mappings.get(i) instanceof CompositeStatementObjectMapping && mappings.get(1-i) instanceof CompositeStatementObjectMapping &&
					childMapper.getParentMapper() != null && childMapper.getParentMapper().equals(mappers.get(1-i)) &&
					childMapper.compositeMovedToExtractedMethod((CompositeStatementObject)mappings.get(i).getFragment1(), (CompositeStatementObject)mappings.get(i).getFragment2())) {
				return 1-i;
			}
		}
		return -1;
	}

	//a try statement split between methods, i.e., mapped to several try statements: each mapping of it is backed by statements or catch clauses of the try mapped into the try it is mapped to,
	//and no statement or catch clause backs two of them, so all its mappings are kept, i.e., the try with the with statement and except DatabaseError
	//in _persist_pull_request and the try with except RepositoryNotRegisteredError in _handle_pull_request_delivery
	private static boolean splitTryStatement(List<AbstractCodeMapping> mappings, List<UMLOperationBodyMapper> mappers) {
		Set<AbstractCodeFragment> backingChildren = new LinkedHashSet<>();
		for(int i=0; i<mappings.size(); i++) {
			if(!(mappings.get(i).getFragment1() instanceof TryStatementObject try1) || !(mappings.get(i).getFragment2() instanceof TryStatementObject try2) ||
					!try1.equals(mappings.get(0).getFragment1())) {
				return false;
			}
			boolean childMapped = false;
			for(AbstractCodeMapping mapping : mappers.get(i).getMappings()) {
				if((try1.getChildren().contains(mapping.getFragment1()) && try2.getChildren().contains(mapping.getFragment2())) ||
						(try1.getCatchClauses().contains(mapping.getFragment1()) && try2.getCatchClauses().contains(mapping.getFragment2()))) {
					if(!backingChildren.add(mapping.getFragment1())) {
						return false;
					}
					childMapped = true;
				}
			}
			if(!childMapped) {
				return false;
			}
		}
		return new LinkedHashSet<>(mappers).size() == mappers.size();
	}

	private void optimizeDuplicateMappings(Map<AbstractCodeFragment, List<AbstractCodeMapping>> oneToManyMappings,
			Map<AbstractCodeFragment, List<UMLOperationBodyMapper>> oneToManyMappers, Collection<Refactoring> refactorings) {
		for(Iterator<AbstractCodeFragment> it = oneToManyMappers.keySet().iterator(); it.hasNext();) {
			AbstractCodeFragment fragment = it.next();
			if(oneToManyMappings.get(fragment).size() == 1) {
				oneToManyMappings.remove(fragment);
			}
		}
		//sort oneToManyMappings keys to put first composite statements, then blocks, then leaf statements
		TreeSet<AbstractCodeFragment> sortedKeys = new TreeSet<>(new CodeFragmentComparator());
		sortedKeys.addAll(oneToManyMappings.keySet());
		//the composite statements, for which an inlined and an extracted operation compete, are decided last, as the statements inside them support them
		List<AbstractCodeFragment> orderedKeys = new ArrayList<>();
		List<AbstractCodeFragment> postponedKeys = new ArrayList<>();
		for(AbstractCodeFragment fragment : sortedKeys) {
			if(fragment instanceof CompositeStatementObject && inlinedToExtractedOperation(oneToManyMappers.get(fragment))) {
				postponedKeys.add(fragment);
			}
			else {
				orderedKeys.add(fragment);
			}
		}
		orderedKeys.addAll(postponedKeys);
		Set<UMLOperationBodyMapper> updatedMappers = new LinkedHashSet<>();
		for(AbstractCodeFragment fragment : orderedKeys) {
			List<AbstractCodeMapping> mappings = oneToManyMappings.get(fragment);
			List<UMLOperationBodyMapper> mappers = oneToManyMappers.get(fragment);
			UMLOperationBodyMapper identicalExtractedMethodMapper = null;
			int exactMappers = 0;
			for(UMLOperationBodyMapper mapper : mappers) {
				if(mapper.mappingsWithoutBlocks() == mapper.exactMatches()) {
					exactMappers++;
				}
				if(mapper.getParentMapper() != null && mapper.getParentMapper().getExtractedStatements().keySet().contains(mapper.getContainer2()) &&
						mapper.getContainer1().getBody() != null && mapper.getContainer2().getBody() != null &&
						mapper.getContainer1().getBody().stringRepresentation().equals(mapper.getContainer2().getBody().stringRepresentation())) {
					identicalExtractedMethodMapper = mapper;
					break;
				}
			}
			if(identicalExtractedMethodMapper != null && exactMappers == mappers.size()) {
				continue;
			}
			if(splitTryStatement(mappings, mappers)) {
				continue;
			}
			if(splitDeclaration(mappings, mappers)) {
				continue;
			}
			if(splitElement(mappings, mappers)) {
				continue;
			}
			Iterator<AbstractCodeMapping> mappingIterator = mappings.iterator();
			Iterator<UMLOperationBodyMapper> mapperIterator = mappers.iterator();
			List<Boolean> callsExtractedInlinedMethod = new ArrayList<>();
			List<Boolean> parentMappingFound = new ArrayList<>();
			List<Boolean> parentIsContainerBody = new ArrayList<>();
			List<Boolean> returnObjectLiteral = new ArrayList<>();
			List<Boolean> nestedMapper = new ArrayList<>();
			List<Boolean> identical = new ArrayList<>();
			List<Integer> identicalStatementsForCompositeMappings = new ArrayList<>();
			List<Integer> exactMappingsNestedUnderCompositeExcludingBlocks = new ArrayList<>();
			List<Integer> nonMappedNodes = new ArrayList<>();
			List<Integer> replacementTypeCount = new ArrayList<>();
			List<Boolean> replacementCoversEntireStatement = new ArrayList<>();
			List<Boolean> extractInlineOverlappingRefactoring = new ArrayList<>();
			List<UMLOperationBodyMapper> parentMappers = new ArrayList<>();
			List<Double> editDistances = new ArrayList<>();
			List<Double> compositeChildMatchingScores = new ArrayList<>();
			List<Integer> nestedLeafMappings = new ArrayList<>();
			//check if mappings are the same references
			Set<AbstractCodeMapping> mappingsAsSet = new LinkedHashSet<>();
			mappingsAsSet.addAll(mappings);
			Set<UMLOperationBodyMapper> mappersAsSet = new LinkedHashSet<>();
			mappersAsSet.addAll(mappers);
			if(mappingsAsSet.size() == 1 || (mappersAsSet.size() == 1 && mappersAsSet.iterator().next().getParentMapper() == null)) {
				continue;
			}
			while(mappingIterator.hasNext()) {
				AbstractCodeMapping mapping = mappingIterator.next();
				UMLOperationBodyMapper mapper = mapperIterator.next();
				if(mapping instanceof CompositeStatementObjectMapping) {
					CompositeStatementObject comp1 = (CompositeStatementObject)mapping.getFragment1();
					CompositeStatementObject comp2 = (CompositeStatementObject)mapping.getFragment2();
					List<String> stringRepresentation1 = comp1.stringRepresentation();
					List<String> stringRepresentation2 = comp2.stringRepresentation();
					int minSize = Math.min(stringRepresentation1.size(), stringRepresentation2.size());
					int identicalStatements = 0;
					for(int i=0; i<minSize; i++) {
						if(stringRepresentation1.get(i).equals(stringRepresentation2.get(i)) &&
								!stringRepresentation1.get(i).equals(LANG1.OPEN_BLOCK) && !stringRepresentation1.get(i).equals(LANG1.CLOSE_BLOCK)) {
							identicalStatements++;
						}
						else if(comp1.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE) && comp2.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE) &&
								!stringRepresentation1.get(i).equals(LANG1.OPEN_BLOCK) && !stringRepresentation1.get(i).equals(LANG1.CLOSE_BLOCK) &&
								mapping.containsReplacement(ReplacementType.VARIABLE_NAME) && i > 0) {
							//tolerate variable renames
							int editDistance = StringDistance.editDistance(stringRepresentation1.get(i), stringRepresentation2.get(i));
							for(Replacement r : mapping.getReplacements()) {
								if(r.getType().equals(ReplacementType.VARIABLE_NAME)) {
									if(editDistance == r.getBefore().length() && editDistance == r.getAfter().length()) {
										identicalStatements++;
										break;
									}
								}
							}
						}
					}
					identicalStatementsForCompositeMappings.add(identicalStatements);
					exactMappingsNestedUnderCompositeExcludingBlocks.add(mapper.exactMappingsNestedUnderCompositeExcludingBlocks((CompositeStatementObjectMapping)mapping));
					double score = ((CompositeStatementObjectMapping)mapping).getCompositeChildMatchingScore();
					compositeChildMatchingScores.add(score);
				}
				else {
					identicalStatementsForCompositeMappings.add(0);
					exactMappingsNestedUnderCompositeExcludingBlocks.add(0);
					compositeChildMatchingScores.add(0.0);
				}
				nestedLeafMappings.add(nestedLeafMappings(mapping, mapper));
				returnObjectLiteral.add(mapping.isReturnWithObjectLiteralCoveringEntireBody());
				callsExtractedInlinedMethod.add((mapper.containsExtractedOrInlinedOperationInvocation(mapping) || repeatsCall(mapping, mapper, mappers)) &&
						!callExistedBeforeExtraction(mapping, mapper, mappers));
				parentMappingFound.add(mapper.containsParentMapping(mapping));
				parentIsContainerBody.add(mapper.parentIsContainerBody(mapping));
				nestedMapper.add(mapper.isNested());
				identical.add(mapping.getFragment1().getString().equals(mapping.getFragment2().getString()));
				//one entry per mapping, as the indices of nonMappedNodes are the indices of the mappings
				if(mapper.getParentMapper() != null && mapper.getContainer1().equals(mapper.getParentMapper().getContainer1())) {
					//extract method scenario, also when the parent mapper maps the operation the extracted method delegates to,
					//i.e., the nested mapper of convertIfNecessary(a, b, c) under the mapper of convertIfNecessary(a, b) { return convertIfNecessary(a, b, null); }
					nonMappedNodes.add(mapper.nonMappedElementsT2());
				}
				else if(mapper.getParentMapper() != null && mapper.getContainer2().equals(mapper.getParentMapper().getContainer2())) {
					//inline method scenario
					nonMappedNodes.add(mapper.nonMappedElementsT1());
				}
				else {
					nonMappedNodes.add(0);
				}
				Set<ReplacementType> replacementTypes = mapper.getReplacementTypesExcludingParameterToArgumentMaps(mapping);
				//the argument of the call replaced with the returned expression changes the statement, even when the argument is passed as a parameter,
				//i.e., (dataset, self._decoder) = self._process_dataset(dataset) -> return dataset
				if(mapping.containsReplacement(ReplacementType.ARGUMENT_REPLACED_WITH_RETURN_EXPRESSION)) {
					replacementTypes.add(ReplacementType.ARGUMENT_REPLACED_WITH_RETURN_EXPRESSION);
				}
				replacementTypeCount.add(replacementTypes.size());
				boolean replacementFound = false;
				for(Replacement r : mapping.getReplacements()) {
					if((r.getBefore().equals(mapping.getFragment1().getString()) || (r.getBefore() + LANG1.STATEMENT_TERMINATION).equals(mapping.getFragment1().getString())) &&
							(r.getAfter().equals(mapping.getFragment2().getString()) || (r.getAfter() + LANG2.STATEMENT_TERMINATION).equals(mapping.getFragment2().getString()))) {
						replacementFound = true;
						break;
					}
					if(r instanceof MethodInvocationReplacement methodInvocationReplacement) {
						AbstractCall call1 = methodInvocationReplacement.getInvokedOperationBefore();
						AbstractCall call2 = methodInvocationReplacement.getInvokedOperationAfter();
						AbstractCall invocationCoveringTheEntireStatement1 = mapping.getFragment1().invocationCoveringEntireFragment();
						AbstractCall invocationCoveringTheEntireStatement2 = mapping.getFragment2().invocationCoveringEntireFragment();
						if(invocationCoveringTheEntireStatement1 != null && invocationCoveringTheEntireStatement2 != null) {
							continue;
						}
						AbstractCall assignmentCall1 = invocationCoveringTheEntireStatement1 == null ? mapping.getFragment1().assignmentInvocationCoveringEntireStatement() : invocationCoveringTheEntireStatement1;
						AbstractCall assignmentCall2 = invocationCoveringTheEntireStatement2 == null ? mapping.getFragment2().assignmentInvocationCoveringEntireStatement() : invocationCoveringTheEntireStatement2;	
						if(assignmentCall1 != null && assignmentCall2 != null && assignmentCall1.equals(call1) && assignmentCall2.equals(call2)) {
							replacementFound = true;
							break;
						}
					}
					if(mapping.getFragment1().getString().endsWith(LANG1.ASSIGNMENT + r.getBefore() + LANG1.STATEMENT_TERMINATION) && mapping.getFragment2().getString().endsWith(LANG2.ASSIGNMENT + r.getAfter() + LANG2.STATEMENT_TERMINATION)) {
						replacementFound = true;
						break;
					}
				}
				replacementCoversEntireStatement.add(replacementFound);
				boolean containsExtractInlineVariableRefactoring = false;
				for(Refactoring r : mapping.getRefactorings()) {
					if(r instanceof ExtractVariableRefactoring || r instanceof InlineVariableRefactoring) {
						containsExtractInlineVariableRefactoring = true;
						break;
					}
				}
				if(mapping.isIdenticalWithExtractedVariable() || mapping.isIdenticalWithInlinedVariable() || containsExtractInlineVariableRefactoring) {
					extractInlineOverlappingRefactoring.add(true);
				}
				else {
					extractInlineOverlappingRefactoring.add(false);
				}
				parentMappers.add(mapper.getParentMapper());
				editDistances.add(mapping.editDistance());
			}
			Set<Integer> indicesToBeRemoved = new LinkedHashSet<>();
			int parentMappingOfMovedComposite = parentMappingOfCompositeMovedToExtractedMethod(mappings, mappers);
			if(parentMappingOfMovedComposite != -1) {
				indicesToBeRemoved.add(parentMappingOfMovedComposite);
			}
			else if(singleCompositeWithMappedStatements(mappings, nestedLeafMappings) && !callsExtractedInlinedMethod.contains(true)) {
				//the only composite statement with mapped statements inside it wins, even when another one is identical,
				//i.e., if(filename.variant().is_some()) of the extracted from_tag_priority() loses to if(filename.variant().is_some() && !is_enabled(...)), which returns the same value (uv 1cd91fde),
				//unless the condition calls the extracted method, i.e., if(this.overflowBufferLen > 0) -> if(matchOverflow(structure)) (thymeleaf 378ba377)
				for(int i=0; i<nestedLeafMappings.size(); i++) {
					if(nestedLeafMappings.get(i) == 0) {
						indicesToBeRemoved.add(i);
					}
				}
			}
			else if(fragment instanceof CompositeStatementObject && inlinedToExtractedOperation(mappers) && nestedLeafMappings.contains(0) && Collections.max(nestedLeafMappings) > 0) {
				//the composite statements without any mapped statement inside them lose,
				//i.e., if(material.HasProperty("_BaseMap")) loses to if(materialObj.HasProperty("_BumpMap")) for if(TryGetNormalMap(materialAsset, out tempTexture)) (cvr-sdk-unity f0a0c3a1)
				for(int i=0; i<nestedLeafMappings.size(); i++) {
					if(nestedLeafMappings.get(i) == 0) {
						indicesToBeRemoved.add(i);
					}
				}
			}
			else if(inlinedToExtractedOperation(mappers) && !identical.contains(true) &&
					Collections.frequency(replacementTypeCount, Collections.min(replacementTypeCount)) == 1) {
				//a single mapping with the fewest replacements wins over the other mappings of the statement,
				//i.e., material.EmissiveFactor = ... and not pbr.BaseColorFactor = ... for pbr.BaseColorFactor = tempColor.ToNumericsColorRaw(); (cvr-sdk-unity f0a0c3a1)
				int minimum = Collections.min(replacementTypeCount);
				for(int i=0; i<replacementTypeCount.size(); i++) {
					if(replacementTypeCount.get(i) > minimum) {
						indicesToBeRemoved.add(i);
					}
				}
			}
			else if(returnedValueIsTailExpression(mappings)) {
				//the value is returned unchanged by the tail expression, and not by the statements returning another value,
				//i.e., return builder -> builder, and not return htmlString with builder inlined (leakcanary 50b3d175)
				for(int i=0; i<mappings.size(); i++) {
					if(!StringBasedHeuristics.returnedTailExpression(mappings.get(i).getFragment1(), mappings.get(i).getFragment2()) && !identical.get(i)) {
						indicesToBeRemoved.add(i);
					}
				}
			}
			else if(callsExtractedInlinedMethod.contains(true) && callsExtractedInlinedMethod.contains(false)) {
				int getterCount = 0;
				int setterCount = 0;
				boolean callerToExtractedMethodHasCompositeReplacement = false;
				for(int i=0; i<callsExtractedInlinedMethod.size(); i++) {
					if(callsExtractedInlinedMethod.get(i) == false) {
						//the extracted method is the container2 of its mapper, and the inlined method is the container1 of its mapper,
						//i.e., isEndMax() { return end == Character.MAX_VALUE; } inlined to contains(range) (commons-lang 13e38e1f)
						VariableDeclarationContainer extractedOrInlined = inlineMapper(mappers.get(i)) ? mappers.get(i).getContainer1() : mappers.get(i).getContainer2();
						if(extractedOrInlined.isGetter())
							getterCount++;
						if(extractedOrInlined.isSetter())
							setterCount++;
					}
					else {
						callerToExtractedMethodHasCompositeReplacement = mappings.get(i).containsCompositeReplacement() != null;
					}
				}
				if(!returnObjectLiteral.contains(false)) {
					//all statements are returning object literal and cover entire method body
					for(int i=0; i<callsExtractedInlinedMethod.size(); i++) {
						if(callsExtractedInlinedMethod.get(i) == false)
							indicesToBeRemoved.add(i);
					}
				}
				else if(getterCount == 0 && setterCount == 0) {
					int indexOfExtractedOrInlined = callsExtractedInlinedMethod.indexOf(false);
					for(int i=0; i<callsExtractedInlinedMethod.size(); i++) {
						if(callsExtractedInlinedMethod.get(i) == true && !callToExtractedInlinedMethodIsArgument(mappings.get(i), mappers.get(indexOfExtractedOrInlined)) && mappings.get(i).containsCompositeReplacement() == null) {
							//the statement calling the method matched as the same JSX element, which calls the method in one of its children, so the method replaces only that child,
							//i.e., return (<div className="card-body">...</div>); with {planningSessionStatusLabel(view.status)} in a <p>, and not return STATUS_LABELS[status]; in the method
							if(mappings.get(i).getReplacements().stream().anyMatch(r -> r.getType().equals(ReplacementType.JSX_ELEMENT))) {
								indicesToBeRemoved.add(indexOfExtractedOrInlined);
							}
							else {
								indicesToBeRemoved.add(i);
							}
						}
					}
				}
				if(matchingParentMappers(parentMappers, mappings) > 1) {
					if(parentMappingFound.contains(true)) {
						for(int i=0; i<parentMappingFound.size(); i++) {
							if(parentMappingFound.get(i) == false) {
								indicesToBeRemoved.add(i);
							}
						}
						determineIndicesToBeRemoved(nestedMapper, identical, exactMappingsNestedUnderCompositeExcludingBlocks, replacementTypeCount, replacementCoversEntireStatement, extractInlineOverlappingRefactoring, indicesToBeRemoved, editDistances, compositeChildMatchingScores);
					}
				}
				else if(callerToExtractedMethodHasCompositeReplacement) {
					determineIndicesToBeRemoved(nestedMapper, identical, exactMappingsNestedUnderCompositeExcludingBlocks, replacementTypeCount, replacementCoversEntireStatement, extractInlineOverlappingRefactoring, indicesToBeRemoved, editDistances, compositeChildMatchingScores);
				}
			}
			else if(!identical.contains(true) && mappings.stream().anyMatch(this::returnsDeclaredValue)) {
				//the method returning the declared value unchanged wins over the methods returning another value,
				//i.e., boolean dotOrSlash = (ch == '.' || ch == '/'); -> return ch == '.' || ch == '/'; and not return ch == ':' || ch == '@'; (spring-boot 868bba79),
				//but a composite replacement matches also another statement, i.e., if((identifierStart && dotOrSlash) || ch == ';' || ch == '[') -> return ch == ';' || ch == '[' || ch == '<' || ch == '>';
				for(int i=0; i<mappings.size(); i++) {
					if(!returnsDeclaredValue(mappings.get(i)) && mappings.get(i).containsCompositeReplacement() == null) {
						indicesToBeRemoved.add(i);
					}
				}
			}
			else if(parentMappingFound.contains(true)) {
				boolean anonymousClassDeclarationMatch = false;
				boolean splitConditional = false;
				boolean splitDeclaration = false;
				boolean returnedValue = false;
				for(int i=0; i<parentMappingFound.size(); i++) {
					if(parentMappingFound.get(i) == false) {
						//the extracted method returns the value of the statement, which the caller receives in a variable,
						//i.e., results.push({ id, ... }) -> return { id, ... } in the extracted method, and not results.push(building) after const building = toBuildingShape(...),
						//but not when the extracted method returns a small part of the statement, i.e., return TypeBindings.emptyBindings(); for newType = baseType.refine(subclass, tb, ...)
						if(parentIsContainerBody.get(i) == true && editDistances.get(i) < editDistances.get(parentMappingFound.indexOf(true)) && returnsValueReceivedInVariable(mappings.get(i), mappers.get(i), mappings.get(parentMappingFound.indexOf(true)), mappers.get(parentMappingFound.indexOf(true)))) {
							returnedValue = true;
							continue;
						}
						//check if composite mapping in index i has more identical statements
						boolean skip = false;
						if(!identicalStatementsForCompositeMappings.isEmpty()) {
							int indexOfTrueParentMapping = parentMappingFound.indexOf(true);
							if(identicalStatementsForCompositeMappings.get(i) > identicalStatementsForCompositeMappings.get(indexOfTrueParentMapping)) {
								skip = true;
							}
							if(mappings.get(i).getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
									mappings.get(i).getFragment2().getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT)) {
								String condition = mappings.get(i).getFragment2().getString().substring(3, mappings.get(i).getFragment2().getString().length()-1);
								String conditionOfTrueParentMapping = mappings.get(indexOfTrueParentMapping).getFragment2().getString().substring(3, mappings.get(indexOfTrueParentMapping).getFragment2().getString().length()-1);
								if(mappings.get(i).getFragment1().getString().contains(condition) && mappings.get(indexOfTrueParentMapping).getFragment1().getString().contains(conditionOfTrueParentMapping)) {
									splitConditional = true;
								}
							}
						}
						if(parentIsContainerBody.get(i) == true && editDistances.get(i).equals(editDistances.get(parentMappingFound.indexOf(true))) &&
								!mappings.get(i).getFragment1().getString().startsWith(LANG1.RETURN_SPACE) && !mappings.get(i).getFragment2().getString().startsWith(LANG2.RETURN_SPACE)) {
							skip = true;
						}
						if(parentIsContainerBody.get(i) == true && mappings.get(i).getFragment1().getAnonymousClassDeclarations().size() > 0 && mappings.get(i).getFragment2().getAnonymousClassDeclarations().size() > 0 &&
								!mappings.get(i).getFragment1().getLANG().equals(Constants.TYPESCRIPT) && !mappings.get(i).getFragment2().getLANG().equals(Constants.TYPESCRIPT)) {
							skip = true;
							anonymousClassDeclarationMatch = true;
						}
						List<VariableDeclaration> fragment2VariableDeclarations = mappings.get(i).getFragment2().getVariableDeclarations();
						if(parentIsContainerBody.get(i) == true && fragment2VariableDeclarations.size() > 0 &&
								mappings.get(parentMappingFound.indexOf(true)).getFragment2().getString().startsWith(fragment2VariableDeclarations.get(0).getVariableName() + LANG2.ASSIGNMENT)) {
							skip = true;
							splitDeclaration = true;
						}
						if(parentIsContainerBody.get(i) == true && fragment2VariableDeclarations.size() > 0 && mappings.get(i).getFragment1().getString().startsWith(fragment2VariableDeclarations.get(0).getVariableName() + LANG1.ASSIGNMENT)) {
							skip = true;
						}
						if(extractInlineOverlappingRefactoring.get(i)) {
							skip = true;
						}
						if(!skip) {
							indicesToBeRemoved.add(i);
						}
					}
				}
				if(returnedValue)
					indicesToBeRemoved.add(parentMappingFound.indexOf(true));
				else if(!anonymousClassDeclarationMatch && !splitConditional && !splitDeclaration)
					determineIndicesToBeRemovedAmongRemaining(nestedMapper, identical, exactMappingsNestedUnderCompositeExcludingBlocks, replacementTypeCount, replacementCoversEntireStatement, extractInlineOverlappingRefactoring, indicesToBeRemoved, editDistances, compositeChildMatchingScores);
			}
			else if(parentIsContainerBody.contains(true)) {
				boolean splitConditional = false;
				boolean splitDeclaration = false;
				for(int i=0; i<parentIsContainerBody.size(); i++) {
					if(parentIsContainerBody.get(i) == false && !nestedMapper.get(parentIsContainerBody.indexOf(true))) {
						//check if composite mapping in index i has more identical statements
						boolean skip = false;
						if(!identicalStatementsForCompositeMappings.isEmpty()) {
							int indexOfTrueParentIsContainerBody = parentIsContainerBody.indexOf(true);
							if(identicalStatementsForCompositeMappings.get(i) > identicalStatementsForCompositeMappings.get(indexOfTrueParentIsContainerBody)) {
								skip = true;
							}
							if(mappings.get(i).getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
									mappings.get(i).getFragment2().getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
									mappings.get(indexOfTrueParentIsContainerBody).getFragment2().getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT)) {
								String condition = mappings.get(i).getFragment2().getString().substring(3, mappings.get(i).getFragment2().getString().length()-1);
								String conditionOfTrueParentIsContainerBody = mappings.get(indexOfTrueParentIsContainerBody).getFragment2().getString().substring(3, mappings.get(indexOfTrueParentIsContainerBody).getFragment2().getString().length()-1);
								if(mappings.get(i).getFragment1().getString().contains(condition) && mappings.get(indexOfTrueParentIsContainerBody).getFragment1().getString().contains(conditionOfTrueParentIsContainerBody)) {
									splitConditional = true;
								}
							}
						}
						List<VariableDeclaration> fragment2VariableDeclarations = mappings.get(parentIsContainerBody.indexOf(true)).getFragment2().getVariableDeclarations();
						if(fragment2VariableDeclarations.size() > 0 &&
								mappings.get(i).getFragment2().getString().startsWith(fragment2VariableDeclarations.get(0).getVariableName() + LANG2.ASSIGNMENT)) {
							skip = true;
							splitDeclaration = true;
						}
						if(!skip) {
							indicesToBeRemoved.add(i);
						}
					}
				}
				if(!parentIsContainerBody.contains(false)) {
					if(mappings.get(0).getFragment1() instanceof AbstractExpression &&
							(mappings.get(0).getFragment1().getString().contains(LANG1.OR) ||
							mappings.get(0).getFragment1().getString().contains(LANG1.AND))) {
						splitConditional = true;
					}
				}
				if(!splitConditional && !splitDeclaration)
					determineIndicesToBeRemoved(nestedMapper, identical, exactMappingsNestedUnderCompositeExcludingBlocks, replacementTypeCount, replacementCoversEntireStatement, extractInlineOverlappingRefactoring, indicesToBeRemoved, editDistances, compositeChildMatchingScores);
			}
			else {
				determineIndicesToBeRemoved(nestedMapper, identical, exactMappingsNestedUnderCompositeExcludingBlocks, replacementTypeCount, replacementCoversEntireStatement, extractInlineOverlappingRefactoring, indicesToBeRemoved, editDistances, compositeChildMatchingScores);
			}
			if(indicesToBeRemoved.isEmpty() && matchingParentMappers(parentMappers, mappings) == parentMappers.size()) {
				int minimum = nonMappedNodes.get(0);
				for(int i=1; i<nonMappedNodes.size(); i++) {
					if(nonMappedNodes.get(i) < minimum) {
						minimum = nonMappedNodes.get(i);
					}
				}
				for(int i=0; i<nonMappedNodes.size(); i++) {
					if(nonMappedNodes.get(i) > minimum) {
						indicesToBeRemoved.add(i);
					}
				}
			}
			//the entire body of the method moved to the extracted method, so the method keeps none of its statements,
			//i.e., return (MCA_MORE); of mca_opt_char() moved to mca_opt_nonfirst_char(), and not to the end of the code moved from mca_char() to mca_opt_char() (less 8a6b8185)
			if(indicesToBeRemoved.isEmpty() && identicalExtractedMethodMapper != null) {
				int indexOfParentMapper = mappers.indexOf(identicalExtractedMethodMapper.getParentMapper());
				if(indexOfParentMapper != -1) {
					indicesToBeRemoved.add(indexOfParentMapper);
				}
			}
			mappingIterator = mappings.iterator();
			mapperIterator = mappers.iterator();
			int index = 0;
			boolean atLeastOneMappingCallsExtractedOrInlinedMethodWithVariableDeclarationOrThrow = 
					returnObjectLiteral.contains(false) &&
					atLeastOneMappingCallsExtractedOrInlinedMethodWithVariableDeclarationOrThrow(mappings, mappers);
			while(mappingIterator.hasNext()) {
				AbstractCodeMapping mapping = mappingIterator.next();
				UMLOperationBodyMapper mapper = mapperIterator.next();
				if(indicesToBeRemoved.contains(index)) {
					if(!atLeastOneMappingCallsExtractedOrInlinedMethodWithVariableDeclarationOrThrow) {
						removeMapping(mapping, mapper, mappers);
						updatedMappers.add(mapper);
					}
				}
				index++;
			}
		}
		updateRefactorings(updatedMappers, refactorings);
	}

	private static boolean returnedValueIsTailExpression(List<AbstractCodeMapping> mappings) {
		for(AbstractCodeMapping mapping : mappings) {
			if(StringBasedHeuristics.returnedTailExpression(mapping.getFragment1(), mapping.getFragment2())) {
				return true;
			}
		}
		return false;
	}

	private boolean returnsDeclaredValue(AbstractCodeMapping mapping) {
		return returnsDeclaredValue(mapping.getFragment1(), mapping.getFragment2(), LANG2) || returnsDeclaredValue(mapping.getFragment2(), mapping.getFragment1(), LANG1);
	}

	private static boolean returnsDeclaredValue(AbstractCodeFragment declaration, AbstractCodeFragment returned, Constants LANG) {
		if(declaration.getVariableDeclarations().size() != 1 || declaration.getVariableDeclarations().get(0).getInitializer() == null) {
			return false;
		}
		String initializer = declaration.getVariableDeclarations().get(0).getInitializer().getString();
		String value = returned.isBlockTailExpression() ? returned.getString().strip() : returnedExpression(returned.getString(), LANG);
		return value != null && (value.equals(initializer) || AbstractCall.isParenthesized(value, initializer) || AbstractCall.isParenthesized(initializer, value));
	}

	//a block follows its composite statement, i.e., the block of the if statement, whose statements are extracted, has no mapped statement inside it
	private static boolean singleCompositeWithMappedStatements(List<AbstractCodeMapping> mappings, List<Integer> nestedLeafMappings) {
		for(AbstractCodeMapping mapping : mappings) {
			if(!(mapping instanceof CompositeStatementObjectMapping) || mapping.getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
				return false;
			}
		}
		return Collections.frequency(nestedLeafMappings, 0) == nestedLeafMappings.size() - 1;
	}

	private static int nestedLeafMappings(AbstractCodeMapping compositeMapping, UMLOperationBodyMapper mapper) {
		int count = 0;
		for(AbstractCodeMapping mapping : mapper.getMappings()) {
			if(mapping instanceof LeafMapping && !mapping.equals(compositeMapping) &&
					compositeMapping.getFragment1().getLocationInfo().subsumes(mapping.getFragment1().getLocationInfo()) &&
					compositeMapping.getFragment2().getLocationInfo().subsumes(mapping.getFragment2().getLocationInfo())) {
				count++;
			}
		}
		return count;
	}

	//an operation inlined to an operation, which is itself extracted, competes with the mapper of the extracted operation
	private static boolean inlinedToExtractedOperation(List<UMLOperationBodyMapper> mappers) {
		for(UMLOperationBodyMapper mapper : mappers) {
			if(inlineMapper(mapper) && mapper.getParentMapper().getParentMapper() != null && !inlineMapper(mapper.getParentMapper()) && mappers.contains(mapper.getParentMapper())) {
				return true;
			}
		}
		return false;
	}

	private static boolean inlineMapper(UMLOperationBodyMapper mapper) {
		return mapper.getParentMapper() != null && !mapper.getContainer1().equals(mapper.getParentMapper().getContainer1()) && mapper.getContainer2().equals(mapper.getParentMapper().getContainer2());
	}

	private boolean returnsValueReceivedInVariable(AbstractCodeMapping extractedMapping, UMLOperationBodyMapper extractedMapper, AbstractCodeMapping parentMapping, UMLOperationBodyMapper parentMapper) {
		AbstractCall call = extractedMapper.getOperationInvocation();
		if(call == null || !extractedMapping.getFragment2().getString().startsWith(LANG2.RETURN_SPACE) ||
				!extractedMapper.getContainer1().equals(parentMapper.getContainer1()) || parentMapping.getFragment2().getString().startsWith(LANG2.RETURN_SPACE)) {
			return false;
		}
		for(VariableDeclaration declaration : parentMapper.getContainer2().getAllVariableDeclarations()) {
			AbstractCall initializerCall = declaration.getInitializer() != null ? declaration.getInitializer().invocationCoveringEntireFragment() : null;
			if(initializerCall != null && initializerCall.actualString().equals(call.actualString())) {
				for(LeafExpression variable : parentMapping.getFragment2().getVariables()) {
					if(variable.getString().equals(declaration.getVariableName()) || variable.getString().startsWith(declaration.getVariableName() + ".")) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private boolean callToExtractedInlinedMethodIsArgument(AbstractCodeMapping mapping, UMLOperationBodyMapper mapper) {
		if(mapper.getOperationInvocation() != null) {
			AbstractCodeFragment fragment1 = mapping.getFragment1();
			for(AbstractCall call : fragment1.getCreations()) {
				if(call.arguments().contains(mapper.getOperationInvocation().actualString())) {
					return true;
				}
			}
			for(AbstractCall call : fragment1.getMethodInvocations()) {
				if(call.arguments().contains(mapper.getOperationInvocation().actualString())) {
					return true;
				}
			}
			AbstractCodeFragment fragment2 = mapping.getFragment2();
			for(AbstractCall call : fragment2.getCreations()) {
				if(call.arguments().contains(mapper.getOperationInvocation().actualString())) {
					return true;
				}
			}
			for(AbstractCall call : fragment2.getMethodInvocations()) {
				if(call.arguments().contains(mapper.getOperationInvocation().actualString())) {
					return true;
				}
			}
		}
		return false;
	}

	private boolean atLeastOneMappingCallsExtractedOrInlinedMethodWithVariableDeclarationOrThrow(List<AbstractCodeMapping> mappings, List<UMLOperationBodyMapper> mappers) {
		Set<AbstractCall> operationInvocations = new LinkedHashSet<>();
		for(UMLOperationBodyMapper mapper : mappers) {
			//the call of a method, which is the caller of another method in the mappers, is not in the mapped statements,
			//i.e., FillProperties(...) for ExportPBRMetallicRoughness(materialObj) inlined to the extracted FillProperties (cvr-sdk-unity f0a0c3a1)
			if(mapper.getOperationInvocation() != null && mappers.stream().noneMatch(m -> m.getParentMapper() == mapper)) {
				operationInvocations.add(mapper.getOperationInvocation());
			}
		}
		//a call is counted once, as the text of the call may be also in the statement of the called method, i.e., handle = queue.peek(); and return queue.peek(); in peek() (drools 1bf2875e)
		Set<AbstractCall> matchedInvocations = new LinkedHashSet<>();
		boolean identicalMapping = false;
		for(int i=0; i<mappings.size(); i++) {
			AbstractCodeMapping mapping = mappings.get(i);
			String s1 = mapping.getFragment1().getString();
			String s2 = mapping.getFragment2().getString();
			if(s1.equals(s2) || StringBasedHeuristics.differOnlyInThis(s1, s2, LANG1, LANG2)) {
				identicalMapping = true;
			}
			if(callExistedBeforeExtraction(mapping, mappers.get(i), mappers)) {
				continue;
			}
			for(AbstractCall operationInvocation : operationInvocations) {
				if(callsExtractedOrInlinedMethodWithVariableDeclarationOrThrow(mapping, operationInvocation)) {
					matchedInvocations.add(operationInvocation);
				}
			}
		}
		if(matchedInvocations.size() == operationInvocations.size() && matchedInvocations.size() > 0 && !identicalMapping) {
			return true;
		}
		return false;
	}

	private boolean callsExtractedOrInlinedMethodWithVariableDeclarationOrThrow(AbstractCodeMapping mapping, AbstractCall operationInvocation) {
		if(operationInvocation != null) {
			if(stringBasedInvocationMatch(mapping.getFragment1(), operationInvocation, LANG1)) {
				return true;
			}
			if(stringBasedInvocationMatch(mapping.getFragment2(), operationInvocation, LANG2)) {
				return true;
			}
		}
		return false;
	}

	private boolean stringBasedInvocationMatch(AbstractCodeFragment callFragment, AbstractCall operationInvocation, Constants LANG) {
		AbstractCall invocation = callFragment.invocationCoveringEntireFragment();
		if(invocation == null) {
			invocation = callFragment.fieldAssignmentInvocationCoveringEntireStatement(classDiff);
			//the assigned variable is not a field of the class, i.e., manager.HorizonGroundColor = Utils.GetColorFromTexture(rend, hit.textureCoord); (CEASAR d3a1e212)
			if(invocation == null) {
				invocation = callFragment.assignmentInvocationCoveringEntireStatement();
			}
			if(invocation != null && invocation.actualString().equals(operationInvocation.actualString())) {
				return true;
			}
		}
		if(invocation == null && callFragment.getVariableDeclarations().size() > 0) {
			for(AbstractCall call : callFragment.getMethodInvocations()) {
				if(call.actualString().equals(operationInvocation.actualString())) {
					return true;
				}
			}
		}
		if(invocation != null && invocation.actualString().equals(operationInvocation.actualString())) {
			if(invocation.getCoverage().equals(StatementCoverageType.VARIABLE_DECLARATION_INITIALIZER_CALL)) {
				return true;
			}
			if(callFragment instanceof AbstractExpression) {
				return true;
			}
			String expression = invocation.getExpression();
			if(expression != null && !expression.equals(LANG.THIS) && !Character.isUpperCase(expression.charAt(0))) {
				return true;
			}
		}
		if(invocation != null) {
			for(String argument : invocation.arguments()) {
				if(argument.contains(operationInvocation.actualString())) {
					return true;
				}
			}
			if(invocation.getExpression() != null && invocation.getExpression().equals(operationInvocation.actualString())) {
				return true;
			}
		}
		AbstractCall creation = callFragment.creationCoveringEntireFragment();
		if(creation != null && creation.actualString().contains(operationInvocation.actualString())) {
			return true;
		}
		return false;
	}

	private int matchingParentMappers(List<UMLOperationBodyMapper> parentMappers, List<AbstractCodeMapping> mappings) {
		int matchingParentMappers = 1;
		for(int i=1; i<parentMappers.size(); i++) {
			if(parentMappers.get(i) != null && parentMappers.get(i).equals(parentMappers.get(i-1))) {
				boolean identicalMapping = mappings.get(i).getFragment1().equals(mappings.get(i-1).getFragment1()) &&
						mappings.get(i).getFragment2().equals(mappings.get(i-1).getFragment2());
				if(!identicalMapping)
					matchingParentMappers++;
			}
		}
		return matchingParentMappers;
	}

	//the mappings that are not already removed still compete, i.e., for(match : matches) is mapped by the parent mapper to for(arg : call.arguments()) with replacements,
	//and exactly by the mappers of addRow, extracted twice, so the mapping of the second extraction, without a parent mapping, is removed and the parent mapping still loses
	private void determineIndicesToBeRemovedAmongRemaining(List<Boolean> nestedMapper, List<Boolean> identical,
			List<Integer> exactMappingsNestedUnderCompositeExcludingBlocks,
			List<Integer> replacementTypeCount, List<Boolean> replacementCoversEntireStatement,
			List<Boolean> extractInlineOverlappingRefactoring, Set<Integer> indicesToBeRemoved, List<Double> editDistances, List<Double> compositeChildMatchingScores) {
		List<Integer> remaining = new ArrayList<>();
		for(int i=0; i<identical.size(); i++) {
			if(!indicesToBeRemoved.contains(i)) {
				remaining.add(i);
			}
		}
		if(remaining.size() < 2) {
			return;
		}
		Set<Integer> remainingIndicesToBeRemoved = new LinkedHashSet<>();
		determineIndicesToBeRemoved(sublist(nestedMapper, remaining), sublist(identical, remaining), sublist(exactMappingsNestedUnderCompositeExcludingBlocks, remaining),
				sublist(replacementTypeCount, remaining), sublist(replacementCoversEntireStatement, remaining), sublist(extractInlineOverlappingRefactoring, remaining),
				remainingIndicesToBeRemoved, sublist(editDistances, remaining), sublist(compositeChildMatchingScores, remaining));
		for(int index : remainingIndicesToBeRemoved) {
			indicesToBeRemoved.add(remaining.get(index));
		}
	}

	private static <T> List<T> sublist(List<T> list, List<Integer> indices) {
		List<T> sublist = new ArrayList<>();
		for(int index : indices) {
			sublist.add(list.get(index));
		}
		return sublist;
	}

	//an element split between an extracted component and the caller, which passes the children that did not move to the component, so both mappings are kept,
	//i.e., return (<View style={page}><Title>About</Title><Scroll>{cards}</Scroll></View>); mapped to the element returned by PageScaffold, and to return (<PageScaffold title="About">{cards}</PageScaffold>);
	private static boolean splitElement(List<AbstractCodeMapping> mappings, List<UMLOperationBodyMapper> mappers) {
		if(mappings.size() != 2) {
			return false;
		}
		for(int i=0; i<2; i++) {
			UMLOperationBodyMapper childMapper = mappers.get(i);
			if(childMapper.getParentMapper() != null && childMapper.getParentMapper().equals(mappers.get(1-i)) &&
					childMapper.getOperationInvocation() instanceof JsxElement element && !element.getChildren().isEmpty() &&
					childMapper.containsExtractedOperationInvocation(mappings.get(1-i))) {
				return true;
			}
		}
		return false;
	}

	//a declaration split into a declaration of the same variable without initializer and a later assignment of the variable, which are both mapped to it,
	//i.e., struct vm_struct *vm = task_stack_vm_area(tsk); mapped to struct vm_struct *vm; and vm = task_stack_vm_area(tsk); in the same block
	private static boolean splitDeclaration(List<AbstractCodeMapping> mappings, List<UMLOperationBodyMapper> mappers) {
		if(mappings.size() != 2 || mappers.get(0) != mappers.get(1) || mappings.get(0).getFragment1() != mappings.get(1).getFragment1() || mappings.get(0).getFragment1().getVariableDeclarations().size() != 1) {
			return false;
		}
		VariableDeclaration declaration1 = mappings.get(0).getFragment1().getVariableDeclarations().get(0);
		for(int i=0; i<2; i++) {
			AbstractCodeMapping declarationMapping = mappings.get(i);
			AbstractCodeMapping assignmentMapping = mappings.get(1 - i);
			List<VariableDeclaration> declarations2 = declarationMapping.getFragment2().getVariableDeclarations();
			if(assignmentMapping.isSplitVariableDeclaration() && declarations2.size() == 1 && declarations2.get(0).getInitializer() == null &&
					declarations2.get(0).getVariableName().equals(declaration1.getVariableName()) && assignmentMapping.getFragment2().getVariableDeclarations().isEmpty()) {
				return true;
			}
		}
		return false;
	}

	private void determineIndicesToBeRemoved(List<Boolean> nestedMapper, List<Boolean> identical,
			List<Integer> exactMappingsNestedUnderCompositeExcludingBlocks,
			List<Integer> replacementTypeCount, List<Boolean> replacementCoversEntireStatement,
			List<Boolean> extractInlineOverlappingRefactoring, Set<Integer> indicesToBeRemoved, List<Double> editDistances, List<Double> compositeChildMatchingScores) {
		if(indicesToBeRemoved.isEmpty()) {
			if(nestedMapper.contains(false)) {
				double editDistanceFalseNestedMapper = editDistances.get(nestedMapper.indexOf(false));
				for(int i=0; i<nestedMapper.size(); i++) {
					if(nestedMapper.get(i) == true && identical.get(i) == false && editDistances.get(i) > editDistanceFalseNestedMapper) {
						indicesToBeRemoved.add(i);
					}
				}
			}
			if(identical.contains(true)) {
				for(int i=0; i<identical.size(); i++) {
					if(identical.get(i) == false) {
						indicesToBeRemoved.add(i);
					}
				}
				if(indicesToBeRemoved.isEmpty()) {
					int zeroCount = 0;
					for(int i=0; i<exactMappingsNestedUnderCompositeExcludingBlocks.size(); i++) {
						if(exactMappingsNestedUnderCompositeExcludingBlocks.get(i) == 0) {
							zeroCount++;
						}
					}
					if(zeroCount == 1) {
						for(int i=0; i<exactMappingsNestedUnderCompositeExcludingBlocks.size(); i++) {
							if(exactMappingsNestedUnderCompositeExcludingBlocks.get(i) == 0) {
								indicesToBeRemoved.add(i);
							}
						}
					}
				}
			}
			else {
				int zeroCount = 0;
				for(int i=0; i<exactMappingsNestedUnderCompositeExcludingBlocks.size(); i++) {
					if(exactMappingsNestedUnderCompositeExcludingBlocks.get(i) == 0) {
						zeroCount++;
					}
				}
				if(zeroCount == 1) {
					for(int i=0; i<exactMappingsNestedUnderCompositeExcludingBlocks.size(); i++) {
						if(exactMappingsNestedUnderCompositeExcludingBlocks.get(i) == 0) {
							indicesToBeRemoved.add(i);
						}
					}
				}
				if(indicesToBeRemoved.isEmpty()) {
					boolean allReplacementsCoverEntireStatement = false;
					if(replacementCoversEntireStatement.contains(false)) {
						for(int i=0; i<replacementCoversEntireStatement.size(); i++) {
							if(replacementCoversEntireStatement.get(i) == true) {
								indicesToBeRemoved.add(i);
							}
						}
					}
					else {
						allReplacementsCoverEntireStatement = true;
					}
					if(!allReplacementsCoverEntireStatement) {
						double maximumCompositeChildMatchingScore = compositeChildMatchingScores.get(0);
						for(int i=1; i<compositeChildMatchingScores.size(); i++) {
							if(compositeChildMatchingScores.get(i) > maximumCompositeChildMatchingScore) {
								maximumCompositeChildMatchingScore = compositeChildMatchingScores.get(i);
							}
						}
						for(int i=0; i<compositeChildMatchingScores.size(); i++) {
							if(compositeChildMatchingScores.get(i) < maximumCompositeChildMatchingScore) {
								indicesToBeRemoved.add(i);
							}
						}
						if(indicesToBeRemoved.isEmpty()) {
							int minimum = replacementTypeCount.get(0);
							for(int i=1; i<replacementTypeCount.size(); i++) {
								if(replacementTypeCount.get(i) < minimum && replacementCoversEntireStatement.get(i) == false) {
									minimum = replacementTypeCount.get(i);
								}
							}
							for(int i=0; i<replacementTypeCount.size(); i++) {
								if(replacementTypeCount.get(i) > minimum && !extractInlineOverlappingRefactoring.get(i) == true) {
									indicesToBeRemoved.add(i);
								}
							}
						}
					}
				}
				if(indicesToBeRemoved.isEmpty()) {
					double maximumCompositeChildMatchingScore = compositeChildMatchingScores.get(0);
					for(int i=1; i<compositeChildMatchingScores.size(); i++) {
						if(compositeChildMatchingScores.get(i) > maximumCompositeChildMatchingScore) {
							maximumCompositeChildMatchingScore = compositeChildMatchingScores.get(i);
						}
					}
					for(int i=0; i<compositeChildMatchingScores.size(); i++) {
						if(compositeChildMatchingScores.get(i) < maximumCompositeChildMatchingScore) {
							indicesToBeRemoved.add(i);
						}
					}
					if(indicesToBeRemoved.isEmpty()) {
						double minimumEditDistance = editDistances.get(0);
						for(int i=1; i<editDistances.size(); i++) {
							if(editDistances.get(i) < minimumEditDistance) {
								minimumEditDistance = editDistances.get(i);
							}
						}
						for(int i=0; i<editDistances.size(); i++) {
							if(editDistances.get(i) > minimumEditDistance) {
								indicesToBeRemoved.add(i);
							}
						}
					}
				}
			}
		}
	}

	private void removeMapping(AbstractCodeMapping mapping, UMLOperationBodyMapper mapper, List<UMLOperationBodyMapper> mappers) {
		mapper.removeMapping(mapping);
		for(LeafMapping leafMapping : mapping.getSubExpressionMappings()) {
			mapper.removeMapping(leafMapping);
		}
		if(mapping instanceof LeafMapping) {
			if(!mapper.getNonMappedLeavesT1().contains(mapping.getFragment1())) {
				mapper.getNonMappedLeavesT1().add(mapping.getFragment1());
			}
			if(!mapper.getNonMappedLeavesT2().contains(mapping.getFragment2())) {
				mapper.getNonMappedLeavesT2().add(mapping.getFragment2());
			}
		}
		else if(mapping instanceof CompositeStatementObjectMapping) {
			if(!mapper.getNonMappedInnerNodesT1().contains(mapping.getFragment1())) {
				mapper.getNonMappedInnerNodesT1().add((CompositeStatementObject) mapping.getFragment1());
			}
			if(!mapper.getNonMappedInnerNodesT2().contains(mapping.getFragment2())) {
				mapper.getNonMappedInnerNodesT2().add((CompositeStatementObject) mapping.getFragment2());
			}
		}
		//remove refactorings based on mapping
		Set<Refactoring> refactoringsAfterPostProcessing = mapper.getRefactoringsAfterPostProcessing();
		Set<Refactoring> otherMapperRefactoringsAfterPostProcessing = new LinkedHashSet<>();
		for(UMLOperationBodyMapper otherMapper : mappers) {
			boolean equalMappers = otherMapper.equals(mapper) && otherMapper.getMappings().equals(mapper.getMappings());
			if(!equalMappers) {
				otherMapperRefactoringsAfterPostProcessing.addAll(otherMapper.getRefactoringsAfterPostProcessing());
			}
		}
		for(Refactoring r : refactoringsAfterPostProcessing) {
			if(r instanceof ReferenceBasedRefactoring) {
				ReferenceBasedRefactoring referenceBased = (ReferenceBasedRefactoring)r;
				Set<AbstractCodeMapping> references = referenceBased.getReferences();
				//the refactoring is kept, when an exact mapping of the mapper still supports it, i.e., Rename Parameter materialObj to materialAsset in FillProperties() (cvr-sdk-unity f0a0c3a1)
				boolean supportedByExactMapping = references.stream().anyMatch(reference -> reference.isExact() && mapper.getMappings().contains(reference));
				if(references.contains(mapping) && !supportedByExactMapping && !otherMapperRefactoringsAfterPostProcessing.contains(r)) {
					refactoringsToBeRemoved.add(r);
				}
			}
			else if(r instanceof InvertConditionRefactoring) {
				InvertConditionRefactoring invert = (InvertConditionRefactoring)r;
				if(mapping.getFragment1().equals(invert.getOriginalConditional()) && mapping.getFragment2().equals(invert.getInvertedConditional())
						 && !otherMapperRefactoringsAfterPostProcessing.contains(r)) {
					refactoringsToBeRemoved.add(r);
				}
			}
			else if(r instanceof ReplaceLoopWithPipelineRefactoring) {
				ReplaceLoopWithPipelineRefactoring replace = (ReplaceLoopWithPipelineRefactoring)r;
				if(replace.getCodeFragmentsBefore().contains(mapping.getFragment1()) || replace.getCodeFragmentsAfter().contains(mapping.getFragment2())) {
					refactoringsToBeRemoved.add(r);
				}
			}
			else if(r instanceof ReplaceConditionalWithTernaryRefactoring) {
				ReplaceConditionalWithTernaryRefactoring replace = (ReplaceConditionalWithTernaryRefactoring)r;
				if(mapping.getFragment1().equals(replace.getOriginalConditional()) || mapping.getFragment2().equals(replace.getTernaryConditional())) {
					boolean ternaryCallsExtractedMethod = false;
					for(UMLOperationBodyMapper childMapper : mapper.getChildMappers()) {
						List<AbstractCall> calls = mapping.getFragment2().getMethodInvocations();
						for(AbstractCall call : calls) {
							if(call.matchesOperation(childMapper.getContainer2(), mapper.getContainer2(), classDiff, mapper.getModelDiff())) {
								ternaryCallsExtractedMethod = true;
								break;
							}
						}
					}
					if(!ternaryCallsExtractedMethod) {
						refactoringsToBeRemoved.add(r);
					}
				}
			}
		}
		refactoringsAfterPostProcessing.removeAll(refactoringsToBeRemoved);
	}

	private void updateRefactorings(Set<UMLOperationBodyMapper> updatedMappers, Collection<Refactoring> refactorings) {
		for(Refactoring ref : refactorings) {
			if(ref instanceof ExtractOperationRefactoring) {
				ExtractOperationRefactoring refactoring = (ExtractOperationRefactoring)ref;
				if(updatedMappers.contains(refactoring.getBodyMapper())) {
					if(refactoring.getBodyMapper().getMappings().size() == 0 || refactoring.getBodyMapper().containsOnlyBlockMappings()) {
						refactoringsToBeRemoved.add(refactoring);
					}
					else {
						refactoring.updateMapperInfo();
					}
				}
			}
			else if(ref instanceof InlineOperationRefactoring) {
				InlineOperationRefactoring refactoring = (InlineOperationRefactoring)ref;
				if(updatedMappers.contains(refactoring.getBodyMapper())) {
					if(refactoring.getBodyMapper().getMappings().size() == 0 || refactoring.getBodyMapper().containsOnlyBlockMappings()) {
						refactoringsToBeRemoved.add(refactoring);
					}
					else {
						refactoring.updateMapperInfo();
					}
				}
			}
			else if(ref instanceof MoveCodeRefactoring) {
				MoveCodeRefactoring refactoring = (MoveCodeRefactoring)ref;
				if(updatedMappers.contains(refactoring.getBodyMapper())) {
					if(refactoring.getBodyMapper().getMappings().size() == 0 || refactoring.getBodyMapper().containsOnlyBlockMappings()) {
						refactoringsToBeRemoved.add(refactoring);
					}
					else {
						refactoring.updateMapperInfo();
					}
				}
			}
		}
		refactorings.removeAll(refactoringsToBeRemoved);
	}

	//in extracted or inlined code, a return of no value paired with a return of a value, i.e., return std::nullopt -> return target_key,
	//unless a return is the whole body of its method, and the blocks mapped only through such a pair
	public void removeNoValueReturnedAsValue(UMLOperationBodyMapper mapper, Collection<Refactoring> refactorings) {
		Set<UMLOperationBodyMapper> updatedMappers = new LinkedHashSet<>();
		if(mapper.getContainer1().singleReturnStatement() == null && mapper.getContainer2().singleReturnStatement() == null) {
			List<AbstractCodeMapping> toBeRemoved = new ArrayList<>();
			for(AbstractCodeMapping mapping : mapper.getMappings()) {
				if(mapping instanceof LeafMapping && noValueReturnedAsValue(mapping)) {
					toBeRemoved.add(mapping);
				}
			}
			for(AbstractCodeMapping mapping : new ArrayList<>(toBeRemoved)) {
				CompositeStatementObject parent1 = mapping.getFragment1().getParent();
				CompositeStatementObject parent2 = mapping.getFragment2().getParent();
				for(AbstractCodeMapping other : mapper.getMappings()) {
					if(other.getFragment1().equals(parent1) && other.getFragment2().equals(parent2) &&
							parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK) && !mapsNestedStatement(mapper, parent1, parent2, toBeRemoved)) {
						toBeRemoved.add(other);
					}
				}
			}
			List<UMLOperationBodyMapper> mappers = List.of(mapper);
			for(AbstractCodeMapping mapping : toBeRemoved) {
				removeMapping(mapping, mapper, mappers);
				updatedMappers.add(mapper);
			}
		}
		updateRefactorings(updatedMappers, refactorings);
	}

	//another mapping than the removed ones maps statements directly nested in the blocks
	private static boolean mapsNestedStatement(UMLOperationBodyMapper mapper, CompositeStatementObject block1, CompositeStatementObject block2, List<AbstractCodeMapping> removed) {
		for(AbstractCodeMapping mapping : mapper.getMappings()) {
			if(!removed.contains(mapping) && block1.equals(mapping.getFragment1().getParent()) && block2.equals(mapping.getFragment2().getParent())) {
				return true;
			}
		}
		return false;
	}

	private boolean noValueReturnedAsValue(AbstractCodeMapping mapping) {
		Set<Replacement> replacements = mapping.getReplacements();
		if(replacements.size() != 1) {
			return false;
		}
		String expression1 = returnedExpression(mapping.getFragment1().getString(), LANG1);
		String expression2 = returnedExpression(mapping.getFragment2().getString(), LANG2);
		if(expression1 == null || expression2 == null) {
			return false;
		}
		Replacement replacement = replacements.iterator().next();
		if(!replacement.getBefore().equals(expression1) || !replacement.getAfter().equals(expression2)) {
			return false;
		}
		return noValue(expression1, LANG1) != noValue(expression2, LANG2);
	}

	//null, None, nullptr, and the empty std::optional of C++
	private static boolean noValue(String expression, Constants LANG) {
		if(expression.equals(LANG.NULL)) {
			return true;
		}
		return LANG.equals(Constants.CPP) && (expression.equals("std::nullopt") || expression.equals("nullopt") || expression.equals("NULL"));
	}

	private static String returnedExpression(String statement, Constants LANG) {
		if(statement.startsWith(LANG.RETURN_SPACE)) {
			String expression = statement.substring(LANG.RETURN_SPACE.length());
			if(expression.endsWith(LANG.STATEMENT_TERMINATION)) {
				expression = expression.substring(0, expression.length() - LANG.STATEMENT_TERMINATION.length());
			}
			return expression.strip();
		}
		return null;
	}
}
