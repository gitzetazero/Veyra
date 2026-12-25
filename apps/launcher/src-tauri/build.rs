// SPDX-License-Identifier: GPL-3.0-only

//! Puts the VEYRA client inside the launcher. Builds without `veyra.jar`, which the release makes, do not have it.

use std::{env, error::Error, fs, path::Path};

fn main() -> Result<(), Box<dyn Error>> {
    let client = Path::new(&env::var("CARGO_MANIFEST_DIR")?).join("veyra.jar");
    println!("cargo::rerun-if-changed={}", client.display());
    let code = if client.exists() {
        format!("Some(include_bytes!({client:?}))")
    } else {
        "None".into()
    };
    fs::write(Path::new(&env::var("OUT_DIR")?).join("client.rs"), code)?;
    tauri_build::build();
    Ok(())
}
