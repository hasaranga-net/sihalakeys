//! Core Rust engine for **SihalaKeys** — a Helakuru-style Sinhala & English
//! Android keyboard engine.
//!
//! All text composition logic lives here so it can be unit-tested on the host
//! and compiled to native Android `.so` libraries via JNI (`jni_bridge`).

pub mod dictionary;
pub mod emoji;
pub mod json;
pub mod layouts;
pub mod phonetic;
pub mod wijesekera;

#[cfg(target_os = "android")]
pub mod jni_bridge;

use crate::dictionary::{exact_sinhala, lookup_english, lookup_sinhala, lookup_sinhala_prefix};
use crate::emoji::emoji_categories_json;
use crate::layouts::{build_layout, KeyboardLayout};
use crate::phonetic::{transliterate, transliterate_variants};
use crate::wijesekera::WijesekeraState;

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum InputMode {
    /// Helakuru-style Singlish -> Sinhala phonetic typing.
    Phonetic,
    /// Traditional Sri Lankan Wijesekera layout with Kombuwa reordering.
    Wijesekera,
    /// Standard English QWERTY.
    English,
}

impl InputMode {
    pub fn from_str_lossy(s: &str) -> Self {
        match s.to_ascii_lowercase().as_str() {
            "wijesekera" | "wije" => Self::Wijesekera,
            "english" | "en" => Self::English,
            _ => Self::Phonetic,
        }
    }

    pub fn cycle_next(self) -> Self {
        match self {
            Self::Phonetic => Self::Wijesekera,
            Self::Wijesekera => Self::English,
            Self::English => Self::Phonetic,
        }
    }

