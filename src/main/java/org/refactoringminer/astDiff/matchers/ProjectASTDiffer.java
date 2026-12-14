package org.refactoringminer.astDiff.matchers;


import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.TreeContext;
import com.github.gumtreediff.utils.Pair;

import gr.uom.java.xmi.diff.ReplaceAnonymousWithClassRefactoring;
import gr.uom.java.xmi.diff.UMLAbstractClassDiff;
import gr.uom.java.xmi.diff.UMLClassMergeDiff;
import gr.uom.java.xmi.diff.UMLClassRenameDiff;
import gr.uom.java.xmi.diff.UMLModelDiff;
import gr.uom.java.xmi.diff.UMLModuleDiff;
import gr.uom.java.xmi.diff.UMLPackageInfoDiff;

import org.refactoringminer.api.Refactoring;
import org.refactoringminer.api.RefactoringMinerTimedOutException;
import org.refactoringminer.api.RefactoringType;
import org.refactoringminer.astDiff.actions.editscript.SimplifiedExtendedChawatheScriptGenerator;
import org.refactoringminer.astDiff.models.ExtendedMultiMappingStore;
import org.refactoringminer.astDiff.utils.QualifiedNameAlignment;
import org.refactoringminer.astDiff.models.DeferredFlattenings;
import org.refactoringminer.astDiff.models.OptimizationData;
import org.refactoringminer.astDiff.moved.AllSubTreesMovedASTDiffGenerator;
import org.refactoringminer.astDiff.moved.MovedASTDiffGenerator;
import org.refactoringminer.astDiff.utils.Constants;
import gr.uom.java.xmi.decomposition.UMLOperationBodyMapper;
import org.refactoringminer.astDiff.models.ASTDiff;
import org.refactoringminer.astDiff.models.ProjectASTDiff;
import org.refactoringminer.astDiff.matchers.wrappers.*;
import org.refactoringminer.astDiff.matchers.vanilla.MissingIdenticalNeighbours;
import org.refactoringminer.astDiff.matchers.vanilla.CSharpTokenMatcher;
import org.refactoringminer.util.PathFileUtils;
import org.refactoringminer.astDiff.matchers.vanilla.MissingIdenticalNonAmbiguousSubtrees;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

import static org.refactoringminer.astDiff.utils.Helpers.findAppends;
import static org.refactoringminer.astDiff.utils.Helpers.findTreeContexts;

/**
 * @author  Pourya Alikhani Fard pouryafard75@gmail.com
 */
public class ProjectASTDiffer
{
	private final static Logger logger = LoggerFactory.getLogger(ProjectASTDiffer.class);
	private final UMLModelDiff modelDiff;
	private List<Refactoring> modelDiffRefactorings;
	private final ProjectASTDiff projectASTDiff;
	private final MovedASTDiffGenerator movedDeclarationGenerator;
	private final Map<ASTDiff, OptimizationData> optimizationDataMap = new HashMap<>();
	//the flattenings of the source trees, applied after all diffs are matched
	private final DeferredFlattenings deferredFlattenings = new DeferredFlattenings();
	//the class diffs by the path of their original file, which tell the source expressions the model replaced, i.e., limit.child() replaced with plan
	private final Map<String, List<UMLAbstractClassDiff>> classDiffsBySrcPath = new HashMap<>();

	public ProjectASTDiffer(UMLModelDiff modelDiff, Map<String, String> fileContentsBefore, Map<String, String> fileContentsAfter) throws RefactoringMinerTimedOutException {
		this.modelDiff = modelDiff;
		this.projectASTDiff = new ProjectASTDiff(fileContentsBefore, fileContentsAfter);
//		movedDeclarationGenerator = new MovedDeclarationGenerator(modelDiff, projectASTDiff);
		movedDeclarationGenerator = new AllSubTreesMovedASTDiffGenerator(modelDiff, projectASTDiff);
		diff();
	}

	public ProjectASTDiff getProjectASTDiff() {
		return projectASTDiff;
	}

	//kept for backward compatibility, but getProjectASTDiff() should be used instead
	public Set<ASTDiff> getDiffSet() {
		return projectASTDiff.getDiffSet();
	}

