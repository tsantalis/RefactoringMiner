package gr.uom.java.xmi;

import gr.uom.java.xmi.annotation.source.*;
import gr.uom.java.xmi.decomposition.AbstractCall;
import gr.uom.java.xmi.decomposition.LeafExpression;
import gr.uom.java.xmi.decomposition.StatementObject;

import org.apache.commons.lang3.function.TriFunction;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public abstract class SourceAnnotation {
    protected static final Map<String, TriFunction<UMLAnnotation, UMLOperation, List<UMLAbstractClass>, SourceAnnotation>> implementations = Map.ofEntries(
            Map.entry(CsvSourceAnnotation.ANNOTATION_TYPENAME, CsvSourceAnnotation::new),
            Map.entry(CsvFileSourceAnnotation.ANNOTATION_TYPENAME, CsvFileSourceAnnotation::new),
            Map.entry(ValueSourceAnnotation.ANNOTATION_TYPENAME, ValueSourceAnnotation::new),
            Map.entry(EnumSourceAnnotation.ANNOTATION_TYPENAME, EnumSourceAnnotation::new),
            Map.entry(NullAndEmptySourceAnnotation.ANNOTATION_TYPENAME, NullAndEmptySourceAnnotation::new),
            Map.entry(EmptySourceAnnotation.ANNOTATION_TYPENAME, EmptySourceAnnotation::new),
            Map.entry(NullSourceAnnotation.ANNOTATION_TYPENAME, NullSourceAnnotation::new),
            Map.entry(MethodSourceAnnotation.ANNOTATION_TYPENAME, MethodSourceAnnotation::new),
            Map.entry(ArgumentsSourceAnnotation.ANNOTATION_TYPENAME, ArgumentsSourceAnnotation::new),
            Map.entry(ParametersAnnotation.ANNOTATION_TYPENAME, ParametersAnnotation::new),
            Map.entry(ParametersAnnotation.QUALIFIED_ANNOTATION_TYPENAME, ParametersAnnotation::new),
            Map.entry(CaseAnnotation.ANNOTATION_TYPENAME, CaseAnnotation::new)
    );
    protected List<List<String>> testParameters;
    protected List<List<LeafExpression>> testParameterLeafExpressions;
    protected UMLAnnotation annotation;

    protected SourceAnnotation(UMLAnnotation annotation, String typeName) {
        assert annotation.getTypeName().equals(typeName) : "Annotation is not a " + typeName + " annotation";
        this.annotation = annotation;
        this.testParameters = new ArrayList<>();
        this.testParameterLeafExpressions = new ArrayList<>();
    }

    public static boolean isSourceAnnotation(UMLAnnotation annotation) {
        return implementations.containsKey(annotation.getTypeName()) || CaseAnnotation.isCaseAnnotation(annotation);
    }

    //a composed annotation of a custom arguments provider, meta-annotated with @ArgumentsSource, whose values cannot be read,
    //i.e., @LdapServersSource, @BooleanSource or @ConfigurationParameterSource("basedir") on a @ParameterizedTest
    public static boolean isCustomSourceAnnotation(UMLAnnotation annotation) {
        String typeName = annotation.getTypeName();
        return !implementations.containsKey(typeName) && (typeName.endsWith("Source") || typeName.endsWith("Sources"));
    }

    public static SourceAnnotation create(UMLAnnotation annotation, UMLOperation operation, List<UMLAbstractClass> declaringClasses) {
        String typeName = CaseAnnotation.isCaseAnnotation(annotation) ? CaseAnnotation.ANNOTATION_TYPENAME : annotation.getTypeName();
        if (implementations.containsKey(typeName)) {
            return implementations.get(typeName).apply(annotation, operation, declaringClasses);
        }
        throw new IllegalArgumentException("Annotation type " + annotation.getTypeName() + " is not supported");
    }

    public static String sanitizeLiteral(String literal) {
        literal = literal.startsWith("\"") ? literal.substring(1) : literal;
        literal = literal.endsWith("\"") ? literal.substring(0, literal.length() - 1) : literal;
        literal = literal.endsWith(".class") ? literal.substring(0, literal.length() - 6) : literal;
        literal = literal.endsWith("::class") ? literal.substring(0, literal.length() - 7) : literal;
        return literal;
    }

    private static final java.util.regex.Pattern NUMERIC_BODY = java.util.regex.Pattern.compile("-?\\d+(\\.\\d+)?");

    public static String stripNumericSuffix(String literal) {
        if (literal.length() > 0 && "lLfFdD".indexOf(literal.charAt(literal.length() - 1)) >= 0) {
            String body = literal.substring(0, literal.length() - 1);
            if (NUMERIC_BODY.matcher(body).matches()) {
                return body;
            }
        }
        return literal;
    }

    // the calls of the statement creating an argument row, e.g. Arguments.of(a, b) in Stream.of(Arguments.of(a, b), ...)
    protected static List<AbstractCall> rowCallCandidates(StatementObject statement) {
        List<AbstractCall> rowCallCandidates = new ArrayList<>();
        for(AbstractCall nestedCall : statement.getMethodInvocations()) {
            if(nestedCall.getExpression() != null && !nestedCall.getExpression().equals("Stream") && nestedCall.getName().equals("of")) {
                rowCallCandidates.add(nestedCall);
            }
            else if(nestedCall.getExpression() == null && nestedCall.getName().equals("arguments")) {
                //it is possible to use the arguments() function
                //import static org.junit.jupiter.params.provider.Arguments.arguments
                rowCallCandidates.add(nestedCall);
            }
        }
        return rowCallCandidates;
    }

    public List<List<String>> getTestParameters() {
        return testParameters;
    }

    public List<List<LeafExpression>> getTestParameterLeafExpressions() {
        return testParameterLeafExpressions;
    }
}
