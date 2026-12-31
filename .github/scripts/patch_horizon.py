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
        '    let pub_log_dir = std::fs::read_to_string(paths.data.join("fcl_log_dir.txt"))\n'
        '        .ok()\n'
        '        .map(|s| s.trim().to_owned())\n'
        '        .filter(|s| !s.is_empty())\n'
        '        .map(std::path::PathBuf::from)\n'
        '        .unwrap_or_else(|| std::path::PathBuf::from("/storage/emulated/0/FCL/log"));\n'
        '    let _ = std::fs::create_dir_all(&pub_log_dir);\n'
        '    let pub_panic_file = pub_log_dir.join("horizon-panic.txt");\n'
        '    static PUB_PANIC_PATH: std::sync::OnceLock<std::ffi::CString> = std::sync::OnceLock::new();\n'
        '    if let Ok(cs) = std::ffi::CString::new(pub_panic_file.to_string_lossy().as_bytes()) {\n'
        '        let _ = PUB_PANIC_PATH.set(cs);\n'
        '    }\n'
        '    static mut OLD_SIGSEGV: libc::sigaction = unsafe { std::mem::zeroed() };\n'
        '    static mut OLD_SIGABRT: libc::sigaction = unsafe { std::mem::zeroed() };\n'
        '    extern "C" fn fcl_sig_handler(sig: libc::c_int, info: *mut libc::siginfo_t, uctx: *mut libc::c_void) {\n'
        '        unsafe {\n'
        '            let pc: usize = if !uctx.is_null() {\n'
        '                (*(uctx as *const libc::ucontext_t)).uc_mcontext.pc as usize\n'
        '            } else { 0 };\n'
        '            let mut dl: libc::Dl_info = std::mem::zeroed();\n'
        '            let has_dl = pc != 0 && libc::dladdr(pc as *const libc::c_void, &mut dl) != 0;\n'
        '            let mut is_art_null = false;\n'
        '            if sig == libc::SIGSEGV && !info.is_null() && ((*info).si_addr() as usize) < 0x10000 {\n'
        '                if has_dl && !dl.dli_fname.is_null() {\n'
        '                    let name = std::ffi::CStr::from_ptr(dl.dli_fname).to_string_lossy();\n'
        '                    if name.contains("libart") || name.contains("dalvik") {\n'
        '                        is_art_null = true;\n'
        '                    }\n'
        '                }\n'
        '            }\n'
        '            if !is_art_null {\n'
        '                let lr: usize = if !uctx.is_null() {\n'
        '                    (*(uctx as *const libc::ucontext_t)).uc_mcontext.regs[30] as usize\n'
        '                } else { 0 };\n'
        '                let mut dl_lr: libc::Dl_info = std::mem::zeroed();\n'
        '                let has_lr = lr != 0 && libc::dladdr(lr as *const libc::c_void, &mut dl_lr) != 0;\n'
        '                let fname = if has_dl && !dl.dli_fname.is_null() {\n'
        '                    std::ffi::CStr::from_ptr(dl.dli_fname).to_string_lossy()\n'
        '                } else { std::borrow::Cow::Borrowed("?") };\n'
        '                let sname = if has_dl && !dl.dli_sname.is_null() {\n'
        '                    std::ffi::CStr::from_ptr(dl.dli_sname).to_string_lossy()\n'
        '                } else { std::borrow::Cow::Borrowed("?") };\n'
        '                let off = if has_dl { pc.saturating_sub(dl.dli_fbase as usize) } else { 0 };\n'
        '                let lr_fname = if has_lr && !dl_lr.dli_fname.is_null() {\n'
        '                    std::ffi::CStr::from_ptr(dl_lr.dli_fname).to_string_lossy()\n'
        '                } else { std::borrow::Cow::Borrowed("?") };\n'
        '                let lr_sname = if has_lr && !dl_lr.dli_sname.is_null() {\n'
        '                    std::ffi::CStr::from_ptr(dl_lr.dli_sname).to_string_lossy()\n'
        '                } else { std::borrow::Cow::Borrowed("?") };\n'
        '                let lr_off = if has_lr { lr.saturating_sub(dl_lr.dli_fbase as usize) } else { 0 };\n'
        '                let addr = if !info.is_null() { (*info).si_addr() as usize } else { 0 };\n'
        '                let mut s = format!("NATIVE CRASH sig={sig} pc=0x{pc:x} addr=0x{addr:x} lib={fname}+0x{off:x} ({sname}) | lr=0x{lr:x} lr_lib={lr_fname}+0x{lr_off:x} ({lr_sname})\\n");\n'
        '                #[cfg(target_arch = "aarch64")]\n'
        '                if !uctx.is_null() {\n'
        '                    let mut fp = (*(uctx as *const libc::ucontext_t)).uc_mcontext.regs[29] as usize;\n'
        '                    for i in 0..10usize {\n'
        '                        if fp == 0 || (fp & 7) != 0 { break; }\n'
        '                        let next_fp = *(fp as *const usize);\n'
        '                        let ret = *((fp + 8) as *const usize);\n'
        '                        if ret == 0 { break; }\n'
        '                        let mut dlf: libc::Dl_info = std::mem::zeroed();\n'
        '                        if libc::dladdr(ret as *const libc::c_void, &mut dlf) != 0 {\n'
        '                            let ffn = if !dlf.dli_fname.is_null() { std::ffi::CStr::from_ptr(dlf.dli_fname).to_string_lossy() } else { std::borrow::Cow::Borrowed("?") };\n'
        '                            let fsn = if !dlf.dli_sname.is_null() { std::ffi::CStr::from_ptr(dlf.dli_sname).to_string_lossy() } else { std::borrow::Cow::Borrowed("?") };\n'
        '                            let foff = ret.saturating_sub(dlf.dli_fbase as usize);\n'
        '                            s.push_str(&format!("  #{i} 0x{ret:x} {ffn}+0x{foff:x} ({fsn})\\n"));\n'
        '                        } else {\n'
        '                            s.push_str(&format!("  #{i} 0x{ret:x} ?\\n"));\n'
        '                        }\n'
        '                        if next_fp <= fp || next_fp.saturating_sub(fp) > 0x100000 { break; }\n'
        '                        fp = next_fp;\n'
        '                    }\n'
        '                }\n'
        '                let mut buf = [0u8; 2048];\n'
        '                let n = s.len().min(buf.len());\n'
        '                buf[..n].copy_from_slice(&s.as_bytes()[..n]);\n'
        '                if let Some(p) = CRASH_PATH.get() {\n'
        '                    let fd = libc::open(p.as_ptr(), libc::O_WRONLY | libc::O_CREAT | libc::O_APPEND, 0o644);\n'
        '                    if fd >= 0 {\n'
        '                        libc::write(fd, buf.as_ptr().cast(), n);\n'
        '                        libc::close(fd);\n'
        '                    }\n'
        '                }\n'
        '                if let Some(pub_path) = PUB_PANIC_PATH.get() {\n'
        '                    let fd2 = libc::open(pub_path.as_ptr(), libc::O_WRONLY | libc::O_CREAT | libc::O_APPEND, 0o644);\n'
        '                    if fd2 >= 0 {\n'
        '                        libc::write(fd2, buf.as_ptr().cast(), n);\n'
        '                        libc::close(fd2);\n'
        '                    }\n'
        '                }\n'
        '            }\n'
        '            let old = if sig == libc::SIGSEGV { &raw const OLD_SIGSEGV } else { &raw const OLD_SIGABRT };\n'
        '            let handler = (*old).sa_sigaction;\n'
        '            if handler != 0 && handler != libc::SIG_DFL && handler != libc::SIG_IGN {\n'
        '                if ((*old).sa_flags & libc::SA_SIGINFO) != 0 {\n'
        '                    let f: extern "C" fn(libc::c_int, *mut libc::siginfo_t, *mut libc::c_void) = std::mem::transmute(handler);\n'
        '                    f(sig, info, uctx);\n'
        '                    return;\n'
        '                } else {\n'
        '                    let f: extern "C" fn(libc::c_int) = std::mem::transmute(handler);\n'
        '                    f(sig);\n'
        '                    return;\n'
        '                }\n'
        '            }\n'
        '            libc::signal(sig, libc::SIG_DFL);\n'
        '            libc::raise(sig);\n'
        '        }\n'
        '    }\n'
        '    unsafe {\n'
        '        let mut sa: libc::sigaction = std::mem::zeroed();\n'
        '        sa.sa_flags = libc::SA_SIGINFO | libc::SA_ONSTACK;\n'
        '        sa.sa_sigaction = fcl_sig_handler as *const () as usize;\n'
        '        libc::sigaction(libc::SIGSEGV, &sa, &raw mut OLD_SIGSEGV);\n'
        '        libc::sigaction(libc::SIGABRT, &sa, &raw mut OLD_SIGABRT);\n'
        '    }\n'
        '    let prev_hook = std::panic::take_hook();\n'
        '    std::panic::set_hook(Box::new(move |info| {\n'
        '        let bt = std::backtrace::Backtrace::force_capture();\n'
        '        let msg = format!("PANIC: {info}\\n{bt}");\n'
        '        let _ = std::fs::write(&crash_file, &msg);\n'
        '        let _ = std::fs::write(&pub_panic_file, &msg);\n'
        '        log::error!("{msg}");\n'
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
        '    if std::env::var_os("HORIZON_FLAT_DRAWS").is_none() {\n'
        '        unsafe { std::env::set_var("HORIZON_FLAT_DRAWS", "0") };\n'
        '    }\n'
        '    horizon_client_render::audio::set_android_audio_writer(Box::new(|b| jni::audio_write(b)));'
    )
    assert target in src, "target not found in mod.rs"
    src = src.replace(target, replacement, 1)
    for dead_mod in ["mod controls;\n", "mod draw;\n", "mod launcher;\n", "mod ui;\n", "mod update;\n"]:
        src = src.replace(dead_mod, "")
        src = src.replace(dead_mod.replace("\n", "\r\n"), "")
    old_shell_init = "    let mut shell = shell::Shell::new(launcher::Launcher::new(app, paths, crash));"
    new_shell_init = "    let _ = crash;\n    let mut shell = shell::Shell::new(app, paths);"
    assert old_shell_init in src, "old_shell_init not found in mod.rs"
    src = src.replace(old_shell_init, new_shell_init, 1)
    p.write_text(src, encoding="utf-8")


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

