#!/usr/bin/env python3
"""
Patches MocLG/horizon-android so that:
1. FCL's chosen graphics backend (vulkan / gl) is applied via WGPU_BACKEND.
2. Native POSIX signal handler + Rust panic hook write crashes to last-crash.txt.
3. The Horizon launcher UI is bypassed: if resources are not yet prepared,
   install::install runs automatically; once the Android window is resumed
   (self.window.is_some()) and resources are prepared, the game starts immediately.
4. FCL account (Microsoft session or Offline player name) is passed via --session-file / --name.
5. Audio on Android uses Android AudioTrack via JNI instead of Oboe/cpal.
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
        '    }\n'
        '    let offline_skin = paths.data.join("fcl_offline_skin.png");\n'
        '    if offline_skin.is_file() {\n'
        '        unsafe { std::env::set_var("HORIZON_OFFLINE_SKIN", &offline_skin) };\n'
        '        let model = std::fs::read_to_string(paths.data.join("fcl_offline_skin_model.txt"))\n'
        '            .unwrap_or_default();\n'
        '        let model = model.trim();\n'
        '        if !model.is_empty() {\n'
        '            unsafe { std::env::set_var("HORIZON_OFFLINE_SKIN_MODEL", model) };\n'
        '        }\n'
        '    }\n'
        '    let offline_cape = paths.data.join("fcl_offline_cape.png");\n'
        '    if offline_cape.is_file() {\n'
        '        unsafe { std::env::set_var("HORIZON_OFFLINE_CAPE", &offline_cape) };\n'
        '    }\n'
        '    horizon_client_render::audio::set_android_audio_writer(Box::new(|b| jni::audio_write(b)));'
    )
    assert target in src, "target not found in mod.rs"
    p.write_text(src.replace(target, replacement, 1), encoding="utf-8")


def patch_jni_rs(root: pathlib.Path) -> None:
    p = root / "crates/horizon-client/src/android/jni.rs"
    src = p.read_text(encoding="utf-8")
    addition = """
pub fn audio_write(pcm_bytes: &[u8]) {
    if pcm_bytes.is_empty() {
        return;
    }
    let context = ndk_context::android_context();
    let vm = unsafe { jni::JavaVM::from_raw(context.vm().cast()) };
    let activity = ACTIVITY.load(std::sync::atomic::Ordering::Relaxed) as jni::sys::jobject;
    if activity.is_null() {
        return;
    }
    let _ = vm.attach_current_thread(|env| -> jni::errors::Result<()> {
        let activity = unsafe { env.as_cast_raw::<JObject<'static>>(&activity) }?;
        let arr = env.byte_array_from_slice(pcm_bytes)?;
        let obj = JObject::from(arr);
        env.call_method(
            &*activity,
            jni_str!("audioWrite"),
            jni_sig!("([BI)V"),
            &[JValue::Object(&obj), JValue::Int(pcm_bytes.len() as i32)],
        )?;
        Ok(())
    });
}
"""
    p.write_text(src + addition, encoding="utf-8")


def patch_audio_rs(root: pathlib.Path) -> None:
    p = root / "crates/horizon-client-render/src/audio.rs"
    src = p.read_text(encoding="utf-8")

    writer_def = """
static ANDROID_AUDIO_WRITER: Mutex<Option<Box<dyn FnMut(&[u8]) + Send>>> = Mutex::new(None);

pub fn set_android_audio_writer(writer: Box<dyn FnMut(&[u8]) + Send>) {
    if let Ok(mut guard) = ANDROID_AUDIO_WRITER.lock() {
        *guard = Some(writer);
    }
}
"""
    target_struct = "pub struct Audio {"
    assert target_struct in src, "target_struct not found in audio.rs"
    src = src.replace(target_struct, writer_def + "\n" + target_struct, 1)

    target_opened = """        let (stream, live) = match opened {
            Ok(v) => (Some(v), true),
            Err(e) => {
                if output {
                    log::warn!("Horizon: no sound: {e}");
                }
                (None, false)
            }
        };"""
    replacement_opened = """        let (stream, live) = match opened {
            Ok(v) => (Some(v), true),
            Err(e) => {
                #[cfg(all(target_os = "android", not(feature = "audio")))]
                {
                    if output {
                        log::info!("Horizon: using Android AudioTrack JNI audio output");
                        (None, true)
                    } else {
                        (None, false)
                    }
                }
                #[cfg(not(all(target_os = "android", not(feature = "audio"))))]
                {
                    if output {
                        log::warn!("Horizon: no sound: {e}");
                    }
                    (None, false)
                }
            }
        };"""
    assert target_opened in src, "target_opened not found in audio.rs"
    src = src.replace(target_opened, replacement_opened, 1)

    target_live = """        let mut engine = SoundEngine::new(registry);
        engine.loaded = live;"""
    replacement_live = """        let mut engine = SoundEngine::new(registry);
        engine.loaded = live;
        #[cfg(all(target_os = "android", not(feature = "audio")))]
        if live {
            let mixer_clone = mixer.clone();
            let _ = std::thread::Builder::new().name("fcl-audio".into()).spawn(move || {
                let mut scratch = vec![0.0f32; 2048];
                let mut pcm = vec![0u8; 2048 * 2];
                loop {
                    if let Ok(mut m) = mixer_clone.lock() {
                        mix(&mut m, &mut scratch, 2, 44100);
                    } else {
                        scratch.fill(0.0);
                    }
                    for (i, &s) in scratch.iter().enumerate() {
                        let v = (s.clamp(-1.0, 1.0) * 32767.0) as i16;
                        let bytes = v.to_le_bytes();
                        pcm[i * 2] = bytes[0];
                        pcm[i * 2 + 1] = bytes[1];
                    }
                    let wrote = if let Ok(mut guard) = ANDROID_AUDIO_WRITER.lock() {
                        if let Some(w) = guard.as_mut() {
                            w(&pcm);
                            true
                        } else {
                            false
                        }
                    } else {
                        false
                    };
                    if !wrote {
                        std::thread::sleep(std::time::Duration::from_millis(20));
                    }
                }
            });
        }"""
    assert target_live in src, "target_live not found in audio.rs"
    src = src.replace(target_live, replacement_live, 1)
    p.write_text(src, encoding="utf-8")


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
    new_block = """    let fcl_session = paths.data.join("fcl_session.json");
    let fcl_name = paths.data.join("fcl_player_name.txt");
    if fcl_session.is_file() {
        args.push("--session-file".into());
        args.push(fcl_session.display().to_string());
    } else if let Ok(name) = std::fs::read_to_string(&fcl_name) {
        let name = name.trim();
        if !name.is_empty() {
            args.push("--name".into());
            args.push(name.to_owned());
        }
    } else if account::client_id().is_some() {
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
    patch_jni_rs(root)
    patch_audio_rs(root)
    patch_install_rs(root)
    patch_launcher_rs(root)
    print("Successfully patched Horizon Android (AudioTrack + FCL account sync + direct launch)!")


if __name__ == "__main__":
    main()
