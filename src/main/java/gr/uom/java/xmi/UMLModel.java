package gr.uom.java.xmi;

import gr.uom.java.xmi.diff.UMLClassDiff;
import gr.uom.java.xmi.diff.UMLClassTypeAliasDiff;
import gr.uom.java.xmi.diff.UMLModelDiff;
import gr.uom.java.xmi.diff.UMLModuleDiff;
import gr.uom.java.xmi.diff.UMLPackageInfoDiff;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.ListIterator;
import java.util.Map;
import java.util.Set;

import org.refactoringminer.api.RefactoringMinerTimedOutException;

import com.github.gumtreediff.tree.TreeContext;

public class UMLModel {
	private Set<String> repositoryDirectories;
	private List<UMLModule> moduleList;
	private List<UMLPackageInfo> packageInfoList;
    private List<UMLClass> classList;
    private Map<String, List<UMLClass>> classesByName;
    private List<UMLGeneralization> generalizationList;
    private List<UMLRealization> realizationList;
    private boolean partial;
    private Map<String, TreeContext> treeContextMap = new LinkedHashMap<>();
    private Map<String, List<UMLComment>> commentMap = new LinkedHashMap<>();

    public UMLModel(Set<String> repositoryDirectories) {
    	this.repositoryDirectories = repositoryDirectories;
        classList = new ArrayList<UMLClass>();
        moduleList = new ArrayList<UMLModule>();
        packageInfoList = new ArrayList<UMLPackageInfo>();
        generalizationList = new ArrayList<UMLGeneralization>();
        realizationList = new ArrayList<UMLRealization>();
    }

	public Map<String, TreeContext> getTreeContextMap() {
		return treeContextMap;
	}

	public Map<String, List<UMLComment>> getCommentMap() {
		return commentMap;
	}

	public boolean isPartial() {
		return partial;
	}

	public void setPartial(boolean partial) {
		this.partial = partial;
	}

    //the parts, trees and comments of the model of a file
    public void addFileModel(UMLModel fileModel) {
        moduleList.addAll(fileModel.moduleList);
        packageInfoList.addAll(fileModel.packageInfoList);
        classList.addAll(fileModel.classList);
        classesByName = null;
        generalizationList.addAll(fileModel.generalizationList);
        realizationList.addAll(fileModel.realizationList);
        treeContextMap.putAll(fileModel.treeContextMap);
        commentMap.putAll(fileModel.commentMap);
    }

    public void addClass(UMLClass umlClass) {
        classList.add(umlClass);
        classesByName = null;
    }

    public void addModule(UMLModule umlModule) {
        moduleList.add(umlModule);
    }

    public void addPackageInfo(UMLPackageInfo umlPackageInfo) {
        packageInfoList.add(umlPackageInfo);
    }

    public void addGeneralization(UMLGeneralization umlGeneralization) {
        generalizationList.add(umlGeneralization);
    }

    public void addRealization(UMLRealization umlRealization) {
    	realizationList.add(umlRealization);
    }

    private List<UMLClass> classesWithName(String name) {
        if(classesByName == null) {
            classesByName = new HashMap<>();
            for(UMLClass umlClass : classList) {
                classesByName.computeIfAbsent(umlClass.getName(), key -> new ArrayList<>()).add(umlClass);
            }
        }
        return classesByName.getOrDefault(name, List.of());
    }

    public UMLClass getClass(UMLClass umlClassFromOtherModel, List<UMLClass> otherClassList) {
        List<UMLClass> matches = new ArrayList<>();
        for(UMLClass umlClass : classesWithName(umlClassFromOtherModel.getName())) {
            if(umlClass.equals(umlClassFromOtherModel))
                matches.add(umlClass);
        }
        if(matches.isEmpty())
            return null;
        if(matches.size() == 1)
            return mergedDeclarationPartner(matches.get(0), umlClassFromOtherModel, otherClassList) ? matches.get(0) : null;
        //the declarations merged under the same name, i.e., class Printer {...} and interface Printer extends GeneratorFunctions {} of TypeScript,
        //are matched with the declaration of the same kind
        List<UMLClass> sameKind = new ArrayList<>();
        for(UMLClass umlClass : matches) {
            if(umlClass.isInterface() == umlClassFromOtherModel.isInterface())
                sameKind.add(umlClass);
        }
        if(sameKind.isEmpty())
            return singleDeclarationPartner(matches.get(0), umlClassFromOtherModel, otherClassList) ? matches.get(0) : null;
        //the declarations merged under the same name and of the same kind, i.e., interface X {...} declared twice in a file of TypeScript,
        //are matched in the order they are declared
        int ordinal = 0;
        for(UMLClass umlClass : otherClassList) {
            if(umlClass == umlClassFromOtherModel)
                break;
            if(umlClass.equals(umlClassFromOtherModel) && umlClass.isInterface() == umlClassFromOtherModel.isInterface())
                ordinal++;
        }
        UMLClass match = ordinal < sameKind.size() ? sameKind.get(ordinal) : sameKind.get(0);
        return singleDeclarationPartner(match, umlClassFromOtherModel, otherClassList) ? match : null;
    }

