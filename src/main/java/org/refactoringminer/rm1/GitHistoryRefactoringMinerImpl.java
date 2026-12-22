package org.refactoringminer.rm1;

import gr.uom.java.xmi.UMLModel;
import gr.uom.java.xmi.UMLModelASTReader;
import gr.uom.java.xmi.diff.MoveSourceFolderRefactoring;
import gr.uom.java.xmi.diff.MovedClassToAnotherSourceFolder;
import gr.uom.java.xmi.diff.RenamePattern;
import gr.uom.java.xmi.diff.StringDistance;
import gr.uom.java.xmi.diff.UMLModelDiff;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.StringWriter;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Matcher;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import org.apache.commons.io.FileUtils;
import org.apache.commons.io.IOUtils;
import org.apache.commons.lang3.tuple.Pair;
import org.eclipse.jgit.errors.MissingObjectException;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectLoader;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.revwalk.RevTree;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.treewalk.TreeWalk;
import org.kohsuke.github.*;
import org.refactoringminer.api.GitHistoryRefactoringMiner;
import org.refactoringminer.api.GitService;
import org.refactoringminer.api.Refactoring;
import org.refactoringminer.api.RefactoringHandler;
import org.refactoringminer.api.RefactoringMinerTimedOutException;
import org.refactoringminer.api.RefactoringType;
import org.refactoringminer.astDiff.models.DiffMetaInfo;
import org.refactoringminer.astDiff.models.ProjectASTDiff;
import org.refactoringminer.astDiff.utils.URLHelper;
import org.refactoringminer.mcp.WorktreeChangeCollector;
import org.refactoringminer.astDiff.matchers.ProjectASTDiffer;
import org.refactoringminer.util.GitServiceImpl;
import org.refactoringminer.util.GitHubOAuthTokenProvider;
import org.refactoringminer.util.PathFileUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.difflib.DiffUtils;
import com.github.difflib.UnifiedDiffUtils;

public class GitHistoryRefactoringMinerImpl implements GitHistoryRefactoringMiner {

	private final static Logger logger = LoggerFactory.getLogger(GitHistoryRefactoringMinerImpl.class);
	private Set<RefactoringType> refactoringTypesToConsider = null;
	private GitHub gitHub;

	public GitHistoryRefactoringMinerImpl() {
		this.setRefactoringTypesToConsider(RefactoringType.ALL);
	}

	public void setRefactoringTypesToConsider(RefactoringType ... types) {
		this.refactoringTypesToConsider = new HashSet<RefactoringType>();
		for (RefactoringType type : types) {
			this.refactoringTypesToConsider.add(type);
		}
	}

	private void detect(GitService gitService, Repository repository, final RefactoringHandler handler, Iterator<RevCommit> i) {
		int commitsCount = 0;
		int errorCommitsCount = 0;
		int refactoringsCount = 0;

		File metadataFolder = repository.getDirectory();
		File projectFolder = metadataFolder.getParentFile();
		String projectName = projectFolder.getName();

		long time = System.currentTimeMillis();
		while (i.hasNext()) {
			RevCommit currentCommit = i.next();
			try {
				List<Refactoring> refactoringsAtRevision = detectRefactorings(gitService, repository, handler, currentCommit);
				refactoringsCount += refactoringsAtRevision.size();

			} catch (Exception e) {
				logger.warn(String.format("Ignored revision %s due to error", currentCommit.getId().getName()), e);
				handler.handleException(currentCommit.getId().getName(),e);
				errorCommitsCount++;
			}

			commitsCount++;
			long time2 = System.currentTimeMillis();
			if ((time2 - time) > 20000) {
				time = time2;
				logger.info(String.format("Processing %s [Commits: %d, Errors: %d, Refactorings: %d]", projectName, commitsCount, errorCommitsCount, refactoringsCount));
			}
		}

		handler.onFinish(refactoringsCount, commitsCount, errorCommitsCount);
		logger.info(String.format("Analyzed %s [Commits: %d, Errors: %d, Refactorings: %d]", projectName, commitsCount, errorCommitsCount, refactoringsCount));
	}

	public ProjectASTDiff diffAtCommitRange(Path repositoryDirectory, String startCommit, String endCommit) throws Exception {
		GitService gitService = new GitServiceImpl();
		Repository repository = gitService.openRepository(repositoryDirectory.toString());
		return diffAtCommitRange(repository, startCommit, endCommit);
	}

	public ProjectASTDiff diffAtCommitRange(Repository repository, String startCommit, String endCommit) throws Exception {
		Iterable<RevCommit> commits = new GitServiceImpl().createRevsWalkBetweenCommits(repository, startCommit, endCommit);
		Set<String> repositoryDirectoriesBefore = new LinkedHashSet<String>();
		Set<String> repositoryDirectoriesCurrent = new LinkedHashSet<String>();
		Map<String, String> fileContentsBefore = new LinkedHashMap<String, String>();
		Map<String, String> fileContentsCurrent = new LinkedHashMap<String, String>();

		populateFileContentsForCommitRange(repository, commits, fileContentsBefore, repositoryDirectoriesBefore, fileContentsCurrent, repositoryDirectoriesCurrent);
		List<MoveSourceFolderRefactoring> moveSourceFolderRefactorings = processIdenticalFiles(fileContentsBefore, fileContentsCurrent, Collections.emptyMap(), true);
		UMLModel parentUMLModel = createModelForASTDiff(fileContentsBefore, repositoryDirectoriesBefore);
		UMLModel currentUMLModel = createModelForASTDiff(fileContentsCurrent, repositoryDirectoriesCurrent);

		UMLModelDiff modelDiff = parentUMLModel.diff(currentUMLModel);
		ProjectASTDiffer differ = new ProjectASTDiffer(modelDiff, fileContentsBefore, fileContentsCurrent);
		ProjectASTDiff diff = differ.getProjectASTDiff();
		String cloneURL = repository.getConfig().getString("remote", "origin", "url");
		diff.setMetaInfo(new DiffMetaInfo(
				extractRepositoryName(cloneURL) + " " + URLHelper.shortenCommit(startCommit) + ".." + URLHelper.shortenCommit(endCommit),
				extractCommitURL(cloneURL, endCommit)));
		return diff;
	}

	public List<Refactoring> detectAtCommitRange(Path repositoryDirectory, String startCommit, String endCommit) throws Exception {
		GitService gitService = new GitServiceImpl();
		Repository repository = gitService.openRepository(repositoryDirectory.toString());
		return detectAtCommitRange(repository, startCommit, endCommit);
	}

	public List<Refactoring> detectAtCommitRange(Repository repository, String startCommit, String endCommit) throws Exception {
		Iterable<RevCommit> commits = new GitServiceImpl().createRevsWalkBetweenCommits(repository, startCommit, endCommit);
		Set<String> repositoryDirectoriesBefore = new LinkedHashSet<String>();
		Set<String> repositoryDirectoriesCurrent = new LinkedHashSet<String>();
		Map<String, String> fileContentsBefore = new LinkedHashMap<String, String>();
		Map<String, String> fileContentsCurrent = new LinkedHashMap<String, String>();

		populateFileContentsForCommitRange(repository, commits, fileContentsBefore, repositoryDirectoriesBefore, fileContentsCurrent, repositoryDirectoriesCurrent);
		List<Refactoring> renamedModuleRefactorings = new ArrayList<Refactoring>();
		List<MoveSourceFolderRefactoring> moveSourceFolderRefactorings = processIdenticalFiles(fileContentsBefore, fileContentsCurrent, Collections.emptyMap(), false, repositoryDirectoriesBefore, repositoryDirectoriesCurrent, renamedModuleRefactorings);
		UMLModel parentUMLModel = createModel(fileContentsBefore, repositoryDirectoriesBefore);
		UMLModel currentUMLModel = createModel(fileContentsCurrent, repositoryDirectoriesCurrent);

		UMLModelDiff modelDiff = parentUMLModel.diff(currentUMLModel);
		List<Refactoring> refactoringsAtRevision = modelDiff.getRefactorings();
		addMoveSourceFolderRefactorings(refactoringsAtRevision, moveSourceFolderRefactorings);
		refactoringsAtRevision.addAll(renamedModuleRefactorings);
		refactoringsAtRevision = filter(refactoringsAtRevision);
		return refactoringsAtRevision;
	}

	protected List<Refactoring> detectRefactorings(GitService gitService, Repository repository, final RefactoringHandler handler, RevCommit currentCommit) throws Exception {
		if (currentCommit.getParentCount() == 0) {
			UMLModelDiff modelDiff = new UMLModelDiff(createModel(Collections.emptyMap(), Collections.emptySet()), createModel(Collections.emptyMap(), Collections.emptySet()));
			List<Refactoring> refactoringsAtRevision = Collections.emptyList();
			String commitId = currentCommit.getId().getName();
			handler.handle(commitId, refactoringsAtRevision);
			handler.handleModelDiff(commitId, refactoringsAtRevision, modelDiff);
			return refactoringsAtRevision;
		}
		return detectRefactorings(gitService, repository, handler, currentCommit, currentCommit.getParent(0));
	}

	protected List<Refactoring> detectRefactorings(GitService gitService, Repository repository, final RefactoringHandler handler, RevCommit currentCommit, RevCommit parentCommit) throws Exception {
		List<Refactoring> refactoringsAtRevision;
		UMLModelDiff modelDiff;
		String commitId = currentCommit.getId().getName();
		Set<String> filePathsBefore = new LinkedHashSet<String>();
		Set<String> filePathsCurrent = new LinkedHashSet<String>();
		Map<String, String> renamedFilesHint = new HashMap<String, String>();
		gitService.fileTreeDiff(repository, parentCommit, currentCommit, filePathsBefore, filePathsCurrent, renamedFilesHint);

		Set<String> repositoryDirectoriesBefore = new LinkedHashSet<String>();
		Set<String> repositoryDirectoriesCurrent = new LinkedHashSet<String>();
		Map<String, String> fileContentsBefore = new LinkedHashMap<String, String>();
		Map<String, String> fileContentsCurrent = new LinkedHashMap<String, String>();
		// If no java files changed, there is no refactoring. Also, if there are
		// only ADD's or only REMOVE's there is no refactoring
		if (!filePathsBefore.isEmpty() && !filePathsCurrent.isEmpty()) {
			populateFileContents(repository, parentCommit, filePathsBefore, fileContentsBefore, repositoryDirectoriesBefore);
			populateFileContents(repository, currentCommit, filePathsCurrent, fileContentsCurrent, repositoryDirectoriesCurrent);
			List<Refactoring> renamedModuleRefactorings = new ArrayList<Refactoring>();
			List<MoveSourceFolderRefactoring> moveSourceFolderRefactorings = processIdenticalFiles(fileContentsBefore, fileContentsCurrent, renamedFilesHint, false, repositoryDirectoriesBefore, repositoryDirectoriesCurrent, renamedModuleRefactorings);
			UMLModel parentUMLModel = createModel(fileContentsBefore, repositoryDirectoriesBefore);
			UMLModel currentUMLModel = createModel(fileContentsCurrent, repositoryDirectoriesCurrent);

			modelDiff = parentUMLModel.diff(currentUMLModel);
			refactoringsAtRevision = modelDiff.getRefactorings();
			addMoveSourceFolderRefactorings(refactoringsAtRevision, moveSourceFolderRefactorings);
			refactoringsAtRevision.addAll(renamedModuleRefactorings);
			refactoringsAtRevision = filter(refactoringsAtRevision);
		} else {
			//logger.info(String.format("Ignored revision %s with no changes in java files", commitId));
			modelDiff = new UMLModelDiff(createModel(Collections.emptyMap(), Collections.emptySet()), createModel(Collections.emptyMap(), Collections.emptySet()));
			refactoringsAtRevision = Collections.emptyList();
		}
		handler.handle(commitId, refactoringsAtRevision);
		handler.handleModelDiff(commitId, refactoringsAtRevision, modelDiff);
		return refactoringsAtRevision;
	}

	public static List<MoveSourceFolderRefactoring> processIdenticalFiles(Map<String, String> fileContentsBefore, Map<String, String> fileContentsCurrent,
			Map<String, String> renamedFilesHint, boolean astDiff) throws IOException {
		return processIdenticalFiles(fileContentsBefore, fileContentsCurrent, renamedFilesHint, astDiff, null, null, null);
	}

	//as above, and the identical (or trivially changed) renamed files of a language with a module class named after the file are diffed pair by pair,
	//adding the Rename Class (or Move Class) refactorings to renamedModuleRefactorings, i.e., kernel/power/disk.c -> kernel/power/hibernate.c (issue #1250)
	//diffing each pair alone keeps the pairing of the renamed file hint or the identical contents, which the model diff of all files could change
	public static List<MoveSourceFolderRefactoring> processIdenticalFiles(Map<String, String> fileContentsBefore, Map<String, String> fileContentsCurrent,
			Map<String, String> renamedFilesHint, boolean astDiff, Set<String> repositoryDirectoriesBefore, Set<String> repositoryDirectoriesCurrent,
			List<Refactoring> renamedModuleRefactorings) throws IOException {
		Map<String, String> originalContentsBefore = renamedModuleRefactorings != null ? new HashMap<>(fileContentsBefore) : null;
		Map<String, String> originalContentsCurrent = renamedModuleRefactorings != null ? new HashMap<>(fileContentsCurrent) : null;
		Map<String, String> identicalFiles = new HashMap<String, String>();
		Map<Pair<String, String>, Integer> consistentSourceFolderChanges = new HashMap<>();
		Map<String, String> nonIdenticalFiles = new HashMap<String, String>();
		for(String key : fileContentsBefore.keySet()) {
			//take advantage of renamed file hints, if available
			if(renamedFilesHint.containsKey(key)) {
				String renamedFile = renamedFilesHint.get(key);
				String fileBefore = fileContentsBefore.get(key);
				String fileAfter = fileContentsCurrent.get(renamedFile);
				if(matchCondition(fileBefore, fileAfter, astDiff)) {
					identicalFiles.put(key, renamedFile);
					if(key.contains("/") && renamedFile.contains("/")) {
						String prefix1 = key.substring(0, key.indexOf("/"));
						String prefix2 = renamedFile.substring(0, renamedFile.indexOf("/"));
						Pair<String, String> p = Pair.of(prefix1, prefix2);
						if(consistentSourceFolderChanges.containsKey(p)) {
							consistentSourceFolderChanges.put(p, consistentSourceFolderChanges.get(p) + 1);
						}
						else {
							consistentSourceFolderChanges.put(p, 1);
						}
					}
				}
				else {
					nonIdenticalFiles.put(key, renamedFile);
				}
			}
			if(fileContentsCurrent.containsKey(key)) {
				String fileBefore = fileContentsBefore.get(key);
				String fileAfter = fileContentsCurrent.get(key);
				if(matchCondition(fileBefore, fileAfter, astDiff)) {
					identicalFiles.put(key, key);
				}
				else {
					nonIdenticalFiles.put(key, key);
				}
			}
		}
		fileContentsBefore.keySet().removeAll(identicalFiles.keySet());
		fileContentsCurrent.keySet().removeAll(new HashSet<>(identicalFiles.values()));
		//the files after the commit that are already matched, collected in a set, because searching the values of a map is linear (issue #1274)
		Set<String> matchedFilesCurrent = new HashSet<>(identicalFiles.values());
		matchedFilesCurrent.addAll(nonIdenticalFiles.values());
		Map<String, Long> lineCountsCurrent = new HashMap<>();
		//second iteration to find renamed/moved files with identical contents
		for(String key1 : fileContentsBefore.keySet()) {
			if(!identicalFiles.containsKey(key1) && !nonIdenticalFiles.containsKey(key1) && key1.contains("/")) {
				String prefix1 = key1.substring(0, key1.indexOf("/"));
				String fileBefore = fileContentsBefore.get(key1);
				boolean matchWithConsistentSourceFolderChangeFound = false;
				List<String> matches = new ArrayList<String>();
				long lineCountBefore = fileBefore.lines().count();
				for(String key2 : fileContentsCurrent.keySet()) {
					if(!matchedFilesCurrent.contains(key2) && key2.contains("/")) {
						String prefix2 = key2.substring(0, key2.indexOf("/"));
						String fileAfter = fileContentsCurrent.get(key2);
						//files with a different length and a different number of lines never match, so their contents are not split into lines for every pair
						boolean sameSize = fileBefore.length() == fileAfter.length() ||
								lineCountBefore == lineCountsCurrent.computeIfAbsent(key2, key -> fileAfter.lines().count());
						if(sameSize && matchCondition(fileBefore, fileAfter, astDiff)) {
							if(consistentSourceFolderChanges.containsKey(Pair.of(prefix1, prefix2))) {
								identicalFiles.put(key1, key2);
								matchedFilesCurrent.add(key2);
								matchWithConsistentSourceFolderChangeFound = true;
								break;
							}
							else {
								matches.add(key2);
							}
						}
					}
				}
				if(!matchWithConsistentSourceFolderChangeFound) {
					if(matches.size() == 1) {
						identicalFiles.put(key1, matches.get(0));
						matchedFilesCurrent.add(matches.get(0));
					}
					else if(matches.size() > 1) {
						int minEditDistance = key1.length();
						String bestMatch = null;
						for(int i=0; i< matches.size(); i++) {
							String key2 = matches.get(i);
							int editDistance = StringDistance.editDistance(key1, key2);
							if(editDistance < minEditDistance) {
								minEditDistance = editDistance;
								bestMatch = key2;
							}
						}
						if(bestMatch != null) {
							identicalFiles.put(key1, bestMatch);
							matchedFilesCurrent.add(bestMatch);
						}
					}
				}
			}
		}
		fileContentsBefore.keySet().removeAll(identicalFiles.keySet());
		fileContentsCurrent.keySet().removeAll(new HashSet<>(identicalFiles.values()));

		if(renamedModuleRefactorings != null) {
			for(String key : identicalFiles.keySet()) {
				String renamedFile = identicalFiles.get(key);
				if(renamedModuleFile(key, renamedFile)) {
					try {
						UMLModel parentUMLModel = createModel(Map.of(key, originalContentsBefore.get(key)), repositoryDirectoriesBefore);
						UMLModel currentUMLModel = createModel(Map.of(renamedFile, originalContentsCurrent.get(renamedFile)), repositoryDirectoriesCurrent);
						renamedModuleRefactorings.addAll(parentUMLModel.diff(currentUMLModel).getRefactorings());
					}
					catch(Exception e) {
						logger.warn("Could not diff the renamed file {} -> {}", key, renamedFile, e);
					}
				}
			}
		}
		List<MoveSourceFolderRefactoring> moveSourceFolderRefactorings = new ArrayList<MoveSourceFolderRefactoring>();
		for(String key : identicalFiles.keySet()) {
			String originalPath = key;
			String movedPath = identicalFiles.get(key);
			String originalPathPrefix = "";
			if(originalPath.contains("/")) {
				originalPathPrefix = originalPath.substring(0, originalPath.lastIndexOf('/'));
			}
			String movedPathPrefix = "";
			if(movedPath.contains("/")) {
				movedPathPrefix = movedPath.substring(0, movedPath.lastIndexOf('/'));
			}
			if(!originalPathPrefix.equals(movedPathPrefix) && !key.endsWith("package-info.java")) {
				MovedClassToAnotherSourceFolder refactoring = new MovedClassToAnotherSourceFolder(null, null, originalPathPrefix, movedPathPrefix);
				RenamePattern renamePattern = refactoring.getRenamePattern();
				boolean foundInMatchingMoveSourceFolderRefactoring = false;
				for(MoveSourceFolderRefactoring moveSourceFolderRefactoring : moveSourceFolderRefactorings) {
					if(moveSourceFolderRefactoring.getPattern().equals(renamePattern)) {
						moveSourceFolderRefactoring.putIdenticalFilePaths(originalPath, movedPath);
						foundInMatchingMoveSourceFolderRefactoring = true;
						break;
					}
				}
				if(!foundInMatchingMoveSourceFolderRefactoring) {
					MoveSourceFolderRefactoring moveSourceFolderRefactoring = new MoveSourceFolderRefactoring(renamePattern);
					moveSourceFolderRefactoring.putIdenticalFilePaths(originalPath, movedPath);
					moveSourceFolderRefactorings.add(moveSourceFolderRefactoring);
				}
			}
		}
		return moveSourceFolderRefactorings;
	}

