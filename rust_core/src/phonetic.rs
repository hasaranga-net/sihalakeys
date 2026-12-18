//! Helakuru-style Singlish -> Sinhala phonetic transliterator.
//!
//! Converts romanized Sinhala (Singlish) into proper Sinhala Unicode text,
//! supporting:
//! - Independent vowels and dependent vowel signs (pillam)
//! - Inherent hal kirima (virama U+0DCA) when consonants are followed by consonants or end of word
//! - Rakaransaya (C + ් + ZWJ + ර) and Yansaya (C + ් + ZWJ + ය)
//! - Sanyaka (prenasalized) consonants (`ඟ`, `ඦ`, `ඬ`, `ඳ`, `ඹ`)
//! - Anusvaraya (`ං`) and Visargaya (`ඃ`)
//! - Smart alternate candidate generation for common dental/retroflex & vowel-length ambiguity

const HAL: &str = "\u{0DCA}";
const ZWJ: &str = "\u{200D}";
const ANUSVARA: &str = "\u{0D82}";
const VISARGA: &str = "\u{0D83}";

/// Consonants ordered longest-token first for greedy matching.
const CONSONANTS: &[(&str, &str)] = &[
    // Prenasalized / Sanyaka (explicit digraphs/trigraphs)
    ("nndh", "ඳ"),
    ("nng", "ඟ"),
    ("nnd", "ඬ"),
    ("nnj", "ඦ"),
    ("zdh", "ඳ"),
    ("zg", "ඟ"),
    ("zd", "ඳ"),
    ("zD", "ඬ"),
    ("zb", "ඹ"),
    ("zj", "ඦ"),
    // Aspirated & special digraphs/trigraphs
    ("Thh", "ථ"),
    ("Dhh", "ධ"),
    ("chh", "ඡ"),
    ("Chh", "ඡ"),
    ("shh", "ෂ"),
    ("thh", "ථ"),
    ("dhh", "ධ"),
    ("knh", "ඤ"),
    ("khh", "ඛ"),
    ("ghh", "ඝ"),
    ("phh", "ඵ"),
    ("bhh", "භ"),
    ("jhh", "ඣ"),
    ("ksh", "ක්\u{200D}ෂ"),
    ("Ch", "ඡ"),
    ("ch", "ච"),
    ("Th", "ථ"),
    ("th", "ත"),
    ("Dh", "ධ"),
    ("dh", "ද"),
    ("Sh", "ෂ"),
    ("sh", "ශ"),
    ("kh", "ඛ"),
    ("Kh", "ඛ"),
    ("gh", "ඝ"),
    ("Gh", "ඝ"),
    ("ph", "ඵ"),
    ("Ph", "ඵ"),
    ("bh", "භ"),
    ("Bh", "භ"),
    ("jh", "ඣ"),
    ("Jh", "ඣ"),
    ("gn", "ඥ"),
    ("kn", "ඤ"),
    ("ny", "ඤ"),
    ("jn", "ඥ"),
    ("ng", "ං"),
    ("nk", "ඞ"),
    // Single consonants (case-sensitive Helakuru conventions)
    ("k", "ක"),
    ("K", "ඛ"),
    ("g", "ග"),
    ("G", "ඝ"),
    ("c", "ච"),
    ("C", "ඡ"),
    ("j", "ජ"),
    ("J", "ඣ"),
    ("t", "ට"),
    ("T", "ඨ"),
    ("d", "ඩ"),
    ("D", "ඪ"),
    ("N", "ණ"),
    ("n", "න"),
    ("p", "ප"),
    ("P", "ඵ"),
    ("b", "බ"),
    ("B", "භ"),
    ("m", "ම"),
    ("M", "ඹ"),
    ("y", "ය"),
    ("r", "ර"),
    ("l", "ල"),
    ("L", "ළ"),
    ("v", "ව"),
    ("w", "ව"),
    ("S", "ශ"),
    ("s", "ස"),
    ("h", "හ"),
    ("f", "ෆ"),
    ("F", "ෆ"),
    ("q", "ක"),
    ("Q", "ක"),
    ("z", "ස"),
    ("Z", "ෂ"),
];

