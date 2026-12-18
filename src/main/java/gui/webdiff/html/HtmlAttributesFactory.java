package gui.webdiff.html;

//the attributes of an element starting with one attribute, i.e., div(class_("row").id("x"))
public final class HtmlAttributesFactory {
	public static final boolean ESCAPE_CHARS = true;
	public static final boolean NO_ESCAPE = false;

	private HtmlAttributesFactory() {}

	public static HtmlAttributes add(String key, String value) { return new HtmlAttributes().add(key, value); }
	public static HtmlAttributes add(String key, String value, boolean escape) { return new HtmlAttributes().add(key, value, escape); }
	public static HtmlAttributes class_(String value) { return new HtmlAttributes().class_(value); }
	public static HtmlAttributes id(String value) { return new HtmlAttributes().id(value); }
	public static HtmlAttributes style(String value) { return new HtmlAttributes().style(value); }
	public static HtmlAttributes href(String value) { return new HtmlAttributes().href(value); }
	public static HtmlAttributes src(String value) { return new HtmlAttributes().src(value); }
	public static HtmlAttributes title(String value) { return new HtmlAttributes().title(value); }
	public static HtmlAttributes type(String value) { return new HtmlAttributes().type(value); }
	public static HtmlAttributes name(String value) { return new HtmlAttributes().name(value); }
	public static HtmlAttributes charset(String value) { return new HtmlAttributes().charset(value); }
	public static HtmlAttributes lang(String value) { return new HtmlAttributes().lang(value); }
}