    //the merged declaration of this model is not matched with the only declaration of the other model with that name when they share no member,
    //as the latter is another declaration renamed to the merged name (see mergedDeclarationPartner)
    private static boolean singleDeclarationPartner(UMLClass match, UMLClass umlClassFromOtherModel, List<UMLClass> otherClassList) {
        if(!umlClassFromOtherModel.getLANG().equals(Constants.TYPESCRIPT) || umlClassFromOtherModel.isModule()) {
            return true;
        }
        for(UMLClass umlClass : otherClassList) {
            if(umlClass != umlClassFromOtherModel && umlClass.equals(umlClassFromOtherModel)) {
                return true;
            }
        }
        return !disjointMembers(match, umlClassFromOtherModel);
    }

    //the declaration of the other model merged under the same name with other declarations, i.e., abstract class BaseTagSelector {...} and
    //interface BaseTagSelector { options: FormApplicationOptions; } of TypeScript, is matched with the only declaration of this model with that name
    //if it is the declaration of the same kind, or the first of them in order; the other merged declarations are removed (pf2e 4a785a63 tag-selector/base.ts)
    private static boolean mergedDeclarationPartner(UMLClass match, UMLClass umlClassFromOtherModel, List<UMLClass> otherClassList) {
        if(!umlClassFromOtherModel.getLANG().equals(Constants.TYPESCRIPT) || umlClassFromOtherModel.isModule()) {
            return true;
        }
        UMLClass partner = null;
        int declarations = 0;
        for(UMLClass umlClass : otherClassList) {
            if(umlClass.equals(umlClassFromOtherModel)) {
                declarations++;
                if(partner == null || (partner.isInterface() != match.isInterface() && umlClass.isInterface() == match.isInterface())) {
                    partner = umlClass;
                }
            }
        }
        if(declarations <= 1) {
            return true;
        }
        //the merged declaration shares no member with the only declaration, which is another declaration renamed to the merged name,
        //i.e., interface AnimationSource { type: string; speed: number; intensity: number; } -> interface AnimationData { type: string; ... },
        //while class AnimationData {...} and interface AnimationData extends AnimationSource { readonly _source: AnimationSource; } are removed (pf2e 4a785a63)
        return partner == umlClassFromOtherModel && !disjointMembers(partner, match);
    }

    private static boolean disjointMembers(UMLClass class1, UMLClass class2) {
        if(class1.getAttributes().isEmpty() && class1.getOperations().isEmpty()) {
            return false;
        }
        if(class2.getAttributes().isEmpty() && class2.getOperations().isEmpty()) {
            return false;
        }
        for(UMLAttribute attribute : class1.getAttributes()) {
            if(class2.containsAttributeWithTheSameNameIgnoringChangedType(attribute)) {
                return false;
            }
        }
        for(UMLOperation operation : class1.getOperations()) {
            if(class2.containsOperationWithTheSameName(operation)) {
                return false;
            }
        }
        return true;
    }

    public UMLPackageInfo getPackageInfo(UMLPackageInfo packageInfoFromOtherModel) {
        for(UMLPackageInfo info : packageInfoList) {
            if(info.equals(packageInfoFromOtherModel)) {
                return info;
            }
        }
        return null;
    }

    public UMLModule getModuleInfo(UMLModule moduleInfoFromOtherModel) {
        for(UMLModule info : moduleList) {
            if(info.equals(moduleInfoFromOtherModel)) {
                return info;
            }
        }
        return null;
    }

    public List<UMLClass> getClassList() {
        return this.classList;
    }

    public List<UMLModule> getModuleList() {
        return moduleList;
    }

    public List<UMLPackageInfo> getPackageInfoList() {
        return packageInfoList;
    }

    public List<UMLGeneralization> getGeneralizationList() {
        return this.generalizationList;
    }

    public List<UMLRealization> getRealizationList() {
        return realizationList;
    }

