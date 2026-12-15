package org.refactoringminer.astDiff.utils;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.refactoringminer.astDiff.visitors.JdtVisitor;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.TreeContext;
import org.eclipse.jdt.core.JavaCore;
import org.eclipse.jdt.core.ToolFactory;
import org.eclipse.jdt.core.compiler.IScanner;
import org.eclipse.jdt.core.dom.AST;
import org.eclipse.jdt.core.dom.ASTParser;
import org.eclipse.jdt.core.dom.CompilationUnit;
import org.apache.commons.io.FileUtils;
import org.apache.commons.io.FilenameUtils;
import org.refactoringminer.astDiff.models.ASTDiff;
import org.refactoringminer.rm1.GitHistoryRefactoringMinerImpl;
import org.refactoringminer.rm1.GitHistoryRefactoringMinerImpl.ChangedFileInfo;

import java.io.File;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.LinkedHashSet;
import java.util.Set;

import static gr.uom.java.xmi.JavaFileProcessor.getCompilationUnit;
import static gr.uom.java.xmi.JavaFileProcessor.getMaxRecommendedVersionFromProblems;

public class UtilMethods {
    public static final String DIFF_DATA_PATH = "src/test/resources/astDiff/";
    private static final String COMMITS_MAPPINGS_PATH = DIFF_DATA_PATH + "commits/";
    private static final String TREES_PATH = DIFF_DATA_PATH + "trees";
    private static final String perfectInfoFile = "cases.json";
    private static final String problematicInfoFile = "cases-problematic.json";
    public static final String REPOS = System.getProperty("user.dir") + "/src/test/resources/oracle/commits";
    private static final String DEFECTS4J_MAPPING_PATH = DIFF_DATA_PATH + "defects4j/";
    public static String getDefects4jMappingPath() { return DEFECTS4J_MAPPING_PATH; }
    //method pairs of the FEMP dataset (https://github.com/YoshikiHigo/FEMPDataset), cached like Defects4J with the pair id as commit
    private static final String FEMP_MAPPING_PATH = DIFF_DATA_PATH + "femp/";
    public static String getFempMappingPath() { return FEMP_MAPPING_PATH; }

    public static String getSnapShotPath(String path){
        return path.replace("/resources/astDiff/", "/resources/astDiff/PREV-SNAPSHOT/");
    }

    public static String getCommitsMappingsPath(){
        return COMMITS_MAPPINGS_PATH;
    }
    public static String getTreesPath() { return TREES_PATH; }

    public static String getPerfectInfoFile(){
        return perfectInfoFile;
    }
    public static String getProblematicInfoFile(){
        return problematicInfoFile;
    }
    public static Set<ASTDiff> getProjectDiffLocally(String url) throws Exception {
        String repo = URLHelper.getRepo(url);
        String commit = URLHelper.getCommit(url);
        return new GitHistoryRefactoringMinerImpl().diffAtCommitWithGitHubAPI(repo, commit, new File(REPOS)).getDiffSet();
    }

    //a pull request case has pull/<id> as commit, i.e., https://github.com/Pogut/NikolAI/pull/97, and its files are cached in REPOS
    private static final String PULL_REQUEST_PREFIX = "pull/";
    private static final int PULL_REQUEST_TIMEOUT = 600;

