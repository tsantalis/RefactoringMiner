package org.refactoringminer.astDiff.tests;

import net.joshka.junit.json.params.JsonFileSource;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.converter.ConvertWith;
import org.refactoringminer.astDiff.utils.CaseInfo;
import org.refactoringminer.astDiff.utils.MappingAssertions;

import static org.refactoringminer.astDiff.utils.UtilMethods.*;

/**
 * AST diffs of method pairs from the FEMP dataset (https://github.com/YoshikiHigo/FEMPDataset).
 * As in Defects4J, every pair is cached as a before and an after directory, with FEMPDataset as repo and the pair id as commit.
 * A case with "reversed": true diffs the same pair in the opposite direction, i.e., an inlined variable becomes an extracted one.
 */
public class FEMPDiffTest extends ConsideringCommentsVisitorTest {
    private static final String dir = getFempMappingPath();
    @ParameterizedTest(name= "{index}: {0}")
    @JsonFileSource(resources = "/astDiff/femp/cases.json")
    public void testSubTreeMappings(@ConvertWith(CaseInfo.CaseInfoConverter.class) CaseInfo info) throws Exception {
        MappingAssertions.assertDirectoryCase(dir, info,
                getFempBeforeDir(info.getRepo(), info.getCommit()), getFempAfterDir(info.getRepo(), info.getCommit()));
    }
}