/// Vowels ordered longest-token first: (token, independent_form, dependent_sign).
const VOWELS: &[(&str, &str, &str)] = &[
    ("aae", "ඈ", "ෑ"),
    ("AA", "ආ", "ා"),
    ("AE", "ඈ", "ෑ"),
    ("aa", "ආ", "ා"),
    ("ae", "ඇ", "ැ"),
    ("ii", "ඊ", "ී"),
    ("ee", "ඒ", "ේ"),
    ("oo", "ඕ", "ෝ"),
    ("uu", "ඌ", "ූ"),
    ("ai", "ඓ", "ෛ"),
    ("au", "ඖ", "ෞ"),
    ("ei", "ඓ", "ෛ"),
    ("ou", "ඖ", "ෞ"),
    ("ea", "ඒ", "ේ"),
    ("oe", "ඕ", "ෝ"),
    ("ru", "ඍ", "ෘ"),
    ("Ru", "ඎ", "ෲ"),
    ("A", "ආ", "ා"),
    ("a", "අ", ""),
    ("E", "ඒ", "ේ"),
    ("e", "එ", "ෙ"),
    ("I", "ඊ", "ී"),
    ("i", "ඉ", "ි"),
    ("O", "ඕ", "ෝ"),
    ("o", "ඔ", "ො"),
    ("U", "ඌ", "ූ"),
    ("u", "උ", "ු"),
    ("R", "ඍ", "ෘ"),
];

fn match_vowel(input: &str) -> Option<(&'static str, &'static str, &'static str)> {
    // Check explicit lowercase/uppercase match first.
    for &(tok, indep, dep) in VOWELS {
        if input.starts_with(tok) {
            return Some((tok, indep, dep));
        }
    }
    None
}

fn match_consonant(input: &str) -> Option<(&'static str, &'static str)> {
    for &(tok, ch) in CONSONANTS {
        if input.starts_with(tok) {
            return Some((tok, ch));
        }
    }
    None
}

/// Returns `true` if the consonant token can take Rakaransaya (් + ZWJ + ර)
/// or Yansaya (් + ZWJ + ය) naturally in Sinhala orthography.
fn can_take_rakaransaya(consonant: &str) -> bool {
    matches!(
        consonant,
        "ක" | "ඛ"
            | "ග"
            | "ඝ"
            | "ච"
            | "ජ"
            | "ට"
            | "ඩ"
            | "ත"
            | "ථ"
            | "ද"
            | "ධ"
            | "ප"
            | "ඵ"
            | "බ"
            | "භ"
            | "ම"
            | "ව"
            | "ශ"
            | "ෂ"
            | "ස"
            | "හ"
            | "ෆ"
    )
}

fn can_take_yansaya(consonant: &str) -> bool {
    matches!(
        consonant,
        "ක" | "ඛ"
            | "ග"
            | "ඝ"
            | "ච"
            | "ජ"
            | "ට"
            | "ඩ"
            | "ණ"
            | "ත"
            | "ථ"
            | "ද"
            | "ධ"
            | "න"
            | "ප"
            | "ඵ"
            | "බ"
            | "භ"
            | "ම"
            | "ය"
            | "ල"
            | "ව"
            | "ශ"
            | "ෂ"
            | "ස"
            | "හ"
    )
}

