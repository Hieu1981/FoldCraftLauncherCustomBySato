#!/usr/bin/env python3
"""
Patches MocLG/horizon-android so that:
1. FCL's chosen graphics backend (vulkan / gl) is applied via WGPU_BACKEND.
2. The Horizon launcher UI is bypassed: if resources are not yet prepared,
   install::install runs automatically; once the Android window is resumed
   (self.window.is_some()) and resources are prepared, the game starts immediately.
3. Offline players (without a Horizon MS session) still launch cleanly with
   --resources only, and MocLG upstream update checks are disabled.
"""
import pathlib
import sys


def patch_mod_rs(root: pathlib.Path) -> None:
    p = root / "crates/horizon-client/src/android/mod.rs"
    src = p.read_text(encoding="utf-8")
    target = '    unsafe { std::env::set_var("HORIZON_HOME", &paths.home) };'
    replacement = (
        '    unsafe { std::env::set_var("HORIZON_HOME", &paths.home) };\n'
        '    let crash_file = paths.data.join("last-crash.txt");\n'
        '    static CRASH_PATH: std::sync::OnceLock<std::ffi::CString> = std::sync::OnceLock::new();\n'
        '    if let Ok(cs) = std::ffi::CString::new(crash_file.to_string_lossy().as_bytes()) {\n'
        '        let _ = CRASH_PATH.set(cs);\n'
        '    }\n'
        '    extern "C" fn fcl_signal_handler(sig: libc::c_int) {\n'
        '        if let Some(p) = CRASH_PATH.get() {\n'
        '            unsafe {\n'
        '                let fd = libc::open(p.as_ptr(), libc::O_WRONLY | libc::O_CREAT | libc::O_TRUNC, 0o644);\n'
        '                if fd >= 0 {\n'
        '                    let msg: &[u8] = match sig {\n'
        '                        libc::SIGSEGV => b"NATIVE CRASH: SIGSEGV (Segmentation fault)\\n",\n'
        '                        libc::SIGABRT => b"NATIVE CRASH: SIGABRT (Abort)\\n",\n'
        '                        libc::SIGBUS => b"NATIVE CRASH: SIGBUS (Bus error)\\n",\n'
        '                        libc::SIGILL => b"NATIVE CRASH: SIGILL (Illegal instruction)\\n",\n'
        '                        _ => b"NATIVE CRASH: UNKNOWN SIGNAL\\n",\n'
        '                    };\n'
        '                    libc::write(fd, msg.as_ptr().cast(), msg.len());\n'
        '                    libc::close(fd);\n'
        '                }\n'
        '                libc::signal(sig, libc::SIG_DFL);\n'
        '                libc::raise(sig);\n'
        '            }\n'
        '        }\n'
        '    }\n'
        '    for &sig in &[libc::SIGSEGV, libc::SIGABRT, libc::SIGBUS, libc::SIGILL] {\n'
        '        unsafe { libc::signal(sig, fcl_signal_handler as *const () as libc::sighandler_t) };\n'
        '    }\n'
        '    let prev_hook = std::panic::take_hook();\n'
        '    std::panic::set_hook(Box::new(move |info| {\n'
        '        let bt = std::backtrace::Backtrace::force_capture();\n'
        '        let msg = format!("PANIC: {info}\\n{bt}");\n'
        '        let _ = std::fs::write(&crash_file, &msg);\n'
        '        prev_hook(info);\n'
        '    }));\n'
        '    let backend_file = paths.data.join("fcl_horizon_backend.txt");\n'
        '    if let Ok(b) = std::fs::read_to_string(&backend_file) {\n'
        '        let b = b.trim().to_ascii_lowercase();\n'
        '        if b == "vulkan" || b == "gl" || b == "gles" {\n'
        '            unsafe { std::env::set_var("WGPU_BACKEND", if b == "gles" { "gl" } else { &b }) };\n'
        '        }\n'
        '    }'
    )
    assert target in src, "target not found in mod.rs"
    p.write_text(src.replace(target, replacement, 1), encoding="utf-8")


def patch_install_rs(root: pathlib.Path) -> None:
    p = root / "crates/horizon-client/src/android/install.rs"
    src = p.read_text(encoding="utf-8")
    old_block = """    if account::client_id().is_some() {
        let session = account::session_for_game(&paths.home).map_err(|refused| {
            format!("{refused} Sign in with your Microsoft account in the launcher.")
        })?;
        if let Some(file) = session.file {
            args.push("--session-file".into());
            args.push(file.display().to_string());
        }
    }"""
    new_block = """    if account::client_id().is_some() {
        if let Ok(session) = account::session_for_game(&paths.home) {
            if let Some(file) = session.file {
                args.push("--session-file".into());
                args.push(file.display().to_string());
            }
        }
    }"""
    assert old_block in src, "old_block not found in install.rs"
    p.write_text(src.replace(old_block, new_block, 1), encoding="utf-8")


def patch_launcher_rs(root: pathlib.Path) -> None:
    p = root / "crates/horizon-client/src/android/launcher.rs"
    src = p.read_text(encoding="utf-8")

    old_update = """            update: update::check(),"""
    new_update = """            update: Arc::new(Mutex::new(None)),"""
    assert old_update in src, "old_update not found in launcher.rs"
    src = src.replace(old_update, new_update, 1)

    old_unpack = """        // The app's own files first, so the version folder is there to read.
        launcher.run("Unpacking", |app, paths, log| {
            install::unpack_app(app, paths, log)
        });
        launcher"""
    new_unpack = """        // Auto-prepare when needed; actual game transition waits for resumed() window in about_to_wait().
        if !launcher.paths.prepared() {
            launcher.run("Preparing", |app, paths, log| {
                install::install(app, paths, log)
            });
        }
        launcher"""
    assert old_unpack in src, "old_unpack not found in launcher.rs"
    src = src.replace(old_unpack, new_unpack, 1)

    old_resumed_renderer = """        if self.renderer.is_none()
            && let Some(window) = &self.window"""
    new_resumed_renderer = """        if self.renderer.is_none()
            && !self.paths.prepared()
            && let Some(window) = &self.window"""
    assert old_resumed_renderer in src, "old_resumed_renderer not found in launcher.rs"
    src = src.replace(old_resumed_renderer, new_resumed_renderer, 1)

    old_wait = """    pub fn about_to_wait(&mut self) {"""
    new_wait = """    pub fn about_to_wait(&mut self) {
        if self.window.is_some()
            && self.play.is_none()
            && self.error.is_none()
            && !self.busy()
            && self.paths.prepared()
        {
            match install::game_args(&self.paths) {
                Ok(args) => self.play = Some(args),
                Err(e) => self.error = Some(e),
            }
        }"""
    assert old_wait in src, "about_to_wait not found in launcher.rs"
    src = src.replace(old_wait, new_wait, 1)

    p.write_text(src, encoding="utf-8")


def main() -> None:
    root = pathlib.Path(sys.argv[1]).resolve()
    patch_mod_rs(root)
    patch_install_rs(root)
    patch_launcher_rs(root)
    print("Successfully patched Horizon Android for direct FCL launch!")


if __name__ == "__main__":
    main()
