package extension.base.lang.rust.mbe;

/** A value with the first error met in making it, null if none. Ported from rust-analyzer's ValueResult (MIT OR Apache-2.0). */
public record ExpandResult<T>(T value, ExpandError err) {
	public static <T> ExpandResult<T> ok(T value) {
		return new ExpandResult<>(value, null);
	}
}
