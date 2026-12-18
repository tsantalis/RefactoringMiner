package gui.webdiff.html;

import static gui.webdiff.html.HtmlAttributesFactory.type;

import java.io.IOException;

//the elements a page writes often: its scripts and stylesheets
public class CanvasMacros {
	private final HtmlCanvas canvas;

	CanvasMacros(HtmlCanvas canvas) {
		this.canvas = canvas;
	}

	//an inline script, written as it is in a CDATA section
	public HtmlCanvas script(String code) throws IOException {
		return canvas.script(type("text/javascript")).cdata().write(code, false)._cdata()._script();
	}

	public HtmlCanvas javascript(String src) throws IOException {
		return canvas.script(type("text/javascript").src(src))._script();
	}

	public HtmlCanvas stylesheet(String href) throws IOException {
		return canvas.link(type("text/css").href(href).rel("stylesheet"));
	}
}
