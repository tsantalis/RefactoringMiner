package extension.umladapter;

import extension.ast.node.declaration.LangMethodDeclaration;
import extension.ast.node.declaration.LangSingleVariableDeclaration;
import extension.ast.node.metadata.LangAnnotation;
import extension.ast.node.statement.LangImportStatement;
import extension.ast.node.unit.LangCompilationUnit;
import extension.base.LangSupportedEnum;
import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.UMLImport;

import java.io.File;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class UMLAdapterUtil {

    public static String resolveQualifiedTypeName(String name, List<UMLImport> imports, String currentPackage) {
        if (name == null || name.isEmpty()) return name;
        if (name.contains(".")) return name; // already qualified
        // Try exact import matches (from X import Name)
        for (UMLImport imp : imports) {
            if (!imp.isOnDemand()) {
                String impName = imp.getName();
                if (impName != null && impName.endsWith("." + name)) {
                    return impName;
                }
                if (impName != null && impName.equals(name)) {
                    return impName;
                }
            }
        }
        // Try module imports (import module) -> module.Name
        /*for (UMLImport imp : imports) {
            if (!imp.isOnDemand()) {
                String impName = imp.getName();
                if (impName != null && !impName.contains(".")) {
                    // simple module import
                    return impName + "." + name;
                }
            }
        }*/
        // Fallback to current package qualification if available
        if (currentPackage != null && !currentPackage.isEmpty()) {
            return currentPackage + "." + name;
        }
        return name;
    }

    public static int getParamOffset(LangMethodDeclaration methodDecl, List<LangSingleVariableDeclaration> params, LangSupportedEnum language) {
        int paramOffset = 0;
        if (!params.isEmpty()) {
            String firstParamName = params.get(0).getLangSimpleName().getIdentifier();
            boolean isPython = LangSupportedEnum.PYTHON.equals(language);

            if (isPython) {
                // Skip 'self' for instance methods
                if ("self".equals(firstParamName) && !methodDecl.isStatic()) {
                    paramOffset = 1;
                } else if ("cls".equals(firstParamName)) {
                    // Try to detect @classmethod to skip 'cls'
                    boolean hasClassMethodDecorator = false;
                    for (LangAnnotation ann : methodDecl.getAnnotations()) {
                        if ("classmethod".equalsIgnoreCase(ann.getName().getIdentifier())) {
                            hasClassMethodDecorator = true;
                            break;
                        }
                    }
                    if (hasClassMethodDecorator) {
                        paramOffset = 1;
                    }
                }
            }
        }
        return paramOffset;
    }

    public static final Set<String> DEFAULT_SOURCE_FOLDERS = Set.of("src", "lib", "tests", "");

    public static String extractSourceFolder(String filename) {
        return extractSourceFolder(filename, DEFAULT_SOURCE_FOLDERS);
    }

    public static String extractSourceFolder(String filename, Set<String> commonSourceFolders) {
        Path path = Paths.get(filename);

        // Check for common source folder patterns
        for (int i = 0; i < path.getNameCount() - 1; i++) {
            String segment = path.getName(i).toString();
            if (commonSourceFolders.contains(segment)) {
                return path.subpath(0, i + 1).toString() + "/";
            }
        }

        // Fallback to project root if no source folder found
        //the source folders end with a separator, like the source folders of the classes, i.e., pkg/ for pkg/sub/mod.py (#1251)
        return path.getNameCount() > 1 ? path.subpath(0, 1).toString() + "/" : "";
    }

    //the folder of the file, which is the source folder of the module classes of the languages whose class names do not include the folders of their files,
    //i.e., kernel/rcu/ for kernel/rcu/srcutree.c, like the source folder of its module class srcutree (#1251)
    public static String extractFileFolder(String filename) {
        int index = filename.lastIndexOf('/');
        return index != -1 ? filename.substring(0, index + 1) : "";
    }

    // Add this to UMLAdapterUtil.java
    public static String extractPackageName(String filename) {
        String sourceFolder = extractSourceFolder(filename);
        return extractPackageName(filename, sourceFolder);
    }

    public static String extractPackageName(String filename, String sourceFolder) {
        Path path = Paths.get(filename);
        Path sourcePath = Paths.get(sourceFolder);

        try {
            Path relativePath = sourcePath.relativize(path);
            Path parent = relativePath.getParent();

            if (parent == null) return "";

            // Convert path segments to dot notation, validating Python package names
            List<String> packageParts = new ArrayList<>();
            for (int i = 0; i < parent.getNameCount(); i++) {
                String segment = parent.getName(i).toString();
                if (isValidPythonPackageName(segment)) {
                    packageParts.add(segment);
                }
            }

            return String.join(".", packageParts);
        } catch (IllegalArgumentException e) {
            // Path is not relative to source folder
            return "";
        }
    }

    private static boolean isValidPythonPackageName(String name) {
        return name.matches("[a-zA-Z_][a-zA-Z0-9_]*"); //&& !PYTHON_KEYWORDS.contains(name);
    }

    // Returns the path of the file relative to the project root
    public static String extractFilePath(String filename) {
        return filename.replace(File.separatorChar, '/');
    }

    public static List<UMLImport> extractUMLImports(LangCompilationUnit compilationUnit, String filename) {
        List<UMLImport> umlImports = new ArrayList<>();

        // Get source folder and file path for location info
        String sourceFolder = UMLAdapterUtil.extractSourceFolder(filename);
        String filepath = UMLAdapterUtil.extractFilePath(filename);

        for (LangImportStatement importStmt : compilationUnit.getImports()) {
            // Create location info for this import
            createImports(umlImports, sourceFolder, filepath, importStmt);
        }

        return umlImports;
    }

    //the module of a from-import, with a relative import resolved against the package of the importing file, as the classes are named,
    //i.e., from .m import x in pkg/sub/a.py (source folder pkg/) gives sub.m and from .. import x gives the root package, an empty name;
    //a relative import above the source folder keeps one dot per level, i.e., .. for from .. import x in pkg/a.py
    private static String fromImportModuleName(LangImportStatement importStmt, String sourceFolder, String filepath) {
        String module = importStmt.getModuleName() != null ? importStmt.getModuleName() : "";
        int level = importStmt.getRelativeLevel();
        if (level == 0) {
            return module;
        }
        String packageName = extractPackageName(filepath, sourceFolder);
        List<String> packageParts = packageName.isEmpty() ? new ArrayList<>() : new ArrayList<>(List.of(packageName.split("\\.")));
        if (level - 1 <= packageParts.size()) {
            List<String> parts = new ArrayList<>(packageParts.subList(0, packageParts.size() - (level - 1)));
            if (!module.isEmpty()) {
                parts.add(module);
            }
            return String.join(".", parts);
        }
        return ".".repeat(level) + module;
    }

    public static void createImports(List<UMLImport> umlImports, String sourceFolder, String filepath, LangImportStatement importStmt) {
        LocationInfo locationInfo = new LocationInfo(
                sourceFolder,
                filepath,
                importStmt,
                LocationInfo.CodeElementType.IMPORT_DECLARATION
        );

        if (importStmt.isFromImport()) {
            // Handle 'from' imports (from X import Y)
            String moduleName = fromImportModuleName(importStmt, sourceFolder, filepath);
            if (importStmt.isWildcardImport()) {
                // from module import *
                // the wildcard import of the root package keeps its dot, since an empty name would match any name
                String importName = moduleName.isEmpty() ? "." : moduleName;
                // isOnDemand is true for wildcard imports
                // isStatic is false since Python doesn't have static imports like Java
                UMLImport umlImport = new UMLImport(importName, importStmt.isWildcardImport(), false, locationInfo);
                umlImports.add(umlImport);
            } else {
                // from module import specific items
                // Create separate UMLImport for each imported item
                for (LangImportStatement.LangImportItem item : importStmt.getImports()) {
                    String fullImportName = moduleName.isEmpty() || moduleName.endsWith(".") ? moduleName + item.getName() : moduleName + "." + item.getName();
                    // isOnDemand is false because we're importing specific items
                    // isStatic is false since Python doesn't have static imports like Java
                    UMLImport umlImport = new UMLImport(fullImportName, false, false, new LocationInfo(
                            sourceFolder,
                            filepath,
                            item,
                            LocationInfo.CodeElementType.IMPORT_DECLARATION));
                    if(item.getAlias() != null) {
                        umlImport.setAlias(item.getAlias());
                    }
                    umlImports.add(umlImport);
                }
            }
        } else {
            // If there are aliases, create separate imports for each
            if (!importStmt.getImports().isEmpty()) {
                for (LangImportStatement.LangImportItem item : importStmt.getImports()) {
                    UMLImport umlImport = new UMLImport(item.getName(), false, false, new LocationInfo(
                            sourceFolder,
                            filepath,
                            item,
                            LocationInfo.CodeElementType.IMPORT_DECLARATION));
                    if(item.getAlias() != null) {
                        umlImport.setAlias(item.getAlias());
                    }
                    umlImports.add(umlImport);
                }
            }
        }
    }

    public static String extractModuleName(String filename) {
        String packageName = UMLAdapterUtil.extractPackageName(filename);

        String baseFileName = Paths.get(filename).getFileName().toString();
        if (baseFileName.endsWith(".py")) {
            baseFileName = baseFileName.substring(0, baseFileName.length() - 3);
        }

        return packageName.isEmpty() ?
                baseFileName/* + "_module"*/ :
                packageName + "." + baseFileName/* + "_module"*/;
    }

}