#[derive(Debug, Clone, Copy)]
pub enum FclInputEvent {
    Key { glfw_code: i32, pressed: bool },
    MouseButton { button: i32, pressed: bool },
    Scroll { lines: f32 },
    CursorPos { x: f32, y: f32 },
    LookDelta { dx: f32, dy: f32 },
    Char { ch: char },
    SurfaceSize { width: i32, height: i32 },
}

static FCL_INPUTS: Mutex<VecDeque<FclInputEvent>> = Mutex::new(VecDeque::new());

pub fn take_fcl_inputs() -> Vec<FclInputEvent> {
    FCL_INPUTS.lock().unwrap().drain(..).collect()
}

pub fn notify_cursor_mode(mode: i32) {
    let context = ndk_context::android_context();
    let vm = unsafe { jni::JavaVM::from_raw(context.vm().cast()) };
    let activity = ACTIVITY.load(std::sync::atomic::Ordering::Relaxed) as jni::sys::jobject;
    if activity.is_null() {
        log::warn!("Horizon: notify_cursor_mode({mode}) skipped: ACTIVITY is null");
        return;
    }
    let res = vm.attach_current_thread(|env| -> jni::errors::Result<()> {
        let activity = unsafe { env.as_cast_raw::<JObject<'static>>(&activity) }?;
        env.call_method(
            &*activity,
            jni_str!("onCursorModeChanged"),
            jni_sig!("(I)V"),
            &[JValue::Int(mode)],
        )?;
        Ok(())
    });
    match res {
        Ok(()) => log::info!("Horizon: notify_cursor_mode({mode}) sent"),
        Err(e) => log::warn!("Horizon: notify_cursor_mode({mode}) failed: {e}"),
    }
}

fn push_fcl_input(ev: FclInputEvent) {
    FCL_INPUTS.lock().unwrap().push_back(ev);
    if let Some(proxy) = WAKE.lock().unwrap().as_ref() {
        let _ = proxy.send_event(());
    }
}

#[unsafe(no_mangle)]
extern "system" fn Java_com_lukagejak_horizon_HorizonActivity_nativeFclKey<'caller>(
    _env: EnvUnowned<'caller>,
    _class: JClass<'caller>,
    glfw_code: jni::sys::jint,
    pressed: jni::sys::jboolean,
) {
    push_fcl_input(FclInputEvent::Key {
        glfw_code,
        pressed,
    });
}

#[unsafe(no_mangle)]
extern "system" fn Java_com_lukagejak_horizon_HorizonActivity_nativeFclMouseButton<'caller>(
    _env: EnvUnowned<'caller>,
    _class: JClass<'caller>,
    button: jni::sys::jint,
    pressed: jni::sys::jboolean,
) {
    push_fcl_input(FclInputEvent::MouseButton {
        button,
        pressed,
    });
}

#[unsafe(no_mangle)]
extern "system" fn Java_com_lukagejak_horizon_HorizonActivity_nativeFclScroll<'caller>(
    _env: EnvUnowned<'caller>,
    _class: JClass<'caller>,
    lines: jni::sys::jfloat,
) {
    push_fcl_input(FclInputEvent::Scroll { lines });
}

#[unsafe(no_mangle)]
extern "system" fn Java_com_lukagejak_horizon_HorizonActivity_nativeFclCursorPos<'caller>(
    _env: EnvUnowned<'caller>,
    _class: JClass<'caller>,
    x: jni::sys::jfloat,
    y: jni::sys::jfloat,
) {
    push_fcl_input(FclInputEvent::CursorPos { x, y });
}

#[unsafe(no_mangle)]
extern "system" fn Java_com_lukagejak_horizon_HorizonActivity_nativeFclLookDelta<'caller>(
    _env: EnvUnowned<'caller>,
    _class: JClass<'caller>,
    dx: jni::sys::jfloat,
    dy: jni::sys::jfloat,
) {
    push_fcl_input(FclInputEvent::LookDelta { dx, dy });
}

#[unsafe(no_mangle)]
extern "system" fn Java_com_lukagejak_horizon_HorizonActivity_nativeFclChar<'caller>(
    _env: EnvUnowned<'caller>,
    _class: JClass<'caller>,
    ch: jni::sys::jchar,
) {
    if let Some(c) = char::from_u32(u32::from(ch)) {
        push_fcl_input(FclInputEvent::Char { ch: c });
    }
}

#[unsafe(no_mangle)]
extern "system" fn Java_com_lukagejak_horizon_HorizonActivity_nativeFclGetFps<'caller>(
    _env: EnvUnowned<'caller>,
    _class: JClass<'caller>,
) -> jni::sys::jint {
    0
}

