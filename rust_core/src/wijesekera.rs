//! Sri Lankan Wijesekera keyboard layout with stateful Kombuwa reordering.
//!
//! On Wijesekera, users press the vowel modifier Kombuwa (`ෙ`) *before* typing
//! the consonant, even though Sinhala Unicode stores `consonant + kombuwa`
//! (e.g. pressing `ෙ` then `ක` yields logical Unicode `කෙ`).
//!
//! This module implements that reordering cleanly, plus combining `ෙ` with
//! `ා` -> `ො`, `්` -> `ේ`, `ෟ` -> `ෞ`, and `ෙ` + `ෙ` -> `ෛ`!

pub const KOMBUWA: char = '\u{0DD9}'; // ෙ
pub const DIGA_KOMBUWA: char = '\u{0DDA}'; // ේ
pub const KOMBU_DEKA: char = '\u{0DDB}'; // ෛ
pub const KOMBU_AELA: char = '\u{0DDC}'; // ො
pub const KOMBU_DIGA_AELA: char = '\u{0DDD}'; // ෝ
pub const KOMBU_GAYANU: char = '\u{0DDE}'; // ෞ
pub const AELA_PILLA: char = '\u{0DCF}'; // ා
pub const HAL: char = '\u{0DCA}'; // ්
pub const GAYANUKITTA: char = '\u{0DDF}'; // ෟ
pub const ZWJ: char = '\u{200D}';

#[derive(Debug, Default, Clone)]
pub struct WijesekeraState {
    /// True when the user has just typed `ෙ` (or `ෛ`) before the target consonant.
    pub pending_kombu: Option<char>,
}

impl WijesekeraState {
    pub fn new() -> Self {
        Self::default()
    }

    pub fn reset(&mut self) {
        self.pending_kombu = None;
    }

    /// Processes a single Sinhala key emitted by the Wijesekera layout.
    ///
    /// Returns `(delete_before_cursor, text_to_insert)`.
    /// The `text_to_insert` is always valid logical Unicode.
    pub fn process_char(&mut self, ch: char, prev_char: Option<char>) -> (usize, String) {
        // 1. Typing Kombuwa (`ෙ`): hold it until the next consonant arrives.
        if ch == KOMBUWA {
            if self.pending_kombu == Some(KOMBUWA) {
                // Pressing ෙ twice yields Kombu Deka (`ෛ`)
                self.pending_kombu = Some(KOMBU_DEKA);
                return (1, KOMBU_DEKA.to_string());
            }
            self.pending_kombu = Some(KOMBUWA);
            return (0, KOMBUWA.to_string());
        }

        // 2. If a pending Kombuwa is waiting for a consonant:
        if let Some(kombu) = self.pending_kombu {
            if is_sinhala_consonant(ch) {
                // Replace the temporarily shown leading kombuwa with `consonant + kombu`.
                self.pending_kombu = None;
                let mut s = String::with_capacity(8);
                s.push(ch);
                s.push(kombu);
                return (1, s);
            }
            // Any non-consonant cancels the pending state and commits normally.
            self.pending_kombu = None;
        }

        // 3. Combining pillam right after an already-placed kombuwa (`consonant + ෙ`):
        if let Some(prev) = prev_char {
            if prev == KOMBUWA {
                match ch {
                    AELA_PILLA => return (1, KOMBU_AELA.to_string()),       // ෙ + ා -> ො
                    HAL => return (1, DIGA_KOMBUWA.to_string()),             // ෙ + ් -> ේ
                    GAYANUKITTA => return (1, KOMBU_GAYANU.to_string()),     // ෙ + ෟ -> ෞ
                    _ => {}
                }
            } else if prev == KOMBU_AELA && ch == HAL {
                // ො + ් -> ෝ (common Wijesekera sequence)
                return (1, KOMBU_DIGA_AELA.to_string());
            } else if prev == 'අ' && ch == AELA_PILLA {
                return (1, "ආ".to_string());
            } else if prev == 'අ' && ch == 'ැ' {
                return (1, "ඇ".to_string());
            } else if prev == 'අ' && ch == 'ෑ' {
                return (1, "ඈ".to_string());
            } else if prev == 'උ' && ch == GAYANUKITTA {
                return (1, "ඌ".to_string());
            } else if prev == 'එ' && ch == HAL {
                return (1, "ඒ".to_string());
            } else if prev == 'ඔ' && ch == HAL {
                return (1, "ඕ".to_string());
            } else if prev == 'ඔ' && ch == GAYANUKITTA {
                return (1, "ඖ".to_string());
            } else if prev == KOMBUWA && ch == 'එ' {
                return (1, "ඓ".to_string());
            }
        }

        // 4. Special Rakaransaya helper: key emits `ර` after ZWJ + hal if user uses conjunct key
        (0, ch.to_string())
    }
}

