// SPDX-License-Identifier: GPL-3.0-only
//! What each system needs before VEYRA starts another program.

use std::{
    env,
    ffi::{OsStr, OsString},
    path::Path,
    process::Command,
};

/// Call it before starting any program, so that it starts as if the player had opened it.
pub(crate) fn prepare(command: &mut Command) {
    #[cfg(windows)]
    {
        // Without this, Windows opens a black window for each Java tool.
        use std::os::windows::process::CommandExt;
        const CREATE_NO_WINDOW: u32 = 0x0800_0000;
        command.creation_flags(CREATE_NO_WINDOW);
    }
    if cfg!(target_os = "linux")
        && let Some(image) = env::var_os("APPDIR")
    {
        leave(command, Path::new(&image));
    }
}

/// An AppImage tells its programs to use the libraries it carries, which are not the ones that Java or Horizon expect.
fn leave(command: &mut Command, image: &Path) {
    for name in ["APPDIR", "APPIMAGE", "ARGV0", "OWD"] {
        command.env_remove(name);
    }
    for (name, value) in env::vars_os() {
        match without(&value, image) {
            Some(rest) if rest.is_empty() => command.env_remove(name),
            Some(rest) => command.env(name, rest),
            None => continue,
        };
    }
}

/// A list of paths without the ones inside `folder`. `None` if there are not any.
fn without(value: &OsStr, folder: &Path) -> Option<OsString> {
    let paths = || env::split_paths(value);
    if !paths().any(|path| path.starts_with(folder)) {
        return None;
    }
    env::join_paths(paths().filter(|path| !path.starts_with(folder))).ok()
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn only_what_is_inside_the_image_is_taken_out() -> Result<(), env::JoinPathsError> {
        let image = Path::new("/tmp/.mount_VEYRA");
        let list = |paths: &[&str]| env::join_paths(paths);
        assert_eq!(
            without(
                &list(&["/tmp/.mount_VEYRA/usr/share", "/usr/share"])?,
                image
            ),
            Some(list(&["/usr/share"])?)
        );
        assert_eq!(
            without(&list(&["/tmp/.mount_VEYRA/usr/lib"])?, image),
            Some(OsString::new())
        );
        for untouched in ["", "es_ES.UTF-8", "/usr/bin", "/tmp/.mount_VEYRA2/x"] {
            assert_eq!(without(OsStr::new(untouched), image), None, "{untouched}");
        }
        Ok(())
    }
}