	public UMLGeneralization matchGeneralization(UMLGeneralization otherGeneralization) {
    	ListIterator<UMLGeneralization> generalizationIt = generalizationList.listIterator();
    	while(generalizationIt.hasNext()) {
    		UMLGeneralization generalization = generalizationIt.next();
    		if(generalization.getChild().equals(otherGeneralization.getChild())) {
    			String thisParent = generalization.getParent();
    			String otherParent = otherGeneralization.getParent();
    			String thisParentComparedString = null;
    			if(thisParent.contains("."))
    				thisParentComparedString = thisParent.substring(thisParent.lastIndexOf(".")+1);
    			else
    				thisParentComparedString = thisParent;
    			String otherParentComparedString = null;
    			if(otherParent.contains("."))
    				otherParentComparedString = otherParent.substring(otherParent.lastIndexOf(".")+1);
    			else
    				otherParentComparedString = otherParent;
    			if(thisParentComparedString.equals(otherParentComparedString))
    				return generalization;
    		}
    	}
    	return null;
    }

    public UMLRealization matchRealization(UMLRealization otherRealization) {
    	ListIterator<UMLRealization> realizationIt = realizationList.listIterator();
    	while(realizationIt.hasNext()) {
    		UMLRealization realization = realizationIt.next();
    		if(realization.getClient().equals(otherRealization.getClient())) {
    			String thisSupplier = realization.getSupplier();
    			String otherSupplier = otherRealization.getSupplier();
    			String thisSupplierComparedString = null;
    			if(thisSupplier.contains("."))
    				thisSupplierComparedString = thisSupplier.substring(thisSupplier.lastIndexOf(".")+1);
    			else
    				thisSupplierComparedString = thisSupplier;
    			String otherSupplierComparedString = null;
    			if(otherSupplier.contains("."))
    				otherSupplierComparedString = otherSupplier.substring(otherSupplier.lastIndexOf(".")+1);
    			else
    				otherSupplierComparedString = otherSupplier;
    			if(thisSupplierComparedString.equals(otherSupplierComparedString))
    				return realization;
    		}
    	}
    	return null;
    }

	//the C/C++ types without an equal class in the other model, paired with their variants in the closest preprocessor branches, i.e., struct Q {...} of #ifdef X[0]
	//with the one of #ifdef X[0], or a struct Q {...} without a branch with the first of its variants, like the variants of the functions
	private Map<UMLClass, UMLClass> preprocessorVariants(UMLModel umlModel) {
		Map<UMLClass, UMLClass> pairs = new IdentityHashMap<>();
		if(classList.stream().allMatch(c -> c.getPreprocessorBranch() == null) && umlModel.classList.stream().allMatch(c -> c.getPreprocessorBranch() == null)) {
			return pairs;
		}
		Set<UMLClass> classes1 = new HashSet<>(classList);
		Set<UMLClass> classes2 = new HashSet<>(umlModel.classList);
		List<UMLClass> unmatched2 = new ArrayList<>();
		for(UMLClass otherClass : umlModel.classList) {
			if(!classes1.contains(otherClass)) {
				unmatched2.add(otherClass);
			}
		}
		List<UMLClass[]> candidates = new ArrayList<>();
		for(UMLClass umlClass : classList) {
			if(classes2.contains(umlClass)) {
				continue;
			}
			for(UMLClass otherClass : unmatched2) {
				if(umlClass.equalsIgnoringPreprocessorBranch(otherClass) && (umlClass.getPreprocessorBranch() != null || otherClass.getPreprocessorBranch() != null)) {
					candidates.add(new UMLClass[] {umlClass, otherClass});
				}
			}
		}
		if(candidates.isEmpty()) {
			return pairs;
		}
		//the closest variants are paired first, and the variants in branches equally close are paired in their order
		candidates.sort(Comparator.comparingInt((UMLClass[] pair) -> -pair[0].commonPreprocessorBranches(pair[1])));
		Set<UMLClass> pairedClasses = Collections.newSetFromMap(new IdentityHashMap<>());
		for(UMLClass[] pair : candidates) {
			if(!pairs.containsKey(pair[0]) && !pairedClasses.contains(pair[1])) {
				pairs.put(pair[0], pair[1]);
				pairedClasses.add(pair[1]);
			}
		}
		return pairs;
	}