	private void diff() throws RefactoringMinerTimedOutException {
		long start = System.currentTimeMillis();
		this.modelDiffRefactorings = modelDiff.getRefactorings();
		long finish = System.currentTimeMillis();
		logger.info("ModelDiff.getRefactorings() execution time: " + (finish - start)/ 1000 + " seconds");
		projectASTDiff.setRefactorings(this.modelDiffRefactorings);
		projectASTDiff.setModelDiff(modelDiff);
		projectASTDiff.setParentContextMap(modelDiff.getParentModel().getTreeContextMap());
		projectASTDiff.setChildContextMap(modelDiff.getChildModel().getTreeContextMap());
		long diff_execution_started = System.currentTimeMillis();
		makeASTDiff(modelDiff.getCommonClassDiffList(),false);
		makeASTDiffForPackageInfos(modelDiff.getPackageInfoDiffList(),false);
		makeASTDiffForModuleInfos(modelDiff.getModuleDiffList(),false);
		makeASTDiff(withCorrectOrder(modelDiff.getClassRenameDiffList()),false);
		makeASTDiff(withCorrectOrder(modelDiff.getClassMoveDiffList()),false);
		//each class merged into another class is diffed with the merged class, as a renamed class
		makeASTDiffForMergedClasses();
		makeASTDiff(modelDiff.getInnerClassMoveDiffList(),true);
		makeASTDiff(getExtraDiffs(),true);
		//Process the ModelDiffRefactorings once at the end
		UnifiedModelDiffRefactoringsMatcher unifiedModelDiffRefactoringsMatcher = new UnifiedModelDiffRefactoringsMatcher(projectASTDiff.getDiffSet(), optimizationDataMap, modelDiff, modelDiffRefactorings, deferredFlattenings);
		//flatten the source trees after all diffs are matched, so that a source tree matched with multiple target trees has the same structure for all of them
		applyDeferredFlattenings(unifiedModelDiffRefactoringsMatcher.getNewlyGeneratedDiffsOptimizationMap().keySet());
		processAllOptimizations(unifiedModelDiffRefactoringsMatcher.getNewlyGeneratedDiffsOptimizationMap());
		//the Java qualified names are aligned by their names and flattened, after they are matched in their nested form
		for (ASTDiff diff : projectASTDiff.getDiffSet())
			QualifiedNameAlignment.align(diff, deferredFlattenings);
		for (ASTDiff diff : unifiedModelDiffRefactoringsMatcher.getNewlyGeneratedDiffsOptimizationMap().keySet())
			QualifiedNameAlignment.align(diff, deferredFlattenings);
		//the flattenings registered while processing the optimizations
		applyDeferredFlattenings(unifiedModelDiffRefactoringsMatcher.getNewlyGeneratedDiffsOptimizationMap().keySet());
		for (ASTDiff diff : projectASTDiff.getDiffSet()) {
			new MissingIdenticalNonAmbiguousSubtrees(diff.LANG1, diff.LANG2, (src, dst) -> isReplacedElsewhere(diff.getSrcPath(), src, dst)).match(diff.src.getRoot(), diff.dst.getRoot(), diff.getAllMappings());
			if ((PathFileUtils.isCppFile(diff.getSrcPath()) || PathFileUtils.isCFile(diff.getSrcPath())) && (PathFileUtils.isCppFile(diff.getDstPath()) || PathFileUtils.isCFile(diff.getDstPath()))) {
				new MissingIdenticalNeighbours().match(diff.src.getRoot(), diff.dst.getRoot(), diff.getAllMappings());
			}
			if (PathFileUtils.isCSharpFile(diff.getSrcPath()) && PathFileUtils.isCSharpFile(diff.getDstPath())) {
				new CSharpTokenMatcher().match(diff.src.getRoot(), diff.dst.getRoot(), diff.getAllMappings());
			}
			//the leaf mappings in the bodies of nested functions that the mappers of these functions mapped elsewhere afterwards
			diff.getAllMappings().removeNestedFunctionBodyMappingsWithOtherPartners();
		}
		long diff_execution_finished =  System.currentTimeMillis();
		logger.info("Diff execution: " + (diff_execution_finished - diff_execution_started)/ 1000 + " seconds");
		long movedDiff_execution_started =  System.currentTimeMillis();
		computeAllEditScripts();
		projectASTDiff.addMoveASTDiff(unifiedModelDiffRefactoringsMatcher.getNewlyGeneratedDiffsOptimizationMap().keySet());
		projectASTDiff.addMoveASTDiff(movedDeclarationGenerator.make());
		long movedDiff_execution_finished =  System.currentTimeMillis();
		logger.info("MovedDiff execution: " + (movedDiff_execution_finished - movedDiff_execution_started)/ 1000 + " seconds");
		computeMovedDiffsEditScripts();
	}

