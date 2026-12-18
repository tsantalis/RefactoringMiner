package gui.webdiff.html;

import java.io.IOException;
import java.io.Writer;

//the attributes of an element, written as  key="value" in the order they are added; a null value adds nothing
public class HtmlAttributes implements CharactersWriteable {
	private final StringBuilder out = new StringBuilder(64);

	public HtmlAttributes add(String key, String value) {
		return add(key, value, true);
	}

	//the value with its quotes, apostrophes, angle brackets and ampersands escaped, or as it is
	public HtmlAttributes add(String key, String value, boolean escape) {
		if(value == null) {
			return this;
		}
		out.append(' ').append(key).append('=').append('"');
		if(escape) {
			for(int i = 0; i < value.length(); i++) {
				char c = value.charAt(i);
				switch(c) {
					case '"' -> out.append("&quot;");
					case '\'' -> out.append("&#39;");
					case '<' -> out.append("&lt;");
					case '>' -> out.append("&gt;");
					case '&' -> out.append("&amp;");
					default -> out.append(c);
				}
			}
		}
		else {
			out.append(value);
		}
		out.append('"');
		return this;
	}

	//a number, written without quotes
	public HtmlAttributes add(String key, Integer value) {
		if(value == null) {
			return this;
		}
		out.append(' ').append(key).append('=').append(value);
		return this;
	}

	public HtmlAttributes class_(String value) { return add("class", value); }
	public HtmlAttributes id(String value) { return add("id", value); }
	public HtmlAttributes style(String value) { return add("style", value); }
	public HtmlAttributes href(String value) { return add("href", value); }
	public HtmlAttributes src(String value) { return add("src", value); }
	public HtmlAttributes rel(String value) { return add("rel", value); }
	public HtmlAttributes type(String value) { return add("type", value); }
	public HtmlAttributes name(String value) { return add("name", value); }
	public HtmlAttributes value(String value) { return add("value", value); }
	public HtmlAttributes value(Integer value) { return add("value", value); }
	public HtmlAttributes width(Integer value) { return add("width", value); }
	public HtmlAttributes height(Integer value) { return add("height", value); }
	public HtmlAttributes content(String value) { return add("content", value); }
	public HtmlAttributes charset(String value) { return add("charset", value); }
	public HtmlAttributes lang(String value) { return add("lang", value); }
	public HtmlAttributes target(String value) { return add("target", value); }
	public HtmlAttributes for_(String value) { return add("for", value); }
	public HtmlAttributes checked(String value) { return add("checked", value); }
	public HtmlAttributes title(String value) { return add("title", value); }
	public HtmlAttributes role(String value) { return add("role", value, false); }
	public HtmlAttributes data(String extension, String value) { return add("data-" + extension, value); }
	public HtmlAttributes data(String extension, Integer value) { return add("data-" + extension, value); }

	//a script, written as it is
	public HtmlAttributes onClick(String script) { return add("onclick", script, false); }

	public void writeCharsOn(Writer writer) throws IOException {
		writer.append(out);
	}

	public String toHtml() {
		return out.toString();
	}
}
