package gui.webdiff.html;

import java.io.IOException;
import java.io.StringWriter;
import java.io.Writer;
import java.util.ArrayList;
import java.util.List;

import org.apache.commons.text.StringEscapeUtils;

//writes HTML as a stream of elements: div(..) opens an element and _div() closes it, content(..) writes escaped text and closes the open element,
//write(..) writes text, escaped unless told otherwise, and void elements, i.e., input(..), close themselves
public class HtmlCanvas {
	public static final boolean NO_ESCAPE = false;

	protected final Writer out;
	//the end tags of the open elements, the innermost last
	private final List<String> openTagStack = new ArrayList<>();
	private CanvasMacros macros;

	public HtmlCanvas() {
		this(new StringWriter(1024));
	}

	public HtmlCanvas(Writer out) {
		this.out = out;
	}

	public CanvasMacros macros() {
		if(macros == null) {
			macros = new CanvasMacros(this);
		}
		return macros;
	}

	public Writer getOutputWriter() {
		return out;
	}

	public String toHtml() {
		return out.toString();
	}

	/** Text **/

	public HtmlCanvas write(String text) throws IOException {
		return write(text, true);
	}

	public HtmlCanvas write(String text, boolean escape) throws IOException {
		if(text != null) {
			out.write(escape ? StringEscapeUtils.escapeHtml4(text) : text);
		}
		return this;
	}

	public HtmlCanvas write(Integer number) throws IOException {
		if(number != null) {
			out.write(Integer.toString(number));
		}
		return this;
	}

	public HtmlCanvas content(Integer number) throws IOException {
		return write(number).close();
	}

	public HtmlCanvas content(String text) throws IOException {
		return write(text).close();
	}

	public HtmlCanvas content(String text, boolean escape) throws IOException {
		return write(text, escape).close();
	}

	/** Components and conditions **/

	public HtmlCanvas render(Renderable component) throws IOException {
		if(component != null) {
			component.renderOn(this);
		}
		return this;
	}

	public HtmlCanvas render_if(Renderable component, boolean condition) throws IOException {
		return condition ? render(component) : this;
	}

	//what is written up to _if() is kept only if the condition holds
	public HtmlCanvas if_(boolean condition) {
		return condition ? this : new SinkCanvas(this);
	}

	public HtmlCanvas _if() {
		return this;
	}

	/** Elements **/

	protected HtmlCanvas open(String tag, CharactersWriteable attributes) throws IOException {
		out.write('<');
		out.write(tag);
		if(attributes != null) {
			attributes.writeCharsOn(out);
		}
		out.write('>');
		openTagStack.add("</" + tag + ">");
		return this;
	}

	protected HtmlCanvas empty(String tag, CharactersWriteable attributes) throws IOException {
		out.write('<');
		out.write(tag);
		if(attributes != null) {
			attributes.writeCharsOn(out);
		}
		out.write("/>");
		return this;
	}

	//closes the innermost open element
	public HtmlCanvas close() throws IOException {
		if(openTagStack.isEmpty()) {
			throw new IllegalStateException("no open element to close");
		}
		out.write(openTagStack.remove(openTagStack.size() - 1));
		return this;
	}

	protected HtmlCanvas close(String tag) throws IOException {
		String endTag = "</" + tag + ">";
		if(openTagStack.isEmpty() || !openTagStack.get(openTagStack.size() - 1).equals(endTag)) {
			throw new IllegalStateException("closing " + endTag + " but the open elements are " + openTagStack);
		}
		return close();
	}

	HtmlCanvas cdata() throws IOException {
		out.write("/*<![CDATA[*/");
		openTagStack.add("/*]]>*/");
		return this;
	}

	HtmlCanvas _cdata() throws IOException {
		if(openTagStack.isEmpty() || !openTagStack.get(openTagStack.size() - 1).equals("/*]]>*/")) {
			throw new IllegalStateException("closing CDATA but the open elements are " + openTagStack);
		}
		return close();
	}

