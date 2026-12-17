package gr.uom.java.xmi;

/**
 * The roles of the collection pipeline calls that replace loops (Java streams, C# LINQ).
 * {@link Constants#isStreamOperation(String, StreamOperation)} gives the call names of each role per language.
 */
public enum StreamOperation {
	STREAM, FOR_EACH, FILTER, MAP, FLAT_MAP, COLLECT, REMOVE_IF, IF_PRESENT, IF_PRESENT_OR_ELSE, ITERATOR, NEXT
}
