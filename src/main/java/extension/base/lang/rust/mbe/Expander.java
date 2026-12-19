package extension.base.lang.rust.mbe;

import java.util.List;
import java.util.function.UnaryOperator;

import extension.base.lang.rust.tt.DelimSpan;
import extension.base.lang.rust.tt.Span;
import extension.base.lang.rust.tt.TopSubtree;

/**
 * The expansion of a call of a declarative macro with its rules: the first rule that matches and transcribes without error, or
 * else the rule that matched the most tokens. Ported from rust-analyzer crates/mbe/src/expander.rs (MIT OR Apache-2.0).
 */
final class Expander {
	private Expander() {
	}

	/** The output, and the index of the matched rule (null if none). */
	record Expansion(TopSubtree tt, Integer matchedArm) {
	}

	static ExpandResult<Expansion> expandRules(List<DeclarativeMacro.Rule> rules, TopSubtree input, UnaryOperator<Span> marker, MacroCallStyle callStyle,
			Span callSite) {
		Matcher.Match best = null;
		DeclarativeMacro.Rule bestRule = null;
		int bestIndex = -1;
		for(int idx = 0; idx < rules.size(); idx++) {
			DeclarativeMacro.Rule rule = rules.get(idx);
			//skip the rules of another call style (fn-like, attr or derive)
			if(callStyle != rule.style()) {
				continue;
			}
			Matcher.Match newMatch = Matcher.match(rule.lhs(), input);
			if(newMatch.err == null) {
				//a rule that applies without errors; the transcription must succeed too (test_repeat_bad_var)
				ExpandResult<TopSubtree> transcribed = Transcriber.transcribe(rule.rhs(), newMatch.bindings, marker, callSite);
				if(transcribed.err() == null) {
					return ExpandResult.ok(new Expansion(transcribed.value(), idx));
				}
			}
			//the rule that matched more tokens, or bound more variables
			if(best == null || newMatch.unmatchedTts < best.unmatchedTts || (newMatch.unmatchedTts == best.unmatchedTts && newMatch.boundCount > best.boundCount)) {
				best = newMatch;
				bestRule = rule;
				bestIndex = idx;
			}
		}
		if(best != null) {
			//no match without errors
			ExpandResult<TopSubtree> transcribed = Transcriber.transcribe(bestRule.rhs(), best.bindings, marker, callSite);
			return new ExpandResult<>(new Expansion(transcribed.value(), bestIndex), best.err != null ? best.err : transcribed.err());
		}
		return new ExpandResult<>(new Expansion(TopSubtree.empty(DelimSpan.fromSingle(callSite)), null), ExpandError.of(callSite, ExpandError.Kind.NO_MATCHING_RULE));
	}
}