    pub fn as_str(self) -> &'static str {
        match self {
            Self::Phonetic => "phonetic",
            Self::Wijesekera => "wijesekera",
            Self::English => "english",
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum KeyboardLayer {
    Alpha,
    Symbols,
    Symbols2,
}

impl KeyboardLayer {
    pub fn from_str_lossy(s: &str) -> Self {
        match s.to_ascii_lowercase().as_str() {
            "symbols" | "sym" => Self::Symbols,
            "symbols2" | "sym2" => Self::Symbols2,
            _ => Self::Alpha,
        }
    }

    pub fn as_str(self) -> &'static str {
        match self {
            Self::Alpha => "alpha",
            Self::Symbols => "symbols",
            Self::Symbols2 => "symbols2",
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum ShiftState {
    Off,
    Once,
    Lock,
}

impl ShiftState {
    pub fn as_str(self) -> &'static str {
        match self {
            Self::Off => "off",
            Self::Once => "once",
            Self::Lock => "lock",
        }
    }
}

/// Output instruction returned to the Android `InputMethodService` after every event.
#[derive(Debug, Clone)]
pub struct EngineOutput {
    /// Number of UTF-16 code units (or chars via Kotlin `deleteSurroundingText`) to delete
    /// immediately before the cursor before committing `commit_text`.
    pub delete_before_cursor: usize,
    /// Finalized text to commit into the editor.
    pub commit_text: String,
    /// Active composing text shown inline (underlined) in the editor.
    pub composing_text: String,
    /// Raw ASCII Singlish buffer (displayed subtly in the suggestion bar in Phonetic mode).
    pub raw_input: String,
    /// Ranked candidate words shown in the suggestion strip.
    pub suggestions: Vec<String>,
    pub mode: InputMode,
    pub layer: KeyboardLayer,
    pub shift: ShiftState,
    /// True when the Android view should re-fetch `get_layout_json()` and redraw keys.
    pub layout_changed: bool,
    /// True when the IME should send the editor's Enter/IME action instead of `\n`.
    pub perform_enter_action: bool,
}

impl EngineOutput {
    pub fn to_json(&self) -> String {
        format!(
            "{{\"delete_before_cursor\":{},\"commit_text\":{},\"composing_text\":{},\"raw_input\":{},\"suggestions\":{},\"mode\":{},\"layer\":{},\"shift\":{},\"layout_changed\":{},\"perform_enter_action\":{}}}",
            self.delete_before_cursor,
            json::escape(&self.commit_text),
            json::escape(&self.composing_text),
            json::escape(&self.raw_input),
            json::str_array(&self.suggestions),
            json::escape(self.mode.as_str()),
            json::escape(self.layer.as_str()),
            json::escape(self.shift.as_str()),
            self.layout_changed,
            self.perform_enter_action
        )
    }
}

/// Stateful keyboard engine holding the active mode, shift state, phonetic buffer,
/// and Wijesekera Kombuwa state.
pub struct KeyboardEngine {
    mode: InputMode,
    layer: KeyboardLayer,
    shift: ShiftState,
    /// Raw Singlish letters currently being composed in Phonetic mode.
    raw_buffer: String,
    /// Active Sinhala word being composed in Wijesekera mode (for predictions).
    wije_word: String,
    /// Previous committed character in Wijesekera mode (for pillam composition).
    wije_prev_char: Option<char>,
    /// Kombuwa reordering state.
    wije_state: WijesekeraState,
    /// Active English word prefix being typed (for suggestions).
    en_buffer: String,
}

impl Default for KeyboardEngine {
    fn default() -> Self {
        Self::new()
    }
}

impl KeyboardEngine {
    pub fn new() -> Self {
        Self {
            mode: InputMode::Phonetic,
            layer: KeyboardLayer::Alpha,
            shift: ShiftState::Off,
            raw_buffer: String::new(),
            wije_word: String::new(),
            wije_prev_char: None,
            wije_state: WijesekeraState::new(),
            en_buffer: String::new(),
        }
    }

    pub fn mode(&self) -> InputMode {
        self.mode
    }

    pub fn layer(&self) -> KeyboardLayer {
        self.layer
    }

    pub fn shift(&self) -> ShiftState {
        self.shift
    }

    pub fn current_layout(&self) -> KeyboardLayout {
        build_layout(self.mode, self.layer, self.shift)
    }

    pub fn current_layout_json(&self) -> String {
        self.current_layout().to_json()
    }

    pub fn emojis_json(&self) -> String {
        emoji_categories_json()
    }

    pub fn state_output(&self, layout_changed: bool) -> EngineOutput {
        let (composing_text, suggestions) = self.compute_composing_and_suggestions();
        EngineOutput {
            delete_before_cursor: 0,
            commit_text: String::new(),
            composing_text,
            raw_input: self.raw_buffer.clone(),
            suggestions,
            mode: self.mode,
            layer: self.layer,
            shift: self.shift,
            layout_changed,
            perform_enter_action: false,
        }
    }

    fn compute_composing_and_suggestions(&self) -> (String, Vec<String>) {
        match self.mode {
            InputMode::Phonetic => {
                if self.raw_buffer.is_empty() {
                    let defaults = vec![
                        "කොහොමද".to_string(),
                        "ආයුබෝවන්".to_string(),
                        "හොඳයි".to_string(),
                        "ස්තූතියි".to_string(),
                    ];
                    return (String::new(), defaults);
                }

                let mut suggestions = Vec::new();
                // 1. Exact dictionary word gets top spot for authentic Helakuru feel.
                let exact = exact_sinhala(&self.raw_buffer);
                if let Some(w) = exact {
                    suggestions.push(w.to_string());
                }
                // 2. Phonetic variants next.
                for v in transliterate_variants(&self.raw_buffer) {
                    if !suggestions.contains(&v) {
                        suggestions.push(v);
                    }
                }
                // 3. Dictionary prefix completions.
                for d in lookup_sinhala(&self.raw_buffer, 5) {
                    if !suggestions.contains(&d) {
                        suggestions.push(d);
                    }
                }
                suggestions.truncate(5);

                let composing = exact
                    .map(str::to_string)
                    .unwrap_or_else(|| transliterate(&self.raw_buffer));
                (composing, suggestions)
            }
            InputMode::Wijesekera => {
                if self.wije_word.is_empty() {
                    let defaults = vec![
                        "මම".to_string(),
                        "ඔයා".to_string(),
                        "අපි".to_string(),
                        "සිංහල".to_string(),
                    ];
                    return (String::new(), defaults);
                }
                let suggestions = lookup_sinhala_prefix(&self.wije_word, 5);
                (String::new(), suggestions)
            }
            InputMode::English => {
                if self.en_buffer.is_empty() {
                    let defaults = vec![
                        "Hi".to_string(),
                        "Hello".to_string(),
                        "Thanks".to_string(),
                        "Okay".to_string(),
                    ];
                    return (String::new(), defaults);
                }
                let mut suggestions = lookup_english(&self.en_buffer, 4);
                if !suggestions.contains(&self.en_buffer) {
                    suggestions.insert(0, self.en_buffer.clone());
                }
                suggestions.truncate(5);
                (String::new(), suggestions)
            }
        }
    }

    fn consume_once_shift(&mut self) -> bool {
        if self.shift == ShiftState::Once {
            self.shift = ShiftState::Off;
            true
        } else {
            false
        }
    }

    /// Processes a character key press.
    pub fn process_key(&mut self, text: &str) -> EngineOutput {
        if text.is_empty() {
            return self.state_output(false);
        }

        // Non-alpha symbols or punctuation commit any active phonetic buffer first.
        let is_ascii_letter = text.len() == 1 && text.chars().next().is_some_and(|c| c.is_ascii_alphabetic());

        match self.mode {
            InputMode::Phonetic => {
                if is_ascii_letter && self.layer == KeyboardLayer::Alpha {
                    self.raw_buffer.push_str(text);
                    let layout_changed = self.consume_once_shift();
                    return self.state_output(layout_changed);
                }

                // Commit active composing word + the punctuation/symbol.
                let committed_word = self.flush_phonetic_word();
                let layout_changed = self.consume_once_shift();
                let mut commit_text = committed_word;
                commit_text.push_str(text);

                let (_, suggestions) = self.compute_composing_and_suggestions();
                EngineOutput {
                    delete_before_cursor: 0,
                    commit_text,
                    composing_text: String::new(),
                    raw_input: String::new(),
                    suggestions,
                    mode: self.mode,
                    layer: self.layer,
                    shift: self.shift,
                    layout_changed,
                    perform_enter_action: false,
                }
            }
            InputMode::Wijesekera => {
                if self.layer != KeyboardLayer::Alpha {
                    self.wije_state.reset();
                    self.wije_word.clear();
                    self.wije_prev_char = text.chars().last();
                    let layout_changed = self.consume_once_shift();
                    let (_, suggestions) = self.compute_composing_and_suggestions();
                    return EngineOutput {
                        delete_before_cursor: 0,
                        commit_text: text.to_string(),
                        composing_text: String::new(),
                        raw_input: String::new(),
                        suggestions,
                        mode: self.mode,
                        layer: self.layer,
                        shift: self.shift,
                        layout_changed,
                        perform_enter_action: false,
                    };
                }

                // Handle multi-char keys like `්‍ය` or `ළු` cleanly.
                let chars: Vec<char> = text.chars().collect();
                if chars.len() == 1 {
                    let ch = chars[0];
                    let (del, insert) = self.wije_state.process_char(ch, self.wije_prev_char);
                    if ch.is_ascii_punctuation() || ch.is_whitespace() {
                        self.wije_word.clear();
                        self.wije_prev_char = Some(ch);
                    } else {
                        for _ in 0..del {
                            self.wije_word.pop();
                        }
                        self.wije_word.push_str(&insert);
                        self.wije_prev_char = insert.chars().last();
                    }
                    let layout_changed = self.consume_once_shift();
                    let (_, suggestions) = self.compute_composing_and_suggestions();
                    EngineOutput {
                        delete_before_cursor: del,
                        commit_text: insert,
                        composing_text: String::new(),
                        raw_input: String::new(),
                        suggestions,
                        mode: self.mode,
                        layer: self.layer,
                        shift: self.shift,
                        layout_changed,
                        perform_enter_action: false,
                    }
                } else {
                    self.wije_state.reset();
                    self.wije_word.push_str(text);
                    self.wije_prev_char = text.chars().last();
                    let layout_changed = self.consume_once_shift();
                    let (_, suggestions) = self.compute_composing_and_suggestions();
                    EngineOutput {
                        delete_before_cursor: 0,
                        commit_text: text.to_string(),
                        composing_text: String::new(),
                        raw_input: String::new(),
                        suggestions,
                        mode: self.mode,
                        layer: self.layer,
                        shift: self.shift,
                        layout_changed,
                        perform_enter_action: false,
                    }
                }
            }
            InputMode::English => {
                if is_ascii_letter {
                    self.en_buffer.push_str(text);
                } else {
                    self.en_buffer.clear();
                }
                let layout_changed = self.consume_once_shift();
                let (_, suggestions) = self.compute_composing_and_suggestions();
                EngineOutput {
                    delete_before_cursor: 0,
                    commit_text: text.to_string(),
                    composing_text: String::new(),
                    raw_input: String::new(),
                    suggestions,
                    mode: self.mode,
                    layer: self.layer,
                    shift: self.shift,
                    layout_changed,
                    perform_enter_action: false,
                }
            }
        }
    }

    fn flush_phonetic_word(&mut self) -> String {
        if self.raw_buffer.is_empty() {
            return String::new();
        }
        let word = exact_sinhala(&self.raw_buffer)
            .map(str::to_string)
            .unwrap_or_else(|| transliterate(&self.raw_buffer));
        self.raw_buffer.clear();
        word
    }

    /// Clears all composing/prediction buffers without committing any text.
    /// Used when the user moves the cursor, selects text, or deletes a selection.
    pub fn clear_buffers(&mut self) -> EngineOutput {
        self.raw_buffer.clear();
        self.wije_word.clear();
        self.wije_prev_char = None;
        self.wije_state.reset();
        self.en_buffer.clear();
        self.state_output(false)
    }

    /// Commits any active composing text without inserting a space.
    pub fn commit_composing(&mut self) -> EngineOutput {
        let committed = match self.mode {
            InputMode::Phonetic => self.flush_phonetic_word(),
            InputMode::Wijesekera => {
                self.wije_state.reset();
                self.wije_word.clear();
                self.wije_prev_char = None;
                String::new()
            }
            InputMode::English => {
                self.en_buffer.clear();
                String::new()
            }
        };
        let (_, suggestions) = self.compute_composing_and_suggestions();
        EngineOutput {
            delete_before_cursor: 0,
            commit_text: committed,
            composing_text: String::new(),
            raw_input: String::new(),
            suggestions,
            mode: self.mode,
            layer: self.layer,
            shift: self.shift,
            layout_changed: false,
            perform_enter_action: false,
        }
    }

    /// Handles the Backspace key.
    pub fn backspace(&mut self) -> EngineOutput {
        match self.mode {
            InputMode::Phonetic => {
                if !self.raw_buffer.is_empty() {
                    self.raw_buffer.pop();
                    return self.state_output(false);
                }
                let (_, suggestions) = self.compute_composing_and_suggestions();
                EngineOutput {
                    delete_before_cursor: 1,
                    commit_text: String::new(),
                    composing_text: String::new(),
                    raw_input: String::new(),
                    suggestions,
                    mode: self.mode,
                    layer: self.layer,
                    shift: self.shift,
                    layout_changed: false,
                    perform_enter_action: false,
                }
            }
            InputMode::Wijesekera => {
                self.wije_state.reset();
                self.wije_word.pop();
                self.wije_prev_char = self.wije_word.chars().last();
                let (_, suggestions) = self.compute_composing_and_suggestions();
                EngineOutput {
                    delete_before_cursor: 1,
                    commit_text: String::new(),
                    composing_text: String::new(),
                    raw_input: String::new(),
                    suggestions,
                    mode: self.mode,
                    layer: self.layer,
                    shift: self.shift,
                    layout_changed: false,
                    perform_enter_action: false,
                }
            }
            InputMode::English => {
                self.en_buffer.pop();
                let (_, suggestions) = self.compute_composing_and_suggestions();
                EngineOutput {
                    delete_before_cursor: 1,
                    commit_text: String::new(),
                    composing_text: String::new(),
                    raw_input: String::new(),
                    suggestions,
                    mode: self.mode,
                    layer: self.layer,
                    shift: self.shift,
                    layout_changed: false,
                    perform_enter_action: false,
                }
            }
        }
    }

    /// Handles the Space bar.
    pub fn space(&mut self) -> EngineOutput {
        let mut commit_text = self.commit_composing().commit_text;
        commit_text.push(' ');
        let (_, suggestions) = self.compute_composing_and_suggestions();
        EngineOutput {
            delete_before_cursor: 0,
            commit_text,
            composing_text: String::new(),
            raw_input: String::new(),
            suggestions,
            mode: self.mode,
            layer: self.layer,
            shift: self.shift,
            layout_changed: false,
            perform_enter_action: false,
        }
    }

    /// Handles the Enter / Done / Search key.
    pub fn enter(&mut self) -> EngineOutput {
        let commit_text = self.commit_composing().commit_text;
        let (_, suggestions) = self.compute_composing_and_suggestions();
        EngineOutput {
            delete_before_cursor: 0,
            commit_text,
            composing_text: String::new(),
            raw_input: String::new(),
            suggestions,
            mode: self.mode,
            layer: self.layer,
            shift: self.shift,
            layout_changed: false,
            perform_enter_action: true,
        }
    }

    /// Accepts a tapped suggestion from the candidate strip and appends a trailing space.
    pub fn select_suggestion(&mut self, word: &str) -> EngineOutput {
        let delete_before_cursor = match self.mode {
            InputMode::Phonetic => {
                self.raw_buffer.clear();
                0 // Active phonetic word is in composing_text, replaced by commitText.
            }
            InputMode::Wijesekera => {
                let len = self.wije_word.encode_utf16().count();
                self.wije_word.clear();
                self.wije_state.reset();
                self.wije_prev_char = Some(' ');
                len
            }
            InputMode::English => {
                let len = self.en_buffer.encode_utf16().count();
                self.en_buffer.clear();
                len
            }
        };

        let mut commit_text = word.to_string();
        commit_text.push(' ');
        let (_, suggestions) = self.compute_composing_and_suggestions();
        EngineOutput {
            delete_before_cursor,
            commit_text,
            composing_text: String::new(),
            raw_input: String::new(),
            suggestions,
            mode: self.mode,
            layer: self.layer,
            shift: self.shift,
            layout_changed: false,
            perform_enter_action: false,
        }
    }

    /// Switches keyboard mode (`phonetic` -> `wijesekera` -> `english`), or sets a specific mode.
    pub fn set_mode(&mut self, mode: InputMode) -> EngineOutput {
        let flushed = self.commit_composing().commit_text;
        self.mode = mode;
        self.layer = KeyboardLayer::Alpha;
        self.shift = ShiftState::Off;
        let (_, suggestions) = self.compute_composing_and_suggestions();
        EngineOutput {
            delete_before_cursor: 0,
            commit_text: flushed,
            composing_text: String::new(),
            raw_input: String::new(),
            suggestions,
            mode: self.mode,
            layer: self.layer,
            shift: self.shift,
            layout_changed: true,
            perform_enter_action: false,
        }
    }

    pub fn cycle_mode(&mut self) -> EngineOutput {
        self.set_mode(self.mode.cycle_next())
    }

    /// Cycles Shift: Off -> Once -> Lock -> Off.
    pub fn toggle_shift(&mut self) -> EngineOutput {
        self.shift = match self.shift {
            ShiftState::Off => ShiftState::Once,
            ShiftState::Once => ShiftState::Lock,
            ShiftState::Lock => ShiftState::Off,
        };
        self.state_output(true)
    }

    pub fn set_layer(&mut self, layer: KeyboardLayer) -> EngineOutput {
        let flushed = if layer != KeyboardLayer::Alpha {
            self.commit_composing().commit_text
        } else {
            String::new()
        };
        self.layer = layer;
        let (_, suggestions) = self.compute_composing_and_suggestions();
        EngineOutput {
            delete_before_cursor: 0,
            commit_text: flushed,
            composing_text: String::new(),
            raw_input: String::new(),
            suggestions,
            mode: self.mode,
            layer: self.layer,
            shift: self.shift,
            layout_changed: true,
            perform_enter_action: false,
        }
    }

    /// Inserts an emoji directly (flushing any active composing word first).
    pub fn insert_emoji(&mut self, emoji: &str) -> EngineOutput {
        let mut commit_text = self.commit_composing().commit_text;
        commit_text.push_str(emoji);
        let (_, suggestions) = self.compute_composing_and_suggestions();
        EngineOutput {
            delete_before_cursor: 0,
            commit_text,
            composing_text: String::new(),
            raw_input: String::new(),
            suggestions,
            mode: self.mode,
            layer: self.layer,
            shift: self.shift,
            layout_changed: false,
            perform_enter_action: false,
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn phonetic_typing_flow_with_space() {
        let mut eng = KeyboardEngine::new();
        for ch in "kohomada".chars() {
            let out = eng.process_key(&ch.to_string());
            assert!(out.commit_text.is_empty());
        }
        let state = eng.state_output(false);
        assert_eq!(state.composing_text, "කොහොමද");
        assert!(state.suggestions.contains(&"කොහොමද".to_string()));

        let spaced = eng.space();
        assert_eq!(spaced.commit_text, "කොහොමද ");
        assert!(spaced.composing_text.is_empty());
    }

    #[test]
    fn phonetic_backspace_edits_raw_buffer() {
        let mut eng = KeyboardEngine::new();
        for ch in "amma".chars() {
            eng.process_key(&ch.to_string());
        }
        assert_eq!(eng.state_output(false).composing_text, "අම්මා");
        let after_bs = eng.backspace();
        assert_eq!(after_bs.delete_before_cursor, 0);
        assert_eq!(after_bs.raw_input, "amm");
        assert_eq!(after_bs.composing_text, "අම්ම්");
    }

    #[test]
    fn wijesekera_kombuwa_flow() {
        let mut eng = KeyboardEngine::new();
        eng.set_mode(InputMode::Wijesekera);
        let o1 = eng.process_key("ෙ");
        assert_eq!(o1.commit_text, "ෙ");
        let o2 = eng.process_key("ක");
        assert_eq!(o2.delete_before_cursor, 1);
        assert_eq!(o2.commit_text, "කෙ");
    }

    #[test]
    fn english_mode_suggestions_and_select() {
        let mut eng = KeyboardEngine::new();
        eng.set_mode(InputMode::English);
        for ch in "mor".chars() {
            let out = eng.process_key(&ch.to_string());
            assert_eq!(out.commit_text, ch.to_string());
        }
        let state = eng.state_output(false);
        assert!(state.suggestions.contains(&"morning".to_string()));

        let picked = eng.select_suggestion("morning");
        assert_eq!(picked.delete_before_cursor, 3);
        assert_eq!(picked.commit_text, "morning ");
    }

    #[test]
    fn mode_switch_flushes_pending_word() {
        let mut eng = KeyboardEngine::new();
        for ch in "sinhala".chars() {
            eng.process_key(&ch.to_string());
        }
        let switched = eng.set_mode(InputMode::English);
        assert_eq!(switched.commit_text, "සිංහල");
        assert_eq!(switched.mode, InputMode::English);
        assert!(switched.layout_changed);
    }

    #[test]
    fn clear_buffers_discards_without_committing() {
        let mut eng = KeyboardEngine::new();
        for ch in "amma".chars() {
            eng.process_key(&ch.to_string());
        }
        let cleared = eng.clear_buffers();
        assert!(cleared.commit_text.is_empty());
        assert!(cleared.composing_text.is_empty());
        assert!(cleared.raw_input.is_empty());
        let after_bs = eng.backspace();
        assert_eq!(after_bs.delete_before_cursor, 1);
    }

    #[test]
    fn layouts_and_emojis_serialize_to_valid_json() {
        let eng = KeyboardEngine::new();
        let layout_json = eng.current_layout_json();
        assert!(layout_json.contains("phonetic"));
        assert!(layout_json.contains("සිංහල"));
        let emojis_json = eng.emojis_json();
        assert!(emojis_json.contains("🇱🇰"));
    }
}
