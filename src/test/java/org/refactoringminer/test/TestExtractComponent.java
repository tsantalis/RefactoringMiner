package org.refactoringminer.test;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.refactoringminer.api.Refactoring;
import org.refactoringminer.api.RefactoringHandler;
import org.refactoringminer.rm1.GitHistoryRefactoringMinerImpl;

import gr.uom.java.xmi.VariableDeclarationContainer;
import gr.uom.java.xmi.decomposition.JsxElement;
import gr.uom.java.xmi.decomposition.LeafMapping;
import gr.uom.java.xmi.decomposition.UMLOperationBodyMapper;
import gr.uom.java.xmi.decomposition.replacement.JsxElementReplacement;
import gr.uom.java.xmi.diff.ExtractOperationRefactoring;
import gr.uom.java.xmi.diff.JsxElementDiff;
import gr.uom.java.xmi.diff.UMLClassDiff;
import gr.uom.java.xmi.diff.UMLModelDiff;

//the element of an extracted component is the call of the component with named arguments
public class TestExtractComponent {
	private static final String BEFORE = """
			export function Profile({ user, onEdit, onRemove }: ProfileProps) {
			  return (
			    <View style={styles.page}>
			      <Header title={user.name} />
			      <View style={styles.row}>
			        <Icon name="edit" size={16} color="gray" />
			        <Text style={styles.label}>Edit</Text>
			        <Button onPress={() => onEdit(user.id)} disabled={false} />
			      </View>
			      <View style={styles.row}>
			        <Icon name="trash" size={16} color="gray" />
			        <Text style={styles.label}>Remove</Text>
			        <Button onPress={() => onRemove(user.id)} disabled={false} />
			      </View>
			    </View>
			  );
			}
			""";
	private static final String AFTER = """
			export function Profile({ user, onEdit, onRemove }: ProfileProps) {
			  return (
			    <View style={styles.page}>
			      <Header title={user.name} />
			      <ActionRow icon="edit" label="Edit" onPress={() => onEdit(user.id)} />
			      <ActionRow icon="trash" label="Remove" onPress={() => onRemove(user.id)} />
			    </View>
			  );
			}
			""";
	private static final String ROW = """
			    <View style={styles.row}>
			      <Icon name={icon} size={16} color="gray" />
			      <Text style={styles.label}>{label}</Text>
			      <Button onPress={onPress} disabled={false} />
			    </View>
			""";

	//one Extract Method for each of the duplicated elements, whatever way the component is declared
	@ParameterizedTest
	@ValueSource(strings = {
			"function ActionRow({ icon, label, onPress }: ActionRowProps) {\n  return (\n%s  );\n}\n",
			"const ActionRow = ({ icon, label, onPress }: ActionRowProps) => {\n  return (\n%s  );\n};\n",
			"const ActionRow = ({ icon, label, onPress }: ActionRowProps) => (\n%s);\n",
			"const ActionRow = React.memo(function ActionRow({ icon, label, onPress }: ActionRowProps) {\n  return (\n%s  );\n});\n",
			"const ActionRow = memo(({ icon, label, onPress }: ActionRowProps) => {\n  return (\n%s  );\n});\n"
	})
	public void testDuplicatedElements(String component) throws Exception {
		assertEquals(List.of("ActionRow <- Profile L5 R5", "ActionRow <- Profile L10 R6"),
				extractions(Map.of("src/Profile.tsx", BEFORE), Map.of("src/Profile.tsx", component.formatted(ROW) + AFTER)));
	}

	@Test
	public void testComponentInNewFile() throws Exception {
		assertEquals(List.of("ActionRow <- Profile L5 R5", "ActionRow <- Profile L10 R6"), extractions(Map.of("src/Profile.tsx", BEFORE),
				Map.of("src/Profile.tsx", "import { ActionRow } from './ActionRow';\n" + AFTER,
						"src/ActionRow.tsx", "export function ActionRow({ icon, label, onPress }: ActionRowProps) {\n  return (\n" + ROW + "  );\n}\n")));
	}

	@Test
	public void testElementInCallbackWithDefaultValue() throws Exception {
		String before = """
				export function List({ items }: ListProps) {
				  return (
				    <Scroll>
				      {items.map((item) => (
				        <Card key={item.id} elevation={2}>
				          <Text style={styles.title}>{item.title}</Text>
				          <Text style={styles.detail}>{item.detail}</Text>
				        </Card>
				      ))}
				    </Scroll>
				  );
				}
				""";
		String after = """
				function ItemCard({ item, elevation = 2 }: ItemCardProps) {
				  return (
				    <Card elevation={elevation}>
				      <Text style={styles.title}>{item.title}</Text>
				      <Text style={styles.detail}>{item.detail}</Text>
				    </Card>
				  );
				}
				export function List({ items }: ListProps) {
				  return (
				    <Scroll>
				      {items.map((item) => <ItemCard key={item.id} item={item} />)}
				    </Scroll>
				  );
				}
				""";
		assertEquals(List.of("ItemCard <- List L5 R4"), extractions(Map.of("src/List.tsx", before), Map.of("src/List.tsx", after)));
	}

