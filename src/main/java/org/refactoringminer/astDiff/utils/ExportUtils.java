package org.refactoringminer.astDiff.utils;

import java.util.Collection;

import org.refactoringminer.astDiff.models.ASTDiff;

/* Created by pourya on 2024-04-02*/
public class ExportUtils {
    private static final String JSON_SUFFIX = ".json";
    private static final String JAVA_SUFFIX = ".java";
    public static String repoToFolder(String repo) {
        String folderName = repo.replace("https://github.com/", "").replace(".git","");
        return folderName.replace("/","_") + "/";
    }
    //separates the source and target file of a diff in the name of its file, when its source file has diffs with more than one target file
    public static final String TARGET_SEPARATOR = "-";
    public static String getFinalFilePath(ASTDiff astDiff, String dir, String repo, String commit) {
        String exportName = getFileNameFromSrcDiff(astDiff.getSrcPath());
        return getFinalFolderPath(dir,repo,commit)+ exportName;
    }
    //the file of a diff is named after its source file, or after its source and target file when its source file has diffs with more than one target file,
    //i.e., the classes of DevServerJvm.kt merged into DevServer.kt and moved to InsecureExtendedTrustManager.kt (okhttp 1364ea44)
    public static String getFinalFilePath(ASTDiff astDiff, Collection<ASTDiff> astDiffs, String dir, String repo, String commit) {
        return getFinalFolderPath(dir,repo,commit) + getFileNameFromDiff(astDiff, astDiffs);
    }
    public static String getFileNameFromDiff(ASTDiff astDiff, Collection<ASTDiff> astDiffs) {
        long diffsOfSource = astDiffs.stream().filter(diff -> diff.getSrcPath().equals(astDiff.getSrcPath())).count();
        if (diffsOfSource <= 1)
            return getFileNameFromSrcDiff(astDiff.getSrcPath());
        return getBaseName(astDiff.getSrcPath()) + TARGET_SEPARATOR + getBaseName(astDiff.getDstPath()) + JSON_SUFFIX;
    }
    //the file of a diff of the source file, with or without its target file
    public static boolean isExpectedFileOfSource(String fileName, String srcPath) {
        return fileName.equals(getFileNameFromSrcDiff(srcPath)) || fileName.startsWith(getBaseName(srcPath) + TARGET_SEPARATOR);
    }
    public static String getFileNameFromSrcDiff(String astSrcName)
    {
        return getBaseName(astSrcName) + JSON_SUFFIX;
    }
    private static String getBaseName(String path) {
        return path.replace(".java","").replace("/",".");
    }
    public static String getSrcASTDiffFromFile(String astSrcName)
    {
        int separator = astSrcName.indexOf(TARGET_SEPARATOR);
        if (separator != -1)
            astSrcName = astSrcName.substring(0, separator) + JSON_SUFFIX;
        String exportName1 = astSrcName.replace(".","/").replace("/json","");
        return exportName1 + JAVA_SUFFIX;
    }

    public static String getFinalFolderPath(String dir, String repo, String commit) {
        String repoFolder = repoToFolder(repo);
        return dir + repoFolder + commit + "/";
    }

}