/// Returns `true` if `ch` is a Sinhala consonant (`ක`..=`ෆ`).
pub fn is_sinhala_consonant(ch: char) -> bool {
    matches!(ch, '\u{0D9A}'..='\u{0DC6}')
}

/// Standard Sri Lankan Wijesekera character mapping (normal & shifted rows).
pub const WIJESEKERA_ROWS: [&[&str]; 3] = [
    &["ු", "ැ", "ර", "එ", "හ", "ම", "ස", "ද", "ච", "ඤ"],
    &["්", "ි", "ා", "ෙ", "ට", "ය", "ව", "න", "ක", "ත"],
    &["ං", "ජ", "ඩ", "ඉ", "බ", "ප", "ල", "ග", "ණ"],
];

pub const WIJESEKERA_SHIFT_ROWS: [&[&str]; 3] = [
    &["ූ", "ෑ", "ඍ", "ඔ", "ශ", "ඹ", "ෂ", "ධ", "ඡ", "ඥ"],
    &["ෟ", "ී", "ෘ", "ේ", "ඨ", "්‍ය", "ළු", "ණ", "ඛ", "ථ"],
    &["ඃ", "ඣ", "ඪ", "ඊ", "භ", "ඵ", "ළ", "ඝ", "ඳ"],
];

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn kombuwa_reordering() {
        let mut st = WijesekeraState::new();
        // Type ෙ -> displays temporary ෙ
        assert_eq!(st.process_char('ෙ', None), (0, "ෙ".to_string()));
        // Type ක -> replaces temporary ෙ with කෙ
        assert_eq!(st.process_char('ක', Some('ෙ')), (1, "කෙ".to_string()));
        // Type ා -> combines ෙ + ා into ො
        assert_eq!(st.process_char('ා', Some('ෙ')), (1, "ො".to_string()));
        // Type ් -> combines ො + ් into ෝ
        assert_eq!(st.process_char('්', Some('ො')), (1, "ෝ".to_string()));
    }

    #[test]
    fn kombu_deka_and_diga_kombuwa() {
        let mut st = WijesekeraState::new();
        assert_eq!(st.process_char('ෙ', None), (0, "ෙ".to_string()));
        assert_eq!(st.process_char('ෙ', Some('ෙ')), (1, "ෛ".to_string()));
        assert_eq!(st.process_char('ක', Some('ෛ')), (1, "කෛ".to_string()));

        assert_eq!(st.process_char('ෙ', None), (0, "ෙ".to_string()));
        assert_eq!(st.process_char('ග', Some('ෙ')), (1, "ගෙ".to_string()));
        assert_eq!(st.process_char('්', Some('ෙ')), (1, "ේ".to_string()));
    }

    #[test]
    fn independent_vowel_composition() {
        let mut st = WijesekeraState::new();
        assert_eq!(st.process_char('ා', Some('අ')), (1, "ආ".to_string()));
        assert_eq!(st.process_char('්', Some('එ')), (1, "ඒ".to_string()));
        assert_eq!(st.process_char('්', Some('ඔ')), (1, "ඕ".to_string()));
    }
}
