#!/usr/bin/env rust
//! inner doc
/// outer doc
/** block doc */
fn f() {
    // before
    let x = 1; /* after */
    let s = r#"
raw"#;
    let t = br"bytes";
    // at the end of the block
}
/*! trailing inner */
// last
