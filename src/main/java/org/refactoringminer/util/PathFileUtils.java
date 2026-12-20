package org.refactoringminer.util;

import gr.uom.java.xmi.Constants;

import java.util.List;

public class PathFileUtils {
    public static boolean isSupportedFile(String path){
        return isJavaFile(path) || isPythonFile(path) || isKotlinFile(path) || isTypeScriptFile(path) || isCFile(path) || isCppFile(path) || isCSharpFile(path);
    }

    public static boolean isJavaFile(String path){
        return path.endsWith(".java");
    }

    public static boolean isPythonFile(String path){
        return path.endsWith(".py");
    }

    public static boolean isCSharpFile(String path){
        return path.endsWith(".cs");
    }

    public static boolean isRustFile(String path){
        return path.endsWith(".rs");
    }

    public static boolean isKotlinFile(String path){
        return path.endsWith(".kt");
    }

    public static boolean isTypeScriptFile(String path){
        return path.endsWith(".ts") || path.endsWith(".tsx") || isJavaScriptFile(path);
    }

    public static boolean isJavaScriptFile(String path){
        return path.endsWith(".js") || path.endsWith(".jsx");
    }

    // The extensions GCC and Clang take as C++ sources and headers, plus C++20 module units and the inline/template
    // implementation files that headers include. Upper-case .C and .H are C++ files and are matched exactly, so that a .c
    // file stays C; the others are matched ignoring case (i.e., .CPP, .HPP).
    public static final List<String> CPP_SOURCE_EXTENSIONS = List.of(".cpp", ".cc", ".cxx", ".c++", ".cp", ".C", ".cppm", ".ixx");
    public static final List<String> CPP_HEADER_EXTENSIONS = List.of(".h", ".hpp", ".hh", ".hxx", ".h++", ".hp", ".H", ".inl", ".ipp", ".tpp", ".tcc", ".txx");

    public static boolean isCFile(String path){
        return path.endsWith(".c");
    }

    public static boolean isCppFile(String path){
        return isCppSourceFile(path) || isCppHeaderFile(path);
    }

    public static boolean isCppSourceFile(String path){
        return hasExtension(path, CPP_SOURCE_EXTENSIONS);
    }

    public static boolean isCppHeaderFile(String path){
        return hasExtension(path, CPP_HEADER_EXTENSIONS);
    }

    private static boolean hasExtension(String path, List<String> extensions){
        String lowerCasePath = path.toLowerCase();
        for(String extension : extensions) {
            boolean caseSensitive = extension.equals(".C") || extension.equals(".H");
            if(caseSensitive ? path.endsWith(extension) : lowerCasePath.endsWith(extension))
                return true;
        }
        return false;
    }

    public static boolean isLangSupportedFile(String path){
        // Add new languages in the future
        return isPythonFile(path);
    }

    public static String filePathWithoutExtension(String path) {
        if(path.contains("."))
            return path.substring(0, path.lastIndexOf("."));
        return path;
    }

    public static Constants getLang(String path) {
        if (isJavaFile(path))
            return Constants.JAVA;
        else if (isPythonFile(path))
            return Constants.PYTHON;
        else if (isKotlinFile(path))
            return Constants.KOTLIN;
        else if (isTypeScriptFile(path))
            return Constants.TYPESCRIPT;
        else if (isCppFile(path) || isCFile(path))
            return Constants.CPP;
        else if (isCSharpFile(path))
            return Constants.CSHARP;
        else if (isRustFile(path))
            return Constants.RUST;
        return Constants.JAVA;
    }
}