	private OptimizationData newOptimizationData(Tree srcTree, Tree dstTree, Constants LANG1, Constants LANG2) {
		OptimizationData optimizationData = new OptimizationData(new ArrayList<>(), new ExtendedMultiMappingStore(srcTree, dstTree, LANG1, LANG2));
		optimizationData.setDeferredFlattenings(deferredFlattenings);
		return optimizationData;
	}

	private void applyDeferredFlattenings(Collection<ASTDiff> newlyGeneratedDiffs) {
		if (deferredFlattenings.isEmpty())
			return;
		List<ExtendedMultiMappingStore> mappingStores = new ArrayList<>();
		for (ASTDiff diff : projectASTDiff.getDiffSet())
			mappingStores.add(diff.getAllMappings());
		for (ASTDiff diff : newlyGeneratedDiffs)
			mappingStores.add(diff.getAllMappings());
		deferredFlattenings.apply(mappingStores);
	}

	private void processAllOptimizations(Map<ASTDiff, OptimizationData> newlyGeneratedDiffMap) {
		for (ASTDiff diff : projectASTDiff.getDiffSet()) {
//			optimizationDataMap.get()
			new ASTDiffMappingOptimizer(optimizationDataMap.get(diff), diff, modelDiff.getParentModel().getTreeContextMap(), modelDiff.getChildModel().getTreeContextMap()).
					match(diff.src.getRoot(), diff.dst.getRoot(), diff.getAllMappings());
		}
		for (Map.Entry<ASTDiff, OptimizationData> astDiffOptimizationDataEntry : newlyGeneratedDiffMap.entrySet()) {
			ASTDiff diff = astDiffOptimizationDataEntry.getKey();
			OptimizationData optimizationData = astDiffOptimizationDataEntry.getValue();
			new ASTDiffMappingOptimizer(optimizationData, diff, modelDiff.getParentModel().getTreeContextMap(), modelDiff.getChildModel().getTreeContextMap()).
					match(diff.src.getRoot(), diff.dst.getRoot(), diff.getAllMappings());
		}
	}

	private List<? extends UMLAbstractClassDiff> withCorrectOrder(List<? extends UMLAbstractClassDiff> umlDiffs) {
		ArrayList<UMLAbstractClassDiff> result = new ArrayList<>(umlDiffs);
		Set<UMLAbstractClassDiff> seen = new HashSet<>();
		for (UMLAbstractClassDiff umlDiff : umlDiffs) {
			UMLAbstractClassDiff found = findDiffWith(result, umlDiff.getOriginalClassName(), umlDiff.getNextClassName());
			if (found != null && !seen.contains(found))
			{
				seen.add(found);
				result.remove(found);
				result.add(0, found);
			}
		}
		return result;
	}

	private UMLAbstractClassDiff findDiffWith(ArrayList<? extends UMLAbstractClassDiff> result, String originalClassName, String nextClassName) {
		for (UMLAbstractClassDiff umlAbstractClassDiff : result) {
			if (umlAbstractClassDiff.getOriginalClassName().equals(originalClassName)
				&&
				umlAbstractClassDiff.getNextClassName().equals(nextClassName))
				return umlAbstractClassDiff;
		}
		return null;
	}

	//each class merged into another class is diffed with the merged class as a renamed class, in its own diff of the file pair,
	//without the refactorings of the other classes merged into the same class, i.e., the same variable extracted in each of them
	private void makeASTDiffForMergedClasses() {
		for (UMLClassMergeDiff classMergeDiff : modelDiff.getClassMergeDiffList()) {
			for (UMLClassRenameDiff classDiff : classMergeDiff.getClassRenameDiffs()) {
				Set<String> otherMergedClassPaths = new HashSet<>();
				for (UMLClassRenameDiff otherClassDiff : classMergeDiff.getClassRenameDiffs())
					if (otherClassDiff != classDiff)
						otherMergedClassPaths.add(otherClassDiff.getOriginalClass().getLocationInfo().getFilePath());
				List<Refactoring> refactorings = new ArrayList<>();
				for (Refactoring refactoring : modelDiffRefactorings)
					if (refactoring.getInvolvedClassesBeforeRefactoring().stream().noneMatch(pair -> otherMergedClassPaths.contains(pair.getLeft())))
						refactorings.add(refactoring);
				makeASTDiff(List.of(classDiff), false, true, refactorings);
			}
		}
	}