	//the folder moves of the identical files join the folder move between the same folders the model diff reported for the changed files,
	//i.e., one Move Source Folder Kerbal-VR/Kerbal-VR to KerbalVR when only some of the moved files are changed, compared without the trailing
	//separator the pattern of the identical Kerbal-VR/Kerbal-VR/Properties/AssemblyInfo.cs keeps after removing the common suffix Properties
	public static void addMoveSourceFolderRefactorings(Collection<Refactoring> refactorings, List<MoveSourceFolderRefactoring> identicalFileMoves) {
		for(MoveSourceFolderRefactoring identicalFileMove : identicalFileMoves) {
			MoveSourceFolderRefactoring matching = null;
			for(Refactoring refactoring : refactorings) {
				if(refactoring instanceof MoveSourceFolderRefactoring move && move.getTemplateParameterBefore().equals(identicalFileMove.getTemplateParameterBefore()) &&
						move.getTemplateParameterAfter().equals(identicalFileMove.getTemplateParameterAfter())) {
					matching = move;
					break;
				}
			}
			if(matching != null) {
				identicalFileMove.getIdenticalFilePaths().forEach(matching::putIdenticalFilePaths);
			}
			else {
				refactorings.add(identicalFileMove);
			}
		}
	}

	//a renamed file of a language with a module class named after the file, i.e., all supported languages except Java, is a Rename Class even with identical contents
	private static boolean renamedModuleFile(String path1, String path2) {
		if(PathFileUtils.isJavaFile(path1) || PathFileUtils.isJavaFile(path2))
			return false;
		return !fileNameWithoutExtension(path1).equals(fileNameWithoutExtension(path2));
	}

	private static String fileNameWithoutExtension(String path) {
		String fileName = path.contains("/") ? path.substring(path.lastIndexOf('/') + 1) : path;
		return fileName.contains(".") ? fileName.substring(0, fileName.lastIndexOf('.')) : fileName;
	}

	private static boolean matchCondition(String fileBefore, String fileAfter, boolean astDiff) throws IOException {
		if(astDiff) {
			return fileBefore.equals(fileAfter);
		}
		return fileBefore.equals(fileAfter) || StringDistance.trivialCommentChange(fileBefore, fileAfter);
	}

	public static void populateFileContentsForCommitRange(Repository repository, Iterable<RevCommit> commits,
			Map<String, String> fileContentsBefore, Set<String> repositoryDirectoriesBefore,
			Map<String, String> fileContentsCurrent, Set<String> repositoryDirectoriesCurrent) throws Exception {
		GitService gitService = new GitServiceImpl();
		for(RevCommit commit : commits) {
			logger.info("Processing {} {} ...", repository.getDirectory().getParent().toString(), commit.getName());
			Set<String> filePathsBef = new LinkedHashSet<String>();
			Set<String> filePathsCur = new LinkedHashSet<String>();
			Map<String, String> renamedFilesHint = new HashMap<String, String>();
			gitService.fileTreeDiff(repository, commit, filePathsBef, filePathsCur, renamedFilesHint);

			if(commit.getParents().length > 0) {
				RevCommit parentCommit = commit.getParent(0);
				try (TreeWalk treeWalk = new TreeWalk(repository)) {
					treeWalk.addTree(parentCommit.getTree());
					treeWalk.setRecursive(true);
					while (treeWalk.next()) {
						String pathString = treeWalk.getPathString();
						if(filePathsBef.contains(pathString)) {
							//keep only the first version of the file
							if(!fileContentsBefore.containsKey(pathString)) {
								ObjectId objectId = treeWalk.getObjectId(0);
								ObjectLoader loader = repository.open(objectId);
								String fileContent = objectLoaderToString(loader);
								fileContentsBefore.put(pathString, fileContent);
							}
						}
						if(PathFileUtils.isSupportedFile(pathString) && pathString.contains("/")) {
							String directory = pathString.substring(0, pathString.lastIndexOf("/"));
							repositoryDirectoriesBefore.add(directory);
							//include sub-directories
							String subDirectory = new String(directory);
							while(subDirectory.contains("/")) {
								subDirectory = subDirectory.substring(0, subDirectory.lastIndexOf("/"));
								repositoryDirectoriesBefore.add(subDirectory);
							}
						}
					}
				}
			}
			try (TreeWalk treeWalk = new TreeWalk(repository)) {
				treeWalk.addTree(commit.getTree());
				treeWalk.setRecursive(true);
				while (treeWalk.next()) {
					String pathString = treeWalk.getPathString();
					if(filePathsCur.contains(pathString)) {
						//always update with the latest version of the file
						ObjectId objectId = treeWalk.getObjectId(0);
						ObjectLoader loader = repository.open(objectId);
						String fileContent = objectLoaderToString(loader);
						fileContentsCurrent.put(pathString, fileContent);
					}
					if(PathFileUtils.isSupportedFile(pathString) && pathString.contains("/")) {
						String directory = pathString.substring(0, pathString.lastIndexOf("/"));
						repositoryDirectoriesCurrent.add(directory);
						//include sub-directories
						String subDirectory = new String(directory);
						while(subDirectory.contains("/")) {
							subDirectory = subDirectory.substring(0, subDirectory.lastIndexOf("/"));
							repositoryDirectoriesCurrent.add(subDirectory);
						}
					}
				}
			}
		}
	}

	private static String objectLoaderToString(ObjectLoader loader) throws IOException, MissingObjectException {
		StringWriter writer = new StringWriter();
		IOUtils.copy(loader.openStream(), writer, StandardCharsets.UTF_8);
		return writer.toString();
	}

	public static void populateFileContents(Repository repository, RevCommit commit,
			Set<String> filePaths, Map<String, String> fileContents, Set<String> repositoryDirectories) throws Exception {
		logger.info("Processing {} {} ...", repository.getDirectory().getParent().toString(), commit.getName());
		RevTree parentTree = commit.getTree();
		try (TreeWalk treeWalk = new TreeWalk(repository)) {
			treeWalk.addTree(parentTree);
			treeWalk.setRecursive(true);
			while (treeWalk.next()) {
				String pathString = treeWalk.getPathString();
				if(filePaths.contains(pathString)) {
					ObjectId objectId = treeWalk.getObjectId(0);
					ObjectLoader loader = repository.open(objectId);
					String fileContent = objectLoaderToString(loader);
					fileContents.put(pathString, fileContent);
				}
				if(PathFileUtils.isSupportedFile(pathString) && pathString.contains("/")) {
					String directory = pathString.substring(0, pathString.lastIndexOf("/"));
					repositoryDirectories.add(directory);
					//include sub-directories
					String subDirectory = new String(directory);
					while(subDirectory.contains("/")) {
						subDirectory = subDirectory.substring(0, subDirectory.lastIndexOf("/"));
						repositoryDirectories.add(subDirectory);
					}
				}
			}
		}
	}

	public static void populateFileContentsAndSave(Repository repository, RevCommit commit,
			Set<String> filePaths, Map<String, String> fileContents, Set<String> repositoryDirectories, File rootFolder) throws Exception {
		String cloneURL = repository.getConfig().getString("remote", "origin", "url");
		String repoName = cloneURL.substring(cloneURL.lastIndexOf('/') + 1, cloneURL.lastIndexOf('.'));
		logger.info("Processing {} {} ...", repository.getDirectory().getParent().toString(), commit.getName());
		RevTree parentTree = commit.getTree();
		try (TreeWalk treeWalk = new TreeWalk(repository)) {
			treeWalk.addTree(parentTree);
			treeWalk.setRecursive(true);
			while (treeWalk.next()) {
				String pathString = treeWalk.getPathString();
				if(filePaths.contains(pathString)) {
					ObjectId objectId = treeWalk.getObjectId(0);
					ObjectLoader loader = repository.open(objectId);
					String fileContent = objectLoaderToString(loader);
					fileContents.put(pathString, fileContent);
					File currentFilePath = new File(rootFolder, repoName + "-" + commit.getId().getName() + "/" + pathString);
					FileUtils.writeStringToFile(currentFilePath, fileContent, StandardCharsets.UTF_8);
				}
				if(PathFileUtils.isSupportedFile(pathString) && pathString.contains("/")) {
					String directory = pathString.substring(0, pathString.lastIndexOf("/"));
					repositoryDirectories.add(directory);
					//include sub-directories
					String subDirectory = new String(directory);
					while(subDirectory.contains("/")) {
						subDirectory = subDirectory.substring(0, subDirectory.lastIndexOf("/"));
						repositoryDirectories.add(subDirectory);
					}
				}
			}
		}
	}

	protected List<Refactoring> detectRefactorings(final RefactoringHandler handler, File projectFolder, String cloneURL, String currentCommitId) {
		return detectRefactorings(handler, projectFolder, cloneURL, currentCommitId, 0);
	}

	protected List<Refactoring> detectRefactorings(final RefactoringHandler handler, File projectFolder, String cloneURL, String currentCommitId, int parentIndex) {
		List<Refactoring> refactoringsAtRevision = Collections.emptyList();
		UMLModelDiff modelDiff;
		try {
			ChangedFileInfo changedFileInfo = populateWithGitHubAPI(projectFolder, cloneURL, currentCommitId, parentIndex);
			String parentCommitId = changedFileInfo.getParentCommitId();
			List<String> filesBefore = changedFileInfo.getFilesBefore();
			List<String> filesCurrent = changedFileInfo.getFilesCurrent();
			Map<String, String> renamedFilesHint = changedFileInfo.getRenamedFilesHint();
			File currentFolder = new File(projectFolder.getParentFile(), projectFolder.getName() + "-" + currentCommitId);
			File parentFolder = new File(projectFolder.getParentFile(), projectFolder.getName() + "-" + parentCommitId);
			if (!currentFolder.exists()) {
				downloadAndExtractZipFile(projectFolder, cloneURL, currentCommitId);
			}
			if (!parentFolder.exists()) {
				downloadAndExtractZipFile(projectFolder, cloneURL, parentCommitId);
			}
			Set<String> repositoryDirectoriesBefore = new LinkedHashSet<String>();
			Set<String> repositoryDirectoriesCurrent = new LinkedHashSet<String>();
			Map<String, String> fileContentsBefore = new LinkedHashMap<String, String>();
			Map<String, String> fileContentsCurrent = new LinkedHashMap<String, String>();
			if (currentFolder.exists() && parentFolder.exists()) {
				populateFileContents(currentFolder, filesCurrent, fileContentsCurrent, repositoryDirectoriesCurrent);
				populateFileContents(parentFolder, filesBefore, fileContentsBefore, repositoryDirectoriesBefore);
				List<Refactoring> renamedModuleRefactorings = new ArrayList<Refactoring>();
				List<MoveSourceFolderRefactoring> moveSourceFolderRefactorings = processIdenticalFiles(fileContentsBefore, fileContentsCurrent, renamedFilesHint, false, repositoryDirectoriesBefore, repositoryDirectoriesCurrent, renamedModuleRefactorings);
				UMLModel parentUMLModel = createModel(fileContentsBefore, repositoryDirectoriesBefore);
				UMLModel currentUMLModel = createModel(fileContentsCurrent, repositoryDirectoriesCurrent);
				modelDiff = parentUMLModel.diff(currentUMLModel);
				refactoringsAtRevision = modelDiff.getRefactorings();
				addMoveSourceFolderRefactorings(refactoringsAtRevision, moveSourceFolderRefactorings);
				refactoringsAtRevision.addAll(renamedModuleRefactorings);
				refactoringsAtRevision = filter(refactoringsAtRevision);
			}
			else {
				modelDiff = new UMLModelDiff(createModel(Collections.emptyMap(), Collections.emptySet()), createModel(Collections.emptyMap(), Collections.emptySet()));
				logger.warn(String.format("Folder %s not found", currentFolder.getPath()));
			}
			handler.handle(currentCommitId, refactoringsAtRevision);
			handler.handleModelDiff(currentCommitId, refactoringsAtRevision, modelDiff);
		} catch (Exception e) {
			logger.warn(String.format("Ignored revision %s due to error", currentCommitId), e);
			handler.handleException(currentCommitId, e);
		}

		return refactoringsAtRevision;
	}

	private static void populateFileContents(File projectFolder, List<String> filePaths, Map<String, String> fileContents,	Set<String> repositoryDirectories) throws IOException {
		for(String path : filePaths) {
			String fullPath = projectFolder + File.separator + path.replaceAll("/", systemFileSeparator);
			String contents = FileUtils.readFileToString(new File(fullPath), StandardCharsets.UTF_8);
			fileContents.put(path, contents);
			String directory = new String(path);
			while(directory.contains("/")) {
				directory = directory.substring(0, directory.lastIndexOf("/"));
				repositoryDirectories.add(directory);
			}
		}
	}

	private void downloadAndExtractZipFile(File projectFolder, String cloneURL, String commitId) throws IOException, URISyntaxException {
		String downloadLink = extractDownloadLink(cloneURL, commitId);
		File destinationFile = new File(projectFolder.getParentFile(), projectFolder.getName() + "-" + commitId + ".zip");
		logger.info(String.format("Downloading archive %s", downloadLink));
		FileUtils.copyURLToFile(new URI(downloadLink).toURL(), destinationFile);
		logger.info(String.format("Unzipping archive %s", downloadLink));
		java.util.zip.ZipFile zipFile = new ZipFile(destinationFile);
		try {
			Enumeration<? extends ZipEntry> entries = zipFile.entries();
			while (entries.hasMoreElements()) {
				ZipEntry entry = entries.nextElement();
				File entryDestination = new File(projectFolder.getParentFile(),  entry.getName());
				if (entry.isDirectory()) {
					entryDestination.mkdirs();
				} else {
					entryDestination.getParentFile().mkdirs();
					InputStream in = zipFile.getInputStream(entry);
					OutputStream out = new FileOutputStream(entryDestination);
					IOUtils.copy(in, out);
					IOUtils.closeQuietly(in);
					out.close();
				}
			}
		} finally {
			zipFile.close();
		}
	}

	public static class ChangedFileInfo {
		private String parentCommitId;
		private String currentCommitId;
		private List<String> filesBefore;
		private List<String> filesCurrent;
		private Map<String, String> renamedFilesHint;
		private Set<String> repositoryDirectoriesBefore;
		private Set<String> repositoryDirectoriesCurrent;
		private long commitTime;
		private long authoredTime;
		private String commitAuthorName;

		public ChangedFileInfo() {

		}

		public ChangedFileInfo(String parentCommitId, List<String> filesBefore,
				List<String> filesCurrent, Map<String, String> renamedFilesHint) {
			this.filesBefore = filesBefore;
			this.filesCurrent = filesCurrent;
			this.renamedFilesHint = renamedFilesHint;
			this.parentCommitId = parentCommitId;
		}

		public ChangedFileInfo(String parentCommitId, String currentCommitId,
				List<String> filesBefore, List<String> filesCurrent,
				Set<String> repositoryDirectoriesBefore, Set<String> repositoryDirectoriesCurrent, Map<String, String> renamedFilesHint) {
			this.filesBefore = filesBefore;
			this.filesCurrent = filesCurrent;
			this.renamedFilesHint = renamedFilesHint;
			this.repositoryDirectoriesBefore = repositoryDirectoriesBefore;
			this.repositoryDirectoriesCurrent = repositoryDirectoriesCurrent;
			this.parentCommitId = parentCommitId;
			this.currentCommitId = currentCommitId;
		}

		public ChangedFileInfo(String parentCommitId, String currentCommitId,
				List<String> filesBefore, List<String> filesCurrent,
				Set<String> repositoryDirectoriesBefore, Set<String> repositoryDirectoriesCurrent, Map<String, String> renamedFilesHint,
				long commitTime, long authoredTime, String commitAuthorName) {
			this.filesBefore = filesBefore;
			this.filesCurrent = filesCurrent;
			this.renamedFilesHint = renamedFilesHint;
			this.repositoryDirectoriesBefore = repositoryDirectoriesBefore;
			this.repositoryDirectoriesCurrent = repositoryDirectoriesCurrent;
			this.parentCommitId = parentCommitId;
			this.currentCommitId = currentCommitId;
			this.commitTime = commitTime;
			this.authoredTime = authoredTime;
			this.commitAuthorName = commitAuthorName;
		}

		public String getParentCommitId() {
			return parentCommitId;
		}

		public String getCurrentCommitId() {
			return currentCommitId;
		}

		public List<String> getFilesBefore() {
			return filesBefore;
		}

		public List<String> getFilesCurrent() {
			return filesCurrent;
		}

		public Set<String> getRepositoryDirectoriesBefore() {
			return repositoryDirectoriesBefore;
		}

		public Set<String> getRepositoryDirectoriesCurrent() {
			return repositoryDirectoriesCurrent;
		}

		public Map<String, String> getRenamedFilesHint() {
			return renamedFilesHint;
		}

		public long getCommitTime() {
			return commitTime;
		}

		public long getAuthoredTime() {
			return authoredTime;
		}

		public String getCommitAuthorName() {
			return commitAuthorName;
		}
	}

	private ChangedFileInfo populateWithGitHubAPI(File projectFolder, String cloneURL, String currentCommitId) throws IOException {
		return populateWithGitHubAPI(projectFolder, cloneURL, currentCommitId, 0);
	}

	private ChangedFileInfo populateWithGitHubAPI(File projectFolder, String cloneURL, String currentCommitId, int parentIndex) throws IOException {
		logger.info("Processing {} {} ...", cloneURL, currentCommitId);
		String jsonFilePath = changedFileInfoCacheFileName(projectFolder.getName(), currentCommitId, parentIndex);
		File jsonFile = new File(projectFolder.getParent(), jsonFilePath);
		if(jsonFile.exists()) {
			final ObjectMapper mapper = new ObjectMapper();
			ChangedFileInfo changedFileInfo = mapper.readValue(jsonFile, ChangedFileInfo.class);
			return changedFileInfo;
		}
		else {
			GHRepository repository = getGitHubRepository(cloneURL);
        	GHCommit commit = repository.getCommit(currentCommitId);
			String parentCommitId = resolveGitHubParentCommitId(commit, currentCommitId, parentIndex);
			List<GHCommit.File> commitFiles = parentIndex > 0 && parentCommitId != null
					? Arrays.asList(repository.getCompare(parentCommitId, commit.getSHA1()).getFiles())
					: commit.listFiles().toList();
			List<String> filesBefore = new ArrayList<String>();
			List<String> filesCurrent = new ArrayList<String>();
			Map<String, String> renamedFilesHint = new HashMap<String, String>();
			for (GHCommit.File commitFile : commitFiles) {
				if (PathFileUtils.isSupportedFile(commitFile.getFileName())) {
					if (commitFile.getStatus().equals("modified")) {
						filesBefore.add(commitFile.getFileName());
						filesCurrent.add(commitFile.getFileName());
					}
					else if (commitFile.getStatus().equals("added")) {
						filesCurrent.add(commitFile.getFileName());
					}
					else if (commitFile.getStatus().equals("removed")) {
						filesBefore.add(commitFile.getFileName());
					}
					else if (commitFile.getStatus().equals("renamed")) {
						filesBefore.add(commitFile.getPreviousFilename());
						filesCurrent.add(commitFile.getFileName());
						renamedFilesHint.put(commitFile.getPreviousFilename(), commitFile.getFileName());
					}
				}
			}
			ChangedFileInfo changedFileInfo = new ChangedFileInfo(parentCommitId, filesBefore, filesCurrent, renamedFilesHint);
			final ObjectMapper mapper = new ObjectMapper();
			mapper.writeValue(jsonFile, changedFileInfo);
			return changedFileInfo;
		}
	}

	@Override
	public GitHub connectToGitHub(String oAuthToken) {
		if(gitHub == null) {
			try {
				GitHub authenticatedGitHub = GitHub.connectUsingOAuth(oAuthToken);
				if(authenticatedGitHub.isCredentialValid()) {
					gitHub = authenticatedGitHub;
					logger.info("Connected to GitHub with OAuth token");
				} else {
					logger.warn("Configured GitHub OAuth token is invalid, falling back to anonymous access");
					gitHub = GitHub.connectAnonymously();
				}
			} catch(IOException ioe) {
				ioe.printStackTrace();
			}
		}
		return gitHub;
	}

	private GitHub connectToGitHub() {
		if(gitHub == null) {
			try {
				String oAuthToken = GitHubOAuthTokenProvider.getOAuthToken();
				if (oAuthToken != null) {
					GitHub authenticatedGitHub = GitHub.connectUsingOAuth(oAuthToken);
					if(authenticatedGitHub.isCredentialValid()) {
						gitHub = authenticatedGitHub;
						logger.info("Connected to GitHub with OAuth token");
					}
					else {
						logger.warn("Configured GitHub OAuth token is invalid, falling back to anonymous access");
						gitHub = GitHub.connectAnonymously();
					}
				}
				else {
					gitHub = GitHub.connectAnonymously();
				}
			} catch(IOException ioe) {
				ioe.printStackTrace();
			}
		}
		return gitHub;
	}