	public HtmlCanvas a() throws IOException { return open("a", null); }
	public HtmlCanvas a(CharactersWriteable attributes) throws IOException { return open("a", attributes); }
	public HtmlCanvas _a() throws IOException { return close("a"); }
	public HtmlCanvas body() throws IOException { return open("body", null); }
	public HtmlCanvas body(CharactersWriteable attributes) throws IOException { return open("body", attributes); }
	public HtmlCanvas _body() throws IOException { return close("body"); }
	public HtmlCanvas button() throws IOException { return open("button", null); }
	public HtmlCanvas button(CharactersWriteable attributes) throws IOException { return open("button", attributes); }
	public HtmlCanvas _button() throws IOException { return close("button"); }
	public HtmlCanvas details() throws IOException { return open("details", null); }
	public HtmlCanvas details(CharactersWriteable attributes) throws IOException { return open("details", attributes); }
	public HtmlCanvas _details() throws IOException { return close("details"); }
	public HtmlCanvas div() throws IOException { return open("div", null); }
	public HtmlCanvas div(CharactersWriteable attributes) throws IOException { return open("div", attributes); }
	public HtmlCanvas _div() throws IOException { return close("div"); }
	public HtmlCanvas h4() throws IOException { return open("h4", null); }
	public HtmlCanvas h4(CharactersWriteable attributes) throws IOException { return open("h4", attributes); }
	public HtmlCanvas _h4() throws IOException { return close("h4"); }
	public HtmlCanvas h5() throws IOException { return open("h5", null); }
	public HtmlCanvas h5(CharactersWriteable attributes) throws IOException { return open("h5", attributes); }
	public HtmlCanvas _h5() throws IOException { return close("h5"); }
	public HtmlCanvas h6() throws IOException { return open("h6", null); }
	public HtmlCanvas h6(CharactersWriteable attributes) throws IOException { return open("h6", attributes); }
	public HtmlCanvas _h6() throws IOException { return close("h6"); }
	public HtmlCanvas head() throws IOException { return open("head", null); }
	public HtmlCanvas head(CharactersWriteable attributes) throws IOException { return open("head", attributes); }
	public HtmlCanvas _head() throws IOException { return close("head"); }
	public HtmlCanvas html() throws IOException { return open("html", null); }
	public HtmlCanvas html(CharactersWriteable attributes) throws IOException { return open("html", attributes); }
	public HtmlCanvas _html() throws IOException { return close("html"); }
	public HtmlCanvas label() throws IOException { return open("label", null); }
	public HtmlCanvas label(CharactersWriteable attributes) throws IOException { return open("label", attributes); }
	public HtmlCanvas _label() throws IOException { return close("label"); }
	public HtmlCanvas li() throws IOException { return open("li", null); }
	public HtmlCanvas li(CharactersWriteable attributes) throws IOException { return open("li", attributes); }
	public HtmlCanvas _li() throws IOException { return close("li"); }
	public HtmlCanvas ol() throws IOException { return open("ol", null); }
	public HtmlCanvas ol(CharactersWriteable attributes) throws IOException { return open("ol", attributes); }
	public HtmlCanvas _ol() throws IOException { return close("ol"); }
	public HtmlCanvas pre() throws IOException { return open("pre", null); }
	public HtmlCanvas pre(CharactersWriteable attributes) throws IOException { return open("pre", attributes); }
	public HtmlCanvas _pre() throws IOException { return close("pre"); }
	public HtmlCanvas script() throws IOException { return open("script", null); }
	public HtmlCanvas script(CharactersWriteable attributes) throws IOException { return open("script", attributes); }
	public HtmlCanvas _script() throws IOException { return close("script"); }
	public HtmlCanvas span() throws IOException { return open("span", null); }
	public HtmlCanvas span(CharactersWriteable attributes) throws IOException { return open("span", attributes); }
	public HtmlCanvas _span() throws IOException { return close("span"); }
	public HtmlCanvas strong() throws IOException { return open("strong", null); }
	public HtmlCanvas strong(CharactersWriteable attributes) throws IOException { return open("strong", attributes); }
	public HtmlCanvas _strong() throws IOException { return close("strong"); }
	public HtmlCanvas style() throws IOException { return open("style", null); }
	public HtmlCanvas style(CharactersWriteable attributes) throws IOException { return open("style", attributes); }
	public HtmlCanvas _style() throws IOException { return close("style"); }
	public HtmlCanvas summary() throws IOException { return open("summary", null); }
	public HtmlCanvas summary(CharactersWriteable attributes) throws IOException { return open("summary", attributes); }
	public HtmlCanvas _summary() throws IOException { return close("summary"); }
	public HtmlCanvas table() throws IOException { return open("table", null); }
	public HtmlCanvas table(CharactersWriteable attributes) throws IOException { return open("table", attributes); }
	public HtmlCanvas _table() throws IOException { return close("table"); }
	public HtmlCanvas tbody() throws IOException { return open("tbody", null); }
	public HtmlCanvas tbody(CharactersWriteable attributes) throws IOException { return open("tbody", attributes); }
	public HtmlCanvas _tbody() throws IOException { return close("tbody"); }
	public HtmlCanvas td() throws IOException { return open("td", null); }
	public HtmlCanvas td(CharactersWriteable attributes) throws IOException { return open("td", attributes); }
	public HtmlCanvas _td() throws IOException { return close("td"); }
	public HtmlCanvas title() throws IOException { return open("title", null); }
	public HtmlCanvas title(CharactersWriteable attributes) throws IOException { return open("title", attributes); }
	public HtmlCanvas _title() throws IOException { return close("title"); }
	public HtmlCanvas tr() throws IOException { return open("tr", null); }
	public HtmlCanvas tr(CharactersWriteable attributes) throws IOException { return open("tr", attributes); }
	public HtmlCanvas _tr() throws IOException { return close("tr"); }
	public HtmlCanvas ul() throws IOException { return open("ul", null); }
	public HtmlCanvas ul(CharactersWriteable attributes) throws IOException { return open("ul", attributes); }
	public HtmlCanvas _ul() throws IOException { return close("ul"); }

	public HtmlCanvas img(CharactersWriteable attributes) throws IOException { return empty("img", attributes); }
	public HtmlCanvas input(CharactersWriteable attributes) throws IOException { return empty("input", attributes); }
	public HtmlCanvas link(CharactersWriteable attributes) throws IOException { return empty("link", attributes); }
	public HtmlCanvas meta(CharactersWriteable attributes) throws IOException { return empty("meta", attributes); }

	//a canvas whose output is dropped, from if_(false) to its _if(), which returns the canvas it was made from
	private static class SinkCanvas extends HtmlCanvas {
		private final HtmlCanvas parent;

		SinkCanvas(HtmlCanvas parent) {
			this.parent = parent;
		}

		@Override
		public HtmlCanvas render(Renderable component) {
			return this;
		}

		@Override
		public HtmlCanvas _if() {
			return parent;
		}
	}
}