	private List<? extends UMLAbstractClassDiff> getExtraDiffs() {
		List<UMLAbstractClassDiff> extraDiffs = new ArrayList<>();
		for (Refactoring modelDiffRefactoring : modelDiffRefactorings) {
			if (modelDiffRefactoring.getRefactoringType() == RefactoringType.REPLACE_ANONYMOUS_WITH_CLASS)
			{
				ReplaceAnonymousWithClassRefactoring replaceAnonymousWithClassRefactoring = (ReplaceAnonymousWithClassRefactoring) modelDiffRefactoring;
				extraDiffs.add(replaceAnonymousWithClassRefactoring.getDiff());
			}
		}
		return extraDiffs;
	}

	private void computeAllEditScripts() {
		long editScript_start = System.currentTimeMillis();
		for (ASTDiff diff : projectASTDiff.getDiffSet()) {
			diff.computeEditScript(modelDiff.getParentModel().getTreeContextMap(), modelDiff.getChildModel().getTreeContextMap(), new SimplifiedExtendedChawatheScriptGenerator());
		}
		long editScript_end = System.currentTimeMillis();
		logger.info("EditScript execution: " + (editScript_end - editScript_start)/ 1000 + " seconds");
	}

	private void computeMovedDiffsEditScripts() {
		for (ASTDiff diff : projectASTDiff.getMoveDiffSet()) {
			Tree srcRoot = diff.src.getRoot();
			Tree dstRoot = diff.dst.getRoot();
			diff.getAllMappings().addMapping(srcRoot, dstRoot); //This helps Chawathe to generate the editscript properly, however the mapping is actually incorrect
			diff.computeEditScript(null, null, new SimplifiedExtendedChawatheScriptGenerator());
			diff.getAllMappings().removeMapping(srcRoot, dstRoot); //Removes the mapping that was added to help Chawathe
		}
	}

	private void makeASTDiff(List<? extends UMLAbstractClassDiff> umlClassBaseDiffList, boolean mergeFlag){
		makeASTDiff(umlClassBaseDiffList, mergeFlag, false, modelDiffRefactorings);
	}

	//the classes merged into the same class have their own file diffs with the file of the merged class, so they are appended only to a diff of the same file pair
	private void makeASTDiff(List<? extends UMLAbstractClassDiff> umlClassBaseDiffList, boolean mergeFlag, boolean sameFilePair, List<Refactoring> refactorings){
		for (UMLAbstractClassDiff classDiff : umlClassBaseDiffList) {
			Collection<ASTDiff> appends = findAppends(projectASTDiff.getDiffSet(), classDiff.getOriginalClass().getSourceFile(), classDiff.getNextClass().getSourceFile(), sameFilePair);
			boolean decision = (!appends.isEmpty()) || mergeFlag;
			classDiffsBySrcPath.computeIfAbsent(classDiff.getOriginalClass().getLocationInfo().getFilePath(), k -> new ArrayList<>()).add(classDiff);
			ASTDiff classASTDiff = process(classDiff, findTreeContexts(modelDiff, classDiff), decision, appends, refactorings);
			if (!appends.isEmpty()) {
				for (ASTDiff append : appends) {
					append.getAllMappings().mergeMappings(classASTDiff.getAllMappings());
				}
			}
			else {
				projectASTDiff.addASTDiff(classASTDiff);
			}
			makeASTDiff(classDiff.getNestedClassDiffList(), mergeFlag, sameFilePair, refactorings);
		}
	}

