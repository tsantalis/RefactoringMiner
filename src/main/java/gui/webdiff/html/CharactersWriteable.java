package gui.webdiff.html;

import java.io.IOException;
import java.io.Writer;

//the attributes of an element, written after its name, i.e., HtmlAttributes or w -> w.write(" rel=\"icon\"")
@FunctionalInterface
public interface CharactersWriteable {
	void writeCharsOn(Writer writer) throws IOException;
}
