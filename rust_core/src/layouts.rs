//! Declarative keyboard layouts served to the Android renderer as JSON.

use crate::json;
use crate::wijesekera::{WIJESEKERA_ROWS, WIJESEKERA_SHIFT_ROWS};
use crate::{InputMode, KeyboardLayer, ShiftState};

#[derive(Debug, Clone)]
pub struct KeyDef {
    pub label: String,
    pub output: String,
    pub hint: Option<String>,
    pub kind: &'static str,
    pub weight: f32,
}

impl KeyDef {
    fn ch(label: impl Into<String>, output: impl Into<String>, hint: Option<&str>) -> Self {
        Self {
            label: label.into(),
            output: output.into(),
            hint: hint.map(str::to_string),
            kind: "char",
            weight: 1.0,
        }
    }

    fn action(label: impl Into<String>, kind: &'static str, weight: f32) -> Self {
        Self {
            label: label.into(),
            output: String::new(),
            hint: None,
            kind,
            weight,
        }
    }

    pub fn to_json(&self) -> String {
        let hint_json = match &self.hint {
            Some(h) => json::escape(h),
            None => "null".to_string(),
        };
        format!(
            "{{\"label\":{},\"output\":{},\"hint\":{},\"kind\":{},\"weight\":{}}}",
            json::escape(&self.label),
            json::escape(&self.output),
            hint_json,
            json::escape(self.kind),
            self.weight
        )
    }
}

#[derive(Debug, Clone)]
pub struct KeyboardLayout {
    pub mode: InputMode,
    pub layer: KeyboardLayer,
    pub shift: ShiftState,
    pub rows: Vec<Vec<KeyDef>>,
}

impl KeyboardLayout {
    pub fn to_json(&self) -> String {
        let mut rows_json = String::from("[");
        for (ri, row) in self.rows.iter().enumerate() {
            if ri > 0 {
                rows_json.push(',');
            }
            rows_json.push('[');
            for (ki, key) in row.iter().enumerate() {
                if ki > 0 {
                    rows_json.push(',');
                }
                rows_json.push_str(&key.to_json());
            }
            rows_json.push(']');
        }
        rows_json.push(']');
        format!(
            "{{\"mode\":{},\"layer\":{},\"shift\":{},\"rows\":{}}}",
            json::escape(self.mode.as_str()),
            json::escape(self.layer.as_str()),
            json::escape(self.shift.as_str()),
            rows_json
        )
    }
}

const QWERTY_ROW1: &[(&str, &str)] = &[
    ("q", "ක"),
    ("w", "ව"),
    ("e", "එ"),
    ("r", "ර"),
    ("t", "ට"),
    ("y", "ය"),
    ("u", "උ"),
    ("i", "ඉ"),
    ("o", "ඔ"),
    ("p", "ප"),
];
const QWERTY_ROW2: &[(&str, &str)] = &[
    ("a", "අ"),
    ("s", "ස"),
    ("d", "ඩ"),
    ("f", "ෆ"),
    ("g", "ග"),
    ("h", "හ"),
    ("j", "ජ"),
    ("k", "ක"),
    ("l", "ල"),
];
const QWERTY_ROW3: &[(&str, &str)] = &[
    ("z", "ස"),
    ("x", "ං"),
    ("c", "ච"),
    ("v", "ව"),
    ("b", "බ"),
    ("n", "න"),
    ("m", "ම"),
];

const QWERTY_SHIFT_HINTS: &[(&str, &str)] = &[
    ("Q", "ක"),
    ("W", "ව"),
    ("E", "ඒ"),
    ("R", "ඍ"),
    ("T", "ඨ"),
    ("Y", "ය"),
    ("U", "ඌ"),
    ("I", "ඊ"),
    ("O", "ඕ"),
    ("P", "ඵ"),
    ("A", "ආ"),
    ("S", "ශ"),
    ("D", "ඪ"),
    ("F", "ෆ"),
    ("G", "ඝ"),
    ("H", "ඃ"),
    ("J", "ඣ"),
    ("K", "ඛ"),
    ("L", "ළ"),
    ("Z", "ෂ"),
    ("X", "ඞ"),
    ("C", "ඡ"),
    ("V", "ව"),
    ("B", "භ"),
    ("N", "ණ"),
    ("M", "ඹ"),
];

fn shift_hint(upper: &str) -> Option<&'static str> {
    QWERTY_SHIFT_HINTS
        .iter()
        .find(|&&(k, _)| k == upper)
        .map(|&(_, h)| h)
}

fn lang_label(mode: InputMode) -> &'static str {
    match mode {
        InputMode::Phonetic => "සිං",
        InputMode::Wijesekera => "විජේ",
        InputMode::English => "EN",
    }
}

fn space_label(mode: InputMode) -> &'static str {
    match mode {
        InputMode::Phonetic => "සිංහල (Singlish)",
        InputMode::Wijesekera => "සිංහල (විජේසේකර)",
        InputMode::English => "English",
    }
}

fn bottom_row(mode: InputMode, in_symbols: bool) -> Vec<KeyDef> {
    let switch_key = if in_symbols {
        let label = match mode {
            InputMode::English => "ABC",
            InputMode::Phonetic => "සිං",
            InputMode::Wijesekera => "අආ",
        };
        KeyDef::action(label, "alpha", 1.4)
    } else {
        KeyDef::action("?123", "symbols", 1.4)
    };

    vec![
        switch_key,
        KeyDef::action("😊", "emoji", 1.0),
        KeyDef::action(lang_label(mode), "lang", 1.2),
        KeyDef::ch(",", ",", None),
        KeyDef::action(space_label(mode), "space", 3.9),
        KeyDef::ch(".", ".", None),
        KeyDef::action("↵", "enter", 1.5),
    ]
}