    public static Set<ASTDiff> getProjectDiffLocally(CaseInfo info) throws Exception {
        if(info.getCommit().startsWith(PULL_REQUEST_PREFIX)) {
            int pullRequestId = Integer.parseInt(info.getCommit().substring(PULL_REQUEST_PREFIX.length()));
            Set<ASTDiff> diffSet = new GitHistoryRefactoringMinerImpl().diffAtPullRequest(info.getRepo(), pullRequestId, PULL_REQUEST_TIMEOUT, new File(REPOS)).getDiffSet();
            //the whole pull request is diffed, but only the given files are checked
            if(info.getSrc_files() != null && !info.getSrc_files().isEmpty()) {
                diffSet.removeIf(diff -> !info.getSrc_files().contains(diff.getSrcPath()));
            }
            return diffSet;
        }
        if(info.getSrc_files() != null) {
            String cloneURL = info.getRepo();
            String repoName = cloneURL.substring(cloneURL.lastIndexOf('/') + 1, cloneURL.lastIndexOf('.'));
            String jsonFilePath = repoName + "-" + info.getCommit() + ".json";
            File jsonFile = new File(new File(REPOS), jsonFilePath);
            if(jsonFile.exists()) {
                final ObjectMapper mapper = new ObjectMapper();
                ChangedFileInfo changedFileInfo = mapper.readValue(jsonFile, ChangedFileInfo.class);
                Set<ASTDiff> allDiffs = new LinkedHashSet<>();
                for(String s : info.getSrc_files()) {
                    String s1 = s;
                    String s2 = s;
                    //no file extension provided, language migration
                    if(FilenameUtils.getExtension(s).isEmpty()) {
                        //the dot excludes other files starting with the same name, i.e., Http2ConnectionTest.java
                        String prefix = s + ".";
                        s1 = changedFileInfo.getFilesBefore().stream().filter(path -> path.startsWith(prefix)).findFirst().orElse(null);
                        s2 = changedFileInfo.getFilesCurrent().stream().filter(path -> path.startsWith(prefix)).findFirst().orElse(null);
                    }
                    String folder1 = info.getCommit().contains("...") ?
                        REPOS + "/" + repoName + "-" + info.getCommit() + "/before/" + s1 :
                        REPOS + "/" + repoName + "-" + changedFileInfo.getParentCommitId() + "/" + s1;
                    String folder2 = info.getCommit().contains("...") ?
                        REPOS + "/" + repoName + "-" + info.getCommit() + "/after/" + s2 :
                        REPOS + "/" + repoName + "-" + changedFileInfo.getCurrentCommitId() + "/" + s2;
                    Set<ASTDiff> diffSet = new GitHistoryRefactoringMinerImpl().diffAtDirectories(Path.of(folder1), Path.of(folder2)).getDiffSet();
                    for(ASTDiff diff : diffSet) {
                        diff.setSrcPath(s);
                        diff.setDstPath(s);
                        allDiffs.add(diff);
                    }
                }
                return allDiffs;
            }
            return Collections.emptySet();
        }
        else
            return getProjectDiffLocally(info.makeURL());
    }
    //the diffs of the listed files of a case diffed together, so that the files see each other, i.e., the definitions of BitControl.pb.cc renamed with
    //their declarations in BitControl.pb.h (drill a3f8b366), and not each file alone as in getProjectDiffLocally(CaseInfo)
    public static Set<ASTDiff> getListedFilesDiffLocally(CaseInfo info) throws Exception {
        String cloneURL = info.getRepo();
        String repoName = cloneURL.substring(cloneURL.lastIndexOf('/') + 1, cloneURL.lastIndexOf('.'));
        File jsonFile = new File(new File(REPOS), repoName + "-" + info.getCommit() + ".json");
        if (!jsonFile.exists())
            return Collections.emptySet();
        ChangedFileInfo changedFileInfo = new ObjectMapper().readValue(jsonFile, ChangedFileInfo.class);
        String folder1 = info.getCommit().contains("...") ? REPOS + "/" + repoName + "-" + info.getCommit() + "/before" : REPOS + "/" + repoName + "-" + changedFileInfo.getParentCommitId();
        String folder2 = info.getCommit().contains("...") ? REPOS + "/" + repoName + "-" + info.getCommit() + "/after" : REPOS + "/" + repoName + "-" + changedFileInfo.getCurrentCommitId();
        Map<String, String> fileContentsBefore = new LinkedHashMap<>();
        Map<String, String> fileContentsAfter = new LinkedHashMap<>();
        for (String s : info.getSrc_files()) {
            File file1 = new File(folder1, s);
            File file2 = new File(folder2, s);
            if (file1.isFile())
                fileContentsBefore.put(s, FileUtils.readFileToString(file1, "utf-8"));
            if (file2.isFile())
                fileContentsAfter.put(s, FileUtils.readFileToString(file2, "utf-8"));
        }
        return new GitHistoryRefactoringMinerImpl().diffAtFileContents(fileContentsBefore, fileContentsAfter).getDiffSet();
    }

    //the diffs of a case cached as a before and an after directory (Defects4J, FEMP), from the after to the before directory when the case is reversed
    public static Set<ASTDiff> getDirectoryDiffs(CaseInfo info, String beforeDir, String afterDir) throws Exception {
        Path before = Path.of(info.isReversed() ? afterDir : beforeDir);
        Path after = Path.of(info.isReversed() ? beforeDir : afterDir);
        return new GitHistoryRefactoringMinerImpl().diffAtDirectories(before, after).getDiffSet();
    }
    public static String getDefect4jAfterDir(String projectDir, String bugID) {
        return getProperDir("after",projectDir,bugID);
    }
    public static String getDefect4jBeforeDir(String projectDir, String bugID) {
        return getProperDir("before",projectDir,bugID);
    }

    private static String getProperDir(String prefix, String projectDir, String bugID) {
        String dir = getDefect4jDir();
        return dir + prefix + "/" + projectDir + "/" + bugID;
    }
    public static String getDefect4jDir() {
        return  REPOS + "/defects4j/";
    }
    public static String getFempBeforeDir(String repo, String pairID) {
        return REPOS + "/femp/before/" + repo + "/" + pairID;
    }
    public static String getFempAfterDir(String repo, String pairID) {
        return REPOS + "/femp/after/" + repo + "/" + pairID;
    }
    public static Tree getRefactoringMinerParsedTree(String code) {
        /// XXX this is a poor replica of {@link UMLModelASTReader#processJavaFileContents}
        /// However, The original one, not easily refactorable due to the for loop in the method,
        /// and the dependency to the umlModel.
        char[] charArray = code.toCharArray();
        IScanner scanner = ToolFactory.createScanner(true, false, false, false);
        ASTParser parser = ASTParser.newParser(AST.getJLSLatest());
        // TODO For module-info.java the last argument in getCompilationUnit should be:
        // source folder + file path
        // jabgui/src/main/java/module-info.java
        CompilationUnit compilationUnit = getCompilationUnit(JavaCore.VERSION_14, parser, charArray, "");
        String maxRecommendedVersionFromProblems = getMaxRecommendedVersionFromProblems(compilationUnit);
        if (maxRecommendedVersionFromProblems != null)
            compilationUnit = getCompilationUnit(maxRecommendedVersionFromProblems, parser, charArray, "");
        scanner.setSource(charArray);
        JdtVisitor visitor = new JdtVisitor(scanner);
        compilationUnit.accept(visitor);
        TreeContext treeContext = visitor.getTreeContext();
        return treeContext.getRoot();
    }
}
