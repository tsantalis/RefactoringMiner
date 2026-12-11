package org.refactoringminer.test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.refactoringminer.api.Refactoring;
import org.refactoringminer.api.RefactoringHandler;
import org.refactoringminer.rm1.GitHistoryRefactoringMinerImpl;

import gr.uom.java.xmi.UMLModel;

//a class existing in both versions is renamed to an added class (or a removed class is renamed to it) only with the members it loses (or gains),
//not with the members it keeps (issue #1257)
public class TestRenameFromClassWithSameName {
	private static final String REPOS = System.getProperty("user.dir") + "/src/test/resources/oracle/commits";

	private static final String ALWAYS_BE_CASTING_BEFORE = """
			class AlwaysBeCasting extends CoreAlwaysBeCasting {
			  get suggestionThresholds() {
			    return {
			      actual: this.downtimePercentage,
			      isGreaterThan: {
			        minor: 0.1,
			        average: 0.15,
			        major: 0.2,
			      },
			      style: 'percentage',
			    };
			  }

			  suggestions(when) {
			    when(this.suggestionThresholds).addSuggestion((suggest, actual, recommended) => {
			      return suggest('Your downtime can be improved.')
			        .actual(`${formatPercentage(actual)}% downtime`)
			        .recommended(`<${formatPercentage(recommended)}% is recommended`);
			    });
			  }

			  statisticOrder = STATISTIC_ORDER.CORE(6);
			}
			""";
	private static final String ALWAYS_BE_CASTING_AFTER = """
			class AlwaysBeCasting extends CoreAlwaysBeCasting {
			  get suggestionThresholds() {
			    return {
			      actual: this.downtimePercentage,
			      isGreaterThan: {
			        minor: 0.1,
			        average: 0.15,
			        major: 0.2,
			      },
			      style: 'percentage',
			    };
			  }

			  suggestions(when) {
			    when(this.suggestionThresholds).addSuggestion((suggest, actual, recommended) => {
			      return suggest('Your downtime can be improved.')
			        .actual(`${formatPercentage(actual)}% downtime`)
			        .recommended(`<${formatPercentage(recommended)}% is recommended`);
			    });
			  }
			}
			""";
	private static final String MOONFIRE = """
			class Moonfire extends Analyzer {
			  statistic() {
			    const uptime = this.enemies.getBuffUptime(SPELLS.MOONFIRE.id) / this.owner.fightDuration;
			    return formatPercentage(uptime);
			  }
			}
			""";
	private static final String MOONFIRE_UPTIME = """
			class MoonfireUptime extends Analyzer {
			  get suggestionThresholds() {
			    const uptime = this.enemies.getBuffUptime(SPELLS.MOONFIRE.id) / this.owner.fightDuration;
			    return {
			      actual: uptime,
			      isLessThan: {
			        minor: 0.95,
			        average: 0.9,
			        major: 0.8,
			      },
			      style: 'percentage',
			    };
			  }

			  suggestions(when) {
			    when(this.suggestionThresholds).addSuggestion((suggest, actual, recommended) => {
			      return suggest('Your Moonfire uptime can be improved.')
			        .actual(`${formatPercentage(actual)}% uptime`)
			        .recommended(`>${formatPercentage(recommended)}% is recommended`);
			    });
			  }

			  statistic() {
			    const uptime = this.enemies.getBuffUptime(SPELLS.MOONFIRE.id) / this.owner.fightDuration;
			    return formatPercentage(uptime);
			  }

			  statisticOrder = STATISTIC_ORDER.CORE(4);
			}
			""";

	//AlwaysBeCasting keeps suggestionThresholds and suggestions, which it shares with MoonfireUptime, and loses only statisticOrder,
	//so the removed Moonfire is the class renamed to MoonfireUptime
	@Test
	public void testClassKeepingTheSharedMembersIsNotRenamed() throws Exception {
		UMLModel before = GitHistoryRefactoringMinerImpl.createModel(Map.of(
				"src/shadow/AlwaysBeCasting.js", ALWAYS_BE_CASTING_BEFORE,
				"src/spells/Moonfire.js", MOONFIRE), Set.of("src", "src/shadow", "src/spells"));
		UMLModel after = GitHistoryRefactoringMinerImpl.createModel(Map.of(
				"src/shadow/AlwaysBeCasting.js", ALWAYS_BE_CASTING_AFTER,
				"src/features/MoonfireUptime.js", MOONFIRE_UPTIME), Set.of("src", "src/shadow", "src/features"));
		List<String> refactorings = new ArrayList<>();
		for(Refactoring refactoring : before.diff(after).getRefactorings()) {
			refactorings.add(refactoring.toString());
		}
		assertTrue(refactorings.contains("Move And Rename Class\tMoonfire.Moonfire moved and renamed to MoonfireUptime.MoonfireUptime"), refactorings.toString());
		assertFalse(refactorings.stream().anyMatch(r -> r.contains("AlwaysBeCasting.AlwaysBeCasting moved and renamed")), refactorings.toString());
	}

	//https://github.com/dit/dit/commit/5b8629a6899fe014895367c35d85cfca785e3b88
	//npdist.Distribution became npscalardist.ScalarDistribution and npjdist.JointDistribution took its place as npdist.Distribution,
	//the case betterMatchThanCounterpart was added for
	@Test
	public void testClassRenamedWhileAnotherClassTakesItsName() {
		List<String> refactorings = detect("https://github.com/dit/dit.git", "5b8629a6899fe014895367c35d85cfca785e3b88");
		assertTrue(refactorings.contains("Move And Rename Class\tnpdist.Distribution moved and renamed to npscalardist.ScalarDistribution"), refactorings.toString());
		assertTrue(refactorings.contains("Move And Rename Class\tnpjdist.JointDistribution moved and renamed to npdist.Distribution"), refactorings.toString());
	}

	private static List<String> detect(String cloneURL, String commitId) {
		List<String> refactorings = new ArrayList<>();
		new GitHistoryRefactoringMinerImpl().detectAtCommitWithGitHubAPI(cloneURL, commitId, new File(REPOS), new RefactoringHandler() {
			@Override
			public void handle(String commitId, List<Refactoring> refactoringsAtRevision) {
				for(Refactoring refactoring : refactoringsAtRevision) {
					refactorings.add(refactoring.toString());
				}
			}
		});
		return refactorings;
	}
}
