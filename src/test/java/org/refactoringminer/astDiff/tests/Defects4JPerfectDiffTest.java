package org.refactoringminer.astDiff.tests;

import net.joshka.junit.json.params.JsonFileSource;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.converter.ConvertWith;
import org.refactoringminer.astDiff.utils.CaseInfo;
import org.refactoringminer.astDiff.utils.MappingAssertions;

import static org.refactoringminer.astDiff.utils.UtilMethods.*;

/**
 * @author  Pourya Alikhani Fard pouryafard75@gmail.com
 */
public class Defects4JPerfectDiffTest extends ConsideringCommentsVisitorTest {
    private static final String dir = getDefects4jMappingPath();
    @ParameterizedTest(name= "{index}: {0}")
//    @JsonFileSource(resources = "/astDiff/defects4j/cases-problematic.json")
    @JsonFileSource(resources = "/astDiff/defects4j/cases.json")
    public void testSubTreeMappings(@ConvertWith(CaseInfo.CaseInfoConverter.class) CaseInfo info) throws Exception {
        MappingAssertions.assertDirectoryCase(dir, info.getRepo(), info.getCommit(),
                getDefect4jBeforeDir(info.getRepo(), info.getCommit()), getDefect4jAfterDir(info.getRepo(), info.getCommit()));
    }
}