pub fn build_layout(mode: InputMode, layer: KeyboardLayer, shift: ShiftState) -> KeyboardLayout {
    let is_shifted = shift != ShiftState::Off;
    let rows = match layer {
        KeyboardLayer::Alpha => match mode {
            InputMode::English | InputMode::Phonetic => {
                let show_hints = mode == InputMode::Phonetic;
                let map_key = |&(ch, hint): &(&str, &str)| {
                    if is_shifted {
                        let upper = ch.to_ascii_uppercase();
                        let h = if show_hints {
                            shift_hint(&upper)
                        } else {
                            None
                        };
                        KeyDef::ch(upper.clone(), upper, h)
                    } else {
                        KeyDef::ch(ch, ch, if show_hints { Some(hint) } else { None })
                    }
                };

                let r1: Vec<KeyDef> = QWERTY_ROW1.iter().map(map_key).collect();
                let r2: Vec<KeyDef> = QWERTY_ROW2.iter().map(map_key).collect();

                let mut r3 = Vec::with_capacity(9);
                r3.push(KeyDef::action(
                    match shift {
                        ShiftState::Off => "⇧",
                        ShiftState::Once => "⬆",
                        ShiftState::Lock => "⇪",
                    },
                    "shift",
                    1.5,
                ));
                r3.extend(QWERTY_ROW3.iter().map(map_key));
                r3.push(KeyDef::action("⌫", "backspace", 1.5));

                vec![r1, r2, r3, bottom_row(mode, false)]
            }
            InputMode::Wijesekera => {
                let src = if is_shifted {
                    WIJESEKERA_SHIFT_ROWS
                } else {
                    WIJESEKERA_ROWS
                };
                let r1: Vec<KeyDef> = src[0]
                    .iter()
                    .enumerate()
                    .map(|(i, &k)| {
                        let hint = if is_shifted {
                            WIJESEKERA_ROWS[0].get(i).copied()
                        } else {
                            WIJESEKERA_SHIFT_ROWS[0].get(i).copied()
                        };
                        KeyDef::ch(k, k, hint)
                    })
                    .collect();

                let r2: Vec<KeyDef> = src[1]
                    .iter()
                    .enumerate()
                    .map(|(i, &k)| {
                        let hint = if is_shifted {
                            WIJESEKERA_ROWS[1].get(i).copied()
                        } else {
                            WIJESEKERA_SHIFT_ROWS[1].get(i).copied()
                        };
                        KeyDef::ch(k, k, hint)
                    })
                    .collect();

                let mut r3 = Vec::with_capacity(11);
                r3.push(KeyDef::action(
                    match shift {
                        ShiftState::Off => "⇧",
                        ShiftState::Once => "⬆",
                        ShiftState::Lock => "⇪",
                    },
                    "shift",
                    1.2,
                ));
                for (i, &k) in src[2].iter().enumerate() {
                    let hint = if is_shifted {
                        WIJESEKERA_ROWS[2].get(i).copied()
                    } else {
                        WIJESEKERA_SHIFT_ROWS[2].get(i).copied()
                    };
                    r3.push(KeyDef::ch(k, k, hint));
                }
                r3.push(KeyDef::action("⌫", "backspace", 1.2));

                vec![r1, r2, r3, bottom_row(mode, false)]
            }
        },
        KeyboardLayer::Symbols => {
            let r1: Vec<KeyDef> = ["1", "2", "3", "4", "5", "6", "7", "8", "9", "0"]
                .into_iter()
                .map(|d| KeyDef::ch(d, d, None))
                .collect();
            let r2: Vec<KeyDef> = ["@", "#", "$", "_", "&", "-", "+", "(", ")", "/"]
                .into_iter()
                .map(|s| KeyDef::ch(s, s, None))
                .collect();
            let mut r3 = vec![KeyDef::action("=\\<", "symbols2", 1.5)];
            for s in ["*", "\"", "'", ":", ";", "!", "?"] {
                r3.push(KeyDef::ch(s, s, None));
            }
            r3.push(KeyDef::action("⌫", "backspace", 1.5));
            vec![r1, r2, r3, bottom_row(mode, true)]
        }
        KeyboardLayer::Symbols2 => {
            let r1: Vec<KeyDef> = ["~", "`", "|", "•", "√", "π", "÷", "×", "¶", "△"]
                .into_iter()
                .map(|s| KeyDef::ch(s, s, None))
                .collect();
            let r2: Vec<KeyDef> = ["£", "¢", "€", "¥", "^", "°", "=", "{", "}", "\\"]
                .into_iter()
                .map(|s| KeyDef::ch(s, s, None))
                .collect();
            let mut r3 = vec![KeyDef::action("?123", "symbols", 1.5)];
            for s in ["%", "©", "®", "™", "✓", "[", "]"] {
                r3.push(KeyDef::ch(s, s, None));
            }
            r3.push(KeyDef::action("⌫", "backspace", 1.5));
            vec![r1, r2, r3, bottom_row(mode, true)]
        }
    };

    KeyboardLayout {
        mode,
        layer,
        shift,
        rows,
    }
}