	protected List<Refactoring> filter(List<Refactoring> refactoringsAtRevision) {
		if (this.refactoringTypesToConsider == null) {
			return refactoringsAtRevision;
		}
		List<Refactoring> filteredList = new ArrayList<Refactoring>();
		for (Refactoring ref : refactoringsAtRevision) {
			if (this.refactoringTypesToConsider.contains(ref.getRefactoringType())) {
				filteredList.add(ref);
			}
		}
		return filteredList;
	}

	@Override
	public void detectAll(Path repositoryDirectory, String branch, final RefactoringHandler handler) throws Exception {
		GitService gitService = new GitServiceImpl() {
			@Override
			public boolean isCommitAnalyzed(String sha1) {
				return handler.skipCommit(sha1);
			}
		};
		Repository repository = gitService.openRepository(repositoryDirectory.toString());
		detectAll(repository, branch, handler);
	}

	@Override
	public void detectAll(Repository repository, String branch, final RefactoringHandler handler) throws Exception {
		GitService gitService = new GitServiceImpl() {
			@Override
			public boolean isCommitAnalyzed(String sha1) {
				return handler.skipCommit(sha1);
			}
		};
		RevWalk walk = gitService.createAllRevsWalk(repository, branch);
		try {
			detect(gitService, repository, handler, walk.iterator());
		} finally {
			walk.dispose();
		}
	}

	@Override
	public void fetchAndDetectNew(Path repositoryDirectory, final RefactoringHandler handler) throws Exception {
		GitService gitService = new GitServiceImpl() {
			@Override
			public boolean isCommitAnalyzed(String sha1) {
				return handler.skipCommit(sha1);
			}
		};
		Repository repository = gitService.openRepository(repositoryDirectory.toString());
		fetchAndDetectNew(repository, handler);
	}

	@Override
	public void fetchAndDetectNew(Repository repository, final RefactoringHandler handler) throws Exception {
		GitService gitService = new GitServiceImpl() {
			@Override
			public boolean isCommitAnalyzed(String sha1) {
				return handler.skipCommit(sha1);
			}
		};
		RevWalk walk = gitService.fetchAndCreateNewRevsWalk(repository);
		try {
			detect(gitService, repository, handler, walk.iterator());
		} finally {
			walk.dispose();
		}
	}

	public static UMLModel createModel(Map<String, String> fileContents, Set<String> repositoryDirectories) throws Exception {
		return new UMLModelASTReader(fileContents, repositoryDirectories, false).getUmlModel();
	}

	public static UMLModel createModelForASTDiff(Map<String, String> fileContents, Set<String> repositoryDirectories) throws Exception {
		return new UMLModelASTReader(fileContents, repositoryDirectories, true).getUmlModel();
	}

	private static RevCommit resolveParentCommit(RevWalk walk, RevCommit currentCommit, String commitId, int parentIndex) throws IOException {
		if (parentIndex < 0) {
			throw new IllegalArgumentException(String.format("Parent index must be non-negative for commit %s", commitId));
		}
		if (currentCommit.getParentCount() == 0) {
			if (parentIndex == 0) {
				return null;
			}
			throw new IllegalArgumentException(String.format("Commit %s has no parents", commitId));
		}
		if (parentIndex >= currentCommit.getParentCount()) {
			throw new IllegalArgumentException(String.format("Commit %s has %d parent(s), but parent index %d was requested",
					commitId, currentCommit.getParentCount(), parentIndex));
		}
		return walk.parseCommit(currentCommit.getParent(parentIndex));
	}

	private static String resolveGitHubParentCommitId(GHCommit currentCommit, String commitId, int parentIndex) throws IOException {
		if (parentIndex < 0) {
			throw new IllegalArgumentException(String.format("Parent index must be non-negative for commit %s", commitId));
		}
		if (currentCommit.getParents().isEmpty()) {
			if (parentIndex == 0) {
				return null;
			}
			throw new IllegalArgumentException(String.format("Commit %s has no parents", commitId));
		}
		if (parentIndex >= currentCommit.getParents().size()) {
			throw new IllegalArgumentException(String.format("Commit %s has %d parent(s), but parent index %d was requested",
					commitId, currentCommit.getParents().size(), parentIndex));
		}
		return currentCommit.getParents().get(parentIndex).getSHA1();
	}

	private static List<String> resolveParentCommitIds(RevCommit currentCommit) {
		List<String> parentCommitIds = new ArrayList<>();
		for (RevCommit parent : currentCommit.getParents()) {
			parentCommitIds.add(parent.getId().getName());
		}
		return parentCommitIds;
	}

	private static List<String> resolveGitHubParentCommitIds(GHCommit currentCommit) throws IOException {
		List<String> parentCommitIds = new ArrayList<>();
		for (GHCommit parent : currentCommit.getParents()) {
			parentCommitIds.add(parent.getSHA1());
		}
		return parentCommitIds;
	}

	private List<String> resolveGitHubParentCommitIds(String cloneURL, String commitId) throws IOException {
		return resolveGitHubParentCommitIds(getGitHubRepository(cloneURL).getCommit(commitId));
	}

	private static String parentIndexSuffix(int parentIndex) {
		return parentIndex == 0 ? "" : "-parent-" + parentIndex;
	}

	private static String changedFileInfoCacheFileName(String prefix, String currentCommitId, int parentIndex) {
		return prefix + "-" + currentCommitId + parentIndexSuffix(parentIndex) + ".json";
	}

	private static DiffMetaInfo createDiffMetaInfo(String cloneURL, String repositoryPath, String commitId,
			int parentIndex, List<String> parentCommitIds, Integer timeout) {
		String normalizedRepositoryPath = repositoryPath;
		if (repositoryPath != null && !repositoryPath.isBlank()) {
			normalizedRepositoryPath = Paths.get(repositoryPath).toAbsolutePath().normalize().toString();
		}
		boolean hasBrowsableCloneURL = cloneURL != null && (cloneURL.startsWith(GITHUB_URL) || cloneURL.startsWith(GITLAB_URL)
				|| cloneURL.startsWith(BITBUCKET_URL));
		String repositoryName = hasBrowsableCloneURL ? extractRepositoryName(cloneURL) : "";
		if (repositoryName.isEmpty() && normalizedRepositoryPath != null && !normalizedRepositoryPath.isBlank()) {
			Path path = Paths.get(normalizedRepositoryPath);
			Path fileName = path.getFileName();
			repositoryName = fileName != null ? fileName.toString() : normalizedRepositoryPath;
		}
		if (repositoryName.isEmpty()) {
			repositoryName = "repository";
		}
			String url = hasBrowsableCloneURL ? extractCommitURL(cloneURL, commitId) : "";
			return new DiffMetaInfo(
					repositoryName + " " + URLHelper.shortenCommit(commitId),
					url)
					.setCommitContext(cloneURL, normalizedRepositoryPath, commitId, parentIndex, parentCommitIds.size(), timeout, parentCommitIds);
	}

	private static Map<String, String> retainOrderedFiles(List<String> fileNames, Map<String, String> fileContents) {
		Map<String, String> orderedFiles = new LinkedHashMap<>();
		for (String fileName : fileNames) {
			if (fileContents.containsKey(fileName)) {
				orderedFiles.put(fileName, fileContents.get(fileName));
			}
		}
		return orderedFiles;
	}

	private static ProjectASTDiff emptyProjectASTDiff(Map<String, String> fileContentsBefore,
			Map<String, String> fileContentsCurrent, DiffMetaInfo metaInfo) {
		ProjectASTDiff diff = new ProjectASTDiff(fileContentsBefore, fileContentsCurrent);
		diff.setRefactorings(Collections.emptyList());
		diff.setParentContextMap(Collections.emptyMap());
		diff.setChildContextMap(Collections.emptyMap());
		diff.setMetaInfo(metaInfo);
		return diff;
	}

	private static ProjectASTDiff createProjectASTDiff(Map<String, String> fileContentsBefore, Set<String> repositoryDirectoriesBefore,
			Map<String, String> fileContentsCurrent, Set<String> repositoryDirectoriesCurrent,
			Map<String, String> renamedFilesHint, DiffMetaInfo metaInfo) throws Exception {
		List<MoveSourceFolderRefactoring> moveSourceFolderRefactorings = processIdenticalFiles(fileContentsBefore, fileContentsCurrent, renamedFilesHint, true);
		UMLModel parentUMLModel = createModelForASTDiff(fileContentsBefore, repositoryDirectoriesBefore);
		UMLModel currentUMLModel = createModelForASTDiff(fileContentsCurrent, repositoryDirectoriesCurrent);
		UMLModelDiff modelDiff = parentUMLModel.diff(currentUMLModel);
		ProjectASTDiffer differ = new ProjectASTDiffer(modelDiff, fileContentsBefore, fileContentsCurrent);
		ProjectASTDiff diff = differ.getProjectASTDiff();
		diff.setMetaInfo(metaInfo);
		return diff;
	}

	private static final String systemFileSeparator = Matcher.quoteReplacement(File.separator);

	private static List<String> getJavaFilePaths(File folder) throws IOException {
		Stream<Path> walk = Files.walk(Paths.get(folder.toURI()));
		List<String> paths = walk.map(x -> x.toString())
				.filter(f -> PathFileUtils.isSupportedFile(f))
				.map(x -> x.substring(folder.getPath().length()+1).replaceAll(systemFileSeparator, "/"))
				.collect(Collectors.toList());
		walk.close();
		return paths;
	}

	public static Set<String> populateDirectories(Map<String, String> fileContents) {
		Set<String> repositoryDirectories = new LinkedHashSet<>();
		for(String path : fileContents.keySet()) {
			addDirectoryPath(repositoryDirectories, path);
		}
		return repositoryDirectories;
	}

	private static void addDirectoryPath(Set<String> repositoryDirectories, String path) {
		String directory = new String(path);
		while(directory.contains("/")) {
			directory = directory.substring(0, directory.lastIndexOf("/"));
			repositoryDirectories.add(directory);
		}
	}

	private static void addDirectoryPaths(Set<String> repositoryDirectories, Iterable<String> filePaths) {
		for (String filePath : filePaths) {
			addDirectoryPath(repositoryDirectories, filePath);
		}
	}

	@Override
	public void detectAtFileContents(Map<String, String> fileContentsBefore, Map<String, String> fileContentsAfter, RefactoringHandler handler) {
		List<Refactoring> refactorings = Collections.emptyList();
		Set<String> repositoryDirectoriesBefore = populateDirectories(fileContentsBefore);
		Set<String> repositoryDirectoriesCurrent = populateDirectories(fileContentsAfter);
		String rootDirBefore = repositoryDirectoriesBefore.stream()
                .sorted(Comparator.comparingInt(String::length))
                .findFirst()
                .orElse("");
		String rootDirCurrent = repositoryDirectoriesCurrent.stream()
                .sorted(Comparator.comparingInt(String::length))
                .findFirst()
                .orElse("");
		String id = rootDirBefore + " -> " + rootDirCurrent;
		try {
			List<Refactoring> renamedModuleRefactorings = new ArrayList<Refactoring>();
			List<MoveSourceFolderRefactoring> moveSourceFolderRefactorings = processIdenticalFiles(fileContentsBefore, fileContentsAfter, Collections.emptyMap(), false, repositoryDirectoriesBefore, repositoryDirectoriesCurrent, renamedModuleRefactorings);
			UMLModel parentUMLModel = createModel(fileContentsBefore, repositoryDirectoriesBefore);
			UMLModel currentUMLModel = createModel(fileContentsAfter, repositoryDirectoriesCurrent);
			UMLModelDiff modelDiff = parentUMLModel.diff(currentUMLModel);
			refactorings = modelDiff.getRefactorings();
			addMoveSourceFolderRefactorings(refactorings, moveSourceFolderRefactorings);
			refactorings.addAll(renamedModuleRefactorings);
			refactorings = filter(refactorings);
			handler.handleModelDiff(id, refactorings, modelDiff);
		} catch (Exception e) {
			logger.warn(String.format("Ignored revision %s due to error", id), e);
			handler.handleException(id, e);
		}
		handler.handle(id, refactorings);
	}


	public void detectAtWorktree(Path repositoryDirectory, String baseRef, RefactoringHandler handler) throws Exception {
		GitService gitService = new GitServiceImpl();
		Repository repository = gitService.openRepository(repositoryDirectory.toString());
		detectAtWorktree(repository, baseRef, handler);
	}

	public void detectAtWorktree(Repository repository, String baseRef, RefactoringHandler handler) {
		List<Refactoring> refactorings = Collections.emptyList();
		try {
			WorktreeChangeCollector.WorktreeChanges changes = new WorktreeChangeCollector()
					.collect(repository, baseRef, true);
			Map<String, String> fileContentsBefore = changes.beforeFiles();
			Map<String, String> fileContentsAfter = changes.afterFiles();
			Set<String> repositoryDirectoriesBefore = populateDirectories(fileContentsBefore);
			Set<String> repositoryDirectoriesCurrent = populateDirectories(fileContentsAfter);
			List<Refactoring> renamedModuleRefactorings = new ArrayList<Refactoring>();
			List<MoveSourceFolderRefactoring> moveSourceFolderRefactorings = processIdenticalFiles(fileContentsBefore, fileContentsAfter, Collections.emptyMap(), false, repositoryDirectoriesBefore, repositoryDirectoriesCurrent, renamedModuleRefactorings);
			UMLModel parentUMLModel = createModel(fileContentsBefore, repositoryDirectoriesBefore);
			UMLModel currentUMLModel = createModel(fileContentsAfter, repositoryDirectoriesCurrent);
			UMLModelDiff modelDiff = parentUMLModel.diff(currentUMLModel);
			refactorings = modelDiff.getRefactorings();
			addMoveSourceFolderRefactorings(refactorings, moveSourceFolderRefactorings);
			refactorings.addAll(renamedModuleRefactorings);
			refactorings = filter(refactorings);
			handler.handleModelDiff(baseRef, refactorings, modelDiff);
		} catch (Exception e) {
			logger.warn(String.format("Ignored worktree %s due to error", baseRef), e);
			handler.handleException(baseRef, e);
		}
		handler.handle(baseRef, refactorings);
	}

	@Override
	public void detectAtDirectories(Path previousPath, Path nextPath, RefactoringHandler handler) {
		File previousFile = previousPath.toFile();
		File nextFile = nextPath.toFile();
		detectAtDirectories(previousFile, nextFile, handler);
	}

	@Override
	public void detectAtDirectories(File previousFile, File nextFile, RefactoringHandler handler) {
		if(previousFile.exists() && nextFile.exists()) {
			List<Refactoring> refactorings = Collections.emptyList();
			String id = previousFile.getName() + " -> " + nextFile.getName();
			try {
				if(previousFile.isDirectory() && nextFile.isDirectory()) {
					Set<String> repositoryDirectoriesBefore = new LinkedHashSet<String>();
					Set<String> repositoryDirectoriesCurrent = new LinkedHashSet<String>();
					Map<String, String> fileContentsBefore = new LinkedHashMap<String, String>();
					Map<String, String> fileContentsCurrent = new LinkedHashMap<String, String>();
					populateFileContents(nextFile, getJavaFilePaths(nextFile), fileContentsCurrent, repositoryDirectoriesCurrent);
					populateFileContents(previousFile, getJavaFilePaths(previousFile), fileContentsBefore, repositoryDirectoriesBefore);
					List<Refactoring> renamedModuleRefactorings = new ArrayList<Refactoring>();
					List<MoveSourceFolderRefactoring> moveSourceFolderRefactorings = processIdenticalFiles(fileContentsBefore, fileContentsCurrent, Collections.emptyMap(), false, repositoryDirectoriesBefore, repositoryDirectoriesCurrent, renamedModuleRefactorings);
					UMLModel parentUMLModel = createModel(fileContentsBefore, repositoryDirectoriesBefore);
					UMLModel currentUMLModel = createModel(fileContentsCurrent, repositoryDirectoriesCurrent);
					UMLModelDiff modelDiff = parentUMLModel.diff(currentUMLModel);
					refactorings = modelDiff.getRefactorings();
					addMoveSourceFolderRefactorings(refactorings, moveSourceFolderRefactorings);
					refactorings.addAll(renamedModuleRefactorings);
					refactorings = filter(refactorings);
					handler.handleModelDiff(id, refactorings, modelDiff);
				}
				else if(previousFile.isFile() && nextFile.isFile()) {
					String previousFileName = previousFile.getName();
					String nextFileName = nextFile.getName();
					if(PathFileUtils.isSupportedFile(previousFileName) && PathFileUtils.isSupportedFile(nextFileName)) {
						Set<String> repositoryDirectoriesBefore = new LinkedHashSet<String>();
						Set<String> repositoryDirectoriesCurrent = new LinkedHashSet<String>();
						Map<String, String> fileContentsBefore = new LinkedHashMap<String, String>();
						Map<String, String> fileContentsCurrent = new LinkedHashMap<String, String>();
						populateFileContents(nextFile.getParentFile(), List.of(nextFileName), fileContentsCurrent, repositoryDirectoriesCurrent);
						populateFileContents(previousFile.getParentFile(), List.of(previousFileName), fileContentsBefore, repositoryDirectoriesBefore);
						List<Refactoring> renamedModuleRefactorings = new ArrayList<Refactoring>();
						List<MoveSourceFolderRefactoring> moveSourceFolderRefactorings = processIdenticalFiles(fileContentsBefore, fileContentsCurrent, Collections.emptyMap(), false, repositoryDirectoriesBefore, repositoryDirectoriesCurrent, renamedModuleRefactorings);
						UMLModel parentUMLModel = createModel(fileContentsBefore, repositoryDirectoriesBefore);
						UMLModel currentUMLModel = createModel(fileContentsCurrent, repositoryDirectoriesCurrent);
						UMLModelDiff modelDiff = parentUMLModel.diff(currentUMLModel);
						refactorings = modelDiff.getRefactorings();
						addMoveSourceFolderRefactorings(refactorings, moveSourceFolderRefactorings);
						refactorings.addAll(renamedModuleRefactorings);
						refactorings = filter(refactorings);
						handler.handleModelDiff(id, refactorings, modelDiff);
					}
				}
			}
			catch (Exception e) {
				logger.warn(String.format("Ignored revision %s due to error", id), e);
				handler.handleException(id, e);
			}
			handler.handle(id, refactorings);
		}
	}

	@Override
	public void detectAtCommit(Path repositoryDirectory, String commitId, RefactoringHandler handler) throws Exception {
		detectAtMergeCommit(repositoryDirectory, commitId, 0, handler);
	}

	@Override
	public void detectAtMergeCommit(Path repositoryDirectory, String commitId, int parentIndex, RefactoringHandler handler) throws Exception {
		GitService gitService = new GitServiceImpl();
		Repository repository = gitService.openRepository(repositoryDirectory.toString());
		detectAtMergeCommit(repository, commitId, parentIndex, handler);
	}

	@Override
	public void detectAtCommit(Repository repository, String commitId, RefactoringHandler handler) {
		detectAtMergeCommit(repository, commitId, 0, handler);
	}

	@Override
	public void detectAtMergeCommit(Repository repository, String commitId, int parentIndex, RefactoringHandler handler) {
		String cloneURL = repository.getConfig().getString("remote", "origin", "url");
		File metadataFolder = repository.getDirectory();
		File projectFolder = metadataFolder.getParentFile();
		GitService gitService = new GitServiceImpl();
		RevWalk walk = new RevWalk(repository);
		try {
			RevCommit commit = walk.parseCommit(repository.resolve(commitId));
			RevCommit parentCommit = resolveParentCommit(walk, commit, commitId, parentIndex);
			if (parentCommit != null) {
				this.detectRefactorings(gitService, repository, handler, commit, parentCommit);
			}
			else {
				this.detectRefactorings(gitService, repository, handler, commit);
			}
		} catch (IllegalArgumentException e) {
			throw e;
		} catch (MissingObjectException moe) {
			this.detectRefactorings(handler, projectFolder, cloneURL, commitId, parentIndex);
		} catch (RefactoringMinerTimedOutException e) {
			logger.warn(String.format("Ignored revision %s due to timeout", commitId), e);
		} catch (Exception e) {
			logger.warn(String.format("Ignored revision %s due to error", commitId), e);
			handler.handleException(commitId, e);
		} finally {
			walk.close();
			walk.dispose();
		}
	}