	//whether the model replaced the source subtree in a statement mapping of an operation, or left the statement having the subtree as a part unmatched in it,
	//and the target subtree is in another operation than that operation and the operations calling it or called by it
	private boolean isReplacedElsewhere(String srcPath, Tree src, Tree dst) {
		for (UMLAbstractClassDiff classDiff : classDiffsBySrcPath.getOrDefault(srcPath, Collections.emptyList())) {
			UMLOperationBodyMapper mapper = classDiff.getMapperReplacingExpression(src.getPos(), src.getEndPos());
			//a whole unmatched statement may have moved to another operation, i.e., an identical statement
			for (Tree tree = src.getParent(); mapper == null && tree != null; tree = tree.getParent())
				if (tree.getPos() != src.getPos() || tree.getEndPos() != src.getEndPos())
					mapper = classDiff.getMapperLeavingStatementUnmatched(tree.getPos(), tree.getEndPos());
			if (mapper != null) {
				//only a move to an unrelated operation, and not, i.e., to a field initializer
				boolean inOperation = false;
				for (Tree tree = dst; tree != null; tree = tree.getParent()) {
					if (classDiff.isCallRelatedOperation(mapper, tree.getPos(), tree.getEndPos()))
						return false;
					inOperation |= classDiff.isNextOperation(tree.getPos(), tree.getEndPos());
				}
				return inOperation;
			}
		}
		return false;
	}

	private void makeASTDiffForPackageInfos(List<UMLPackageInfoDiff> umlPackageInfoDiffList, boolean mergeFlag){
		for (UMLPackageInfoDiff packageInfoDiff : umlPackageInfoDiffList) {
			Collection<ASTDiff> appends = findAppends(projectASTDiff.getDiffSet(), packageInfoDiff.getOriginalPackageInfo().getLocationInfo().getFilePath(), packageInfoDiff.getNextPackageInfo().getLocationInfo().getFilePath(), false);
			boolean decision = (!appends.isEmpty()) || mergeFlag;
			ASTDiff packageInfoASTDiff = process(packageInfoDiff, findTreeContexts(modelDiff, packageInfoDiff), decision, appends);
			if (!appends.isEmpty()) {
				for (ASTDiff append : appends) {
					append.getAllMappings().mergeMappings(packageInfoASTDiff.getAllMappings());
				}
			}
			else {
				projectASTDiff.addASTDiff(packageInfoASTDiff);
			}
		}
	}

	private void makeASTDiffForModuleInfos(List<UMLModuleDiff> umlModuleDiffList, boolean mergeFlag){
		for (UMLModuleDiff moduleDiff : umlModuleDiffList) {
			Collection<ASTDiff> appends = findAppends(projectASTDiff.getDiffSet(), moduleDiff.getOriginalModule().getLocationInfo().getFilePath(), moduleDiff.getNextModule().getLocationInfo().getFilePath(), false);
			boolean decision = (!appends.isEmpty()) || mergeFlag;
			ASTDiff moduleASTDiff = process(moduleDiff, findTreeContexts(modelDiff, moduleDiff), decision, appends);
			if (!appends.isEmpty()) {
				for (ASTDiff append : appends) {
					append.getAllMappings().mergeMappings(moduleASTDiff.getAllMappings());
				}
			}
			else {
				projectASTDiff.addASTDiff(moduleASTDiff);
			}
		}
	}

	private ASTDiff process(UMLAbstractClassDiff classDiff, Pair<TreeContext, TreeContext> treeContextPair, boolean mergeFlag, Collection<ASTDiff> appends, List<Refactoring> refactorings){
		Tree srcTree = treeContextPair.first.getRoot();
		Tree dstTree = treeContextPair.second.getRoot();
		String srcPath = classDiff.getOriginalClass().getLocationInfo().getFilePath();
		String dstPath = classDiff.getNextClass().getLocationInfo().getFilePath();
		Constants LANG1 = new Constants(srcPath);
		Constants LANG2 = new Constants(dstPath);
		ExtendedMultiMappingStore mappingStore = new ExtendedMultiMappingStore(srcTree,dstTree,LANG1,LANG2);
		ASTDiff astDiff = new ASTDiff(srcPath,
				dstPath,
				treeContextPair.first,
				treeContextPair.second,
				mappingStore);

		OptimizationData optimizationData = optimizationDataMap.get(astDiff);
		if (optimizationData == null){
			if (!mergeFlag) {
				optimizationDataMap.putIfAbsent(astDiff,
						newOptimizationData(srcTree, dstTree, LANG1, LANG2));
				optimizationData = optimizationDataMap.get(astDiff);
			}
			else {
				try {
					optimizationData = optimizationDataMap.get(appends.iterator().next());
				}
				catch (Exception e)
				{
					optimizationDataMap.putIfAbsent(astDiff,
							newOptimizationData(srcTree, dstTree, LANG1, LANG2));
					optimizationData = optimizationDataMap.get(astDiff);
				}
			}
		}
		new ClassDiffMatcher(optimizationData, classDiff, mergeFlag, refactorings, astDiff.LANG1, astDiff.LANG2).match(srcTree, dstTree, mappingStore);
		return astDiff;
	}

