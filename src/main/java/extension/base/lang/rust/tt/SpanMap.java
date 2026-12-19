package extension.base.lang.rust.tt;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Maps the offsets of a text, i.e., the text of a macro expansion, to the spans of the token trees it comes from: an entry
 * is the end offset of a range and its span, and the ranges follow each other from offset 0. Ported from rust-analyzer
 * crates/span/src/map.rs (MIT OR Apache-2.0); the offsets are UTF-16 offsets.
 */
public final class SpanMap {
	/** A range of a text, from start to end, and its hygiene context. */
	public record RangeWithContext(int start, int end, SyntaxContext ctx) {
	}

	private record Entry(int end, Span span) {
	}

	private final List<Entry> spans = new ArrayList<>();
	/** The index of the matched arm of a declarative macro on a successful expansion, -1 if none. */
	public int matchedArm = -1;

	public static SpanMap empty() {
		return new SpanMap();
	}

	/** Checks that the offsets are in order. */
	public void finish() {
		for(int i = 1; i < spans.size(); i++) {
			if(spans.get(i - 1).end >= spans.get(i).end) {
				throw new IllegalStateException("spans are not in order");
			}
		}
	}

	/** Adds the span of the range from the end of the last range to the offset. */
	public void push(int offset, Span span) {
		if(!spans.isEmpty() && spans.get(spans.size() - 1).end >= offset) {
			throw new IllegalArgumentException("last_offset(" + spans.get(spans.size() - 1).end + ") must be smaller than offset(" + offset + ")");
		}
		spans.add(new Entry(offset, span));
	}

	/** The ranges whose span is the span, the context aside. */
	public List<RangeWithContext> rangesWithSpanExact(Span span) {
		List<RangeWithContext> result = new ArrayList<>();
		for(int i = 0; i < spans.size(); i++) {
			Entry entry = spans.get(i);
			if(entry.span.eqIgnoringCtx(span)) {
				result.add(new RangeWithContext(i == 0 ? 0 : spans.get(i - 1).end, entry.end, entry.span.ctx()));
			}
		}
		return result;
	}

	/** The ranges whose span contains the span. */
	public List<RangeWithContext> rangesWithSpan(Span span) {
		List<RangeWithContext> result = new ArrayList<>();
		for(int i = 0; i < spans.size(); i++) {
			Entry entry = spans.get(i);
			Span s = entry.span;
			if(s.anchor().equals(span.anchor()) && s.start() <= span.start() && span.end() <= s.end()) {
				result.add(new RangeWithContext(i == 0 ? 0 : spans.get(i - 1).end, entry.end, s.ctx()));
			}
		}
		return result;
	}

	/** The index of the first entry whose end is greater than the offset (partition_point of end <= offset). */
	private int partitionPoint(int from, int offset) {
		int low = from, high = spans.size();
		while(low < high) {
			int mid = (low + high) >>> 1;
			if(spans.get(mid).end <= offset) {
				low = mid + 1;
			}
			else {
				high = mid;
			}
		}
		return low;
	}

	/** The span at the offset. */
	public Span spanAt(int offset) {
		return spans.get(partitionPoint(0, offset)).span;
	}

	/** The spans of the offsets of the range [start, end]. */
	public List<Span> spansForRange(int start, int end) {
		int startEntry = partitionPoint(0, start);
		int endEntry = partitionPoint(startEntry, end);
		List<Span> result = new ArrayList<>();
		for(int i = startEntry; i < endEntry; i++) {
			result.add(spans.get(i).span);
		}
		return result;
	}

	/** The end offsets with their spans. */
	public List<Span> spans() {
		List<Span> result = new ArrayList<>();
		for(Entry entry : spans) {
			result.add(entry.span);
		}
		return result;
	}

	public List<Integer> offsets() {
		List<Integer> result = new ArrayList<>();
		for(Entry entry : spans) {
			result.add(entry.end);
		}
		return result;
	}

	/**
	 * Inserts the other map at the range [otherStart, otherEnd) of this map, which it replaces; the text of the other map has the
	 * length otherSize.
	 */
	public void merge(int otherStart, int otherEnd, int otherSize, SpanMap other) {
		List<Entry> kept = new ArrayList<>();
		for(Entry entry : spans) {
			if(otherStart < entry.end && entry.end <= otherEnd) {
				continue;
			}
			if(entry.end > otherEnd) {
				kept.add(new Entry(entry.end + otherSize - (otherEnd - otherStart), entry.span));
			}
			else {
				kept.add(entry);
			}
		}
		for(Entry entry : other.spans) {
			kept.add(new Entry(entry.end + otherStart, entry.span));
		}
		kept.sort(Comparator.comparingInt(Entry::end));
		spans.clear();
		spans.addAll(kept);
		matchedArm = -1;
	}
}
