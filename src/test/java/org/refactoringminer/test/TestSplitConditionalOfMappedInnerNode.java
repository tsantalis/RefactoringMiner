package org.refactoringminer.test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.refactoringminer.api.Refactoring;
import org.refactoringminer.rm1.GitHistoryRefactoringMinerImpl;

import gr.uom.java.xmi.UMLModel;

//if(isRadio || isMulti) { if(isRadio) {...} else if(isMulti) {...} } -> if(isRadio) { if(isRadio) {...} } else if(isMulti) {...}
//the check for a possibly missed split conditional, run within the recursive processInnerNodes call for the two if(isRadio) of the right side,
//matched if(isRadio || isMulti) with the nested if(isRadio) already matched to the left if(isRadio), and the caller cast the added
//sub-condition leaf mapping isRadio to CompositeStatementObject (openneuro 066066e0, PR #1259)
public class TestSplitConditionalOfMappedInnerNode {
	private static final String BEFORE = """
			const JobParameters = ({ parameters, onChange, parametersMetadata, arrInput, arrControl }) => {
			  const parameterInputs = Object.keys(parameters).map(parameter => {
			    let input
			    let isCheckbox = parametersMetadata[parameter].type === 'checkbox'
			    let isMulti = parametersMetadata[parameter].type === 'multi'
			    let isRadio = parametersMetadata[parameter].type === 'radio'
			    let isFile = parametersMetadata[parameter].type === 'file'
			    if (isFile) {
			      input = (
			        <input className="form-control" type="file" name={parameter} onChange={onChange.bind(null, parameter)} />
			      )
			    } else if (isCheckbox) {
			      let onCheckChange = e => {
			        let event = { target: { value: e.target.checked } }
			        return onChange(parameter, event)
			      }
			      input = (
			        <input className="form-control" type="checkbox" name={parameter} onChange={onCheckChange} />
			      )
			    } else if (isRadio || isMulti) {
			      let op = parametersMetadata[parameter].defaultValue
			      let options = op.filter(value => value.trim() != '')

			      if (isRadio) {
			        let handleChange = e => {
			          let value = e.target.value
			          let event = { target: { value: value } }
			          return onChange(parameter, event)
			        }
			        if (parameters[parameter].indexOf(' ') !== -1) {
			          parameters[parameter] = options[0]
			        }
			        input = (
			          <CheckOrRadio type="radio" setName={parameter} options={options} selectedOptions={parameters[parameter]} controlFunc={handleChange} />
			        )
			      } else if (isMulti) {
			        if (!arrControl.includes(parameter)) {
			          arrControl.push(parameter)
			          arrInput.push({ label: parameter, action: { value: [] } })
			        }
			        let handleChange = e => {
			          let value = e.target.value
			          let name = e.target.name
			          let v = arrInput.map(obj => {
			            if (obj.label === name) {
			              let val = obj.action.value
			              let index = val.indexOf(value)
			              if (index === -1) {
			                val.push(value)
			              } else {
			                val.splice(index, 1)
			              }
			              return val
			            }
			          })
			          let event = { target: { value: v } }
			          return onChange(parameter, event)
			        }
			        input = (
			          <CheckOrRadio type="checkbox" setName={parameter} options={options} controlFunc={handleChange} />
			        )
			      }
			    } else {
			      input = (
			        <input className="form-control" value={parameters[parameter]} onChange={onChange.bind(null, parameter)} />
			      )
			    }
			    return input
			  })
			  return parameterInputs
			}
			""";
	private static final String AFTER = """
			const JobParameters = ({ parameters, onChange, parametersMetadata }) => {
			  const parameterInputs = Object.keys(parameters).map(parameter => {
			    let input
			    let isCheckbox = parametersMetadata[parameter].type === 'checkbox'
			    let isMulti = parametersMetadata[parameter].type === 'multi'
			    let isRadio = parametersMetadata[parameter].type === 'radio'
			    let isFile = parametersMetadata[parameter].type === 'file'
			    if (isFile) {
			      input = (
			        <input className="form-control" type="file" name={parameter} onChange={onChange.bind(null, parameter)} />
			      )
			    } else if (isRadio) {
			      const options = parametersMetadata[parameter].options
			      const handleChange = e => {
			        const value = e.target.value
			        const event = { target: { value: value } }
			        return onChange(parameter, event)
			      }

			      if (isRadio) {
			        input = (
			          <Radio setName={parameter} options={options} onChange={handleChange} value={parameters[parameter]} />
			        )
			      }
			    } else if (isMulti) {
			      const handleChange = e => {
			        const value = e.target.value
			        const arrParam = parameters[parameter]
			        let index = arrParam.indexOf(value)
			        if (index === -1) {
			          arrParam.push(value)
			        } else {
			          arrParam.splice(index, 1)
			        }
			        let event = { target: { value: arrParam } }
			        return onChange(parameter, event)
			      }
			      input = (
			        <MultiCheckbox setName={parameter} options={parametersMetadata[parameter].options} onChange={handleChange} selectedOptions={parameters[parameter]} />
			      )
			    } else if (isCheckbox) {
			      const onCheck = e => {
			        const value = e.target.checked
			        const event = { target: { value: value } }
			        return onChange(parameter, event)
			      }
			      input = (
			        <input className="form-control" type="checkbox" name={parameter} checked={parameters[parameter]} onChange={onCheck} />
			      )
			    } else {
			      input = (
			        <input className="form-control" value={parameters[parameter]} onChange={onChange.bind(null, parameter)} />
			      )
			    }
			    return input
			  })
			  return parameterInputs
			}
			""";

	@Test
	public void testNestedConditionalAlreadyMappedIsNotSplitTarget() throws Exception {
		UMLModel before = GitHistoryRefactoringMinerImpl.createModel(Map.of("app/parameters.jsx", BEFORE), Set.of("app"));
		UMLModel after = GitHistoryRefactoringMinerImpl.createModel(Map.of("app/parameters.jsx", AFTER), Set.of("app"));
		List<String> refactorings = new ArrayList<>();
		assertDoesNotThrow(() -> {
			for(Refactoring refactoring : before.diff(after).getRefactorings()) {
				refactorings.add(refactoring.toString());
			}
		});
		assertFalse(refactorings.stream().anyMatch(r -> r.startsWith("Split Conditional")), refactorings.toString());
	}
}