	private ASTDiff process(UMLPackageInfoDiff packageInfoDiff, Pair<TreeContext, TreeContext> treeContextPair, boolean mergeFlag, Collection<ASTDiff> appends){
		Tree srcTree = treeContextPair.first.getRoot();
		Tree dstTree = treeContextPair.second.getRoot();
		String srcPath = packageInfoDiff.getOriginalPackageInfo().getLocationInfo().getFilePath();
		String dstPath = packageInfoDiff.getNextPackageInfo().getLocationInfo().getFilePath();
		Constants LANG1 = new Constants(srcPath);
		Constants LANG2 = new Constants(dstPath);
		ExtendedMultiMappingStore mappingStore = new ExtendedMultiMappingStore(srcTree,dstTree,LANG1,LANG2);
		ASTDiff astDiff = new ASTDiff(srcPath,
				dstPath,
				treeContextPair.first,
				treeContextPair.second,
				mappingStore);

		OptimizationData optimizationData = optimizationDataMap.get(astDiff);
		if (optimizationData == null){
			if (!mergeFlag) {
				optimizationDataMap.putIfAbsent(astDiff,
						newOptimizationData(srcTree, dstTree, LANG1, LANG2));
				optimizationData = optimizationDataMap.get(astDiff);
			}
			else {
				try {
					optimizationData = optimizationDataMap.get(appends.iterator().next());
				}
				catch (Exception e)
				{
					optimizationDataMap.putIfAbsent(astDiff,
							newOptimizationData(srcTree, dstTree, LANG1, LANG2));
					optimizationData = optimizationDataMap.get(astDiff);
				}
			}
		}
		new PackageInfoDiffMatcher(optimizationData, packageInfoDiff, mergeFlag, astDiff.LANG1, astDiff.LANG2).match(srcTree, dstTree, mappingStore);
		return astDiff;
	}

	private ASTDiff process(UMLModuleDiff moduleDiff, Pair<TreeContext, TreeContext> treeContextPair, boolean mergeFlag, Collection<ASTDiff> appends){
		Tree srcTree = treeContextPair.first.getRoot();
		Tree dstTree = treeContextPair.second.getRoot();
		String srcPath = moduleDiff.getOriginalModule().getLocationInfo().getFilePath();
		String dstPath = moduleDiff.getNextModule().getLocationInfo().getFilePath();
		Constants LANG1 = new Constants(srcPath);
		Constants LANG2 = new Constants(dstPath);
		ExtendedMultiMappingStore mappingStore = new ExtendedMultiMappingStore(srcTree,dstTree,LANG1,LANG2);
		ASTDiff astDiff = new ASTDiff(srcPath,
				dstPath,
				treeContextPair.first,
				treeContextPair.second,
				mappingStore);

		OptimizationData optimizationData = optimizationDataMap.get(astDiff);
		if (optimizationData == null){
			if (!mergeFlag) {
				optimizationDataMap.putIfAbsent(astDiff,
						newOptimizationData(srcTree, dstTree, LANG1, LANG2));
				optimizationData = optimizationDataMap.get(astDiff);
			}
			else {
				try {
					optimizationData = optimizationDataMap.get(appends.iterator().next());
				}
				catch (Exception e)
				{
					optimizationDataMap.putIfAbsent(astDiff,
							newOptimizationData(srcTree, dstTree, LANG1, LANG2));
					optimizationData = optimizationDataMap.get(astDiff);
				}
			}
		}
		new ModuleInfoDiffMatcher(optimizationData, moduleDiff, mergeFlag, astDiff.LANG1, astDiff.LANG2).match(srcTree, dstTree, mappingStore);
		return astDiff;
	}
}