	@Override
	public void detectAtCommit(Path repositoryDirectory, String commitId, RefactoringHandler handler, int timeout) throws Exception {
		detectAtMergeCommit(repositoryDirectory, commitId, 0, handler, timeout);
	}

	@Override
	public void detectAtMergeCommit(Path repositoryDirectory, String commitId, int parentIndex, RefactoringHandler handler, int timeout) throws Exception {
		GitService gitService = new GitServiceImpl();
		Repository repository = gitService.openRepository(repositoryDirectory.toString());
		detectAtMergeCommit(repository, commitId, parentIndex, handler, timeout);
	}

	@Override
	public void detectAtCommit(Repository repository, String commitId, RefactoringHandler handler, int timeout) {
		detectAtMergeCommit(repository, commitId, 0, handler, timeout);
	}

	@Override
	public void detectAtMergeCommit(Repository repository, String commitId, int parentIndex, RefactoringHandler handler, int timeout) {
		ExecutorService service = Executors.newSingleThreadExecutor();
		Future<?> f = null;
		try {
			Runnable r = () -> detectAtMergeCommit(repository, commitId, parentIndex, handler);
			f = service.submit(r);
			f.get(timeout, TimeUnit.SECONDS);
		} catch (TimeoutException e) {
			f.cancel(true);
		} catch (ExecutionException e) {
			if (e.getCause() instanceof IllegalArgumentException illegalArgumentException) {
				throw illegalArgumentException;
			}
			e.printStackTrace();
		} catch (InterruptedException e) {
			e.printStackTrace();
		} finally {
			service.shutdown();
		}
	}

	@Override
	public String getConfigId() {
	    return "RM1";
	}

	@Override
	public void detectBetweenTags(Path repositoryDirectory, String startTag, String endTag, RefactoringHandler handler)
			throws Exception {
		GitService gitService = new GitServiceImpl() {
			@Override
			public boolean isCommitAnalyzed(String sha1) {
				return handler.skipCommit(sha1);
			}
		};
		Repository repository = gitService.openRepository(repositoryDirectory.toString());
		detectBetweenTags(repository, startTag, endTag, handler);
	}

	@Override
	public void detectBetweenTags(Repository repository, String startTag, String endTag, RefactoringHandler handler)
			throws Exception {
		GitService gitService = new GitServiceImpl() {
			@Override
			public boolean isCommitAnalyzed(String sha1) {
				return handler.skipCommit(sha1);
			}
		};

		Iterable<RevCommit> walk = gitService.createRevsWalkBetweenTags(repository, startTag, endTag);
		detect(gitService, repository, handler, walk.iterator());
	}

	@Override
	public void detectBetweenCommits(Path repositoryDirectory, String startCommitId, String endCommitId,
			RefactoringHandler handler) throws Exception {
		GitService gitService = new GitServiceImpl() {
			@Override
			public boolean isCommitAnalyzed(String sha1) {
				return handler.skipCommit(sha1);
			}
		};
		Repository repository = gitService.openRepository(repositoryDirectory.toString());
		detectBetweenCommits(repository, startCommitId, endCommitId, handler);
	}

	@Override
	public void detectBetweenCommits(Repository repository, String startCommitId, String endCommitId,
			RefactoringHandler handler) throws Exception {
		GitService gitService = new GitServiceImpl() {
			@Override
			public boolean isCommitAnalyzed(String sha1) {
				return handler.skipCommit(sha1);
			}
		};

		Iterable<RevCommit> walk = gitService.createRevsWalkBetweenCommits(repository, startCommitId, endCommitId);
		detect(gitService, repository, handler, walk.iterator());
	}

	@Override
	public void detectAtCommit(String gitURL, String commitId, RefactoringHandler handler, int timeout) {
		detectAtMergeCommit(gitURL, commitId, 0, handler, timeout);
	}

	@Override
	public void detectAtMergeCommit(String gitURL, String commitId, int parentIndex, RefactoringHandler handler, int timeout) {
		ExecutorService service = Executors.newSingleThreadExecutor();
		Future<?> f = null;
		try {
			Runnable r = () -> detectRefactorings(handler, gitURL, commitId, parentIndex);
			f = service.submit(r);
			f.get(timeout, TimeUnit.SECONDS);
		} catch (TimeoutException e) {
			f.cancel(true);
		} catch (ExecutionException e) {
			if (e.getCause() instanceof IllegalArgumentException illegalArgumentException) {
				throw illegalArgumentException;
			}
			e.printStackTrace();
		} catch (InterruptedException e) {
			e.printStackTrace();
		} finally {
			service.shutdown();
		}
	}

	public List<Refactoring> detectRefactorings(final RefactoringHandler handler, String gitURL, String currentCommitId) {
		return detectRefactorings(handler, gitURL, currentCommitId, 0);
	}

	protected List<Refactoring> detectRefactorings(final RefactoringHandler handler, String gitURL, String currentCommitId, int parentIndex) {
		List<Refactoring> refactoringsAtRevision = Collections.emptyList();
		try {
			Set<String> repositoryDirectoriesBefore = ConcurrentHashMap.newKeySet();
			Set<String> repositoryDirectoriesCurrent = ConcurrentHashMap.newKeySet();
			Map<String, String> fileContentsBefore = new ConcurrentHashMap<String, String>();
			Map<String, String> fileContentsCurrent = new ConcurrentHashMap<String, String>();
			Map<String, String> renamedFilesHint = new ConcurrentHashMap<String, String>();
			List<String> commitFileNames = new ArrayList<>();
			populateWithGitHubAPI(gitURL, currentCommitId, commitFileNames, fileContentsBefore, fileContentsCurrent,
					renamedFilesHint, repositoryDirectoriesBefore, repositoryDirectoriesCurrent, parentIndex);
			fileContentsBefore = retainOrderedFiles(commitFileNames, fileContentsBefore);
			fileContentsCurrent = retainOrderedFiles(commitFileNames, fileContentsCurrent);
			repositoryDirectoriesBefore = populateDirectories(fileContentsBefore);
			repositoryDirectoriesCurrent = populateDirectories(fileContentsCurrent);
			UMLModelDiff modelDiff;
			if (!fileContentsBefore.isEmpty() && !fileContentsCurrent.isEmpty()) {
				List<Refactoring> renamedModuleRefactorings = new ArrayList<Refactoring>();
				List<MoveSourceFolderRefactoring> moveSourceFolderRefactorings = processIdenticalFiles(fileContentsBefore, fileContentsCurrent, renamedFilesHint, false, repositoryDirectoriesBefore, repositoryDirectoriesCurrent, renamedModuleRefactorings);
				UMLModel currentUMLModel = createModel(fileContentsCurrent, repositoryDirectoriesCurrent);
				UMLModel parentUMLModel = createModel(fileContentsBefore, repositoryDirectoriesBefore);
				modelDiff = parentUMLModel.diff(currentUMLModel);
				refactoringsAtRevision = modelDiff.getRefactorings();
				addMoveSourceFolderRefactorings(refactoringsAtRevision, moveSourceFolderRefactorings);
				refactoringsAtRevision.addAll(renamedModuleRefactorings);
				refactoringsAtRevision = filter(refactoringsAtRevision);
			}
			else {
				modelDiff = new UMLModelDiff(createModel(Collections.emptyMap(), Collections.emptySet()),
						createModel(Collections.emptyMap(), Collections.emptySet()));
			}
			handler.handle(currentCommitId, refactoringsAtRevision);
			handler.handleModelDiff(currentCommitId, refactoringsAtRevision, modelDiff);
		}
		catch(RefactoringMinerTimedOutException e) {
			logger.warn(String.format("Ignored revision %s due to timeout", currentCommitId), e);
			handler.handleException(currentCommitId, e);
		}
		catch (Exception e) {
			logger.warn(String.format("Ignored revision %s due to error", currentCommitId), e);
			handler.handleException(currentCommitId, e);
		}

		return refactoringsAtRevision;
	}

	private void populateWithGitHubAPI(String cloneURL, String currentCommitId, List<String> commitFileNames,
			Map<String, String> filesBefore, Map<String, String> filesCurrent, Map<String, String> renamedFilesHint,
			Set<String> repositoryDirectoriesBefore, Set<String> repositoryDirectoriesCurrent) throws IOException, InterruptedException {
		populateWithGitHubAPI(cloneURL, currentCommitId, commitFileNames, filesBefore, filesCurrent, renamedFilesHint,
				repositoryDirectoriesBefore, repositoryDirectoriesCurrent, 0);
	}

	private void populateWithGitHubAPI(String cloneURL, String currentCommitId, List<String> commitFileNames,
			Map<String, String> filesBefore, Map<String, String> filesCurrent, Map<String, String> renamedFilesHint,
			Set<String> repositoryDirectoriesBefore, Set<String> repositoryDirectoriesCurrent, int parentIndex) throws IOException, InterruptedException {
		GHRepository repository = getGitHubRepository(cloneURL);
		GHCommit currentCommit = repository.getCommit(currentCommitId);
		final String commitId = currentCommit.getSHA1();
		logger.info("Processing {} {} ...", cloneURL, commitId);
		final String parentCommitId = resolveGitHubParentCommitId(currentCommit, currentCommitId, parentIndex);
		List<GHCommit.File> commitFiles = parentIndex > 0 && parentCommitId != null
				? Arrays.asList(repository.getCompare(parentCommitId, commitId).getFiles())
				: currentCommit.listFiles().toList();
		if (commitFiles.isEmpty()) {
			return;
		}
		Set<String> deletedAndRenamedFileParentDirectories = ConcurrentHashMap.newKeySet();
		ExecutorService pool = Executors.newFixedThreadPool(commitFiles.size());
		int count = 1;
		for (GHCommit.File commitFile : commitFiles) {
			String fileName = commitFile.getFileName();
			if (PathFileUtils.isSupportedFile(commitFile.getFileName())) {
				commitFileNames.add(fileName);
				logger.info(String.format("Processing file: " + fileName));
				//sleep every 20 files to avoid HTTP 403 error
				if (count % 20 == 0 && commitFiles.size() >= 1000) {
					Thread.sleep(500);
				}
				multiThreadedFetch(commitFileNames, filesBefore, filesCurrent, renamedFilesHint,
						repository, commitId, parentCommitId, deletedAndRenamedFileParentDirectories, pool, commitFile,
						fileName);
				count++;
			}
		}
		pool.shutdown();
		pool.awaitTermination(Long.MAX_VALUE, TimeUnit.MILLISECONDS);
		LinkedHashSet<String> orderedFilesBefore = new LinkedHashSet<>();
		LinkedHashSet<String> orderedFilesCurrent = new LinkedHashSet<>();
		for (String fileName : commitFileNames) {
			if (filesBefore.containsKey(fileName)) {
				orderedFilesBefore.add(fileName);
			}
			if (filesCurrent.containsKey(fileName)) {
				orderedFilesCurrent.add(fileName);
			}
		}
		addDirectoryPaths(repositoryDirectoriesBefore, orderedFilesBefore);
		addDirectoryPaths(repositoryDirectoriesCurrent, orderedFilesCurrent);
		repositoryDirectoriesCurrent.addAll(deletedAndRenamedFileParentDirectories);
	}

	private void multiThreadedFetch(List<String> commitFileNames,
			Map<String, String> filesBefore, Map<String, String> filesCurrent, Map<String, String> renamedFilesHint,
			GHRepository repository, final String commitId, final String parentCommitId,
			Set<String> deletedAndRenamedFileParentDirectories, ExecutorService pool, GHCommit.File commitFile,
			String fileName) {
		if (commitFile.getStatus().equals("modified")) {
			Runnable r = () -> {
				try {
					String currentRawFile = null;
					String parentRawFile = null;
					if(repository.isPrivate()) {
						InputStream currentRawFileInputStream = repository.getFileContent(fileName, commitId).read();
						currentRawFile = streamToString(currentRawFileInputStream);
						InputStream parentRawFileInputStream = repository.getFileContent(fileName, parentCommitId).read();
						parentRawFile = streamToString(parentRawFileInputStream);
					}
					else {
						URL currentRawURL = commitFile.getRawUrl();
						currentRawFile = fetchRawFileContent(currentRawURL);
						String rawURLInParentCommit = currentRawURL.toString().replace(commitId, parentCommitId);
						URL parentRawURL = new URI(rawURLInParentCommit).toURL();
						parentRawFile = fetchRawFileContent(parentRawURL);
					}
					if(!filesBefore.containsKey(fileName))
						filesBefore.put(fileName, parentRawFile);
					filesCurrent.put(fileName, currentRawFile);
				}
				catch(IOException | URISyntaxException e) {
					e.printStackTrace();
				}
			};
			pool.submit(r);
		}
		else if (commitFile.getStatus().equals("added")) {
			Runnable r = () -> {
				try {
					String currentRawFile = null;
					if(repository.isPrivate()) {
						InputStream currentRawFileInputStream = repository.getFileContent(fileName, commitId).read();
						currentRawFile = streamToString(currentRawFileInputStream);
					}
					else {
						URL currentRawURL = commitFile.getRawUrl();
						currentRawFile = fetchRawFileContent(currentRawURL);
					}
					filesCurrent.put(fileName, currentRawFile);
				}
				catch(IOException e) {
					e.printStackTrace();
				}
			};
			pool.submit(r);
		}
		else if (commitFile.getStatus().equals("removed")) {
			Runnable r = () -> {
				try {
					String parentRawFile = null;
					if(repository.isPrivate()) {
						InputStream parentRawFileInputStream = repository.getFileContent(fileName, parentCommitId).read();
						parentRawFile = streamToString(parentRawFileInputStream);
					}
					else {
						URL rawURL = commitFile.getRawUrl();
						parentRawFile = fetchRawFileContent(rawURL);
					}
					filesBefore.put(fileName, parentRawFile);
					if(fileName.contains("/")) {
						deletedAndRenamedFileParentDirectories.add(fileName.substring(0, fileName.lastIndexOf("/")));
					}
				}
				catch(IOException e) {
					e.printStackTrace();
				}
			};
			pool.submit(r);
		}
		else if (commitFile.getStatus().equals("renamed")) {
			commitFileNames.add(commitFile.getPreviousFilename());
			Runnable r = () -> {
				try {
					String previousFilename = commitFile.getPreviousFilename();
					String currentRawFile = null;
					String parentRawFile = null;
					if(repository.isPrivate()) {
						InputStream currentRawFileInputStream = repository.getFileContent(fileName, commitId).read();
						currentRawFile = streamToString(currentRawFileInputStream);
						InputStream parentRawFileInputStream = repository.getFileContent(previousFilename, parentCommitId).read();
						parentRawFile = streamToString(parentRawFileInputStream);
					}
					else {
						URL currentRawURL = commitFile.getRawUrl();
						currentRawFile = fetchRawFileContent(currentRawURL);
						String encodedFileName = URLEncoder.encode(fileName, StandardCharsets.UTF_8);
						String encodedPreviousFilename = URLEncoder.encode(previousFilename, StandardCharsets.UTF_8);
						String rawURLInParentCommit = currentRawURL.toString().replace(commitId, parentCommitId).replace(encodedFileName, encodedPreviousFilename);
						URL parentRawURL = new URI(rawURLInParentCommit).toURL();
						parentRawFile = fetchRawFileContent(parentRawURL);
					}
					if(!filesBefore.containsKey(previousFilename))
						filesBefore.put(previousFilename, parentRawFile);
					filesCurrent.put(fileName, currentRawFile);
					renamedFilesHint.put(previousFilename, fileName);
					if(previousFilename.contains("/")) {
						deletedAndRenamedFileParentDirectories.add(previousFilename.substring(0, previousFilename.lastIndexOf("/")));
					}
				}
				catch(IOException | URISyntaxException e) {
					e.printStackTrace();
				}
			};
			pool.submit(r);
		}
	}

	public String streamToString(InputStream rawFileInputStream) throws IOException {
		return IOUtils.toString(rawFileInputStream, StandardCharsets.UTF_8);
	}