	//the type aliases by their file and qualified name, i.e., src/app/account/account.types.ts#account.types.Account for type Account = User
	private Map<String, UMLTypeAlias> typeAliasesBySourceFileAndName() {
		Map<String, UMLTypeAlias> typeAliases = new LinkedHashMap<>();
		for(UMLClass umlClass : classList) {
			for(UMLTypeAlias typeAlias : umlClass.getTypeAliasList()) {
				typeAliases.put(typeAlias.getSourceFile() + "#" + typeAlias.getName(), typeAlias);
			}
		}
		return typeAliases;
	}

	//the type alias of this model has the name that the class has in the other model, and stands for the class under its other name,
	//i.e., pub type AsyncFdTryNewError<T> = AsyncFdRegisterError<T>; after struct AsyncFdTryNewError is renamed to AsyncFdRegisterError (tokio 2598543b)
	private boolean aliasesRenamedClass(UMLTypeAlias typeAlias, UMLClass umlClass, UMLModel otherModel) {
		for(UMLClass aliasedClass : classList) {
			if(aliasedClass.getSourceFile().equals(typeAlias.getSourceFile()) && aliasedClass.getNonQualifiedName().equals(typeAlias.getRightType().getClassType()) &&
					!otherModel.classList.contains(aliasedClass) && new UMLClassMatcher.Rename().match(umlClass, aliasedClass).isMatch()) {
				return true;
			}
		}
		return false;
	}

	//build variants declare the same qualified name in several source folders, i.e., src/debug and src/release
	private void markClassesDeclaredInSeveralSourceFolders() {
		Map<String, Set<String>> sourceFilesByQualifiedName = new LinkedHashMap<>();
		for(UMLClass umlClass : classList) {
			sourceFilesByQualifiedName.computeIfAbsent(umlClass.getName(), k -> new HashSet<>()).add(umlClass.getSourceFile());
		}
		for(UMLClass umlClass : classList) {
			umlClass.setDeclaredInSeveralSourceFolders(sourceFilesByQualifiedName.get(umlClass.getName()).size() > 1);
		}
	}

