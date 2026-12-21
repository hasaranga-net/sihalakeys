//! Android JNI bridge exposing `KeyboardEngine` to `com.sihalakeys.ime.RustEngine`.

use jni::objects::{JClass, JString};
use jni::sys::{jlong, jstring};
use jni::JNIEnv;

use crate::phonetic::transliterate;
use crate::{EngineOutput, InputMode, KeyboardEngine, KeyboardLayer};

fn to_jstring(env: &JNIEnv, value: &str) -> jstring {
    env.new_string(value)
        .expect("failed to allocate Java string")
        .into_raw()
}

fn output_to_jstring(env: &JNIEnv, output: &EngineOutput) -> jstring {
    to_jstring(env, &output.to_json())
}

unsafe fn engine_mut<'a>(handle: jlong) -> &'a mut KeyboardEngine {
    debug_assert!(handle != 0, "null KeyboardEngine handle");
    &mut *(handle as *mut KeyboardEngine)
}

#[no_mangle]
pub extern "system" fn Java_com_sihalakeys_ime_RustEngine_nativeCreate(
    _env: JNIEnv,
    _class: JClass,
) -> jlong {
    let _ = android_logger::init_once(
        android_logger::Config::default()
            .with_max_level(log::LevelFilter::Info)
            .with_tag("SihalaKeysRust"),
    );
    Box::into_raw(Box::new(KeyboardEngine::new())) as jlong
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_sihalakeys_ime_RustEngine_nativeDestroy(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) {
    if handle != 0 {
        drop(Box::from_raw(handle as *mut KeyboardEngine));
    }
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_sihalakeys_ime_RustEngine_nativeProcessKey(
    mut env: JNIEnv,
    _class: JClass,
    handle: jlong,
    text: JString,
) -> jstring {
    let input: String = env
        .get_string(&text)
        .map(|s| s.into())
        .unwrap_or_default();
    let out = engine_mut(handle).process_key(&input);
    output_to_jstring(&env, &out)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_sihalakeys_ime_RustEngine_nativeBackspace(
    env: JNIEnv,
    _class: JClass,
    handle: jlong,
) -> jstring {
    let out = engine_mut(handle).backspace();
    output_to_jstring(&env, &out)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_sihalakeys_ime_RustEngine_nativeSpace(
    env: JNIEnv,
    _class: JClass,
    handle: jlong,
) -> jstring {
    let out = engine_mut(handle).space();
    output_to_jstring(&env, &out)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_sihalakeys_ime_RustEngine_nativeEnter(
    env: JNIEnv,
    _class: JClass,
    handle: jlong,
) -> jstring {
    let out = engine_mut(handle).enter();
    output_to_jstring(&env, &out)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_sihalakeys_ime_RustEngine_nativeCommitComposing(
    env: JNIEnv,
    _class: JClass,
    handle: jlong,
) -> jstring {
    let out = engine_mut(handle).commit_composing();
    output_to_jstring(&env, &out)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_sihalakeys_ime_RustEngine_nativeClearBuffers(
    env: JNIEnv,
    _class: JClass,
    handle: jlong,
) -> jstring {
    let out = engine_mut(handle).clear_buffers();
    output_to_jstring(&env, &out)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_sihalakeys_ime_RustEngine_nativeSelectSuggestion(
    mut env: JNIEnv,
    _class: JClass,
    handle: jlong,
    word: JString,
) -> jstring {
    let input: String = env
        .get_string(&word)
        .map(|s| s.into())
        .unwrap_or_default();
    let out = engine_mut(handle).select_suggestion(&input);
    output_to_jstring(&env, &out)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_sihalakeys_ime_RustEngine_nativeInsertEmoji(
    mut env: JNIEnv,
    _class: JClass,
    handle: jlong,
    emoji: JString,
) -> jstring {
    let input: String = env
        .get_string(&emoji)
        .map(|s| s.into())
        .unwrap_or_default();
    let out = engine_mut(handle).insert_emoji(&input);
    output_to_jstring(&env, &out)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_sihalakeys_ime_RustEngine_nativeSetMode(
    mut env: JNIEnv,
    _class: JClass,
    handle: jlong,
    mode: JString,
) -> jstring {
    let mode_str: String = env
        .get_string(&mode)
        .map(|s| s.into())
        .unwrap_or_default();
    let out = engine_mut(handle).set_mode(InputMode::from_str_lossy(&mode_str));
    output_to_jstring(&env, &out)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_sihalakeys_ime_RustEngine_nativeCycleMode(
    env: JNIEnv,
    _class: JClass,
    handle: jlong,
) -> jstring {
    let out = engine_mut(handle).cycle_mode();
    output_to_jstring(&env, &out)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_sihalakeys_ime_RustEngine_nativeToggleShift(
    env: JNIEnv,
    _class: JClass,
    handle: jlong,
) -> jstring {
    let out = engine_mut(handle).toggle_shift();
    output_to_jstring(&env, &out)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_sihalakeys_ime_RustEngine_nativeSetLayer(
    mut env: JNIEnv,
    _class: JClass,
    handle: jlong,
    layer: JString,
) -> jstring {
    let layer_str: String = env
        .get_string(&layer)
        .map(|s| s.into())
        .unwrap_or_default();
    let out = engine_mut(handle).set_layer(KeyboardLayer::from_str_lossy(&layer_str));
    output_to_jstring(&env, &out)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_sihalakeys_ime_RustEngine_nativeGetLayout(
    env: JNIEnv,
    _class: JClass,
    handle: jlong,
) -> jstring {
    let json = engine_mut(handle).current_layout_json();
    to_jstring(&env, &json)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_sihalakeys_ime_RustEngine_nativeGetEmojis(
    env: JNIEnv,
    _class: JClass,
    handle: jlong,
) -> jstring {
    let json = engine_mut(handle).emojis_json();
    to_jstring(&env, &json)
}

#[no_mangle]
pub unsafe extern "system" fn Java_com_sihalakeys_ime_RustEngine_nativeGetState(
    env: JNIEnv,
    _class: JClass,
    handle: jlong,
) -> jstring {
    let out = engine_mut(handle).state_output(false);
    output_to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_sihalakeys_ime_RustEngine_nativeTransliterate(
    mut env: JNIEnv,
    _class: JClass,
    input: JString,
) -> jstring {
    let text: String = env
        .get_string(&input)
        .map(|s| s.into())
        .unwrap_or_default();
    let converted = transliterate(&text);
    to_jstring(&env, &converted)
}
