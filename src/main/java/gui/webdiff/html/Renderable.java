package gui.webdiff.html;

import java.io.IOException;

//a component that writes its HTML on a canvas
public interface Renderable {
	void renderOn(HtmlCanvas html) throws IOException;
}