	//the children did not move to the component, as the caller passes them to it, so the returned element is mapped in both the component and the caller
	@Test
	public void testChildrenPassedToComponent() throws Exception {
		String before = """
				export function About() {
				  return (
				    <View style={styles.page}>
				      <Icon name="back" size={24} color="gray" />
				      <Text style={styles.title}>About</Text>
				      <Scroll style={styles.scroll}>
				        <Card elevation={2}>Version</Card>
				      </Scroll>
				    </View>
				  );
				}
				""";
		String after = """
				export function About() {
				  return (
				    <PageScaffold title="About">
				      <Card elevation={2}>Version</Card>
				    </PageScaffold>
				  );
				}
				function PageScaffold({ title, children }: PageScaffoldProps) {
				  return (
				    <View style={styles.page}>
				      <Icon name="back" size={24} color="gray" />
				      <Text style={styles.title}>{title}</Text>
				      <Scroll style={styles.scroll}>{children}</Scroll>
				    </View>
				  );
				}
				""";
		assertEquals(List.of("PageScaffold <- About L2 R3"), extractions(Map.of("src/About.tsx", before), Map.of("src/About.tsx", after)));
		assertEquals(List.of("L2 R2"), callerMappings(Map.of("src/About.tsx", before), Map.of("src/About.tsx", after)));
	}

	//the component stores the card in a variable, and adds <View style={styles.content}> around its header
	@Test
	public void testElementAddedAroundChildren() throws Exception {
		String before = """
				export function EventPopup({ title, onClose }: EventPopupProps) {
				  return (
				    <Pressable style={styles.backdrop} onPress={onClose}>
				      <Pressable style={styles.card} onPress={(e) => e.stopPropagation()}>
				        <View style={styles.header}>
				          <Text style={styles.title}>{title}</Text>
				          <Icon name="close" size={20} color="#111" />
				        </View>
				        <Text style={styles.body}>Details</Text>
				      </Pressable>
				    </Pressable>
				  );
				}
				""";
		String after = """
				export function EventPopup({ title, onClose }: EventPopupProps) {
				  return <PopupTemplate title={title} onClose={onClose} renderBody={() => <Text style={styles.body}>Details</Text>} />;
				}
				function PopupTemplate({ title, onClose, renderBody }: PopupTemplateProps) {
				  const card = (
				    <Pressable style={styles.card} onPress={(e) => e.stopPropagation()}>
				      <View style={styles.content}>
				        <View style={styles.header}>
				          <Text style={styles.title}>{title}</Text>
				          <Icon name="close" size={20} color="#111" />
				        </View>
				        {renderBody()}
				      </View>
				    </Pressable>
				  );
				  return (
				    <Pressable style={styles.backdrop} onPress={onClose}>
				      {card}
				    </Pressable>
				  );
				}
				""";
		List<JsxElementDiff> diffs = elementDiffs(Map.of("src/EventPopup.tsx", before), Map.of("src/EventPopup.tsx", after));
		assertEquals(List.of("backdrop", "card"), diffs.stream().map(diff -> diff.getElement1().getAttributes().get(0).value().replaceAll("\\{styles\\.|\\}", "")).sorted().toList());
		JsxElementDiff card = diffs.stream().filter(diff -> diff.getElement1().getString().startsWith("<Pressable style={styles.card}")).findFirst().orElseThrow();
		assertEquals(List.of("styles.content"), card.getAddedWrappers().stream().map(wrapper -> wrapper.getAttributes().get(0).expression()).toList());
		assertEquals(List.of("styles.header"), card.getCommonChildren().stream().map(pair -> pair.getLeft().element().getAttributes().get(0).expression()).toList());
	}

	//the first <Text> was removed, and the second one is paired with the remaining <Text>, although its style changed
	@Test
	public void testSiblingsWithSameTag() throws Exception {
		String before = """
				export function Settings({ dark }: SettingsProps) {
				  return (
				    <Scroll style={styles.page}>
				      <Text style={dark ? styles.dark : styles.light}>Appearance</Text>
				      <Text style={dark ? styles.darkTitle : styles.title}>Account</Text>
				    </Scroll>
				  );
				}
				""";
		String after = """
				export function Settings({ dark }: SettingsProps) {
				  return (
				    <Scroll style={styles.page}>
				      <Text style={titleStyle}>Account</Text>
				    </Scroll>
				  );
				}
				""";
		UMLOperationBodyMapper mapper = modelDiff(Map.of("src/Settings.tsx", before), Map.of("src/Settings.tsx", after)).getCommonClassDiffList().stream()
				.flatMap(classDiff -> classDiff.getOperationBodyMapperList().stream()).filter(m -> m.getContainer1().getName().equals("Settings")).findFirst().orElseThrow();
		JsxElementDiff diff = new JsxElementDiff(returnedElement(mapper.getContainer1()), returnedElement(mapper.getContainer2()));
		assertEquals(List.of("Account"), diff.getChildElementDiffs().stream().map(child -> child.getElement1().getChildren().get(0).string()).toList());
	}