#[unsafe(no_mangle)]
extern "system" fn Java_com_lukagejak_horizon_HorizonActivity_nativeFclSetSurfaceSize<'caller>(
    _env: EnvUnowned<'caller>,
    _class: JClass<'caller>,
    width: jni::sys::jint,
    height: jni::sys::jint,
) {
    if width > 0 && height > 0 {
        push_fcl_input(FclInputEvent::SurfaceSize { width, height });
    }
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
            Err(_e) => {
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
                        log::warn!("Horizon: no sound: {_e}");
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
    android_dir = root / "crates/horizon-client/src/android"
    for dead in ["controls.rs", "draw.rs", "launcher.rs", "ui.rs", "update.rs"]:
        (android_dir / dead).unlink(missing_ok=True)

    shell_rs = android_dir / "shell.rs"
    shell_rs.write_text("""//! Direct game host without Horizon's launcher UI.
use super::install;
use crate::game::android::AndroidGame;
use winit::application::ApplicationHandler;
use winit::event::{DeviceEvent, DeviceId, WindowEvent};
use winit::event_loop::{ActiveEventLoop, ControlFlow};
use winit::platform::android::activity::AndroidApp;
use winit::window::WindowId;

pub struct Shell {
    app: AndroidApp,
    paths: install::Paths,
    game: Option<Box<AndroidGame>>,
    preparing: Option<std::thread::JoinHandle<Result<(), String>>>,
    window_ready: bool,
    pub error: Option<Box<dyn std::error::Error>>,
}

impl Shell {
    pub fn new(app: AndroidApp, paths: install::Paths) -> Self {
        Self {
            app,
            paths,
            game: None,
            preparing: None,
            window_ready: false,
            error: None,
        }
    }

    fn try_start_game(&mut self, event_loop: &ActiveEventLoop) {
        if self.game.is_some() || !self.window_ready {
            return;
        }
        if let Some(handle) = self.preparing.take() {
            if !handle.is_finished() {
                self.preparing = Some(handle);
                return;
            }
            match handle.join() {
                Ok(Ok(())) => {}
                Ok(Err(e)) => {
                    log::error!("Horizon: prepare failed: {e}");
                    let _ = std::fs::write(self.paths.data.join("last-crash.txt"), &e);
                    self.error = Some(e.into());
                    event_loop.exit();
                    return;
                }
                Err(_) => {
                    let e = "Horizon prepare thread panicked".to_string();
                    let _ = std::fs::write(self.paths.data.join("last-crash.txt"), &e);
                    self.error = Some(e.into());
                    event_loop.exit();
                    return;
                }
            }
        }
        if !self.paths.prepared() {
            let app = self.app.clone();
            let paths = self.paths.clone();
            self.preparing = Some(std::thread::spawn(move || {
                install::install(&app, &paths, &|line| log::info!("Horizon prepare: {line}"))
            }));
            return;
        }
        match install::game_args(&self.paths).and_then(|args| AndroidGame::start(args).map_err(|e| e.to_string())) {
            Ok(mut game) => {
                game.resumed(event_loop);
                self.game = Some(Box::new(game));
            }
            Err(e) => {
                log::error!("Horizon: the game could not start: {e}");
                let _ = std::fs::write(self.paths.data.join("last-crash.txt"), &e);
                self.error = Some(e.into());
                event_loop.exit();
            }
        }
    }
}

impl ApplicationHandler for Shell {
    fn resumed(&mut self, event_loop: &ActiveEventLoop) {
        self.window_ready = true;
        if let Some(g) = &mut self.game {
            g.resumed(event_loop);
        }
    }

    fn suspended(&mut self, event_loop: &ActiveEventLoop) {
        self.window_ready = false;
        if let Some(g) = &mut self.game {
            g.suspended(event_loop);
        }
    }

    fn user_event(&mut self, _: &ActiveEventLoop, (): ()) {}

    fn window_event(&mut self, event_loop: &ActiveEventLoop, id: WindowId, event: WindowEvent) {
        if let Some(g) = &mut self.game {
            g.window_event(event_loop, id, event);
        }
    }

    fn device_event(&mut self, event_loop: &ActiveEventLoop, id: DeviceId, event: DeviceEvent) {
        if let Some(g) = &mut self.game {
            g.device_event(event_loop, id, event);
        }
    }

    fn about_to_wait(&mut self, event_loop: &ActiveEventLoop) {
        if let Some(g) = &mut self.game {
            g.about_to_wait(event_loop);
        } else {
            self.try_start_game(event_loop);
            event_loop.set_control_flow(ControlFlow::WaitUntil(
                std::time::Instant::now() + std::time::Duration::from_millis(50),
            ));
        }
    }

    fn exiting(&mut self, event_loop: &ActiveEventLoop) {
        if let Some(g) = &mut self.game {
            g.exiting(event_loop);
            self.error = g.error();
        }
    }
}
""", encoding="utf-8")


def patch_gfx_rs(root: pathlib.Path) -> None:
    p = root / "crates/horizon-client-render/src/gfx.rs"
    src = p.read_text(encoding="utf-8")
    target = """    pub fn release_surface(&mut self) {"""
    addition = """    /// Drop the window surface without keeping it in `spare_surface` (Android surfaceDestroyed).
    pub fn discard_surface(&mut self) {
        self.release_surface();
        *self
            .spare_surface
            .get_mut()
            .unwrap_or_else(std::sync::PoisonError::into_inner) = None;
    }
    pub fn needs_surface(&self) -> bool {
        self.surface.is_none() || self.surface_unconfigured
    }
    pub fn release_surface(&mut self) {"""
    assert target in src, "release_surface not found in gfx.rs"
    p.write_text(src.replace(target, addition, 1), encoding="utf-8")


def patch_game_android_rs(root: pathlib.Path) -> None:
    p = root / "crates/horizon-client/src/game/android.rs"
    src = p.read_text(encoding="utf-8")

    # 1. Completely remove Horizon's built-in touch controller, H menu ball, and pointer
    old_draw_touch = """pub(crate) fn draw_touch(batch: &mut HudBatch, atlas: &horizon_client::hud::HudAtlas) {"""
    new_draw_touch = """pub(crate) fn draw_touch(batch: &mut HudBatch, atlas: &horizon_client::hud::HudAtlas) {
    if true {
        let _ = (batch, atlas);
        return;
    }"""
    assert old_draw_touch in src, "old_draw_touch not found in game/android.rs"
    src = src.replace(old_draw_touch, new_draw_touch, 1)

    old_enabled = """        let enabled = flag(&home, "touchControls", true);"""
    new_enabled = """        let enabled = false;"""
    assert old_enabled in src, "old_enabled not found in game/android.rs"
    src = src.replace(old_enabled, new_enabled, 1)

    old_touch_fn = """    fn touch(&mut self, event_loop: &ActiveEventLoop, id: WindowId, finger: Finger) {"""
    new_touch_fn = """    fn touch(&mut self, event_loop: &ActiveEventLoop, id: WindowId, finger: Finger) {
        if true {
            return;
        }"""
    assert old_touch_fn in src, "old_touch_fn not found in game/android.rs"
    src = src.replace(old_touch_fn, new_touch_fn, 1)

    # 2. Fix screen-off -> screen-on black screen: discard dead surface on suspend,
    #    recreate surface on Resized if surface was lost/unconfigured.
    old_suspend = """        if let Some(renderer) = self.renderer() {
            renderer.release_surface();
            renderer.suspended = true;
        }"""
    new_suspend = """        if let Some(renderer) = self.renderer() {
            renderer.discard_surface();
            renderer.suspended = true;
        }"""
    assert old_suspend in src, "old_suspend not found in game/android.rs"
    src = src.replace(old_suspend, new_suspend, 1)

    old_window_event_fallback = """            event => self.app.window_event(event_loop, id, event),"""
    new_window_event_fallback = """            WindowEvent::Resized(size) => {
                if size.width > 0
                    && size.height > 0
                    && let Some(renderer) = self.renderer()
                    && renderer.needs_surface()
                {
                    let _ = renderer.recreate_surface();
                }
                self.app.window_event(event_loop, id, WindowEvent::Resized(size));
            }
            event => self.app.window_event(event_loop, id, event),"""
    assert old_window_event_fallback in src, "old_window_event_fallback not found in game/android.rs"
    src = src.replace(old_window_event_fallback, new_window_event_fallback, 1)

    # 3. Notify FCL GameMenu when cursor mode (in_game vs menu) changes
    old_was_in_game = """        if in_game != self.was_in_game {
            self.was_in_game = in_game;
            if !in_game {
                self.release_mouse_buttons();
            }
        }"""
    new_was_in_game = """        if in_game != self.was_in_game {
            self.was_in_game = in_game;
            jni::notify_cursor_mode(if in_game { 0 } else { 1 });
            if !in_game {
                self.release_mouse_buttons();
            }
        }"""
    assert old_was_in_game in src, "old_was_in_game not found in game/android.rs"
    src = src.replace(old_was_in_game, new_was_in_game, 1)

    # 4. Drain FCL JNI input queue in about_to_wait (not in suspended()!)
    old_apply = """        for (button, _) in self.releases.extract_if(.., |(_, at)| now >= *at) {
            if let Some(game) = ready(&mut self.app) {
                let _ = game.play_mouse(button, false);
            }
        }
        self.apply_control_events(event_loop);"""
    new_apply = """        for (button, _) in self.releases.extract_if(.., |(_, at)| now >= *at) {
            if let Some(game) = ready(&mut self.app) {
                let _ = game.play_mouse(button, false);
            }
        }
        self.apply_control_events(event_loop);
        self.apply_fcl_inputs(event_loop);"""
    assert old_apply in src, "old_apply not found in game/android.rs"
    src = src.replace(old_apply, new_apply, 1)

    helper_anchor = """    fn apply_control_events(&mut self, event_loop: &ActiveEventLoop) {"""
    helper_code = """    fn apply_fcl_inputs(&mut self, event_loop: &ActiveEventLoop) {
        let events = jni::take_fcl_inputs();
        if events.is_empty() {
            return;
        }
        for ev in events {
            match ev {
                jni::FclInputEvent::Key { glfw_code, pressed } => {
                    let Some(key) = fcl_glfw_to_keycode(glfw_code) else {
                        log::info!("Horizon: unmapped FCL glfw_code={glfw_code} pressed={pressed}");
                        continue;
                    };
                    static KEY_LOG_COUNT: std::sync::atomic::AtomicU32 =
                        std::sync::atomic::AtomicU32::new(0);
                    if KEY_LOG_COUNT.fetch_add(1, std::sync::atomic::Ordering::Relaxed) < 25 {
                        log::info!("Horizon: FCL key glfw={glfw_code} key={key:?} pressed={pressed}");
                    }
                    let is_mod = matches!(
                        key,
                        KeyCode::ShiftLeft
                            | KeyCode::ShiftRight
                            | KeyCode::ControlLeft
                            | KeyCode::ControlRight
                            | KeyCode::AltLeft
                            | KeyCode::AltRight
                            | KeyCode::SuperLeft
                            | KeyCode::SuperRight
                    );
                    let mut new_mods: Option<winit::keyboard::ModifiersState> = None;
                    if let Some(game) = ready(&mut self.app) {
                        if pressed {
                            game.physical_keys.insert(key);
                        } else {
                            game.physical_keys.remove(&key);
                        }
                        if is_mod {
                            let mut mods = winit::keyboard::ModifiersState::empty();
                            if game.physical_keys.contains(&KeyCode::ShiftLeft)
                                || game.physical_keys.contains(&KeyCode::ShiftRight)
                            {
                                mods |= winit::keyboard::ModifiersState::SHIFT;
                            }
                            if game.physical_keys.contains(&KeyCode::ControlLeft)
                                || game.physical_keys.contains(&KeyCode::ControlRight)
                            {
                                mods |= winit::keyboard::ModifiersState::CONTROL;
                            }
                            if game.physical_keys.contains(&KeyCode::AltLeft)
                                || game.physical_keys.contains(&KeyCode::AltRight)
                            {
                                mods |= winit::keyboard::ModifiersState::ALT;
                            }
                            if game.physical_keys.contains(&KeyCode::SuperLeft)
                                || game.physical_keys.contains(&KeyCode::SuperRight)
                            {
                                mods |= winit::keyboard::ModifiersState::SUPER;
                            }
                            new_mods = Some(mods);
                        }
                    }
                    if let Some(mods) = new_mods
                        && let Some(id) = self.window().map(|w| w.id())
                    {
                        self.app.window_event(
                            event_loop,
                            id,
                            WindowEvent::ModifiersChanged(winit::event::Modifiers::from(mods)),
                        );
                    }
                    if let Some(game) = ready(&mut self.app) {
                        if pressed {
                            match game.screen {
                                Screen::Chat => {
                                    game.chat_key_code(key, None);
                                    continue;
                                }
                                Screen::Options => {
                                    let _ = game.options_key(key, None);
                                    continue;
                                }
                                Screen::CommandBlock => {
                                    game.command_block_key_code(key, None, None);
                                    continue;
                                }
                                Screen::BlockEditor => {
                                    game.block_editor_key_code(key, None, None);
                                    continue;
                                }
                                _ => {}
                            }
                        }
                        let action = if pressed {
                            horizon_client::debug_keys::KeyAction::Press
                        } else {
                            horizon_client::debug_keys::KeyAction::Release
                        };
                        if game.debug_key(key, action) {
                            continue;
                        }
                        if key == KeyCode::Escape {
                            if pressed {
                                let _ = game.pad_back();
                            }
                        } else {
                            game.socket_key_input(key, if pressed { "down" } else { "up" });
                            let _ = game.mapped_key_event(key, pressed, false);
                        }
                    }
                }
                jni::FclInputEvent::MouseButton { button, pressed } => {
                    let btn = match button {
                        0 => MouseButton::Left,
                        1 => MouseButton::Right,
                        2 => MouseButton::Middle,
                        _ => continue,
                    };
                    if self.in_game() {
                        if let Some(game) = ready(&mut self.app) {
                            let _ = game.play_mouse(btn, pressed);
                        }
                    } else if let Some(id) = self.window().map(|w| w.id()) {
                        self.app.window_event(
                            event_loop,
                            id,
                            WindowEvent::MouseInput {
                                device_id: DeviceId::dummy(),
                                state: if pressed {
                                    ElementState::Pressed
                                } else {
                                    ElementState::Released
                                },
                                button: btn,
                            },
                        );
                    }
                }
                jni::FclInputEvent::Scroll { lines } => {
                    self.wheel(event_loop, lines);
                }
                jni::FclInputEvent::CursorPos { x, y } => {
                    if !self.in_game()
                        && let Some(id) = self.window().map(|w| w.id())
                    {
                        self.app.window_event(
                            event_loop,
                            id,
                            WindowEvent::CursorMoved {
                                device_id: DeviceId::dummy(),
                                position: winit::dpi::PhysicalPosition::new(
                                    f64::from(x),
                                    f64::from(y),
                                ),
                            },
                        );
                    }
                }
                jni::FclInputEvent::LookDelta { dx, dy } => {
                    if self.in_game()
                        && let Some(game) = ready(&mut self.app)
                    {
                        let sens = f64::from(game.settings.sensitivity).clamp(0.0, 1.0);
                        let ss = sens * 0.6 + 0.2;
                        let factor = ss * ss * ss * 8.0;
                        let mut xo = f64::from(dx) * factor;
                        let mut yo = f64::from(dy) * factor;
                        if game.settings.invert_x {
                            xo = -xo;
                        }
                        if game.settings.invert_y {
                            yo = -yo;
                        }
                        game.look_turn(xo, yo);
                    }
                }
                jni::FclInputEvent::Char { ch } => {
                    if let Some(game) = ready(&mut self.app) {
                        game.pad_osk_output(osk::Output::Text(ch.to_string()));
                    }
                }
                #[allow(unsafe_code)]
                jni::FclInputEvent::SurfaceSize { width, height } => {
                    if let Some(window) = self.window() {
                        use winit::raw_window_handle::{HasWindowHandle, RawWindowHandle};
                        if let Ok(wh) = window.window_handle() {
                            if let RawWindowHandle::AndroidNdk(ndk) = wh.as_raw() {
                                unsafe extern "C" {
                                    fn ANativeWindow_setBuffersGeometry(
                                        window: *mut std::ffi::c_void,
                                        width: i32,
                                        height: i32,
                                        format: i32,
                                    ) -> i32;
                                }
                                let _ = unsafe {
                                    ANativeWindow_setBuffersGeometry(
                                        ndk.a_native_window.as_ptr(),
                                        width,
                                        height,
                                        0,
                                    )
                                };
                                log::info!("Horizon: ANativeWindow_setBuffersGeometry({width}x{height})");
                            }
                        }
                    }
                }
            }
        }
    }

    fn apply_control_events(&mut self, event_loop: &ActiveEventLoop) {"""
    assert helper_anchor in src, "helper_anchor not found in game/android.rs"
    src = src.replace(helper_anchor, helper_code, 1)

    mapper_fn = """
fn fcl_glfw_to_keycode(code: i32) -> Option<KeyCode> {
    Some(match code {
        32 => KeyCode::Space,
        39 => KeyCode::Quote,
        44 => KeyCode::Comma,
        45 => KeyCode::Minus,
        46 => KeyCode::Period,
        47 => KeyCode::Slash,
        48 => KeyCode::Digit0,
        49 => KeyCode::Digit1,
        50 => KeyCode::Digit2,
        51 => KeyCode::Digit3,
        52 => KeyCode::Digit4,
        53 => KeyCode::Digit5,
        54 => KeyCode::Digit6,
        55 => KeyCode::Digit7,
        56 => KeyCode::Digit8,
        57 => KeyCode::Digit9,
        59 => KeyCode::Semicolon,
        61 => KeyCode::Equal,
        65 => KeyCode::KeyA,
        66 => KeyCode::KeyB,
        67 => KeyCode::KeyC,
        68 => KeyCode::KeyD,
        69 => KeyCode::KeyE,
        70 => KeyCode::KeyF,
        71 => KeyCode::KeyG,
        72 => KeyCode::KeyH,
        73 => KeyCode::KeyI,
        74 => KeyCode::KeyJ,
        75 => KeyCode::KeyK,
        76 => KeyCode::KeyL,
        77 => KeyCode::KeyM,
        78 => KeyCode::KeyN,
        79 => KeyCode::KeyO,
        80 => KeyCode::KeyP,
        81 => KeyCode::KeyQ,
        82 => KeyCode::KeyR,
        83 => KeyCode::KeyS,
        84 => KeyCode::KeyT,
        85 => KeyCode::KeyU,
        86 => KeyCode::KeyV,
        87 => KeyCode::KeyW,
        88 => KeyCode::KeyX,
        89 => KeyCode::KeyY,
        90 => KeyCode::KeyZ,
        91 => KeyCode::BracketLeft,
        92 => KeyCode::Backslash,
        93 => KeyCode::BracketRight,
        96 => KeyCode::Backquote,
        256 => KeyCode::Escape,
        257 => KeyCode::Enter,
        258 => KeyCode::Tab,
        259 => KeyCode::Backspace,
        260 => KeyCode::Insert,
        261 => KeyCode::Delete,
        262 => KeyCode::ArrowRight,
        263 => KeyCode::ArrowLeft,
        264 => KeyCode::ArrowDown,
        265 => KeyCode::ArrowUp,
        266 => KeyCode::PageUp,
        267 => KeyCode::PageDown,
        268 => KeyCode::Home,
        269 => KeyCode::End,
        280 => KeyCode::CapsLock,
        281 => KeyCode::ScrollLock,
        282 => KeyCode::NumLock,
        283 => KeyCode::PrintScreen,
        284 => KeyCode::Pause,
        290 => KeyCode::F1,
        291 => KeyCode::F2,
        292 => KeyCode::F3,
        293 => KeyCode::F4,
        294 => KeyCode::F5,
        295 => KeyCode::F6,
        296 => KeyCode::F7,
        297 => KeyCode::F8,
        298 => KeyCode::F9,
        299 => KeyCode::F10,
        300 => KeyCode::F11,
        301 => KeyCode::F12,
        340 => KeyCode::ShiftLeft,
        341 => KeyCode::ControlLeft,
        342 => KeyCode::AltLeft,
        343 => KeyCode::SuperLeft,
        344 => KeyCode::ShiftRight,
        345 => KeyCode::ControlRight,
        346 => KeyCode::AltRight,
        347 => KeyCode::SuperRight,
        _ => return None,
    })
}
"""
    p.write_text(src + mapper_fn, encoding="utf-8")


def patch_save_rs(root: pathlib.Path) -> None:
    p = root / "crates/horizon-client/src/save.rs"
    src = p.read_text(encoding="utf-8")
    old_lock = """        try_lock(&file)
            .map_err(|_| format!("{} is already open in another instance", world.display()))?;"""
    new_lock = """        match try_lock(&file) {
            Ok(()) => {}
            #[cfg(target_os = "android")]
            Err(fs::TryLockError::Error(e)) => {
                log::warn!("Horizon: session.lock flock unsupported on {}: {e}", world.display());
            }
            Err(_) => {
                return Err(format!("{} is already open in another instance", world.display()).into());
            }
        }"""
    assert old_lock in src, "old_lock not found in save.rs"
    p.write_text(src.replace(old_lock, new_lock, 1), encoding="utf-8")


def patch_dns_srv(root: pathlib.Path) -> None:
    p = root / "crates/horizon-protocol/src/resolver/dns.rs"
    src = p.read_text(encoding="utf-8")
    old_fn = """#[cfg(unix)]
pub(super) fn system_name_servers() -> Vec<SocketAddr> {
    std::fs::read_to_string("/etc/resolv.conf")
        .map_or_else(|_| Vec::new(), |conf| name_servers(&conf))
}"""
    new_fn = """#[cfg(unix)]
pub(super) fn system_name_servers() -> Vec<SocketAddr> {
    let mut servers = std::fs::read_to_string("/etc/resolv.conf")
        .map_or_else(|_| Vec::new(), |conf| name_servers(&conf));
    #[cfg(target_os = "android")]
    {
        if let Ok(env_dns) = std::env::var("FCL_DNS_SERVERS") {
            for part in env_dns.split(',') {
                let s = part.trim();
                if let Ok(ip) = s.parse::<std::net::IpAddr>() {
                    let addr = SocketAddr::new(ip, 53);
                    if !servers.contains(&addr) {
                        servers.push(addr);
                    }
                }
            }
        }
        for fallback in ["1.1.1.1:53", "8.8.8.8:53", "1.0.0.1:53", "8.8.4.4:53"] {
            if let Ok(addr) = fallback.parse::<SocketAddr>() {
                if !servers.contains(&addr) {
                    servers.push(addr);
                }
            }
        }
    }
    servers
}"""
    assert old_fn in src, "old system_name_servers not found in resolver/dns.rs"
    p.write_text(src.replace(old_fn, new_fn, 1), encoding="utf-8")


def patch_wasm_host(root: pathlib.Path) -> None:
    # 1. Force Wasmtime Pulley bytecode interpreter on Android (avoids SELinux W^X / PROT_EXEC JIT blocks)
    rt = root / "crates/horizon-mod-wasm/src/runtime.rs"
    rt_src = rt.read_text(encoding="utf-8")
    if 'config.target("pulley64")' not in rt_src:
        anchor = "    config.epoch_interruption(ENGINE_CONFIG.1);"
        assert anchor in rt_src, "engine_config anchor not found in horizon-mod-wasm/src/runtime.rs"
        rt_src = rt_src.replace(
            anchor,
            anchor
            + '\n    #[cfg(target_os = "android")]\n'
            + '    if let Err(error) = config.target("pulley64") {\n'
            + '        log::warn!("Horizon wasm: failed to select pulley64 interpreter target: {error}");\n'
            + '    }',
            1,
        )
        rt.write_text(rt_src, encoding="utf-8")
    rt_src = rt.read_text(encoding="utf-8")
    if "0 => 100," in rt_src:
        rt_src = rt_src.replace(
            "0 => 100,",
            '0 => if cfg!(target_os = "android") { 4000 } else { 100 },',
            1,
        )
        rt.write_text(rt_src, encoding="utf-8")
        print("[PATCH OK] Raised Android WASM epoch_deadline 100ms -> 4000ms")

    # 2. Skip compile_child subprocess on Android (current_exe() is app_process64, not the Rust cdylib);
    #    compile in-process with Module::new(engine, bytes) using Pulley bytecode.
    mc = root / "crates/horizon-mod-wasm/src/module_cache.rs"
    mc_src = mc.read_text(encoding="utf-8")
    if 'target_os = "android"' not in mc_src:
        old_disabled = (
            "        if let Some(why) = &self.disabled {\n"
            "            #[cfg(unix)]\n"
            "            if let Some((_, timeout)) = child.as_ref() {"
        )
        new_disabled = (
            "        if let Some(why) = &self.disabled {\n"
            '            #[cfg(all(unix, not(target_os = "android")))]\n'
            "            if let Some((_, timeout)) = child.as_ref() {"
        )
        assert old_disabled in mc_src, "disabled compile_child anchor not found in module_cache.rs"
        mc_src = mc_src.replace(old_disabled, new_disabled, 1)
        mc_src = mc_src.replace(
            "            #[cfg(not(unix))]\n            let _ = why;",
            '            #[cfg(any(not(unix), target_os = "android"))]\n            let _ = why;',
            1,
        )
        old_run = (
            "        #[cfg(not(unix))]\n"
            "        let _ = child;\n"
            "        #[cfg(unix)]\n"
            "        if let Some((command, timeout)) = child {"
        )
        new_run = (
            '        #[cfg(any(not(unix), target_os = "android"))]\n'
            "        let _ = child;\n"
            '        #[cfg(all(unix, not(target_os = "android")))]\n'
            "        if let Some((command, timeout)) = child {"
        )
        assert old_run in mc_src, "compile_child run anchor not found in module_cache.rs"
        mc_src = mc_src.replace(old_run, new_run, 1)
        mc.write_text(mc_src, encoding="utf-8")

    # 3. Add horizon-mod-wasm + mod_platform (horizon-mod-api) as Android-only deps on horizon-client
    #    (no dependency cycle: horizon-mod-wasm does not depend on horizon-client).
    cargo_p = root / "crates/horizon-client/Cargo.toml"
    cargo_src = cargo_p.read_text(encoding="utf-8")
    marker = '[target.\'cfg(target_os = "android")\'.dependencies]'
    add_lines = []
    if 'horizon-mod-wasm = { path = "../horizon-mod-wasm" }' not in cargo_src:
        add_lines.append('horizon-mod-wasm = { path = "../horizon-mod-wasm" }')
    if 'mod_platform = { package = "horizon-mod-api", path = "../horizon-mod-api" }' not in cargo_src:
        add_lines.append('mod_platform = { package = "horizon-mod-api", path = "../horizon-mod-api" }')
    if add_lines:
        if marker in cargo_src:
            idx = cargo_src.index(marker) + len(marker)
            cargo_src = cargo_src[:idx] + "\n" + "\n".join(add_lines) + cargo_src[idx:]
        else:
            cargo_src += "\n\n" + marker + "\n" + "\n".join(add_lines) + "\n"
        cargo_p.write_text(cargo_src, encoding="utf-8")

    # 4. Embed horizon-wasm-std.wasm on Android (fixes Refusal::NoStd because current_exe() is app_process64)
    wasm_lib_p = root / "crates/horizon-mod-wasm/src/lib.rs"
    wasm_lib = wasm_lib_p.read_text(encoding="utf-8")
    wasm_std_file = root / "crates/horizon-mod-wasm/horizon-wasm-std.wasm"
    if wasm_std_file.is_file() and 'include_bytes!("../horizon-wasm-std.wasm")' not in wasm_lib:
        old_std = '.and_then(|exe| std::fs::read(exe.with_file_name("horizon-wasm-std.wasm")).ok());'
        new_std = (
            '.and_then(|exe| std::fs::read(exe.with_file_name("horizon-wasm-std.wasm")).ok())\n'
            "                .or_else(|| {\n"
            '                    #[cfg(target_os = "android")]\n'
            '                    {\n'
            '                        Some(include_bytes!("../horizon-wasm-std.wasm").to_vec())\n'
            '                    }\n'
            '                    #[cfg(not(target_os = "android"))]\n'
            '                    {\n'
            '                        None\n'
            '                    }\n'
            "                });"
        )
        assert old_std in wasm_lib, "horizon-wasm-std.wasm anchor not found in horizon-mod-wasm/src/lib.rs"
        wasm_lib = wasm_lib.replace(old_std, new_std, 1)
        wasm_lib_p.write_text(wasm_lib, encoding="utf-8")
        print(f"[PATCH OK] Embedded horizon-wasm-std.wasm ({wasm_std_file.stat().st_size} bytes)")
    else:
        print(f"[PATCH SKIP] horizon-wasm-std.wasm present={wasm_std_file.is_file()}")

    # 4b. Android uses Pulley64 interpreter (heap-allocated frames, not large native C stacks) and
    #     target_os="android" is not in horizon-guest-stack's linux cfg; skip GuestStackUnavailable.
    gs_p = root / "crates/horizon-guest-stack/src/lib.rs"
    gs_src = gs_p.read_text(encoding="utf-8")
    if 'target_os = "android"' not in gs_src:
        old_gs_263 = (
            '    #[cfg(not(any(target_os = "linux", target_vendor = "apple", windows)))]\n'
            '    return Err("GuestStackUnavailable: stack inspection is unsupported on this platform");\n'
            '    #[cfg(any(target_os = "linux", target_vendor = "apple", windows))]\n'
            '    Ok(())'
        )
        old_gs_2641 = (
            "    #[cfg(not(any(\n"
            '        target_os = "linux",\n'
            '        target_os = "freebsd",\n'
            '        target_vendor = "apple",\n'
            "        windows\n"
            "    )))]\n"
            "    return Err((\n"
            "        usize::MAX,\n"
            '        "GuestStackUnavailable: stack inspection is unsupported on this platform",\n'
            "    ));\n"
            "    #[cfg(any(\n"
            '        target_os = "linux",\n'
            '        target_os = "freebsd",\n'
            '        target_vendor = "apple",\n'
            "        windows\n"
            "    ))]\n"
            "    Ok(enough_from)"
        )
        if old_gs_263 in gs_src:
            gs_src = gs_src.replace(
                old_gs_263,
                '    #[cfg(not(any(target_os = "linux", target_os = "android", target_vendor = "apple", windows)))]\n'
                '    return Err("GuestStackUnavailable: stack inspection is unsupported on this platform");\n'
                '    #[cfg(any(target_os = "linux", target_os = "android", target_vendor = "apple", windows))]\n'
                "    Ok(())",
                1,
            )
            gs_p.write_text(gs_src, encoding="utf-8")
            print("[PATCH OK] horizon-guest-stack Android bypass (26.3)")
        elif old_gs_2641 in gs_src:
            gs_src = gs_src.replace(
                old_gs_2641,
                "    #[cfg(not(any(\n"
                '        target_os = "linux",\n'
                '        target_os = "android",\n'
                '        target_os = "freebsd",\n'
                '        target_vendor = "apple",\n'
                "        windows\n"
                "    )))]\n"
                "    return Err((\n"
                "        usize::MAX,\n"
                '        "GuestStackUnavailable: stack inspection is unsupported on this platform",\n'
                "    ));\n"
                "    #[cfg(any(\n"
                '        target_os = "linux",\n'
                '        target_os = "android",\n'
                '        target_os = "freebsd",\n'
                '        target_vendor = "apple",\n'
                "        windows\n"
                "    ))]\n"
                "    Ok(enough_from)",
                1,
            )
            gs_p.write_text(gs_src, encoding="utf-8")
            print("[PATCH OK] horizon-guest-stack Android bypass (26.4.1)")
        else:
            raise AssertionError("GuestStackUnavailable anchor not found in horizon-guest-stack/src/lib.rs")

    # 5. Detect 26.3 vs 26.4.1 APIs cleanly from horizon-mod-wasm/src/lib.rs & horizon-mod-host/src/loading.rs
    is_2641 = "pub fn publish(self)" in wasm_lib
    loading_src = (root / "crates/horizon-mod-host/src/loading.rs").read_text(encoding="utf-8")
    has_trace_slots = "profiler_trace_set:" in loading_src

    extra_slots = (
        "                profiler_rotate: mod_platform::__private::profiler::rotate,\n"
        "                profiler_trace_set: mod_platform::__private::profiler::trace_set,\n"
        "                profiler_trace_take: mod_platform::__private::profiler::trace_take,\n"
        "                profiler_set_turn: mod_platform::__private::profiler::set_turn,\n"
        if has_trace_slots
        else ""
    )

    if is_2641:
        load_and_install = (
            "            let (wasm, _packages) = horizon_mod_wasm::load_installed(\n"
            "                launch,\n"
            "                &crate::logging::player_dir(),\n"
            "                &[],\n"
            "                &[],\n"
            "                &[],\n"
            "            );\n"
            '            wlog(format!("Horizon wasm: discovered {} mod(s), {} refused", wasm.manifests().len(), wasm.refused.len()));\n'
            "            for m in wasm.manifests() {\n"
            '                wlog(format!("Horizon wasm: loaded mod {} v{}", m.id, m.version));\n'
            "            }\n"
            "            for (id, why) in &wasm.refused {\n"
            '                wlog(format!("Horizon wasm: refused mod {id}: {why:?}"));\n'
            "            }\n"
            "            if let Err(refused) = wasm.initialize(&[]) {\n"
            "                for (id, why) in refused {\n"
            '                    wlog(format!("Horizon wasm: init failed for {id}: {why:?}"));\n'
            "                }\n"
            "            }\n"
            "            let entries = wasm.publish();\n"
            '            wlog(format!("Horizon wasm: installed {} mod entry/entries (pulley64)", entries.len()));\n'
            "            mod_platform::__private::install(entries.into());\n"
        )
    else:
        load_and_install = (
            "            let mut wasm = horizon_mod_wasm::load_installed(\n"
            "                launch,\n"
            "                &crate::logging::player_dir(),\n"
            "            );\n"
            '            wlog(format!("Horizon wasm: discovered {} mod(s), {} refused", wasm.manifests.len(), wasm.refused.len()));\n'
            "            for m in &wasm.manifests {\n"
            '                wlog(format!("Horizon wasm: loaded mod {} v{}", m.id, m.version));\n'
            "            }\n"
            "            for (id, why) in &wasm.refused {\n"
            '                wlog(format!("Horizon wasm: refused mod {id}: {why:?}"));\n'
            "            }\n"
            "            if let Err(refused) = wasm.initialize(&[]) {\n"
            "                for (id, why) in refused {\n"
            '                    wlog(format!("Horizon wasm: init failed for {id}: {why:?}"));\n'
            "                }\n"
            "            }\n"
            "            let entries = std::mem::take(&mut wasm.mods);\n"
            '            wlog(format!("Horizon wasm: installed {} mod entry/entries (pulley64)", entries.len()));\n'
            "            mod_platform::__private::install(entries.into());\n"
        )

    # 5. Add init_wasm_mods() into crates/horizon-client/src/android/mod.rs
    mod_p = root / "crates/horizon-client/src/android/mod.rs"
    mod_src = mod_p.read_text(encoding="utf-8")
    if "pub(crate) fn init_wasm_mods(" not in mod_src:
        mod_src += (
            "\npub(crate) fn init_wasm_mods(launch: &horizon_mod_package::selection::LaunchArguments) {\n"
            "    static ONCE: std::sync::Once = std::sync::Once::new();\n"
            "    ONCE.call_once(|| {\n"
            "        let game_dir = &launch.context.game_dir;\n"
            '        let wasm_log_dir = game_dir.parent()\n'
            '            .and_then(|p| std::fs::read_to_string(p.join("launcher/fcl_log_dir.txt")).ok())\n'
            '            .map(|s| s.trim().to_owned())\n'
            '            .filter(|s| !s.is_empty())\n'
            '            .map(std::path::PathBuf::from)\n'
            '            .unwrap_or_else(|| std::path::PathBuf::from("/storage/emulated/0/FCL/log"));\n'
            '        let _ = std::fs::create_dir_all(&wasm_log_dir);\n'
            '        let wasm_log_path = wasm_log_dir.join("horizon-wasm.txt");\n'
            '        let mut diag = String::new();\n'
            '        let mut wlog = |msg: String| {\n'
            '            log::info!("{msg}");\n'
            '            diag.push_str(&msg);\n'
            '            diag.push(\'\\n\');\n'
            '            let _ = std::fs::write(&wasm_log_path, &diag);\n'
            '        };\n'
            '        wlog(format!("Horizon wasm: init (game_dir={})", game_dir.display()));\n'
            '        let mods_dir = game_dir.join("horizon-mods");\n'
            '        match std::fs::read_dir(&mods_dir) {\n'
            '            Ok(rd) => {\n'
            '                let mut names: Vec<String> = rd.flatten().map(|e| e.file_name().to_string_lossy().to_string()).collect();\n'
            '                names.sort();\n'
            '                wlog(format!("Horizon wasm: horizon-mods/ entries ({}): {:?}", names.len(), names));\n'
            '            }\n'
            '            Err(e) => wlog(format!("Horizon wasm: horizon-mods/ unreadable: {e}")),\n'
            '        }\n'
            '        let cfg_path = game_dir.join("horizon-mods.txt");\n'
            '        match std::fs::read_to_string(&cfg_path) {\n'
            '            Ok(txt) => wlog(format!("Horizon wasm: horizon-mods.txt:\\n{txt}")),\n'
            '            Err(e) => wlog(format!("Horizon wasm: horizon-mods.txt unreadable: {e}")),\n'
            '        }\n'
            "        if let Err(error) = mod_platform::__private::initialize() {\n"
            '            wlog(format!("Horizon wasm: mod instrumentation unavailable: {error}"));\n'
            "            return;\n"
            "        }\n"
            "        let _ = horizon_engine_slots::install_platform(horizon_engine_slots::Platform {\n"
            "            install_packages: mod_platform::__private::install_packages,\n"
            "            install_registration_data: mod_platform::__private::install_registration_data,\n"
            "            install_parts: mod_platform::__private::install_parts,\n"
            "            profiler_is_enabled: mod_platform::__private::profiler::is_enabled,\n"
            "            profiler_start: mod_platform::__private::profiler::start,\n"
            "            profiler_stop: mod_platform::__private::profiler::stop,\n"
            "            profiler_summary: mod_platform::__private::profiler::summary,\n"
            "            profiler_firefox_profile: mod_platform::__private::profiler::firefox_profile,\n"
            f"{extra_slots}"
            "        });\n"
            "        crate::entry::runtime_environment::capture(launch);\n"
            "        crate::entry::install_client_hooks();\n"
            "        {\n"
            f"{load_and_install}"
            '            wlog(format!("Horizon wasm: mod_platform::mods().len()={}", mod_platform::__private::mods().len()));\n'
            '            wlog("Horizon wasm: load complete (awaiting registration phase)".to_owned());\n'
            "        }\n"
            "    });\n"
            "}\n"
        )
        mod_p.write_text(mod_src, encoding="utf-8")

    # 6. Call crate::android::init_wasm_mods(&launch) + desktop Registration/Setup phase inside AndroidGame::start
    ga_candidates = [
        root / "crates/horizon-client/src/game/android.rs",
        root / "crates/horizon-client/src/game/runtime/android.rs",
    ]
    ga_patched = False
    for ga_p in ga_candidates:
        if not ga_p.is_file():
            continue
        ga_src = ga_p.read_text(encoding="utf-8")
        if "horizon_engine_slots::seal()" in ga_src:
            ga_patched = True
            break
        anchor = "        let options = Options::read(Options::validate(launch)?."
        if anchor in ga_src:
            ga_src = ga_src.replace(
                anchor,
                "        crate::android::init_wasm_mods(&launch);\n"
                "        let mut options = Options::read(Options::validate(launch)?.",
                1,
            ) if "init_wasm_mods(&launch)" not in ga_src else ga_src.replace(
                anchor,
                "        let mut options = Options::read(Options::validate(launch)?.",
                1,
            )
            vr_anchor = "        let vanilla_root = options.resources.clone();"
            if vr_anchor in ga_src:
                reg_block = (
                    vr_anchor
                    + "\n        {\n"
                    + "            let mod_list = horizon_mod_package::mod_list::ModList::load(&home);\n"
                    + "            options.mods.select(&home, &mod_list.enabled);\n"
                    + "            let mod_phase = mod_api::__private::PhaseOwner::new(mod_api::__private::ModPhase::Packages);\n"
                    + "            let _ = api_values::install_packages(options.mods.native.packages(), &options.mods.selected);\n"
                    + "            if let Err(e) = mods::install_registration_data(&vanilla_root) {\n"
                    + '                log::warn!("Horizon wasm: install_registration_data: {e}");\n'
                    + "            }\n"
                    + "            let _ = horizon_engine_slots::seal();\n"
                    + "            if let Err(e) = mod_phase.advance(mod_api::__private::ModPhase::Registration) {\n"
                    + '                log::warn!("Horizon wasm: advance(Registration): {e}");\n'
                    + "            }\n"
                    + "            if let Err(e) = crate::game::part_admission::admit_parts(mod_api::__private::mods()) {\n"
                    + '                log::warn!("Horizon wasm: admit_parts: {e}");\n'
                    + "            }\n"
                    + "            let _ = mods::register_components(&vanilla_root);\n"
                    + "            mods::register_standalone_models(options.execution_role);\n"
                    + "            mods::register_layer_definitions(options.execution_role, &vanilla_root);\n"
                    + "            mods::register_debug_entries(options.execution_role);\n"
                    + "            mods::register_gui_layers(options.execution_role);\n"
                    + "            mods::register_map_decoration_types();\n"
                    + "            mods::register_range_select_item_model_properties(options.execution_role);\n"
                    + "            mods::register_select_item_model_properties(options.execution_role);\n"
                    + "            mods::register_resource_sources(options.execution_role);\n"
                    + "            mods::register_enchantment_damage_effects();\n"
                    + "            mods::register_client_presentations(options.execution_role);\n"
                    + "            mods::register_meshing(options.execution_role);\n"
                    + "            mods::register_particles(options.execution_role);\n"
                    + "            if let Err(e) = mods::freeze_declarations() {\n"
                    + '                log::warn!("Horizon wasm: freeze_declarations: {e}");\n'
                    + "            }\n"
                    + "            if let Err(e) = mod_phase.advance(mod_api::__private::ModPhase::Setup) {\n"
                    + '                log::warn!("Horizon wasm: advance(Setup): {e}");\n'
                    + "            }\n"
                    + '            log::info!("Horizon wasm: registration & setup phase complete");\n'
                    + "        }"
                )
                ga_src = ga_src.replace(vr_anchor, reg_block, 1)
            ga_p.write_text(ga_src, encoding="utf-8")
            ga_patched = True
            break
    assert ga_patched, "Options::validate(launch) anchor not found in game/**/android.rs"
    print(f"[PATCH OK] patch_wasm_host (is_2641={is_2641}, has_trace_slots={has_trace_slots})")


def main() -> None:
    root = pathlib.Path(sys.argv[1]).resolve()
    patch_mod_rs(root)
    patch_jni_rs(root)
    patch_audio_rs(root)
    patch_install_rs(root)
    patch_launcher_rs(root)
    patch_gfx_rs(root)
    patch_game_android_rs(root)
    patch_save_rs(root)
    patch_dns_srv(root)
    patch_wasm_host(root)
    print("Successfully patched Horizon Android (AudioTrack + FCL account/skin + FCL JNI input + screen-on fix + Android save lock + DNS SRV + WASM Pulley host + no launcher UI)!")


if __name__ == "__main__":
    main()