/// Transliterates a single Singlish token/word into Sinhala Unicode.
///
/// Punctuation, digits, and whitespace are preserved as-is.
pub fn transliterate(input: &str) -> String {
    let mut out = String::with_capacity(input.len() * 3);
    let mut pos = 0;

    while pos < input.len() {
        let rest = &input[pos..];

        // Special marks
        if rest.starts_with('x') || rest.starts_with('X') {
            out.push_str(ANUSVARA);
            pos += 1;
            continue;
        }
        if rest.starts_with('H') {
            out.push_str(VISARGA);
            pos += 1;
            continue;
        }

        // Preserve non-ASCII or digits/punctuation immediately.
        let first_char = rest.chars().next().unwrap();
        if !first_char.is_ascii_alphabetic() {
            out.push(first_char);
            pos += first_char.len_utf8();
            continue;
        }

        // Standalone vowel
        if let Some((vtok, indep, _)) = match_vowel(rest) {
            out.push_str(indep);
            pos += vtok.len();
            continue;
        }

        // Consonant (+ optional Rakaransaya/Yansaya + optional vowel)
        if let Some((ctok, cons)) = match_consonant(rest) {
            // Special case: `ng` maps directly to anusvara `ං` (no hal/vowel needed
            // unless user actually meant `ඟ` which is offered as an alternate variant).
            if ctok == "ng" {
                out.push_str(cons); // "ං"
                pos += ctok.len();
                continue;
            }

            let mut after_cons = pos + ctok.len();
            let mut rest_after = &input[after_cons..];

            // Handle `r` conjunct (Rakaransaya): e.g. `sri` -> `ශ්‍රී`, `kra` -> `ක්‍ර`, `pra` -> `ප්‍ර`
            let mut conjunct_prefix = String::new();
            if can_take_rakaransaya(cons) && rest_after.starts_with('r') && cons != "ර" {
                let after_r = &rest_after[1..];
                if match_vowel(after_r).is_some() {
                    conjunct_prefix.push_str(HAL);
                    conjunct_prefix.push_str(ZWJ);
                    conjunct_prefix.push('ර');
                    after_cons += 1;
                    rest_after = &input[after_cons..];
                }
            } else if can_take_yansaya(cons) && rest_after.starts_with('y') && cons != "ය" {
                // Handle `y` conjunct (Yansaya): e.g. `vya` -> `ව්‍ය`, `kya` -> `ක්‍ය`, `thya` -> `ත්‍ය`
                let after_y = &rest_after[1..];
                if match_vowel(after_y).is_some() {
                    conjunct_prefix.push_str(HAL);
                    conjunct_prefix.push_str(ZWJ);
                    conjunct_prefix.push('ය');
                    after_cons += 1;
                    rest_after = &input[after_cons..];
                }
            }

            out.push_str(cons);
            out.push_str(&conjunct_prefix);

            if let Some((vtok, _, dep)) = match_vowel(rest_after) {
                out.push_str(dep);
                pos = after_cons + vtok.len();
            } else {
                // No vowel follows: apply hal kirima (`්`).
                // Special case: trailing single `n` before `h` or `s` stays `න්`,
                // while `sinhala`/`lanka` are boosted by the dictionary too.
                out.push_str(HAL);
                pos = after_cons;
            }
            continue;
        }

        // Fallback: copy character unchanged.
        out.push(first_char);
        pos += first_char.len_utf8();
    }

    out
}