	public void detectAtCommitWithGitHubAPI(String cloneURL, String commitId, File rootFolder, RefactoringHandler m) {
		try {
			List<Refactoring> refactoringsAtRevision = Collections.emptyList();
			Set<String> repositoryDirectoriesBefore = ConcurrentHashMap.newKeySet();
			Set<String> repositoryDirectoriesCurrent = ConcurrentHashMap.newKeySet();
			Map<String, String> fileContentsBefore = new ConcurrentHashMap<String, String>();
			Map<String, String> fileContentsCurrent = new ConcurrentHashMap<String, String>();
			Map<String, String> renamedFilesHint = new ConcurrentHashMap<String, String>();
			ChangedFileInfo info = populateWithGitHubAPIAndSaveFiles(cloneURL, commitId,
					fileContentsBefore, fileContentsCurrent, renamedFilesHint, repositoryDirectoriesBefore, repositoryDirectoriesCurrent, rootFolder);
			Map<String, String> filesBefore = new LinkedHashMap<String, String>();
			Map<String, String> filesCurrent = new LinkedHashMap<String, String>();
			for(String fileName : info.getFilesBefore()) {
				if(fileContentsBefore.containsKey(fileName)) {
					filesBefore.put(fileName, fileContentsBefore.get(fileName));
				}
			}
			for(String fileName : info.getFilesCurrent()) {
				if(fileContentsCurrent.containsKey(fileName)) {
					filesCurrent.put(fileName, fileContentsCurrent.get(fileName));
				}
			}
			fileContentsBefore = filesBefore;
			fileContentsCurrent = filesCurrent;
			List<Refactoring> renamedModuleRefactorings = new ArrayList<Refactoring>();
			List<MoveSourceFolderRefactoring> moveSourceFolderRefactorings = processIdenticalFiles(fileContentsBefore, fileContentsCurrent, renamedFilesHint, false, repositoryDirectoriesBefore, repositoryDirectoriesCurrent, renamedModuleRefactorings);
			UMLModel currentUMLModel = createModel(fileContentsCurrent, repositoryDirectoriesCurrent);
			UMLModel parentUMLModel = createModel(fileContentsBefore, repositoryDirectoriesBefore);
			UMLModelDiff modelDiff = parentUMLModel.diff(currentUMLModel);
			refactoringsAtRevision = modelDiff.getRefactorings();
			addMoveSourceFolderRefactorings(refactoringsAtRevision, moveSourceFolderRefactorings);
			refactoringsAtRevision.addAll(renamedModuleRefactorings);
			m.handle(commitId, refactoringsAtRevision);
			m.handleModelDiff(commitId, refactoringsAtRevision, modelDiff);
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	public UMLModelDiff detectAtCommitWithGitHubAPI(String cloneURL, String commitId, File rootFolder) {
		try {
			List<Refactoring> refactoringsAtRevision = Collections.emptyList();
			Set<String> repositoryDirectoriesBefore = ConcurrentHashMap.newKeySet();
			Set<String> repositoryDirectoriesCurrent = ConcurrentHashMap.newKeySet();
			Map<String, String> fileContentsBefore = new ConcurrentHashMap<String, String>();
			Map<String, String> fileContentsCurrent = new ConcurrentHashMap<String, String>();
			Map<String, String> renamedFilesHint = new ConcurrentHashMap<String, String>();
			ChangedFileInfo info = populateWithGitHubAPIAndSaveFiles(cloneURL, commitId,
					fileContentsBefore, fileContentsCurrent, renamedFilesHint, repositoryDirectoriesBefore, repositoryDirectoriesCurrent, rootFolder);
			Map<String, String> filesBefore = new LinkedHashMap<String, String>();
			Map<String, String> filesCurrent = new LinkedHashMap<String, String>();
			for(String fileName : info.getFilesBefore()) {
				if(fileContentsBefore.containsKey(fileName)) {
					filesBefore.put(fileName, fileContentsBefore.get(fileName));
				}
			}
			for(String fileName : info.getFilesCurrent()) {
				if(fileContentsCurrent.containsKey(fileName)) {
					filesCurrent.put(fileName, fileContentsCurrent.get(fileName));
				}
			}
			fileContentsBefore = filesBefore;
			fileContentsCurrent = filesCurrent;
			List<Refactoring> renamedModuleRefactorings = new ArrayList<Refactoring>();
			List<MoveSourceFolderRefactoring> moveSourceFolderRefactorings = processIdenticalFiles(fileContentsBefore, fileContentsCurrent, renamedFilesHint, false, repositoryDirectoriesBefore, repositoryDirectoriesCurrent, renamedModuleRefactorings);
			UMLModel currentUMLModel = createModel(fileContentsCurrent, repositoryDirectoriesCurrent);
			UMLModel parentUMLModel = createModel(fileContentsBefore, repositoryDirectoriesBefore);
			UMLModelDiff modelDiff = parentUMLModel.diff(currentUMLModel);
			refactoringsAtRevision = modelDiff.getRefactorings();
			addMoveSourceFolderRefactorings(refactoringsAtRevision, moveSourceFolderRefactorings);
			refactoringsAtRevision.addAll(renamedModuleRefactorings);
			return modelDiff;
		} catch (Exception e) {
			e.printStackTrace();
		}
		return null;
	}

	public static ChangedFileInfo populateWithLocalRepositoryAndSaveFiles(Repository repository, String currentCommitId,
			Map<String, String> filesBefore, Map<String, String> filesCurrent, Map<String, String> renamedFilesHint,
			Set<String> repositoryDirectoriesBefore, Set<String> repositoryDirectoriesCurrent, File rootFolder) throws IOException {
		String cloneURL = repository.getConfig().getString("remote", "origin", "url");
		logger.info("Processing {} {} ...", cloneURL, currentCommitId);
		String repoName = cloneURL.substring(cloneURL.lastIndexOf('/') + 1, cloneURL.lastIndexOf('.'));
		String jsonFilePath = repoName + "-" + currentCommitId + ".json";
		File jsonFile = new File(rootFolder, jsonFilePath);
		if(jsonFile.exists()) {
			final ObjectMapper mapper = new ObjectMapper();
			ChangedFileInfo changedFileInfo = mapper.readValue(jsonFile, ChangedFileInfo.class);
			String parentCommitId = changedFileInfo.getParentCommitId();
			String commitId = changedFileInfo.getCurrentCommitId();
			repositoryDirectoriesBefore.addAll(changedFileInfo.getRepositoryDirectoriesBefore());
			repositoryDirectoriesCurrent.addAll(changedFileInfo.getRepositoryDirectoriesCurrent());
			renamedFilesHint.putAll(changedFileInfo.getRenamedFilesHint());
			for(String filePathBefore : changedFileInfo.getFilesBefore()) {
				String fullPath = rootFolder + File.separator + repoName + "-" + parentCommitId + File.separator + filePathBefore.replaceAll("/", systemFileSeparator);
				String contents = FileUtils.readFileToString(new File(fullPath), StandardCharsets.UTF_8);
				filesBefore.put(filePathBefore, contents);
			}
			for(String filePathCurrent : changedFileInfo.getFilesCurrent()) {
				String fullPath = rootFolder + File.separator + repoName + "-" + commitId + File.separator + filePathCurrent.replaceAll("/", systemFileSeparator);
				String contents = FileUtils.readFileToString(new File(fullPath), StandardCharsets.UTF_8);
				filesCurrent.put(filePathCurrent, contents);
			}
			return changedFileInfo;
		}
		RevWalk walk = new RevWalk(repository);
		try {
			RevCommit currentCommit = walk.parseCommit(repository.resolve(currentCommitId));
			if (currentCommit.getParentCount() > 0) {
				walk.parseCommit(currentCommit.getParent(0));
				Set<String> filePathsBefore = new LinkedHashSet<String>();
				Set<String> filePathsCurrent = new LinkedHashSet<String>();
				new GitServiceImpl().fileTreeDiff(repository, currentCommit, filePathsBefore, filePathsCurrent, renamedFilesHint);

				RevCommit parentCommit = currentCommit.getParent(0);
				populateFileContentsAndSave(repository, parentCommit, filePathsBefore, filesBefore, repositoryDirectoriesBefore, rootFolder);
				populateFileContentsAndSave(repository, currentCommit, filePathsCurrent, filesCurrent, repositoryDirectoriesCurrent, rootFolder);

				String parentCommitId = parentCommit.getId().getName();
				ChangedFileInfo changedFileInfo = new ChangedFileInfo(parentCommitId, currentCommitId,
						new ArrayList<>(filePathsBefore), new ArrayList<>(filePathsCurrent), repositoryDirectoriesBefore, repositoryDirectoriesCurrent, renamedFilesHint);
				final ObjectMapper mapper = new ObjectMapper();
				mapper.writeValue(jsonFile, changedFileInfo);
				walk.close();
				return changedFileInfo;
			}
			else if(currentCommit.getParentCount() == 0) {
				//initial commit of the repository
				Set<String> filePathsBefore = new LinkedHashSet<String>();
				Set<String> filePathsCurrent = new LinkedHashSet<String>();
				new GitServiceImpl().fileTreeDiff(repository, currentCommit, filePathsBefore, filePathsCurrent, renamedFilesHint);
				populateFileContentsAndSave(repository, currentCommit, filePathsCurrent, filesCurrent, repositoryDirectoriesCurrent, rootFolder);

				String parentCommitId = "0";
				ChangedFileInfo changedFileInfo = new ChangedFileInfo(parentCommitId, currentCommitId,
						new ArrayList<>(filePathsBefore), new ArrayList<>(filePathsCurrent), repositoryDirectoriesBefore, repositoryDirectoriesCurrent, renamedFilesHint);
				final ObjectMapper mapper = new ObjectMapper();
				mapper.writeValue(jsonFile, changedFileInfo);
				walk.close();
				return changedFileInfo;
			}
		} catch (Exception e) {
			logger.warn(String.format("Ignored revision %s due to error", currentCommitId), e);
		}
		return null;
	}

	public ChangedFileInfo populateWithGitHubAPIAndSaveFiles(String cloneURL, String currentCommitId,
			Map<String, String> filesBefore, Map<String, String> filesCurrent, Map<String, String> renamedFilesHint,
			Set<String> repositoryDirectoriesBefore, Set<String> repositoryDirectoriesCurrent, File rootFolder) throws IOException, InterruptedException {
		return populateWithGitHubAPIAndSaveFiles(cloneURL, currentCommitId, filesBefore, filesCurrent, renamedFilesHint,
				repositoryDirectoriesBefore, repositoryDirectoriesCurrent, rootFolder, 0);
	}

	public ChangedFileInfo populateWithGitHubAPIAndSaveFiles(String cloneURL, String currentCommitId,
			Map<String, String> filesBefore, Map<String, String> filesCurrent, Map<String, String> renamedFilesHint,
			Set<String> repositoryDirectoriesBefore, Set<String> repositoryDirectoriesCurrent, File rootFolder, int parentIndex) throws IOException, InterruptedException {
		logger.info("Processing {} {} ...", cloneURL, currentCommitId);
		String repoName = cloneURL.substring(cloneURL.lastIndexOf('/') + 1, cloneURL.lastIndexOf('.'));
		String jsonFilePath = changedFileInfoCacheFileName(repoName, currentCommitId, parentIndex);
		File jsonFile = new File(rootFolder, jsonFilePath);
		if(jsonFile.exists()) {
			final ObjectMapper mapper = new ObjectMapper();
			ChangedFileInfo changedFileInfo = mapper.readValue(jsonFile, ChangedFileInfo.class);
			String parentCommitId = changedFileInfo.getParentCommitId();
			String commitId = changedFileInfo.getCurrentCommitId();
			repositoryDirectoriesBefore.addAll(changedFileInfo.getRepositoryDirectoriesBefore());
			repositoryDirectoriesCurrent.addAll(changedFileInfo.getRepositoryDirectoriesCurrent());
			renamedFilesHint.putAll(changedFileInfo.getRenamedFilesHint());
			for(String filePathBefore : changedFileInfo.getFilesBefore()) {
				String fullPath = rootFolder + File.separator + repoName + "-" + parentCommitId + File.separator + filePathBefore.replaceAll("/", systemFileSeparator);
				String contents = FileUtils.readFileToString(new File(fullPath), StandardCharsets.UTF_8);
				filesBefore.put(filePathBefore, contents);
			}
			for(String filePathCurrent : changedFileInfo.getFilesCurrent()) {
				String fullPath = rootFolder + File.separator + repoName + "-" + commitId + File.separator + filePathCurrent.replaceAll("/", systemFileSeparator);
				String contents = FileUtils.readFileToString(new File(fullPath), StandardCharsets.UTF_8);
				filesCurrent.put(filePathCurrent, contents);
			}
			return changedFileInfo;
		}
		GHRepository repository = getGitHubRepository(cloneURL);
		GHCommit currentCommit = repository.getCommit(currentCommitId);
		final String commitId = currentCommit.getSHA1();
		final String parentCommitId = resolveGitHubParentCommitId(currentCommit, currentCommitId, parentIndex);
		List<GHCommit.File> commitFiles = parentIndex > 0 && parentCommitId != null
				? Arrays.asList(repository.getCompare(parentCommitId, commitId).getFiles())
				: currentCommit.listFiles().toList();
		Set<String> deletedAndRenamedFileParentDirectories = ConcurrentHashMap.newKeySet();
		List<String> commitFileNames = new ArrayList<>();
		ExecutorService pool = Executors.newFixedThreadPool(commitFiles.isEmpty() ? 1 : commitFiles.size());
		int count = 1;
		for (GHCommit.File commitFile : commitFiles) {
			String fileName = commitFile.getFileName();
			if (PathFileUtils.isSupportedFile(commitFile.getFileName())) {
				commitFileNames.add(fileName);
				logger.info(String.format("Processing file: " + fileName));
				//sleep every 100 files to avoid HTTP 403 error
				if (count % 100 == 0) {
					Thread.sleep(500);
				}
				if (commitFile.getStatus().equals("modified")) {
					Runnable r = () -> {
						try {
							String currentRawFile = null;
							String parentRawFile = null;
							if(repository.isPrivate()) {
								InputStream currentRawFileInputStream = repository.getFileContent(fileName, currentCommitId).read();
								currentRawFile = streamToString(currentRawFileInputStream);
								InputStream parentRawFileInputStream = repository.getFileContent(fileName, parentCommitId).read();
								parentRawFile = streamToString(parentRawFileInputStream);
							}
							else {
								URL currentRawURL = commitFile.getRawUrl();
								currentRawFile = fetchRawFileContent(currentRawURL);
								String rawURLInParentCommit = currentRawURL.toString().replace(commitId, parentCommitId);
								URL parentRawURL = new URI(rawURLInParentCommit).toURL();
								parentRawFile = fetchRawFileContent(parentRawURL);
							}
							filesBefore.put(fileName, parentRawFile);
							filesCurrent.put(fileName, currentRawFile);
							File parentFilePath = new File(rootFolder, repoName + "-" + parentCommitId + "/" + fileName);
							FileUtils.writeStringToFile(parentFilePath, parentRawFile, StandardCharsets.UTF_8);
							File currentFilePath = new File(rootFolder, repoName + "-" + currentCommitId + "/" + fileName);
							FileUtils.writeStringToFile(currentFilePath, currentRawFile, StandardCharsets.UTF_8);
						}
						catch(IOException | URISyntaxException e) {
							e.printStackTrace();
						}
					};
					pool.submit(r);
				}
				else if (commitFile.getStatus().equals("added")) {
					Runnable r = () -> {
						try {
							String currentRawFile = null;
							if(repository.isPrivate()) {
								InputStream currentRawFileInputStream = repository.getFileContent(fileName, currentCommitId).read();
								currentRawFile = streamToString(currentRawFileInputStream);
							}
							else {
								URL currentRawURL = commitFile.getRawUrl();
								currentRawFile = fetchRawFileContent(currentRawURL);
							}
							filesCurrent.put(fileName, currentRawFile);
							File currentFilePath = new File(rootFolder, repoName + "-" + currentCommitId + "/" + fileName);
							FileUtils.writeStringToFile(currentFilePath, currentRawFile, StandardCharsets.UTF_8);
						}
						catch(IOException e) {
							e.printStackTrace();
						}
					};
					pool.submit(r);
				}
				else if (commitFile.getStatus().equals("removed")) {
					Runnable r = () -> {
						try {
							String parentRawFile = null;
							if(repository.isPrivate()) {
								InputStream parentRawFileInputStream = repository.getFileContent(fileName, parentCommitId).read();
								parentRawFile = streamToString(parentRawFileInputStream);
							}
							else {
								URL rawURL = commitFile.getRawUrl();
								parentRawFile = fetchRawFileContent(rawURL);
							}
							filesBefore.put(fileName, parentRawFile);
							if(fileName.contains("/")) {
								deletedAndRenamedFileParentDirectories.add(fileName.substring(0, fileName.lastIndexOf("/")));
							}
							File parentFilePath = new File(rootFolder, repoName + "-" + parentCommitId + "/" + fileName);
							FileUtils.writeStringToFile(parentFilePath, parentRawFile, StandardCharsets.UTF_8);
						}
						catch(IOException e) {
							e.printStackTrace();
						}
					};
					pool.submit(r);
				}
				else if (commitFile.getStatus().equals("renamed")) {
					commitFileNames.add(commitFile.getPreviousFilename());
					Runnable r = () -> {
						try {
							String previousFilename = commitFile.getPreviousFilename();
							String currentRawFile = null;
							String parentRawFile = null;
							if(repository.isPrivate()) {
								InputStream currentRawFileInputStream = repository.getFileContent(fileName, currentCommitId).read();
								currentRawFile = streamToString(currentRawFileInputStream);
								InputStream parentRawFileInputStream = repository.getFileContent(previousFilename, parentCommitId).read();
								parentRawFile = streamToString(parentRawFileInputStream);
							}
							else {
								URL currentRawURL = commitFile.getRawUrl();
								currentRawFile = fetchRawFileContent(currentRawURL);
								String encodedFileName = URLEncoder.encode(fileName, StandardCharsets.UTF_8);
								String encodedPreviousFilename = URLEncoder.encode(previousFilename, StandardCharsets.UTF_8);
								String rawURLInParentCommit = currentRawURL.toString().replace(commitId, parentCommitId).replace(encodedFileName, encodedPreviousFilename);
								URL parentRawURL = new URI(rawURLInParentCommit).toURL();
								parentRawFile = fetchRawFileContent(parentRawURL);
							}
							filesBefore.put(previousFilename, parentRawFile);
							filesCurrent.put(fileName, currentRawFile);
							renamedFilesHint.put(previousFilename, fileName);
							if(previousFilename.contains("/")) {
								deletedAndRenamedFileParentDirectories.add(previousFilename.substring(0, previousFilename.lastIndexOf("/")));
							}
							File parentFilePath = new File(rootFolder, repoName + "-" + parentCommitId + "/" + previousFilename);
							FileUtils.writeStringToFile(parentFilePath, parentRawFile, StandardCharsets.UTF_8);
							File currentFilePath = new File(rootFolder, repoName + "-" + currentCommitId + "/" + fileName);
							FileUtils.writeStringToFile(currentFilePath, currentRawFile, StandardCharsets.UTF_8);
						}
						catch(IOException | URISyntaxException e) {
							e.printStackTrace();
						}
					};
					pool.submit(r);
				}
				count++;
			}
		}
		pool.shutdown();
		pool.awaitTermination(Long.MAX_VALUE, TimeUnit.MILLISECONDS);
		List<String> orderedFilesBefore = new ArrayList<>();
		List<String> orderedFilesCurrent = new ArrayList<>();
		for(String fileName : commitFileNames) {
			if(filesBefore.containsKey(fileName)) {
				orderedFilesBefore.add(fileName);
			}
			if(filesCurrent.containsKey(fileName)) {
				orderedFilesCurrent.add(fileName);
			}
		}
		addDirectoryPaths(repositoryDirectoriesCurrent, orderedFilesCurrent);
		repositoryDirectoriesCurrent.addAll(deletedAndRenamedFileParentDirectories);
		addDirectoryPaths(repositoryDirectoriesBefore, orderedFilesBefore);
		ChangedFileInfo changedFileInfo = new ChangedFileInfo(parentCommitId, commitId, orderedFilesBefore, orderedFilesCurrent, repositoryDirectoriesBefore, repositoryDirectoriesCurrent, renamedFilesHint);
		final ObjectMapper mapper = new ObjectMapper();
		mapper.writeValue(jsonFile, changedFileInfo);
		return changedFileInfo;
	}

	private void repositoryDirectories(GHTree tree, String pathFromRoot, Set<String> repositoryDirectories, Set<String> targetPaths) throws IOException {
		for(GHTreeEntry entry : tree.getTree()) {
			String path = null;
			if(pathFromRoot.equals("")) {
				path = entry.getPath();
			}
			else {
				path = pathFromRoot + "/" + entry.getPath();
			}
			if(atLeastOneStartsWith(targetPaths, path)) {
				if(targetPaths.contains(path)) {
					repositoryDirectories.add(path);
				}
				else {
					repositoryDirectories.add(path);
					GHTree asTree = entry.asTree();
					if(asTree != null) {
						repositoryDirectories(asTree, path, repositoryDirectories, targetPaths);
					}
				}
			}
		}
	}

	private boolean atLeastOneStartsWith(Set<String> targetPaths, String path) {
		for(String targetPath : targetPaths) {
			if(path.endsWith("/") && targetPath.startsWith(path)) {
				return true;
			}
			else if(!path.endsWith("/") && targetPath.startsWith(path + "/")) {
				return true;
			}
		}
		return false;
	}
	/*
	private void allRepositoryDirectories(GHTree tree, String pathFromRoot, Set<String> repositoryDirectories) throws IOException {
		for(GHTreeEntry entry : tree.getTree()) {
			String path = null;
			if(pathFromRoot.equals("")) {
				path = entry.getPath();
			}
			else {
				path = pathFromRoot + "/" + entry.getPath();
			}
			GHTree asTree = entry.asTree();
			if(asTree != null) {
				allRepositoryDirectories(asTree, path, repositoryDirectories);
			}
			else if(PathFileUtils.isSupportedFile(path)) {
				repositoryDirectories.add(path.substring(0, path.lastIndexOf("/")));
			}
		}
	}
	*/

	public void detectAtPullRequest(String cloneURL, int pullRequestId, RefactoringHandler handler) {
		try {
			GHRepository repository = getGitHubRepository(cloneURL);
			GHPullRequest pullRequest = repository.getPullRequest(pullRequestId);
			Map<String, String> filesBefore = new ConcurrentHashMap<String, String>();
			Map<String, String> filesCurrent = new ConcurrentHashMap<String, String>();
			Map<String, String> renamedFilesHint = new ConcurrentHashMap<String, String>();
			Set<String> repositoryDirectoriesBefore = ConcurrentHashMap.newKeySet();
			Set<String> repositoryDirectoriesCurrent = ConcurrentHashMap.newKeySet();
			Set<String> deletedAndRenamedFileParentDirectories = ConcurrentHashMap.newKeySet();
			List<String> commitFileNames = new ArrayList<>();
			PagedIterable<GHPullRequestFileDetail> files = pullRequest.listFiles();
			int changedFiles = pullRequest.getChangedFiles();
			if(changedFiles == 0) {
				changedFiles = 10;
			}
			ExecutorService pool = Executors.newFixedThreadPool(changedFiles);
			int count = 1;
			String headSha = pullRequest.getHead().getSha();
			String mergeBaseSha = repository.getCompare(pullRequest.getBase().getSha(), headSha).getMergeBaseCommit().getSHA1();
			for(GHPullRequestFileDetail commitFile : files) {
				String fileName = commitFile.getFilename();
				if (PathFileUtils.isSupportedFile(commitFile.getFilename())) {
					commitFileNames.add(fileName);
					logger.info(String.format("Processing file: " + fileName));
					//sleep every 100 files to avoid HTTP 403 error
					if (count % 100 == 0) {
						Thread.sleep(500);
					}
					multiThreadedFetch(filesBefore, filesCurrent, renamedFilesHint, repositoryDirectoriesBefore,
							repositoryDirectoriesCurrent, deletedAndRenamedFileParentDirectories, commitFileNames, pool,
							commitFile, fileName, headSha, mergeBaseSha, repository);
					count++;
				}
			}
			pool.shutdown();
			pool.awaitTermination(Long.MAX_VALUE, TimeUnit.MILLISECONDS);
			Map<String, String> filesContentsBefore = new LinkedHashMap<String, String>();
			Map<String, String> filesContentsCurrent = new LinkedHashMap<String, String>();
			for(String fileName : commitFileNames) {
				if(filesBefore.containsKey(fileName)) {
					filesContentsBefore.put(fileName, filesBefore.get(fileName));
				}
				if(filesCurrent.containsKey(fileName)) {
					filesContentsCurrent.put(fileName, filesCurrent.get(fileName));
				}
			}
			List<MoveSourceFolderRefactoring> moveSourceFolderRefactorings = processIdenticalFiles(filesContentsBefore, filesContentsCurrent, renamedFilesHint, true);
			UMLModel currentUMLModel = createModelForASTDiff(filesContentsCurrent, repositoryDirectoriesCurrent);
			UMLModel parentUMLModel = createModelForASTDiff(filesContentsBefore, repositoryDirectoriesBefore);
			UMLModelDiff modelDiff = parentUMLModel.diff(currentUMLModel);
			List<Refactoring> refactoringsAtRevision = modelDiff.getRefactorings();
			addMoveSourceFolderRefactorings(refactoringsAtRevision, moveSourceFolderRefactorings);
			refactoringsAtRevision = filter(refactoringsAtRevision);
			handler.handle(String.valueOf(pullRequestId), refactoringsAtRevision);
			handler.handleModelDiff(String.valueOf(pullRequestId), refactoringsAtRevision, modelDiff);
		}
		catch(RefactoringMinerTimedOutException e) {
			logger.warn(String.format("Ignored PR %s due to timeout", pullRequestId), e);
			handler.handleException(String.valueOf(pullRequestId), e);
		}
		catch (Exception e) {
			logger.warn(String.format("Ignored PR %s due to error", pullRequestId), e);
			handler.handleException(String.valueOf(pullRequestId), e);
		}
	}

	@Override
	public void detectAtPullRequest(String cloneURL, int pullRequestId, RefactoringHandler handler, int timeout) throws IOException {
		GHRepository repository = getGitHubRepository(cloneURL);
		GHPullRequest pullRequest = repository.getPullRequest(pullRequestId);
		PagedIterable<GHPullRequestCommitDetail> commits = pullRequest.listCommits();
		for(GHPullRequestCommitDetail commit : commits) {
			detectAtCommit(cloneURL, commit.getSha(), handler, timeout);
		}
	}

	public GHRepository getGitHubRepository(String cloneURL) throws IOException {
		GitHub gitHub = connectToGitHub();
		String repoName = extractRepositoryName(cloneURL);
		return gitHub.getRepository(repoName);
	}

	private static final String GITHUB_URL = "https://github.com/";
	private static final String GITLAB_URL = "https://gitlab.com/";
	private static final String BITBUCKET_URL = "https://bitbucket.org/";

	private static String extractRepositoryName(String cloneURL) {
		int hostLength = 0;
		if(cloneURL.startsWith(GITHUB_URL)) {
			hostLength = GITHUB_URL.length();
		}
		else if(cloneURL.startsWith(GITLAB_URL)) {
			hostLength = GITLAB_URL.length();
		}
		else if(cloneURL.startsWith(BITBUCKET_URL)) {
			hostLength = BITBUCKET_URL.length();
		}
		int indexOfDotGit = cloneURL.length();
		if(cloneURL.endsWith(".git")) {
			indexOfDotGit = cloneURL.indexOf(".git");
		}
		else if(cloneURL.endsWith("/")) {
			indexOfDotGit = cloneURL.length() - 1;
		}
		String repoName = cloneURL.substring(hostLength, indexOfDotGit);
		return repoName;
	}

	public static String extractPullRequestURL(String cloneURL, int pullRequestId) {
		int indexOfDotGit = cloneURL.length();
		if(cloneURL.endsWith(".git")) {
			indexOfDotGit = cloneURL.indexOf(".git");
		}
		else if(cloneURL.endsWith("/")) {
			indexOfDotGit = cloneURL.length() - 1;
		}
		String commitResource = "/";
		if(cloneURL.startsWith(GITHUB_URL)) {
			commitResource = "/pull/";
		}
		else if(cloneURL.startsWith(GITLAB_URL)) {
			commitResource = "/merge_requests/";
		}
		else if(cloneURL.startsWith(BITBUCKET_URL)) {
			commitResource = "/pull-requests/";
		}
		String commitURL = cloneURL.substring(0, indexOfDotGit) + commitResource + pullRequestId;
		return commitURL;
	}

	public static String extractCommitURL(String cloneURL, String commitId) {
		int indexOfDotGit = cloneURL.length();
		if(cloneURL.endsWith(".git")) {
			indexOfDotGit = cloneURL.indexOf(".git");
		}
		else if(cloneURL.endsWith("/")) {
			indexOfDotGit = cloneURL.length() - 1;
		}
		String commitResource = "/";
		if(cloneURL.startsWith(GITHUB_URL) || cloneURL.startsWith(GITLAB_URL)) {
			commitResource = "/commit/";
		}
		else if(cloneURL.startsWith(BITBUCKET_URL)) {
			commitResource = "/commits/";
		}
		String commitURL = cloneURL.substring(0, indexOfDotGit) + commitResource + commitId;
		return commitURL;
	}

	public static String extractCompareURL(String cloneURL, String startCommitId, String endCommitId) {
		int indexOfDotGit = cloneURL.length();
		if(cloneURL.endsWith(".git")) {
			indexOfDotGit = cloneURL.indexOf(".git");
		}
		else if(cloneURL.endsWith("/")) {
			indexOfDotGit = cloneURL.length() - 1;
		}
		String commitResource = "/";
		if(cloneURL.startsWith(GITHUB_URL) || cloneURL.startsWith(GITLAB_URL)) {
			commitResource = "/compare/";
		}
		String commitURL = cloneURL.substring(0, indexOfDotGit) + commitResource + startCommitId + "..." + endCommitId;
		return commitURL;
	}

	private static String extractDownloadLink(String cloneURL, String commitId) {
		int indexOfDotGit = cloneURL.length();
		if(cloneURL.endsWith(".git")) {
			indexOfDotGit = cloneURL.indexOf(".git");
		}
		else if(cloneURL.endsWith("/")) {
			indexOfDotGit = cloneURL.length() - 1;
		}
		String downloadResource = "/";
		if(cloneURL.startsWith(GITHUB_URL) || cloneURL.startsWith(GITLAB_URL)) {
			downloadResource = "/archive/";
		}
		else if(cloneURL.startsWith(BITBUCKET_URL)) {
			downloadResource = "/get/";
		}
		String downloadLink = cloneURL.substring(0, indexOfDotGit) + downloadResource + commitId + ".zip";
		return downloadLink;
	}

	@Override
	public ProjectASTDiff diffAtCommit(Path repositoryDirectory, String commitId) throws Exception {
		return diffAtMergeCommit(repositoryDirectory, commitId, 0);
	}

	@Override
	public ProjectASTDiff diffAtMergeCommit(Path repositoryDirectory, String commitId, int parentIndex) throws Exception {
		GitService gitService = new GitServiceImpl();
		Repository repository = gitService.openRepository(repositoryDirectory.toString());
		return diffAtMergeCommit(repository, commitId, parentIndex);
	}

	@Override
	public ProjectASTDiff diffAtCommit(Repository repository, String commitId) {
		return diffAtMergeCommit(repository, commitId, 0);
	}

	@Override
	public ProjectASTDiff diffAtMergeCommit(Repository repository, String commitId, int parentIndex) {
		String cloneURL = repository.getConfig().getString("remote", "origin", "url");
		File metadataFolder = repository.getDirectory();
		File projectFolder = metadataFolder.getParentFile();
		GitService gitService = new GitServiceImpl();
		RevWalk walk = new RevWalk(repository);
		try {
			RevCommit currentCommit = walk.parseCommit(repository.resolve(commitId));
				DiffMetaInfo metaInfo = createDiffMetaInfo(cloneURL, projectFolder.getAbsolutePath(), commitId,
						parentIndex, resolveParentCommitIds(currentCommit), null);
			Set<String> filePathsBefore = new LinkedHashSet<String>();
			Set<String> filePathsCurrent = new LinkedHashSet<String>();
			Map<String, String> renamedFilesHint = new HashMap<String, String>();
			Set<String> repositoryDirectoriesBefore = new LinkedHashSet<String>();
			Set<String> repositoryDirectoriesCurrent = new LinkedHashSet<String>();
			Map<String, String> fileContentsBefore = new LinkedHashMap<String, String>();
			Map<String, String> fileContentsCurrent = new LinkedHashMap<String, String>();
			if (currentCommit.getParentCount() > 0) {
				RevCommit parentCommit = resolveParentCommit(walk, currentCommit, commitId, parentIndex);
				gitService.fileTreeDiff(repository, parentCommit, currentCommit, filePathsBefore, filePathsCurrent, renamedFilesHint);
				if (!filePathsBefore.isEmpty()) {
					populateFileContents(repository, parentCommit, filePathsBefore, fileContentsBefore, repositoryDirectoriesBefore);
				}
				if (!filePathsCurrent.isEmpty()) {
					populateFileContents(repository, currentCommit, filePathsCurrent, fileContentsCurrent, repositoryDirectoriesCurrent);
				}
			}
			else {
				if (parentIndex != 0) {
					throw new IllegalArgumentException(String.format("Commit %s has no parent at index %d", commitId, parentIndex));
				}
				gitService.fileTreeDiff(repository, currentCommit, filePathsBefore, filePathsCurrent, renamedFilesHint);
				if (!filePathsCurrent.isEmpty()) {
					populateFileContents(repository, currentCommit, filePathsCurrent, fileContentsCurrent, repositoryDirectoriesCurrent);
				}
			}
			if (!filePathsBefore.isEmpty() && !filePathsCurrent.isEmpty()) {
				return createProjectASTDiff(fileContentsBefore, repositoryDirectoriesBefore, fileContentsCurrent, repositoryDirectoriesCurrent,
						renamedFilesHint, metaInfo);
			}
			return emptyProjectASTDiff(fileContentsBefore, fileContentsCurrent, metaInfo);
		} catch (IllegalArgumentException e) {
			throw e;
		} catch (MissingObjectException moe) {
			try {
				ChangedFileInfo changedFileInfo = populateWithGitHubAPI(projectFolder, cloneURL, commitId, parentIndex);
					DiffMetaInfo metaInfo = createDiffMetaInfo(cloneURL, projectFolder.getAbsolutePath(), commitId,
							parentIndex, resolveGitHubParentCommitIds(cloneURL, commitId), null);
				String parentCommitId = changedFileInfo.getParentCommitId();
				List<String> filesBefore = changedFileInfo.getFilesBefore();
				List<String> filesCurrent = changedFileInfo.getFilesCurrent();
				Map<String, String> renamedFilesHint = changedFileInfo.getRenamedFilesHint();
				File currentFolder = new File(projectFolder.getParentFile(), projectFolder.getName() + "-" + commitId);
				File parentFolder = new File(projectFolder.getParentFile(), projectFolder.getName() + "-" + parentCommitId);
				if (!currentFolder.exists()) {
					downloadAndExtractZipFile(projectFolder, cloneURL, commitId);
				}
				if (!parentFolder.exists()) {
					downloadAndExtractZipFile(projectFolder, cloneURL, parentCommitId);
				}
				Set<String> repositoryDirectoriesBefore = new LinkedHashSet<String>();
				Set<String> repositoryDirectoriesCurrent = new LinkedHashSet<String>();
				Map<String, String> fileContentsBefore = new LinkedHashMap<String, String>();
				Map<String, String> fileContentsCurrent = new LinkedHashMap<String, String>();
				if (currentFolder.exists() && parentFolder.exists()) {
					populateFileContents(currentFolder, filesCurrent, fileContentsCurrent, repositoryDirectoriesCurrent);
					populateFileContents(parentFolder, filesBefore, fileContentsBefore, repositoryDirectoriesBefore);
					if (!filesBefore.isEmpty() && !filesCurrent.isEmpty()) {
						return createProjectASTDiff(fileContentsBefore, repositoryDirectoriesBefore, fileContentsCurrent, repositoryDirectoriesCurrent,
								renamedFilesHint, metaInfo);
					}
					return emptyProjectASTDiff(fileContentsBefore, fileContentsCurrent, metaInfo);
				}
			} catch (Exception e) {
				logger.warn(String.format("Ignored revision %s due to error", commitId), e);
			}
		} catch (RefactoringMinerTimedOutException e) {
			logger.warn(String.format("Ignored revision %s due to timeout", commitId), e);
		} catch (Exception e) {
			logger.warn(String.format("Ignored revision %s due to error", commitId), e);
		} finally {
			walk.close();
			walk.dispose();
		}
		return null;
	}

	public ProjectASTDiff diffAtCommitWithGitHubAPI(String cloneURL, String commitId, File rootFolder) {
		try {
			Set<String> repositoryDirectoriesBefore = ConcurrentHashMap.newKeySet();
			Set<String> repositoryDirectoriesCurrent = ConcurrentHashMap.newKeySet();
			Map<String, String> fileContentsBefore = new ConcurrentHashMap<String, String>();
			Map<String, String> fileContentsCurrent = new ConcurrentHashMap<String, String>();
			Map<String, String> renamedFilesHint = new ConcurrentHashMap<String, String>();
			ChangedFileInfo info = populateWithGitHubAPIAndSaveFiles(cloneURL, commitId,
					fileContentsBefore, fileContentsCurrent, renamedFilesHint, repositoryDirectoriesBefore, repositoryDirectoriesCurrent, rootFolder);
			Map<String, String> filesBefore = new LinkedHashMap<String, String>();
			Map<String, String> filesCurrent = new LinkedHashMap<String, String>();
			for(String fileName : info.getFilesBefore()) {
				if(fileContentsBefore.containsKey(fileName)) {
					filesBefore.put(fileName, fileContentsBefore.get(fileName));
				}
			}
			for(String fileName : info.getFilesCurrent()) {
				if(fileContentsCurrent.containsKey(fileName)) {
					filesCurrent.put(fileName, fileContentsCurrent.get(fileName));
				}
			}
			fileContentsBefore = filesBefore;
			fileContentsCurrent = filesCurrent;
			List<MoveSourceFolderRefactoring> moveSourceFolderRefactorings = processIdenticalFiles(fileContentsBefore, fileContentsCurrent, renamedFilesHint, true);
			UMLModel currentUMLModel = createModelForASTDiff(fileContentsCurrent, repositoryDirectoriesCurrent);
			UMLModel parentUMLModel = createModelForASTDiff(fileContentsBefore, repositoryDirectoriesBefore);
			UMLModelDiff modelDiff = parentUMLModel.diff(currentUMLModel);
			ProjectASTDiffer differ = new ProjectASTDiffer(modelDiff, fileContentsBefore, fileContentsCurrent);
			ProjectASTDiff diff = differ.getProjectASTDiff();
			diff.setMetaInfo(new DiffMetaInfo(
					extractRepositoryName(cloneURL) + " " + URLHelper.shortenCommit(commitId),
					extractCommitURL(cloneURL, commitId)));
			return diff;
		} catch (Exception e) {
			e.printStackTrace();
		}
		return null;
	}

	public ProjectASTDiff diffAtPullRequest(String cloneURL, int pullRequestId, int timeout) throws Exception {
		return diffAtPullRequest(cloneURL, pullRequestId, timeout, null);
	}

	/**
	 * With a root folder, the files fetched for the pull request are kept there, as
	 * {@code <repoName>-pull-<pullRequestId>.json} and the contents under
	 * {@code <repoName>-pull-<pullRequestId>/before} and {@code .../after}, and read from there afterwards,
	 * with no GitHub access.
	 */
	public ProjectASTDiff diffAtPullRequest(String cloneURL, int pullRequestId, int timeout, File rootFolder) throws Exception {
		String repoName = cloneURL.substring(cloneURL.lastIndexOf('/') + 1, cloneURL.lastIndexOf('.'));
		String cacheName = repoName + "-pull-" + pullRequestId;
		File jsonFile = rootFolder == null ? null : new File(rootFolder, cacheName + ".json");
		if(jsonFile != null && jsonFile.exists()) {
			ChangedFileInfo changedFileInfo = new ObjectMapper().readValue(jsonFile, ChangedFileInfo.class);
			Map<String, String> filesBefore = new ConcurrentHashMap<String, String>();
			Map<String, String> filesCurrent = new ConcurrentHashMap<String, String>();
			for(String fileName : changedFileInfo.getFilesBefore()) {
				filesBefore.put(fileName, FileUtils.readFileToString(new File(rootFolder, cacheName + "/before/" + fileName), StandardCharsets.UTF_8));
			}
			for(String fileName : changedFileInfo.getFilesCurrent()) {
				filesCurrent.put(fileName, FileUtils.readFileToString(new File(rootFolder, cacheName + "/after/" + fileName), StandardCharsets.UTF_8));
			}
			return diffAtPullRequest(cloneURL, pullRequestId, timeout, filesBefore, filesCurrent, changedFileInfo.getFilesBefore(), changedFileInfo.getFilesCurrent(),
					changedFileInfo.getRenamedFilesHint(), changedFileInfo.getRepositoryDirectoriesBefore(), changedFileInfo.getRepositoryDirectoriesCurrent());
		}
		GHRepository repository = getGitHubRepository(cloneURL);
		GHPullRequest pullRequest = repository.getPullRequest(pullRequestId);
		Map<String, String> filesBefore = new ConcurrentHashMap<String, String>();
		Map<String, String> filesCurrent = new ConcurrentHashMap<String, String>();
		Map<String, String> renamedFilesHint = new ConcurrentHashMap<String, String>();
		Set<String> repositoryDirectoriesBefore = ConcurrentHashMap.newKeySet();
		Set<String> repositoryDirectoriesCurrent = ConcurrentHashMap.newKeySet();
		Set<String> deletedAndRenamedFileParentDirectories = ConcurrentHashMap.newKeySet();
		List<String> commitFileNames = new ArrayList<>();
		String headSha = pullRequest.getHead().getSha();
		String baseSha = pullRequest.getBase().getSha();
		PagedIterable<GHPullRequestFileDetail> files = pullRequest.listFiles();
		int changedFiles = pullRequest.getChangedFiles();
		if(changedFiles == 0) {
			changedFiles = 10;
		}
		ExecutorService pool = Executors.newFixedThreadPool(changedFiles);
		int count = 1;
		String mergeBaseSha = repository.getCompare(baseSha, headSha).getMergeBaseCommit().getSHA1();
		baseSha = mergeBaseSha;
		for(GHPullRequestFileDetail commitFile : files) {
			String fileName = commitFile.getFilename();
			if (PathFileUtils.isSupportedFile(commitFile.getFilename())) {
				commitFileNames.add(fileName);
				logger.info(String.format("Processing file: " + fileName));
				//sleep every 100 files to avoid HTTP 403 error
				if (count % 100 == 0) {
					Thread.sleep(500);
				}
				multiThreadedFetch(filesBefore, filesCurrent, renamedFilesHint, repositoryDirectoriesBefore,
						repositoryDirectoriesCurrent, deletedAndRenamedFileParentDirectories, commitFileNames, pool,
						commitFile, fileName, headSha, mergeBaseSha, repository);
				count++;
			}
		}
		pool.shutdown();
		pool.awaitTermination(Long.MAX_VALUE, TimeUnit.MILLISECONDS);
		List<String> orderedFilesBefore = new ArrayList<>();
		List<String> orderedFilesCurrent = new ArrayList<>();
		for(String fileName : new LinkedHashSet<>(commitFileNames)) {
			if(filesBefore.containsKey(fileName)) {
				orderedFilesBefore.add(fileName);
			}
			if(filesCurrent.containsKey(fileName)) {
				orderedFilesCurrent.add(fileName);
			}
		}
		if(jsonFile != null) {
			for(String fileName : orderedFilesBefore) {
				FileUtils.writeStringToFile(new File(rootFolder, cacheName + "/before/" + fileName), filesBefore.get(fileName), StandardCharsets.UTF_8);
			}
			for(String fileName : orderedFilesCurrent) {
				FileUtils.writeStringToFile(new File(rootFolder, cacheName + "/after/" + fileName), filesCurrent.get(fileName), StandardCharsets.UTF_8);
			}
			ChangedFileInfo changedFileInfo = new ChangedFileInfo(baseSha, headSha, orderedFilesBefore, orderedFilesCurrent, repositoryDirectoriesBefore, repositoryDirectoriesCurrent, renamedFilesHint);
			new ObjectMapper().writeValue(jsonFile, changedFileInfo);
		}
		return diffAtPullRequest(cloneURL, pullRequestId, timeout, filesBefore, filesCurrent, orderedFilesBefore, orderedFilesCurrent,
				renamedFilesHint, repositoryDirectoriesBefore, repositoryDirectoriesCurrent);
	}

	private ProjectASTDiff diffAtPullRequest(String cloneURL, int pullRequestId, int timeout, Map<String, String> filesBefore, Map<String, String> filesCurrent,
			List<String> orderedFilesBefore, List<String> orderedFilesCurrent, Map<String, String> renamedFilesHint,
			Set<String> repositoryDirectoriesBefore, Set<String> repositoryDirectoriesCurrent) throws Exception {
		Set<ProjectASTDiff> diffs = new HashSet<>();
		ExecutorService service = Executors.newSingleThreadExecutor();
		Future<?> f = null;
		try {
			Runnable r = () -> {
				try {
					Map<String, String> filesContentsBefore = new LinkedHashMap<String, String>();
					Map<String, String> filesContentsCurrent = new LinkedHashMap<String, String>();
					for(String fileName : orderedFilesBefore) {
						filesContentsBefore.put(fileName, filesBefore.get(fileName));
					}
					for(String fileName : orderedFilesCurrent) {
						filesContentsCurrent.put(fileName, filesCurrent.get(fileName));
					}
					List<MoveSourceFolderRefactoring> moveSourceFolderRefactorings = processIdenticalFiles(filesContentsBefore, filesContentsCurrent, renamedFilesHint, true);
					UMLModel currentUMLModel = createModelForASTDiff(filesContentsCurrent, repositoryDirectoriesCurrent);
					UMLModel parentUMLModel = createModelForASTDiff(filesContentsBefore, repositoryDirectoriesBefore);
					UMLModelDiff modelDiff = parentUMLModel.diff(currentUMLModel);
					ProjectASTDiffer differ = new ProjectASTDiffer(modelDiff, filesBefore, filesCurrent);
					ProjectASTDiff diff = differ.getProjectASTDiff();
					diff.setMetaInfo(new DiffMetaInfo(
							extractRepositoryName(cloneURL) + "#" + pullRequestId,
							extractPullRequestURL(cloneURL, pullRequestId)
					));
					diffs.add(diff);
				}
				catch(RefactoringMinerTimedOutException e) {
					logger.warn(String.format("Ignored PR %s due to timeout", pullRequestId), e);
				}
				catch (Exception e) {
					logger.warn(String.format("Ignored PR %s due to error", pullRequestId), e);
				}
			};
			f = service.submit(r);
			f.get(timeout, TimeUnit.SECONDS);
		} catch (TimeoutException e) {
			f.cancel(true);
		} catch (ExecutionException e) {
			if (e.getCause() instanceof IllegalArgumentException illegalArgumentException) {
				throw illegalArgumentException;
			}
			e.printStackTrace();
		} catch (InterruptedException e) {
			e.printStackTrace();
		} finally {
			service.shutdown();
		}
		return diffs.iterator().next();
	}

	//the raw URLs of a private repository need authentication, so its files are read with the contents API
	private String fetchPullRequestFileContent(GHRepository repository, String path, String sha, URL rawURL) throws IOException {
		if(repository.isPrivate()) {
			return streamToString(repository.getFileContent(path, sha).read());
		}
		return fetchRawFileContent(rawURL);
	}

	private String fetchRawFileContent(URL rawURL) throws IOException {
		URLConnection connection = rawURL.openConnection();
		connection.setRequestProperty("User-Agent", "Mozilla/5.0");
		return streamToString(connection.getInputStream());
	}

	private void multiThreadedFetch(Map<String, String> filesBefore, Map<String, String> filesCurrent,
			Map<String, String> renamedFilesHint, Set<String> repositoryDirectoriesBefore,
			Set<String> repositoryDirectoriesCurrent, Set<String> deletedAndRenamedFileParentDirectories,
			List<String> commitFileNames, ExecutorService pool, GHPullRequestFileDetail commitFile, String fileName, String headSha, String mergeBaseSha,
			GHRepository repository) {
		if (commitFile.getStatus().equals("modified")) {
			Runnable r = () -> {
				try {
					URL currentRawURL = commitFile.getRawUrl();
					String currentRawFile = fetchPullRequestFileContent(repository, fileName, headSha, currentRawURL);
					List<String> patchLineList = createPatchLines(commitFile.getPatch());
					String parentRawFile = null;
					if(repository.isPrivate()) {
						parentRawFile = fetchPullRequestFileContent(repository, fileName, mergeBaseSha, null);
					}
					else if(patchLineList.isEmpty() && commitFile.getChanges() > 0) {
						URL parentRawURL = new URI(currentRawURL.toString().replace(headSha, mergeBaseSha)).toURL();
						parentRawFile = fetchRawFileContent(parentRawURL);
					}
					else {
						com.github.difflib.patch.Patch<String> patch = UnifiedDiffUtils.parseUnifiedDiff(patchLineList);
						List<String> parentRawFileLines = DiffUtils.unpatch(Arrays.asList(currentRawFile.split("\n")), patch);
						parentRawFile = String.join("\n", parentRawFileLines);
					}
					filesBefore.put(fileName, parentRawFile);
					filesCurrent.put(fileName, currentRawFile);
					String directory = new String(fileName);
					while(directory.contains("/")) {
						directory = directory.substring(0, directory.lastIndexOf("/"));
						repositoryDirectoriesBefore.add(directory);
						repositoryDirectoriesCurrent.add(directory);
					}
				}
				catch(IOException | URISyntaxException e) {
					e.printStackTrace();
				}
			};
			pool.submit(r);
		}
		else if (commitFile.getStatus().equals("added")) {
			Runnable r = () -> {
				try {
					URL currentRawURL = commitFile.getRawUrl();
					String currentRawFile = fetchPullRequestFileContent(repository, fileName, headSha, currentRawURL);
					filesCurrent.put(fileName, currentRawFile);
				}
				catch(IOException e) {
					e.printStackTrace();
				}
			};
			pool.submit(r);
		}
		else if (commitFile.getStatus().equals("removed")) {
			Runnable r = () -> {
				try {
					URL rawURL = commitFile.getRawUrl();
					String parentRawFile = fetchPullRequestFileContent(repository, fileName, mergeBaseSha, rawURL);
					filesBefore.put(fileName, parentRawFile);
					if(fileName.contains("/")) {
						deletedAndRenamedFileParentDirectories.add(fileName.substring(0, fileName.lastIndexOf("/")));
					}
				}
				catch(IOException e) {
					e.printStackTrace();
				}
			};
			pool.submit(r);
		}
		else if (commitFile.getStatus().equals("renamed")) {
			commitFileNames.add(commitFile.getPreviousFilename());
			Runnable r = () -> {
				try {
					String previousFilename = commitFile.getPreviousFilename();
					URL currentRawURL = commitFile.getRawUrl();
					String currentRawFile = fetchPullRequestFileContent(repository, fileName, headSha, currentRawURL);
					List<String> patchLineList = createPatchLines(commitFile.getPatch());
					String parentRawFile;
					if(repository.isPrivate()) {
						parentRawFile = fetchPullRequestFileContent(repository, previousFilename, mergeBaseSha, null);
					}
					else if(patchLineList.isEmpty() && commitFile.getChanges() > 0) {
						String encodedFileName = URLEncoder.encode(fileName, StandardCharsets.UTF_8);
						String encodedPreviousFilename = URLEncoder.encode(previousFilename, StandardCharsets.UTF_8);
						URL parentRawURL = new URI(currentRawURL.toString().replace(headSha, mergeBaseSha).replace(encodedFileName, encodedPreviousFilename)).toURL();
						parentRawFile = fetchRawFileContent(parentRawURL);
					}
					else {
						com.github.difflib.patch.Patch<String> patch = UnifiedDiffUtils.parseUnifiedDiff(patchLineList);
						List<String> parentRawFileLines = DiffUtils.unpatch(Arrays.asList(currentRawFile.split("\n")), patch);
						parentRawFile = String.join("\n", parentRawFileLines);
					}
					filesBefore.put(previousFilename, parentRawFile);
					filesCurrent.put(fileName, currentRawFile);
					renamedFilesHint.put(previousFilename, fileName);
					if(previousFilename.contains("/")) {
						deletedAndRenamedFileParentDirectories.add(previousFilename.substring(0, previousFilename.lastIndexOf("/")));
					}
					String directory = new String(fileName);
					while(directory.contains("/")) {
						directory = directory.substring(0, directory.lastIndexOf("/"));
						repositoryDirectoriesCurrent.add(directory);
					}
					directory = new String(previousFilename);
					while(directory.contains("/")) {
						directory = directory.substring(0, directory.lastIndexOf("/"));
						repositoryDirectoriesBefore.add(directory);
					}
				}
				catch(IOException | URISyntaxException e) {
					e.printStackTrace();
				}
			};
			pool.submit(r);
		}
	}

	private List<String> createPatchLines(String patch) {
		if(patch != null) {
			String[] patchLines = patch.split("\n");
			List<String> patchLineList = new ArrayList<String>();
			patchLineList.add("+++");
			for (String raw : patchLines) {
				//the content lines keep their carriage return: the lines of a CRLF file rebuilt from the patch must end like the other lines of the file
				String line = raw.startsWith("@@ ") ? raw.replace("\r", "") : raw;
				// Only treat as a hunk header if it *starts* with "@@ ".
				if (line.startsWith("@@ ")) {
					// Find the *closing* "@@" of the header and keep up to there.
					int close = line.indexOf("@@", 3); // start searching after the initial "@@ "
					if (close != -1) {
						patchLineList.add(line.substring(0, close + 2));
					} else {
						// Malformed header: keep the line untouched rather than corrupting it
						patchLineList.add(line);
					}
				} else {
					// Normal diff/content line (may contain "@@" in the middle—leave it alone)
					patchLineList.add(line);
				}
			}
			return patchLineList;
		}
		return Collections.emptyList();
	}

	@Override
	public ProjectASTDiff diffAtCommit(String gitURL, String commitId, int timeout) {
		return diffAtMergeCommit(gitURL, commitId, 0, timeout);
	}

	@Override
	public ProjectASTDiff diffAtMergeCommit(String gitURL, String commitId, int parentIndex, int timeout) {
		Set<ProjectASTDiff> diffs = new HashSet<>();
		ExecutorService service = Executors.newSingleThreadExecutor();
		Future<?> f = null;
		try {
			Runnable r = () -> {
				try {
					DiffMetaInfo metaInfo = createDiffMetaInfo(gitURL, null, commitId, parentIndex,
							resolveGitHubParentCommitIds(gitURL, commitId), timeout);
					Set<String> repositoryDirectoriesBefore = ConcurrentHashMap.newKeySet();
					Set<String> repositoryDirectoriesCurrent = ConcurrentHashMap.newKeySet();
					Map<String, String> fileContentsBefore = new ConcurrentHashMap<String, String>();
					Map<String, String> fileContentsCurrent = new ConcurrentHashMap<String, String>();
					Map<String, String> renamedFilesHint = new ConcurrentHashMap<String, String>();
					List<String> commitFileNames = new ArrayList<>();
					populateWithGitHubAPI(gitURL, commitId, commitFileNames, fileContentsBefore, fileContentsCurrent,
							renamedFilesHint, repositoryDirectoriesBefore, repositoryDirectoriesCurrent, parentIndex);
					fileContentsBefore = retainOrderedFiles(commitFileNames, fileContentsBefore);
					fileContentsCurrent = retainOrderedFiles(commitFileNames, fileContentsCurrent);
					repositoryDirectoriesBefore = populateDirectories(fileContentsBefore);
					repositoryDirectoriesCurrent = populateDirectories(fileContentsCurrent);
					ProjectASTDiff diff;
					if (!fileContentsBefore.isEmpty() && !fileContentsCurrent.isEmpty()) {
						diff = createProjectASTDiff(fileContentsBefore, repositoryDirectoriesBefore, fileContentsCurrent,
								repositoryDirectoriesCurrent, renamedFilesHint, metaInfo);
					}
					else {
						diff = emptyProjectASTDiff(fileContentsBefore, fileContentsCurrent, metaInfo);
					}
					diffs.add(diff);
				}
				catch (IllegalArgumentException e) {
					throw e;
				}
				catch(RefactoringMinerTimedOutException e) {
					logger.warn(String.format("Ignored revision %s due to timeout", commitId), e);
				}
				catch (Exception e) {
					logger.warn(String.format("Ignored revision %s due to error", commitId), e);
				}
			};
			f = service.submit(r);
			f.get(timeout, TimeUnit.SECONDS);
		} catch (TimeoutException e) {
			f.cancel(true);
		} catch (ExecutionException e) {
			e.printStackTrace();
		} catch (InterruptedException e) {
			e.printStackTrace();
		} finally {
			service.shutdown();
		}
		return diffs.iterator().next();
	}

	@Override
	public ProjectASTDiff diffAtDirectories(Path previousPath, Path nextPath) {
		File previousFile = previousPath.toFile();
		File nextFile = nextPath.toFile();
		return diffAtDirectories(previousFile, nextFile);
	}

	@Override
	public ProjectASTDiff diffAtDirectories(File previousFile, File nextFile) {
		if(previousFile.exists() && nextFile.exists()) {
			String id = makeIdForDirectories(previousFile, nextFile);
			try {
				if(previousFile.isDirectory() && nextFile.isDirectory()) {
					Set<String> repositoryDirectoriesBefore = new LinkedHashSet<String>();
					Set<String> repositoryDirectoriesCurrent = new LinkedHashSet<String>();
					Map<String, String> fileContentsBefore = new LinkedHashMap<String, String>();
					Map<String, String> fileContentsCurrent = new LinkedHashMap<String, String>();
					populateFileContents(nextFile, getJavaFilePaths(nextFile), fileContentsCurrent, repositoryDirectoriesCurrent);
					populateFileContents(previousFile, getJavaFilePaths(previousFile), fileContentsBefore, repositoryDirectoriesBefore);
					List<MoveSourceFolderRefactoring> moveSourceFolderRefactorings = processIdenticalFiles(fileContentsBefore, fileContentsCurrent, Collections.emptyMap(), true);
					UMLModel parentUMLModel = createModelForASTDiff(fileContentsBefore, repositoryDirectoriesBefore);
					UMLModel currentUMLModel = createModelForASTDiff(fileContentsCurrent, repositoryDirectoriesCurrent);
					UMLModelDiff modelDiff = parentUMLModel.diff(currentUMLModel);
					ProjectASTDiffer differ = new ProjectASTDiffer(modelDiff, fileContentsBefore, fileContentsCurrent);
					ProjectASTDiff diff = differ.getProjectASTDiff();
					diff.setMetaInfo(new DiffMetaInfo(id, ""));
					return diff;
				}
				else if(previousFile.isFile() && nextFile.isFile()) {
					String previousFileName = previousFile.getName();
					String nextFileName = nextFile.getName();
					if(PathFileUtils.isSupportedFile(previousFileName) && PathFileUtils.isSupportedFile(nextFileName)) {
						Set<String> repositoryDirectoriesBefore = new LinkedHashSet<String>();
						Set<String> repositoryDirectoriesCurrent = new LinkedHashSet<String>();
						Map<String, String> fileContentsBefore = new LinkedHashMap<String, String>();
						Map<String, String> fileContentsCurrent = new LinkedHashMap<String, String>();
						populateFileContents(nextFile.getParentFile(), List.of(nextFileName), fileContentsCurrent, repositoryDirectoriesCurrent);
						populateFileContents(previousFile.getParentFile(), List.of(previousFileName), fileContentsBefore, repositoryDirectoriesBefore);
						List<MoveSourceFolderRefactoring> moveSourceFolderRefactorings = processIdenticalFiles(fileContentsBefore, fileContentsCurrent, Collections.emptyMap(), true);
						UMLModel parentUMLModel = createModelForASTDiff(fileContentsBefore, repositoryDirectoriesBefore);
						UMLModel currentUMLModel = createModelForASTDiff(fileContentsCurrent, repositoryDirectoriesCurrent);
						UMLModelDiff modelDiff = parentUMLModel.diff(currentUMLModel);
						ProjectASTDiffer differ = new ProjectASTDiffer(modelDiff, fileContentsBefore, fileContentsCurrent);
						ProjectASTDiff diff = differ.getProjectASTDiff();
						diff.setMetaInfo(new DiffMetaInfo(id, ""));
						return diff;
					}
				}
			}
			catch (Exception e) {
				logger.warn(String.format("Ignored revision %s due to error", id), e);
			}
		}
		return null;
	}

    private static String makeIdForDirectories(File previousFile, File nextFile) {
        String id;
        Path prev = previousFile.toPath();
        Path next = nextFile.toPath();
        // Find common ancestor
        while (prev.getFileName().equals(next.getFileName())) {
            prev = prev.getParent();
            next = next.getParent();
            if (prev == null || next == null) break;
        }
        if (prev != null) prev = prev.getParent();
        if (next != null) next = next.getParent();

        id = previousFile.toPath().subpath(prev.getNameCount(), previousFile.toPath().getNameCount())
             + " -> " +
             nextFile.toPath().subpath(next.getNameCount(), nextFile.toPath().getNameCount());
        return id;
    }

	public ProjectASTDiff diffAtCommitRange(String cloneURL, String startCommit, String endCommit) throws Exception {
		Set<String> repositoryDirectoriesBefore = new LinkedHashSet<String>();
		Set<String> repositoryDirectoriesCurrent = new LinkedHashSet<String>();
		Map<String, String> fileContentsBefore = new LinkedHashMap<String, String>();
		Map<String, String> fileContentsCurrent = new LinkedHashMap<String, String>();

		populateWithGitHubAPIForCommitRange(cloneURL, startCommit, endCommit, fileContentsBefore, fileContentsCurrent, repositoryDirectoriesBefore, repositoryDirectoriesCurrent);
		List<MoveSourceFolderRefactoring> moveSourceFolderRefactorings = processIdenticalFiles(fileContentsBefore, fileContentsCurrent, Collections.emptyMap(), true);
		UMLModel parentUMLModel = createModelForASTDiff(fileContentsBefore, repositoryDirectoriesBefore);
		UMLModel currentUMLModel = createModelForASTDiff(fileContentsCurrent, repositoryDirectoriesCurrent);

		UMLModelDiff modelDiff = parentUMLModel.diff(currentUMLModel);
		ProjectASTDiffer differ = new ProjectASTDiffer(modelDiff, fileContentsBefore, fileContentsCurrent);
		ProjectASTDiff diff = differ.getProjectASTDiff();
		diff.setMetaInfo(new DiffMetaInfo(
				extractRepositoryName(cloneURL) + " " + URLHelper.shortenCommit(startCommit) + ".." + URLHelper.shortenCommit(endCommit),
				extractCommitURL(cloneURL, endCommit)));
		return diff;
	}

	public List<Refactoring> detectAtCommitRange(String cloneURL, String startCommit, String endCommit) throws Exception {
		Set<String> repositoryDirectoriesBefore = new LinkedHashSet<String>();
		Set<String> repositoryDirectoriesCurrent = new LinkedHashSet<String>();
		Map<String, String> fileContentsBefore = new LinkedHashMap<String, String>();
		Map<String, String> fileContentsCurrent = new LinkedHashMap<String, String>();

		populateWithGitHubAPIForCommitRange(cloneURL, startCommit, endCommit, fileContentsBefore, fileContentsCurrent, repositoryDirectoriesBefore, repositoryDirectoriesCurrent);
		List<Refactoring> renamedModuleRefactorings = new ArrayList<Refactoring>();
		List<MoveSourceFolderRefactoring> moveSourceFolderRefactorings = processIdenticalFiles(fileContentsBefore, fileContentsCurrent, Collections.emptyMap(), false, repositoryDirectoriesBefore, repositoryDirectoriesCurrent, renamedModuleRefactorings);
		UMLModel parentUMLModel = createModel(fileContentsBefore, repositoryDirectoriesBefore);
		UMLModel currentUMLModel = createModel(fileContentsCurrent, repositoryDirectoriesCurrent);

		UMLModelDiff modelDiff = parentUMLModel.diff(currentUMLModel);
		List<Refactoring> refactoringsAtRevision = modelDiff.getRefactorings();
		addMoveSourceFolderRefactorings(refactoringsAtRevision, moveSourceFolderRefactorings);
		refactoringsAtRevision.addAll(renamedModuleRefactorings);
		refactoringsAtRevision = filter(refactoringsAtRevision);
		return refactoringsAtRevision;
	}

	@Override
	public ProjectASTDiff diffAtFileContents(Map<String, String> fileContentsBefore, Map<String, String> fileContentsAfter) throws Exception {
		Set<String> repositoryDirectoriesBefore = populateDirectories(fileContentsBefore);
		Set<String> repositoryDirectoriesCurrent = populateDirectories(fileContentsAfter);
		List<MoveSourceFolderRefactoring> moveSourceFolderRefactorings = processIdenticalFiles(fileContentsBefore, fileContentsAfter, Collections.emptyMap(), true);
		UMLModel parentUMLModel = createModelForASTDiff(fileContentsBefore, repositoryDirectoriesBefore);
		UMLModel currentUMLModel = createModelForASTDiff(fileContentsAfter, repositoryDirectoriesCurrent);
		UMLModelDiff modelDiff = parentUMLModel.diff(currentUMLModel);
		ProjectASTDiffer differ = new ProjectASTDiffer(modelDiff, fileContentsBefore, fileContentsAfter);
		ProjectASTDiff diff = differ.getProjectASTDiff();
		diff.setMetaInfo(new DiffMetaInfo("", ""));
		return diff;
	}

	@Override
	public ProjectASTDiff diffAtWorktree(Path repositoryDirectory, String baseRef) throws Exception {
		GitService gitService = new GitServiceImpl();
		Repository repository = gitService.openRepository(repositoryDirectory.toString());
		return diffAtWorktree(repository, baseRef);
	}

	@Override
	public ProjectASTDiff diffAtWorktree(Repository repository, String baseRef) {
		try {
			WorktreeChangeCollector.WorktreeChanges changes = new WorktreeChangeCollector()
					.collect(repository, baseRef, true);
			Map<String, String> fileContentsBefore = changes.beforeFiles();
			Map<String, String> fileContentsAfter = changes.afterFiles();
			Set<String> repositoryDirectoriesBefore = populateDirectories(fileContentsBefore);
			Set<String> repositoryDirectoriesCurrent = populateDirectories(fileContentsAfter);
			List<MoveSourceFolderRefactoring> moveSourceFolderRefactorings = processIdenticalFiles(fileContentsBefore, fileContentsAfter, Collections.emptyMap(), true);
			UMLModel parentUMLModel = createModelForASTDiff(fileContentsBefore, repositoryDirectoriesBefore);
			UMLModel currentUMLModel = createModelForASTDiff(fileContentsAfter, repositoryDirectoriesCurrent);
			UMLModelDiff modelDiff = parentUMLModel.diff(currentUMLModel);
			ProjectASTDiffer differ = new ProjectASTDiffer(modelDiff, fileContentsBefore, fileContentsAfter);
			ProjectASTDiff diff = differ.getProjectASTDiff();
			diff.setMetaInfo(new DiffMetaInfo(baseRef + " -> " + "worktree", ""));
			return diff;
		} catch (Exception e) {
			logger.warn(String.format("Ignored worktree %s due to error", baseRef), e);
		}
		return null;
	}

	public void populateWithGitHubAPIForCommitRange(String cloneURL, String startCommit, String endCommit,
			Map<String, String> filesBefore, Map<String, String> filesCurrent,
			Set<String> repositoryDirectoriesBefore, Set<String> repositoryDirectoriesCurrent) throws IOException, InterruptedException {
		GHRepository repository = getGitHubRepository(cloneURL);
		PagedIterable<GHCommit> commits = repository.queryCommits().from(endCommit).list();
		List<GHCommit> reverseCommits = new ArrayList<>();
		for(GHCommit currentGHCommit : commits) {
			reverseCommits.add(0, currentGHCommit);
			if(currentGHCommit.getSHA1().equals(startCommit)) {
				break;
			}
		}
		for(GHCommit currentGHCommit : reverseCommits) {
			final String commitId = currentGHCommit.getSHA1();
			logger.info("Processing {} {} ...", cloneURL, commitId);
			GHCommit currentCommit = repository.getCommit(commitId);
			List<GHCommit.File> commitFiles = currentCommit.listFiles().toList();
			//if parents.size() == 0 then currentCommit is the initial commit of the repository, but then all files will have an ADDED status
			final String parentCommitId = currentCommit.getParents().size() > 0 ? currentCommit.getParents().get(0).getSHA1() : null;
			Set<String> deletedAndRenamedFileParentDirectories = ConcurrentHashMap.newKeySet();
			Map<String, String> renamedFilesHint = new ConcurrentHashMap<String, String>();
			List<String> commitFileNames = new ArrayList<>();
			ExecutorService pool = Executors.newFixedThreadPool(commitFiles.size());
			for (GHCommit.File commitFile : commitFiles) {
				String fileName = commitFile.getFileName();
				if (PathFileUtils.isSupportedFile(commitFile.getFileName())) {
					commitFileNames.add(fileName);
					logger.info(String.format("Processing file: " + fileName));
					multiThreadedFetch(commitFileNames, filesBefore, filesCurrent, renamedFilesHint,
							repository, commitId, parentCommitId, deletedAndRenamedFileParentDirectories, pool, commitFile,
							fileName);
				}
			}
			pool.shutdown();
			pool.awaitTermination(Long.MAX_VALUE, TimeUnit.MILLISECONDS);
			List<String> orderedFilesBefore = new ArrayList<>();
			List<String> orderedFilesCurrent = new ArrayList<>();
			for(String fileName : commitFileNames) {
				if(filesBefore.containsKey(fileName)) {
					orderedFilesBefore.add(fileName);
				}
				if(filesCurrent.containsKey(fileName)) {
					orderedFilesCurrent.add(fileName);
				}
			}
			repositoryDirectories(currentCommit.getTree(), "", repositoryDirectoriesCurrent, new LinkedHashSet<>(orderedFilesCurrent));
			//repositoryDirectoriesCurrent.addAll(deletedAndRenamedFileParentDirectories);
			//allRepositoryDirectories(currentCommit.getTree(), "", repositoryDirectoriesCurrent);
			if(parentCommitId != null) {
				GHCommit parentCommit = repository.getCommit(parentCommitId);
				repositoryDirectories(parentCommit.getTree(), "", repositoryDirectoriesBefore, new LinkedHashSet<>(orderedFilesBefore));
			}
		}
	}

	public ProjectASTDiff diffAtGitHubCompare(String gitURL, String startCommit, String endCommit) throws Exception {
		return diffAtGitHubCompare(gitURL, startCommit, endCommit, null);
	}

	/**
	 * With a root folder, the files fetched for the comparison are kept there, as
	 * {@code <repoName>-<startCommit>...<endCommit>.json} and the contents under
	 * {@code <repoName>-<startCommit>...<endCommit>/before} and {@code .../after}, and read from there afterwards,
	 * with no GitHub access.
	 */
	public ProjectASTDiff diffAtGitHubCompare(String gitURL, String startCommit, String endCommit, File rootFolder) throws Exception {
		String repoName = gitURL.substring(gitURL.lastIndexOf('/') + 1, gitURL.lastIndexOf('.'));
		String cacheName = repoName + "-" + startCommit + "..." + endCommit;
		File jsonFile = rootFolder == null ? null : new File(rootFolder, cacheName + ".json");
		if(jsonFile != null && jsonFile.exists()) {
			ChangedFileInfo changedFileInfo = new ObjectMapper().readValue(jsonFile, ChangedFileInfo.class);
			Map<String, String> fileContentsBefore = new ConcurrentHashMap<String, String>();
			Map<String, String> fileContentsCurrent = new ConcurrentHashMap<String, String>();
			for(String fileName : changedFileInfo.getFilesBefore()) {
				fileContentsBefore.put(fileName, FileUtils.readFileToString(new File(rootFolder, cacheName + "/before/" + fileName), StandardCharsets.UTF_8));
			}
			for(String fileName : changedFileInfo.getFilesCurrent()) {
				fileContentsCurrent.put(fileName, FileUtils.readFileToString(new File(rootFolder, cacheName + "/after/" + fileName), StandardCharsets.UTF_8));
			}
			return diffAtGitHubCompare(gitURL, startCommit, endCommit, fileContentsBefore, fileContentsCurrent,
					changedFileInfo.getRepositoryDirectoriesBefore(), changedFileInfo.getRepositoryDirectoriesCurrent());
		}
		GHRepository repository = getGitHubRepository(gitURL);
		GHCompare compare = repository.getCompare(startCommit, endCommit);
		//final String REPOS = System.getProperty("user.dir") + "/src/test/resources/oracle/commits";
		//File rootFolder = new File(REPOS);
		//String repoName = gitURL.substring(gitURL.lastIndexOf('/') + 1, gitURL.lastIndexOf('.'));
		//String jsonFilePath = changedFileInfoCacheFileName(repoName, endCommit, 0);
		//File jsonFile = new File(rootFolder, jsonFilePath);
		Set<String> repositoryDirectoriesBefore = ConcurrentHashMap.newKeySet();
		Set<String> repositoryDirectoriesCurrent = ConcurrentHashMap.newKeySet();
		Map<String, String> fileContentsBefore = new ConcurrentHashMap<String, String>();
		Map<String, String> fileContentsCurrent = new ConcurrentHashMap<String, String>();
		Map<String, String> renamedFilesHint = new ConcurrentHashMap<String, String>();
		List<String> commitFileNames = new ArrayList<>();
		List<GHCommit.File> commitFiles = Arrays.asList(compare.getFiles());
		Set<String> deletedAndRenamedFileParentDirectories = ConcurrentHashMap.newKeySet();
		ExecutorService pool = Executors.newFixedThreadPool(commitFiles.size());
		int count = 1;
		for (GHCommit.File commitFile : commitFiles) {
			String fileName = commitFile.getFileName();
			if (PathFileUtils.isSupportedFile(commitFile.getFileName())) {
				commitFileNames.add(fileName);
				logger.info(String.format("Processing file: " + fileName));
				//sleep every 100 files to avoid HTTP 403 error
				if (count % 100 == 0) {
					Thread.sleep(500);
				}
				multiThreadedFetchWithPatch(commitFileNames, fileContentsBefore, fileContentsCurrent, renamedFilesHint,
						deletedAndRenamedFileParentDirectories, pool, commitFile, fileName);
						//rootFolder, repoName, startCommit, endCommit);
				count++;
			}
		}
		pool.shutdown();
		pool.awaitTermination(Long.MAX_VALUE, TimeUnit.MILLISECONDS);
		LinkedHashSet<String> orderedFilesBefore = new LinkedHashSet<>();
		LinkedHashSet<String> orderedFilesCurrent = new LinkedHashSet<>();
		for (String fileName : commitFileNames) {
			if (fileContentsBefore.containsKey(fileName)) {
				orderedFilesBefore.add(fileName);
			}
			if (fileContentsCurrent.containsKey(fileName)) {
				orderedFilesCurrent.add(fileName);
			}
		}
		addDirectoryPaths(repositoryDirectoriesBefore, orderedFilesBefore);
		addDirectoryPaths(repositoryDirectoriesCurrent, orderedFilesCurrent);
		repositoryDirectoriesCurrent.addAll(deletedAndRenamedFileParentDirectories);
		if(jsonFile != null) {
			for(String fileName : orderedFilesBefore) {
				FileUtils.writeStringToFile(new File(rootFolder, cacheName + "/before/" + fileName), fileContentsBefore.get(fileName), StandardCharsets.UTF_8);
			}
			for(String fileName : orderedFilesCurrent) {
				FileUtils.writeStringToFile(new File(rootFolder, cacheName + "/after/" + fileName), fileContentsCurrent.get(fileName), StandardCharsets.UTF_8);
			}
			ChangedFileInfo changedFileInfo = new ChangedFileInfo(startCommit, endCommit, new ArrayList<>(orderedFilesBefore), new ArrayList<>(orderedFilesCurrent), repositoryDirectoriesBefore, repositoryDirectoriesCurrent, renamedFilesHint);
			new ObjectMapper().writeValue(jsonFile, changedFileInfo);
		}
		/*
		PagedIterable<Commit> commits = compare.listCommits();
		for(GHCommit currentGHCommit : commits) {
			final String commitId = currentGHCommit.getSHA1();
			logger.info("Processing {} {} ...", gitURL, commitId);
			GHCommit currentCommit = repository.getCommit(commitId);
			List<GHCommit.File> commitFiles = currentCommit.listFiles().toList();
			//if parents.size() == 0 then currentCommit is the initial commit of the repository, but then all files will have an ADDED status
			final String parentCommitId = currentCommit.getParents().size() > 0 ? currentCommit.getParents().get(0).getSHA1() : null;
			Set<String> deletedAndRenamedFileParentDirectories = ConcurrentHashMap.newKeySet();
			Map<String, String> renamedFilesHint = new ConcurrentHashMap<String, String>();
			List<String> commitFileNames = new ArrayList<>();
			ExecutorService pool = Executors.newFixedThreadPool(commitFiles.size());
			for (GHCommit.File commitFile : commitFiles) {
				String fileName = commitFile.getFileName();
				if (PathFileUtils.isSupportedFile(commitFile.getFileName())) {
					commitFileNames.add(fileName);
					logger.info(String.format("Processing file: " + fileName));
					multiThreadedFetch(commitFileNames, fileContentsBefore, fileContentsCurrent, renamedFilesHint,
							repository, commitId, parentCommitId, deletedAndRenamedFileParentDirectories, pool, commitFile,
							fileName);
				}
			}
			pool.shutdown();
			pool.awaitTermination(Long.MAX_VALUE, TimeUnit.MILLISECONDS);
			List<String> orderedFilesBefore = new ArrayList<>();
			List<String> orderedFilesCurrent = new ArrayList<>();
			for(String fileName : commitFileNames) {
				if(fileContentsBefore.containsKey(fileName)) {
					orderedFilesBefore.add(fileName);
				}
				if(fileContentsCurrent.containsKey(fileName)) {
					orderedFilesCurrent.add(fileName);
				}
			}
			repositoryDirectories(currentCommit.getTree(), "", repositoryDirectoriesCurrent, new LinkedHashSet<>(orderedFilesCurrent));
			//repositoryDirectoriesCurrent.addAll(deletedAndRenamedFileParentDirectories);
			//allRepositoryDirectories(currentCommit.getTree(), "", repositoryDirectoriesCurrent);
			if(parentCommitId != null) {
				GHCommit parentCommit = repository.getCommit(parentCommitId);
				repositoryDirectories(parentCommit.getTree(), "", repositoryDirectoriesBefore, new LinkedHashSet<>(orderedFilesBefore));
			}
		}
		*/
		return diffAtGitHubCompare(gitURL, startCommit, endCommit, fileContentsBefore, fileContentsCurrent,
				repositoryDirectoriesBefore, repositoryDirectoriesCurrent);
	}

	private ProjectASTDiff diffAtGitHubCompare(String gitURL, String startCommit, String endCommit,
			Map<String, String> fileContentsBefore, Map<String, String> fileContentsCurrent,
			Set<String> repositoryDirectoriesBefore, Set<String> repositoryDirectoriesCurrent) throws Exception {
		List<MoveSourceFolderRefactoring> moveSourceFolderRefactorings = processIdenticalFiles(fileContentsBefore, fileContentsCurrent, Collections.emptyMap(), true);
		UMLModel parentUMLModel = createModelForASTDiff(fileContentsBefore, repositoryDirectoriesBefore);
		UMLModel currentUMLModel = createModelForASTDiff(fileContentsCurrent, repositoryDirectoriesCurrent);

		UMLModelDiff modelDiff = parentUMLModel.diff(currentUMLModel);
		ProjectASTDiffer differ = new ProjectASTDiffer(modelDiff, fileContentsBefore, fileContentsCurrent);
		ProjectASTDiff diff = differ.getProjectASTDiff();
		diff.setMetaInfo(new DiffMetaInfo(
				extractRepositoryName(gitURL) + " " + URLHelper.shortenCommit(startCommit) + "..." + URLHelper.shortenCommit(endCommit),
				extractCompareURL(gitURL, startCommit, endCommit)));
		return diff;
	}

	private void multiThreadedFetchWithPatch(List<String> commitFileNames,
			Map<String, String> filesBefore, Map<String, String> filesCurrent, Map<String, String> renamedFilesHint,
			Set<String> deletedAndRenamedFileParentDirectories, ExecutorService pool, GHCommit.File commitFile, String fileName) {
			//File rootFolder, String repoName, String parentCommitId, String currentCommitId) {
		if (commitFile.getStatus().equals("modified")) {
			Runnable r = () -> {
				try {
					String currentRawFile = null;
					String parentRawFile = null;
					URL currentRawURL = commitFile.getRawUrl();
					currentRawFile = fetchRawFileContent(currentRawURL);
					List<String> patchLineList = createPatchLines(commitFile.getPatch());
					com.github.difflib.patch.Patch<String> patch = UnifiedDiffUtils.parseUnifiedDiff(patchLineList);
					List<String> parentRawFileLines = DiffUtils.unpatch(Arrays.asList(currentRawFile.split("\n")), patch);
					parentRawFile = String.join("\n", parentRawFileLines);
					if(!filesBefore.containsKey(fileName))
						filesBefore.put(fileName, parentRawFile);
					filesCurrent.put(fileName, currentRawFile);
					//File parentFilePath = new File(rootFolder, repoName + "-" + parentCommitId + "/" + fileName);
					//FileUtils.writeStringToFile(parentFilePath, parentRawFile, StandardCharsets.UTF_8);
					//File currentFilePath = new File(rootFolder, repoName + "-" + currentCommitId + "/" + fileName);
					//FileUtils.writeStringToFile(currentFilePath, currentRawFile, StandardCharsets.UTF_8);
				}
				catch(IOException e) {
					e.printStackTrace();
				}
			};
			pool.submit(r);
		}
		else if (commitFile.getStatus().equals("added")) {
			Runnable r = () -> {
				try {
					String currentRawFile = null;
					URL currentRawURL = commitFile.getRawUrl();
					currentRawFile = fetchRawFileContent(currentRawURL);
					filesCurrent.put(fileName, currentRawFile);
					//File currentFilePath = new File(rootFolder, repoName + "-" + currentCommitId + "/" + fileName);
					//FileUtils.writeStringToFile(currentFilePath, currentRawFile, StandardCharsets.UTF_8);
				}
				catch(IOException e) {
					e.printStackTrace();
				}
			};
			pool.submit(r);
		}
		else if (commitFile.getStatus().equals("removed")) {
			Runnable r = () -> {
				try {
					String parentRawFile = null;
					URL rawURL = commitFile.getRawUrl();
					parentRawFile = fetchRawFileContent(rawURL);
					filesBefore.put(fileName, parentRawFile);
					if(fileName.contains("/")) {
						deletedAndRenamedFileParentDirectories.add(fileName.substring(0, fileName.lastIndexOf("/")));
					}
					//File parentFilePath = new File(rootFolder, repoName + "-" + parentCommitId + "/" + fileName);
					//FileUtils.writeStringToFile(parentFilePath, parentRawFile, StandardCharsets.UTF_8);
				}
				catch(IOException e) {
					e.printStackTrace();
				}
			};
			pool.submit(r);
		}
		else if (commitFile.getStatus().equals("renamed")) {
			commitFileNames.add(commitFile.getPreviousFilename());
			Runnable r = () -> {
				try {
					String previousFilename = commitFile.getPreviousFilename();
					String currentRawFile = null;
					String parentRawFile = null;
					URL currentRawURL = commitFile.getRawUrl();
					currentRawFile = fetchRawFileContent(currentRawURL);
					List<String> patchLineList = createPatchLines(commitFile.getPatch());
					com.github.difflib.patch.Patch<String> patch = UnifiedDiffUtils.parseUnifiedDiff(patchLineList);
					List<String> parentRawFileLines = DiffUtils.unpatch(Arrays.asList(currentRawFile.split("\n")), patch);
					parentRawFile = String.join("\n", parentRawFileLines);
					if(!filesBefore.containsKey(previousFilename))
						filesBefore.put(previousFilename, parentRawFile);
					filesCurrent.put(fileName, currentRawFile);
					renamedFilesHint.put(previousFilename, fileName);
					if(previousFilename.contains("/")) {
						deletedAndRenamedFileParentDirectories.add(previousFilename.substring(0, previousFilename.lastIndexOf("/")));
					}
					//File parentFilePath = new File(rootFolder, repoName + "-" + parentCommitId + "/" + previousFilename);
					//FileUtils.writeStringToFile(parentFilePath, parentRawFile, StandardCharsets.UTF_8);
					//File currentFilePath = new File(rootFolder, repoName + "-" + currentCommitId + "/" + fileName);
					//FileUtils.writeStringToFile(currentFilePath, currentRawFile, StandardCharsets.UTF_8);
				}
				catch(IOException e) {
					e.printStackTrace();
				}
			};
			pool.submit(r);
		}
	}
}