	public UMLModelDiff diff(UMLModel umlModel) throws RefactoringMinerTimedOutException {
    	UMLModelDiff modelDiff = new UMLModelDiff(this, umlModel);
    	Map<UMLClass, UMLClass> preprocessorVariants = preprocessorVariants(umlModel);
    	this.markClassesDeclaredInSeveralSourceFolders();
    	umlModel.markClassesDeclaredInSeveralSourceFolders();
    	//a class declared as a type alias with the same name in the same file of the other model is paired with the type alias, like a common class,
    	//i.e., export interface Account extends User {} -> export type Account = User
    	Map<String, UMLTypeAlias> parentTypeAliases = this.typeAliasesBySourceFileAndName();
    	Map<String, UMLTypeAlias> childTypeAliases = umlModel.typeAliasesBySourceFileAndName();
    	for(UMLClass umlClass : classList) {
    		if(umlModel.getClass(umlClass, classList) == null && !preprocessorVariants.containsKey(umlClass)) {
    			UMLTypeAlias typeAlias = umlClass.isModule() ? null : childTypeAliases.get(umlClass.getSourceFile() + "#" + umlClass.getName());
    			if(typeAlias != null && !umlModel.aliasesRenamedClass(typeAlias, umlClass, this))
    				modelDiff.addUMLClassTypeAliasDiff(new UMLClassTypeAliasDiff(umlClass, typeAlias));
    			else
    				modelDiff.reportRemovedClass(umlClass);
    		}
    	}
    	for(UMLClass umlClass : umlModel.classList) {
    		if(this.getClass(umlClass, umlModel.classList) == null && !preprocessorVariants.containsValue(umlClass)) {
    			UMLTypeAlias typeAlias = umlClass.isModule() ? null : parentTypeAliases.get(umlClass.getSourceFile() + "#" + umlClass.getName());
    			if(typeAlias != null && !this.aliasesRenamedClass(typeAlias, umlClass, umlModel))
    				modelDiff.addUMLClassTypeAliasDiff(new UMLClassTypeAliasDiff(typeAlias, umlClass));
    			else
    				modelDiff.reportAddedClass(umlClass);
    		}
    	}
    	modelDiff.checkForMovedClasses(umlModel.repositoryDirectories, new UMLClassMatcher.Move());
    	modelDiff.checkForMovedClasses(umlModel.repositoryDirectories, new UMLClassMatcher.RelaxedMove());
    	modelDiff.checkForRenamedClasses(new UMLClassMatcher.Rename());
    	for(UMLGeneralization umlGeneralization : generalizationList) {
    		if(!umlModel.generalizationList.contains(umlGeneralization))
    			modelDiff.reportRemovedGeneralization(umlGeneralization);
    	}
    	for(UMLGeneralization umlGeneralization : umlModel.generalizationList) {
    		if(!this.generalizationList.contains(umlGeneralization))
    			modelDiff.reportAddedGeneralization(umlGeneralization);
    	}
    	modelDiff.checkForGeneralizationChanges();
    	for(UMLRealization umlRealization : realizationList) {
    		if(!umlModel.realizationList.contains(umlRealization))
    			modelDiff.reportRemovedRealization(umlRealization);
    	}
    	for(UMLRealization umlRealization : umlModel.realizationList) {
    		if(!this.realizationList.contains(umlRealization))
    			modelDiff.reportAddedRealization(umlRealization);
    	}
    	modelDiff.checkForRealizationChanges();
    	for(UMLPackageInfo packageInfo : packageInfoList) {
    		if(umlModel.packageInfoList.contains(packageInfo)) {
    			UMLPackageInfoDiff diff = new UMLPackageInfoDiff(packageInfo, umlModel.getPackageInfo(packageInfo));
    			modelDiff.addUMLPackageInfoDiff(diff);
    		}
    	}
    	for(UMLModule moduleInfo : moduleList) {
    		if(umlModel.moduleList.contains(moduleInfo)) {
    			UMLModuleDiff diff = new UMLModuleDiff(moduleInfo, umlModel.getModuleInfo(moduleInfo));
    			modelDiff.addUMLModuleDiff(diff);
    		}
    	}
    	List<UMLClass> list = new ArrayList<>(classList);
    	for(int i=0; i<classList.size(); i++) {
    		UMLClass classI = classList.get(i);
    		for(int j=i+1; j<classList.size(); j++) {
    			UMLClass classJ = classList.get(j);
    			if(classJ.explicitStaticImportOrCall(classI.getName())) {
    				boolean cyclic = false;
    				if(umlModel.classList.contains(classI)) {
    					UMLClass otherClassI = umlModel.getClass(classI, classList);
    					if(otherClassI.explicitStaticImportOrCall(classJ.getName())) {
    						cyclic = true;
    					}
    				}
    				if(!cyclic) {
	    				int indexOfI = list.indexOf(classList.get(i));
	    				int indexOfJ = list.indexOf(classList.get(j));
	    				if(indexOfI < indexOfJ) {
	    					Collections.swap(list, indexOfI, indexOfJ);
	    				}
    				}
    			}
    			if(classJ.isInnerClass(classI)) {
    				int indexOfI = list.indexOf(classList.get(i));
    				int indexOfJ = list.indexOf(classList.get(j));
    				if(indexOfI < indexOfJ) {
    					Collections.swap(list, indexOfI, indexOfJ);
    				}
    			}
    			if(classJ.isTestClass() && !classI.isTestClass() && classJ.getNonQualifiedName().startsWith(classI.getNonQualifiedName())) {
    				int indexOfI = list.indexOf(classList.get(i));
    				int indexOfJ = list.indexOf(classList.get(j));
    				if(indexOfI < indexOfJ) {
    					Collections.swap(list, indexOfI, indexOfJ);
    				}
    			}
    		}
    	}
    	//the removed and added operations of all classes are known before the bodies of the operations are mapped
    	List<UMLClassDiff> classDiffs = new ArrayList<>();
    	for(UMLClass umlClass : list) {
    		UMLClass otherClass = umlModel.classList.contains(umlClass) ? umlModel.getClass(umlClass, classList) : preprocessorVariants.get(umlClass);
    		if(otherClass != null) {
    			UMLClassDiff classDiff = new UMLClassDiff(umlClass, otherClass, modelDiff);
    			classDiff.processOperationsBeforeBodies();
    			modelDiff.addClassDiffWithProcessedOperations(classDiff);
    			classDiffs.add(classDiff);
    		}
    	}
    	for(UMLClassDiff classDiff : classDiffs) {
    		classDiff.process();
    		modelDiff.addUMLClassDiff(classDiff);
    	}
    	//modelDiff.checkForMovedClasses(umlModel.repositoryDirectories, new UMLClassMatcher.RelaxedMove());
    	modelDiff.checkForRenamedClasses(new UMLClassMatcher.RelaxedRename());
    	modelDiff.inferClassRenameBasedOnFilePaths(new UMLClassMatcher.RelaxedRename());
    	modelDiff.inferClassRenameBasedOnRenamePatterns(new UMLClassMatcher.RelaxedRename());
    	modelDiff.inferClassRenameBasedOnReferencesInStringLiterals();
    	return modelDiff;
    }
}