/// Generates ranked Sinhala candidates for a Singlish word, starting with the
/// strict phonetic output and adding common spoken-Sinhala variants (such as
/// dental `ද`/`ත` for `d`/`t`, `ං` for `ng`, `ඟ` for `ng`+vowel, and long
/// final vowel `ා` for words ending in `a`).
pub fn transliterate_variants(input: &str) -> Vec<String> {
    let mut results = Vec::new();
    let trimmed = input.trim();
    if trimmed.is_empty() {
        return results;
    }

    let primary = transliterate(trimmed);
    push_unique(&mut results, primary.clone());

    // Spoken Sinhala often writes `d` as `ද` and `t` as `ත`.
    if trimmed.contains('d') || trimmed.contains('t') {
        let mut dental = String::with_capacity(trimmed.len() * 2);
        let chars: Vec<char> = trimmed.chars().collect();
        let mut i = 0;
        while i < chars.len() {
            let c = chars[i];
            let next = chars.get(i + 1).copied();
            if c == 'd' && next != Some('h') {
                dental.push_str("dh");
            } else if c == 't' && next != Some('h') {
                dental.push_str("th");
            } else {
                dental.push(c);
            }
            i += 1;
        }
        push_unique(&mut results, transliterate(&dental));
    }

    // Sanyaka `ඟ` alternative when user typed `ng` followed by a vowel (e.g. `ganga` -> `ගඟ`)
    if trimmed.contains("ng") {
        let sanyaka = trimmed.replace("ng", "nng");
        push_unique(&mut results, transliterate(&sanyaka));
    }

    // Sanyaka `ඳ` / `ඬ` alternative when user typed `nd`
    if trimmed.contains("nd") {
        push_unique(&mut results, transliterate(&trimmed.replace("nd", "nndh")));
        push_unique(&mut results, transliterate(&trimmed.replace("nd", "nnd")));
    }

    // Sanyaka `ඹ` alternative when user typed `mb`
    if trimmed.contains("mb") {
        push_unique(&mut results, transliterate(&trimmed.replace("mb", "zb")));
    }

    // Spoken Sinhala often omits double `a` at the end (e.g. `amma` -> `අම්මා`)
    if trimmed.ends_with('a') && !trimmed.ends_with("aa") && !trimmed.ends_with("ae") {
        let lengthened = format!("{trimmed}a");
        push_unique(&mut results, transliterate(&lengthened));
    }

    // Retroflex `ළ` / `ණ` variants for `l` / `n`
    if trimmed.contains('n') && !trimmed.contains('N') {
        push_unique(&mut results, transliterate(&trimmed.replace('n', "N")));
    }

    // Keep list concise and focused.
    results.truncate(6);
    results
}

fn push_unique(list: &mut Vec<String>, item: String) {
    if !item.is_empty() && !list.contains(&item) {
        list.push(item);
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn basic_vowels_and_words() {
        assert_eq!(transliterate("a"), "අ");
        assert_eq!(transliterate("aa"), "ආ");
        assert_eq!(transliterate("ae"), "ඇ");
        assert_eq!(transliterate("aae"), "ඈ");
        assert_eq!(transliterate("i"), "ඉ");
        assert_eq!(transliterate("ii"), "ඊ");
        assert_eq!(transliterate("u"), "උ");
        assert_eq!(transliterate("uu"), "ඌ");
        assert_eq!(transliterate("e"), "එ");
        assert_eq!(transliterate("ee"), "ඒ");
        assert_eq!(transliterate("o"), "ඔ");
        assert_eq!(transliterate("oo"), "ඕ");
    }

    #[test]
    fn common_singlish_words() {
        assert_eq!(transliterate("ammaa"), "අම්මා");
        assert_eq!(transliterate("kanna"), "කන්න");
        assert_eq!(transliterate("oyaata"), "ඔයාට");
        assert_eq!(transliterate("kohomadha"), "කොහොමද");
        assert_eq!(transliterate("sixhala"), "සිංහල");
        assert_eq!(transliterate("laxkaa"), "ලංකා");
    }

    #[test]
    fn conjuncts_rakaransaya_and_yansaya() {
        assert_eq!(transliterate("shrii"), "ශ්‍රී");
        assert_eq!(transliterate("krama"), "ක්‍රම");
        assert_eq!(transliterate("prathama"), "ප්‍රතම");
        assert_eq!(transliterate("praThama"), "ප්‍රථම");
        assert_eq!(transliterate("vyaakaraNa"), "ව්‍යාකරණ");
    }

    #[test]
    fn variants_cover_spoken_singlish() {
        let vars = transliterate_variants("kohomada");
        assert!(vars.contains(&"කොහොමද".to_string()));

        let vars2 = transliterate_variants("amma");
        assert!(vars2.contains(&"අම්මා".to_string()));

        let vars3 = transliterate_variants("ganga");
        assert!(vars3.contains(&"ගඟ".to_string()));
    }
}