	//the component was called before too, and only its implementation is replaced
	@Test
	public void testComponentAlreadyUsed() throws Exception {
		String component = "function ActionRow({ icon, label, onPress }: ActionRowProps) {\n  return (\n" + ROW + "  );\n}\n";
		String before = BEFORE.replace("      <Header title={user.name} />\n", "      <Header title={user.name} />\n      <ActionRow icon=\"home\" label=\"Home\" />\n");
		assertEquals(List.of(), extractions(Map.of("src/Profile.tsx", before), Map.of("src/Profile.tsx", component + AFTER)));
	}

	//only the tag is common
	@Test
	public void testUnrelatedComponent() throws Exception {
		String component = """
				function ActionRow({ icon, label, onPress }: ActionRowProps) {
				  return (
				    <View testID={label} hidden={!icon}>
				      <Spinner speed={3} />
				      <Link href="/help" onClick={onPress}>Help</Link>
				    </View>
				  );
				}
				""";
		assertEquals(List.of(), extractions(Map.of("src/Profile.tsx", BEFORE), Map.of("src/Profile.tsx", component + AFTER)));
	}

	private static UMLModelDiff modelDiff(Map<String, String> before, Map<String, String> after) throws Exception {
		UMLModelDiff diff = new GitHistoryRefactoringMinerImpl().createModel(before, Set.of("src")).diff(new GitHistoryRefactoringMinerImpl().createModel(after, Set.of("src")));
		diff.getRefactorings();
		return diff;
	}

	//the diffs of the elements mapped to the extracted components
	private static List<JsxElementDiff> elementDiffs(Map<String, String> before, Map<String, String> after) throws Exception {
		return modelDiff(before, after).getRefactorings().stream().filter(r -> r instanceof ExtractOperationRefactoring)
				.flatMap(r -> ((ExtractOperationRefactoring)r).getBodyMapper().getMappings().stream()).flatMap(mapping -> mapping.getReplacements().stream())
				.filter(replacement -> replacement instanceof JsxElementReplacement).map(replacement -> ((JsxElementReplacement)replacement).getDiff()).toList();
	}

	private static JsxElement returnedElement(VariableDeclarationContainer container) {
		return container.getBody().getCompositeStatement().getLeaves().get(0).getJsxElements().stream()
				.max(Comparator.comparingInt(element -> element.getString().length())).orElseThrow();
	}

	private static List<String> callerMappings(Map<String, String> before, Map<String, String> after) throws Exception {
		UMLModelDiff diff = modelDiff(before, after);
		List<String> mappings = new ArrayList<>();
		for(UMLClassDiff classDiff : diff.getCommonClassDiffList()) {
			for(UMLOperationBodyMapper mapper : classDiff.getOperationBodyMapperList()) {
				mapper.getMappings().stream().filter(mapping -> mapping instanceof LeafMapping).forEach(mapping -> mappings.add("L" + mapping.getFragment1().getLocationInfo().getStartLine() +
						" R" + mapping.getFragment2().getLocationInfo().getStartLine()));
			}
		}
		return mappings;
	}

	//the extracted component, the original function, the line of the original element and the order of the call
	private static List<String> extractions(Map<String, String> before, Map<String, String> after) {
		List<String> extractions = new ArrayList<>();
		new GitHistoryRefactoringMinerImpl().detectAtFileContents(before, after, new RefactoringHandler() {
			@Override
			public void handle(String commitId, List<Refactoring> refactorings) {
				for(Refactoring r : refactorings) {
					if(r instanceof ExtractOperationRefactoring extract) {
						int offset = extract.getSourceOperationAfterExtraction().getLocationInfo().getStartLine() - 1;
						extractions.add(extract.getExtractedOperation().getName() + " <- " + extract.getSourceOperationBeforeExtraction().getName() +
								" L" + extract.getBodyMapper().getMappings().stream().mapToInt(mapping -> mapping.getFragment1().getLocationInfo().getStartLine()).min().orElse(0) +
								" R" + (extract.getBodyMapper().getOperationInvocation().getLocationInfo().getStartLine() - offset));
					}
				}
			}
		});
		extractions.sort(Comparator.comparing(String::length).thenComparing(Comparator.naturalOrder()));
		return extractions;
	}
}
