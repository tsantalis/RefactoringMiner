package extension.base.lang.python;

import java.util.ArrayList;
import java.util.List;

import org.antlr.v4.runtime.ANTLRErrorListener;
import org.antlr.v4.runtime.BailErrorStrategy;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.DefaultErrorStrategy;
import org.antlr.v4.runtime.atn.PredictionMode;
import org.antlr.v4.runtime.misc.ParseCancellationException;

//two-stage parsing of a Python file: SLL prediction, which ANTLR caches, and a full LL reparse only when SLL fails,
//as the grammar's overlapping argument sequences make most LL fallbacks end in ambiguities that LL resolves as SLL does,
//so a file that parses with SLL gets the tree of an LL parse, and a file with syntax errors gets the LL parse and its error reports
public class PythonParsing {

	public static PythonParser.File_inputContext fileInput(PythonParser parser, CommonTokenStream tokens) {
		List<ANTLRErrorListener> listeners = new ArrayList<>(parser.getErrorListeners());
		parser.removeErrorListeners();
		parser.getInterpreter().setPredictionMode(PredictionMode.SLL);
		parser.setErrorHandler(new BailErrorStrategy());
		try {
			return parser.file_input();
		}
		catch(ParseCancellationException e) {
			tokens.seek(0);
			parser.reset();
			parser.setErrorHandler(new DefaultErrorStrategy());
			parser.getInterpreter().setPredictionMode(PredictionMode.LL);
			for(ANTLRErrorListener listener : listeners) {
				parser.addErrorListener(listener);
			}
			return parser.file_input();
		}
		finally {
			parser.removeErrorListeners();
			for(ANTLRErrorListener listener : listeners) {
				parser.addErrorListener(listener);
			}
			parser.setErrorHandler(new DefaultErrorStrategy());
			parser.getInterpreter().setPredictionMode(PredictionMode.LL);
		}
	}
}
