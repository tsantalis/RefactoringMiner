package org.refactoringminer.util;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.eclipse.jgit.attributes.Attribute;
import org.eclipse.jgit.attributes.AttributesNode;
import org.eclipse.jgit.attributes.AttributesRule;
import org.eclipse.jgit.lib.ObjectReader;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.treewalk.TreeWalk;

/**
 * The files a repository marks as generated or vendored in its .gitattributes files at a commit, i.e.,
 * packages/mui-icons-material/lib/** linguist-generated in material-ui, as GitHub Linguist honors them (issue #1268).
 * Refactorings in such files do not reflect developer activity, and generated files can be very large.
 */
public class LinguistAttributes {
	private static final String GITATTRIBUTES = ".gitattributes";
	private static final String GENERATED = "linguist-generated";
	private static final String VENDORED = "linguist-vendored";
	private final Repository repository;
	private final RevCommit commit;
	//the rules of the .gitattributes file of each directory ("" for the root), null when the directory has none
	private final Map<String, List<AttributesRule>> rulesPerDirectory = new HashMap<>();

	public LinguistAttributes(Repository repository, RevCommit commit) {
		this.repository = repository;
		this.commit = commit;
	}

	public void removeGeneratedOrVendored(Collection<String> filePaths) {
		filePaths.removeIf(this::isGeneratedOrVendored);
	}

	public boolean isGeneratedOrVendored(String filePath) {
		Boolean generated = null, vendored = null;
		//a deeper .gitattributes file overrides a shallower one, and a later rule of a file overrides an earlier one
		String directory = "";
		while(true) {
			String relativePath = directory.isEmpty() ? filePath : filePath.substring(directory.length() + 1);
			List<AttributesRule> rules = rules(directory);
			if(rules != null) {
				for(AttributesRule rule : rules) {
					if(rule.isMatch(relativePath, false)) {
						for(Attribute attribute : rule.getAttributes()) {
							if(attribute.getKey().equals(GENERATED)) {
								generated = isSet(attribute);
							}
							else if(attribute.getKey().equals(VENDORED)) {
								vendored = isSet(attribute);
							}
						}
					}
				}
			}
			int next = relativePath.indexOf('/');
			if(next == -1) {
				break;
			}
			directory = directory.isEmpty() ? relativePath.substring(0, next) : directory + "/" + relativePath.substring(0, next);
		}
		return Boolean.TRUE.equals(generated) || Boolean.TRUE.equals(vendored);
	}

	//linguist-generated, linguist-generated=true and linguist-generated=1 set it; -linguist-generated, !linguist-generated and linguist-generated=false unset it
	private static Boolean isSet(Attribute attribute) {
		switch(attribute.getState()) {
			case SET: return true;
			case CUSTOM: return attribute.getValue().equalsIgnoreCase("true") || attribute.getValue().equals("1");
			case UNSET:
			case UNSPECIFIED:
			default: return false;
		}
	}

	private List<AttributesRule> rules(String directory) {
		if(rulesPerDirectory.containsKey(directory)) {
			return rulesPerDirectory.get(directory);
		}
		List<AttributesRule> rules = null;
		String path = directory.isEmpty() ? GITATTRIBUTES : directory + "/" + GITATTRIBUTES;
		try (ObjectReader reader = repository.newObjectReader();
				TreeWalk treeWalk = TreeWalk.forPath(reader, path, commit.getTree())) {
			if(treeWalk != null) {
				AttributesNode node = new AttributesNode();
				node.parse(reader.open(treeWalk.getObjectId(0)).openStream());
				rules = new ArrayList<>(node.getRules());
			}
		}
		catch(IOException e) {
			//an unreadable .gitattributes file marks nothing
		}
		rulesPerDirectory.put(directory, rules);
		return rules;
	}
}
