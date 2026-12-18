package gui.webdiff.html;

import java.io.IOException;

//the document type declaration written before the html element
public enum DocType implements Renderable {
	HTML5("<!DOCTYPE html>");

	private final String declaration;

	DocType(String declaration) {
		this.declaration = declaration;
	}

	public void renderOn(HtmlCanvas html) throws IOException {
		html.write(declaration, false);
	}
}
