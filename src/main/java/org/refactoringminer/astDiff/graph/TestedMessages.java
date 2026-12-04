package org.refactoringminer.astDiff.graph;

import com.github.gumtreediff.tree.Tree;
import gr.uom.java.xmi.*;
import gr.uom.java.xmi.decomposition.*;
import java.util.*;
import javax.annotation.Nullable;

/**
 * A test expecting a message relies on the production literal reworded the same way, which the code it checks throws.
 */
final class TestedMessages {
  private final RMIndex rmIndex;
  private final RMLinks rmLinks;
  private final NetworkGraph network;
  private final CodeTrees codeTrees;
  private final ChangeLocator locator;

  TestedMessages(NetworkContext shared) {
    this.rmIndex = shared.rmIndex();
    this.rmLinks = shared.rmLinks();
    this.network = shared.network();
    this.codeTrees = shared.codeTrees();
    this.locator = shared.locator();
  }

  // A test checks code through a string as well as through calls: the message it expects an error to carry, which the
  // code it parses or runs throws. Such a test calls nothing of that code, so nothing relates it to the change rewording
  // the message: StatementParserTests#testEnrich expecting `Using wildcards [*] in ENRICH WITH projections is not
  // allowed [foo*]` where it expected `(*)` read as a chapter of its own (es_107987), and the chapter of the checks
  // rewording their messages did not tell that the new wording is tested, nor the test which check it follows. A literal
  // of test code RM gives as edited relates to the literals of production code RM gives as edited the same way (the
  // text between what the old and the new literal share at their start and at their end, `(*)` becoming `[*]`); the
  // test relies on those of them sharing the most text with it at its ends, as a message names the check throwing it
  // (an ENRICH check, not the RENAME check the same rewording edits) and its arguments fill the end of it. The test then
  // reads with the statement holding the production literal (its used part), after the change
  // TODO: only literals RM gives as edited relate (RMLinks#literalEdits); an added test literal relates to no added
  //  production message holding its parts (es_104911, es_110251)
  void processTestedMessages() {
    List<RMLinks.LiteralEdit> testEdits = new ArrayList<>();
    List<RMLinks.LiteralEdit> productionEdits = new ArrayList<>();
    for (RMLinks.LiteralEdit edit : rmLinks.literalEdits()) {
      (LanguageKnowledge.isTest(edit.mapping().getFragment2().getLocationInfo().getFilePath()) ? testEdits : productionEdits).add(edit);
    }
    for (RMLinks.LiteralEdit testEdit : testEdits) {
      String before = testEdit.replacement().getBefore();
      String after = testEdit.replacement().getAfter();
      List<String> edited = edited(before, after);
      List<RMLinks.LiteralEdit> checked = new ArrayList<>();
      int mostShared = 0;
      for (RMLinks.LiteralEdit productionEdit : productionEdits) {
        String productionAfter = productionEdit.replacement().getAfter();
        if (!edited(productionEdit.replacement().getBefore(), productionAfter).equals(edited)) {
          continue;
        }
        int shared = sharedEnds(after, productionAfter);
        if (shared > mostShared) {
          checked.clear();
          mostShared = shared;
        }
        if (shared == mostShared) {
          checked.add(productionEdit);
        }
      }
      List<Node> testChanges = literalChanges(testEdit);
      for (RMLinks.LiteralEdit productionEdit : checked) {
        LocationInfo location = literalLocation(productionEdit);
        Tree literal = location == null ? null : codeTrees.declarationTree(SrcDst.DST, location);
        Tree statement = literal == null ? null : rmIndex.innermostStatement(SrcDst.DST, location.getFilePath(), literal);
        for (Node productionChange : literalChanges(productionEdit)) {
          for (Node testChange : testChanges) {
            network.addDefUse(productionChange, testChange, statement);
          }
        }
      }
    }
  }

  // What the edit of a literal removes and adds: the text between what the old and the new literal share at their start
  // and at their end
  private static List<String> edited(String before, String after) {
    int start = 0;
    while (start < before.length() && start < after.length() && before.charAt(start) == after.charAt(start)) {
      start++;
    }
    int end = 0;
    while (end < before.length() - start && end < after.length() - start
            && before.charAt(before.length() - 1 - end) == after.charAt(after.length() - 1 - end)) {
      end++;
    }
    return List.of(before.substring(start, before.length() - end), after.substring(start, after.length() - end));
  }

  // The characters two texts share at their start and at their end
  private static int sharedEnds(String text, String other) {
    int start = 0;
    while (start < text.length() && start < other.length() && text.charAt(start) == other.charAt(start)) {
      start++;
    }
    int end = 0;
    while (end < text.length() - start && end < other.length() - start
            && text.charAt(text.length() - 1 - end) == other.charAt(other.length() - 1 - end)) {
      end++;
    }
    return start + end;
  }

  // The new literal of the edit, as RM records the string literals of the statement holding it
  @Nullable
  private static LocationInfo literalLocation(RMLinks.LiteralEdit edit) {
    return edit.mapping().getFragment2().getStringLiterals().stream()
            .filter(literal -> literal.getString().equals(edit.replacement().getAfter()))
            .map(LeafExpression::getLocationInfo).findFirst().orElse(null);
  }

  // The changes of the new revision the new literal of the edit lies in
  private List<Node> literalChanges(RMLinks.LiteralEdit edit) {
    LocationInfo location = literalLocation(edit);
    if (location == null) {
      return List.of();
    }
    return locator.changesAt(location.getFilePath(), SrcDst.DST, location.getStartOffset(), location.getEndOffset());
  }
}
