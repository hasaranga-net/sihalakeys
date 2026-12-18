//! Embedded Sinhala/Singlish & English frequency dictionary for fast,
//! offline Helakuru-style predictions and exact spoken-Singlish overrides.

/// `(singlish_key, sinhala_word, frequency_rank)` — higher rank = preferred first.
const SINGLISH_DICT: &[(&str, &str, u16)] = &[
    // Greetings & polite phrases
    ("ayubowan", "ආයුබෝවන්", 100),
    ("kohomada", "කොහොමද", 100),
    ("kohomadha", "කොහොමද", 95),
    ("hondai", "හොඳයි", 95),
    ("hodai", "හොඳයි", 92),
    ("hondhin", "හොඳින්", 85),
    ("suba", "සුබ", 95),
    ("subha", "සුභ", 85),
    ("udasanak", "උදෑසනක්", 90),
    ("udasana", "උදෑසන", 88),
    ("rathriyak", "රාත්‍රියක්", 90),
    ("dawasak", "දවසක්", 90),
    ("sthuthi", "ස්තූතියි", 98),
    ("sthuuthi", "ස්තූතියි", 95),
    ("sthuthiyi", "ස්තූතියි", 96),
    ("bohoma", "බොහොම", 95),
    ("budu", "බුදු", 92),
    ("saranai", "සරණයි", 92),
    ("theruwan", "තෙරුවන්", 90),
    ("samawenna", "සමාවෙන්න", 92),
    ("karunakara", "කරුණාකර", 90),
    ("harima", "හරිම", 88),
    ("hari", "හරි", 95),
    ("ow", "ඔව්", 96),
    ("owu", "ඔව්", 88),
    ("nae", "නෑ", 95),
    ("na", "නෑ", 80),
    ("naha", "නැහැ", 92),
    ("ehema", "එහෙම", 92),
    ("mehema", "මෙහෙම", 90),
    // Identity & Sri Lanka
    ("sinhala", "සිංහල", 100),
    ("sihala", "සිංහල", 90),
    ("lanka", "ලංකා", 98),
    ("lankaa", "ලංකා", 96),
    ("lankaawa", "ලංකාව", 94),
    ("lankawa", "ලංකාව", 92),
    ("sri", "ශ්‍රී", 100),
    ("shri", "ශ්‍රී", 96),
    ("colombo", "කොළඹ", 95),
    ("kolamba", "කොළඹ", 95),
    ("kandy", "මහනුවර", 85),
    ("nuwara", "නුවර", 90),
    ("galle", "ගාල්ල", 88),
    ("gaalla", "ගාල්ල", 88),
    ("jaffna", "යාපනය", 85),
    ("helakuru", "හෙළකුරු", 95),
    // Pronouns & family
    ("mama", "මම", 100),
    ("mage", "මගේ", 98),
    ("mata", "මට", 98),
    ("oya", "ඔයා", 96),
    ("oyaa", "ඔයා", 99),
    ("oyage", "ඔයාගේ", 95),
    ("oyaage", "ඔයාගේ", 92),
    ("oyata", "ඔයාට", 96),
    ("oyaata", "ඔයාට", 95),
    ("api", "අපි", 99),
    ("ape", "අපේ", 95),
    ("apita", "අපිට", 92),
    ("eya", "එයා", 92),
    ("eyaa", "එයා", 94),
    ("eyage", "එයාගේ", 88),
    ("eyala", "එයාලා", 85),
    ("amma", "අම්මා", 99),
    ("ammaa", "අම්මා", 95),
    ("thaaththa", "තාත්තා", 97),
    ("thaththa", "තාත්තා", 96),
    ("thattha", "තාත්තා", 93),
    ("akka", "අක්කා", 94),
    ("aiya", "අයියා", 94),
    ("nangi", "නංගි", 94),
    ("malli", "මල්ලි", 94),
    ("putha", "පුතා", 90),
    ("duwa", "දුව", 90),
    ("seeya", "සීයා", 85),
    ("achchi", "ආච්චි", 85),
    ("yaaluwa", "යාළුවා", 90),
    ("yaluwa", "යාළුවා", 88),
    ("yaluwo", "යාළුවෝ", 88),
    // Common verbs & daily words
    ("gedara", "ගෙදර", 98),
    ("gedhara", "ගෙදර", 92),
    ("wada", "වැඩ", 95),
    ("wadha", "වැඩ", 85),
    ("kanna", "කන්න", 96),
    ("bonna", "බොන්න", 94),
    ("yanna", "යන්න", 96),
    ("enna", "එන්න", 96),
    ("ganna", "ගන්න", 95),
    ("denna", "දෙන්න", 95),
    ("balanna", "බලන්න", 94),
    ("kiyanna", "කියන්න", 95),
    ("ahanna", "අහන්න", 92),
    ("karanawa", "කරනවා", 94),
    ("karanna", "කරන්න", 95),
    ("karanne", "කරන්නේ", 92),
    ("innawa", "ඉන්නවා", 94),
    ("inne", "ඉන්නේ", 92),
    ("inna", "ඉන්න", 93),
    ("yanawa", "යනවා", 94),
    ("yanne", "යන්නේ", 90),
    ("enawa", "එනවා", 94),
    ("enne", "එන්නේ", 90),
    ("giya", "ගියා", 92),
    ("giyaa", "ගියා", 92),
    ("awa", "ආවා", 92),
    ("awaa", "ආවා", 92),
    ("kala", "කළා", 90),
    ("kaala", "කාලා", 90),
    ("thiyenawa", "තියෙනවා", 93),
    ("thiyanawa", "තියෙනවා", 90),
    ("thiyenne", "තියෙන්නේ", 90),
    ("one", "ඕනේ", 94),
    ("oni", "ඕනි", 90),
    ("puluwan", "පුළුවන්", 95),
    ("ba", "බෑ", 90),
    ("bae", "බෑ", 92),
    ("danna", "දන්න", 90),
    ("dannawa", "දන්නවා", 93),
    ("hithanawa", "හිතනවා", 90),
    ("kamathi", "කැමති", 92),
    ("adarai", "ආදරෙයි", 96),
    ("aadarei", "ආදරෙයි", 97),
    ("aadare", "ආදරේ", 93),
    ("adare", "ආදරේ", 92),
    ("lassana", "ලස්සන", 95),
    ("lassanai", "ලස්සනයි", 94),
    ("loku", "ලොකු", 90),
    ("podi", "පොඩි", 90),
    ("hoda", "හොඳ", 92),
    ("honda", "හොඳ", 93),
    ("naraka", "නරක", 85),
    ("mokada", "මොකද", 96),
    ("mokakda", "මොකක්ද", 95),
    ("koheda", "කොහෙද", 95),
    ("kawda", "කවුද", 94),
    ("kauda", "කවුද", 92),
    ("kawadda", "කවද්ද", 90),
    ("keeyada", "කීයද", 92),
    ("kiyada", "කීයද", 90),
    ("ai", "ඇයි", 92),
    ("eyi", "ඇයි", 90),
    ("ada", "අද", 97),
    ("heta", "හෙට", 96),
    ("iye", "ඊයේ", 94),
    ("iiye", "ඊයේ", 94),
    ("dan", "දැන්", 97),
    ("daen", "දැන්", 95),
    ("passe", "පස්සේ", 93),
    ("kalin", "කලින්", 92),
    ("dawasa", "දවස", 92),
    ("welawa", "වෙලාව", 92),
    ("bath", "බත්", 93),
    ("wathura", "වතුර", 93),
    ("tea", "තේ", 90),
    ("paan", "පාන්", 88),
    ("kema", "කෑම", 92),
    ("kaema", "කෑම", 94),
    ("potha", "පොත", 90),
    ("iskole", "ඉස්කෝලේ", 90),
    ("katha", "කතා", 90),
    ("kathaa", "කතා", 90),
    ("wachanaya", "වචනය", 85),
    ("akuru", "අකුරු", 88),
    ("ganga", "ගඟ", 92),
    ("gaanga", "ගඟ", 85),
    ("rata", "රට", 92),
    ("gama", "ගම", 92),
    ("paara", "පාර", 90),
    ("para", "පාර", 88),
    ("kade", "කඩේ", 88),
    ("salli", "සල්ලි", 92),
    ("aluth", "අලුත්", 93),
    ("awurudu", "අවුරුදු", 92),
    ("aurudu", "අවුරුදු", 90),
];

const ENGLISH_DICT: &[(&str, u16)] = &[
    ("the", 100),
    ("to", 99),
    ("and", 99),
    ("you", 99),
    ("that", 97),
    ("for", 97),
    ("with", 96),
    ("have", 96),
    ("this", 96),
    ("from", 94),
    ("your", 95),
    ("what", 95),
    ("when", 93),
    ("where", 93),
    ("will", 95),
    ("would", 92),
    ("good", 95),
    ("morning", 93),
    ("night", 92),
    ("thanks", 95),
    ("thank", 94),
    ("please", 94),
    ("hello", 95),
    ("sorry", 92),
    ("today", 93),
    ("tomorrow", 91),
    ("great", 92),
    ("awesome", 88),
    ("welcome", 90),
    ("message", 88),
    ("friend", 90),
    ("family", 90),
    ("love", 93),
    ("happy", 92),
    ("time", 93),
    ("work", 92),
    ("home", 92),
    ("school", 89),
    ("phone", 90),
    ("number", 88),
    ("email", 88),
    ("keyboard", 90),
    ("sinhala", 92),
    ("english", 90),
    ("lanka", 90),
    ("colombo", 88),
    ("android", 89),
    ("rust", 89),
    ("just", 92),
    ("like", 93),
    ("about", 91),
    ("there", 92),
    ("their", 91),
    ("really", 90),
    ("going", 91),
    ("doing", 90),
    ("coming", 89),
    ("here", 92),
    ("now", 94),
    ("yes", 95),
    ("okay", 93),
    ("ok", 94),
    ("need", 91),
    ("want", 92),
    ("know", 92),
    ("think", 91),
    ("send", 90),
    ("call", 91),
    ("see", 92),
    ("sure", 91),
    ("fine", 90),
    ("nice", 91),
    ("cool", 89),
    ("help", 91),
    ("meet", 89),
    ("wait", 90),
    ("soon", 89),
];

/// Returns ranked Sinhala dictionary matches for a Singlish prefix (exact match first).
pub fn lookup_sinhala(singlish: &str, max: usize) -> Vec<String> {
    let lower = singlish.to_ascii_lowercase();
    if lower.is_empty() {
        return Vec::new();
    }

    let mut matches: Vec<(&str, u16, bool)> = SINGLISH_DICT
        .iter()
        .filter_map(|&(key, word, rank)| {
            if key == lower {
                Some((word, rank, true))
            } else if key.starts_with(&lower) {
                Some((word, rank, false))
            } else {
                None
            }
        })
        .collect();

    matches.sort_by(|a, b| b.2.cmp(&a.2).then_with(|| b.1.cmp(&a.1)));

    let mut out = Vec::new();
    for (word, _, _) in matches {
        if !out.iter().any(|w: &String| w == word) {
            out.push(word.to_string());
            if out.len() >= max {
                break;
            }
        }
    }
    out
}

/// Returns ranked Sinhala prefix matches for an already-Sinhala word (used in Wijesekera mode).
pub fn lookup_sinhala_prefix(prefix: &str, max: usize) -> Vec<String> {
    if prefix.is_empty() {
        return Vec::new();
    }

    let mut matches: Vec<(&str, u16, bool)> = SINGLISH_DICT
        .iter()
        .filter_map(|&(_, word, rank)| {
            if word == prefix {
                Some((word, rank, true))
            } else if word.starts_with(prefix) {
                Some((word, rank, false))
            } else {
                None
            }
        })
        .collect();

    matches.sort_by(|a, b| b.2.cmp(&a.2).then_with(|| b.1.cmp(&a.1)));

    let mut out = Vec::new();
    for (word, _, _) in matches {
        if !out.iter().any(|w: &String| w == word) {
            out.push(word.to_string());
            if out.len() >= max {
                break;
            }
        }
    }
    out
}

/// Returns ranked English word suggestions for a typed prefix.
pub fn lookup_english(prefix: &str, max: usize) -> Vec<String> {
    let lower = prefix.to_ascii_lowercase();
    if lower.is_empty() {
        return Vec::new();
    }

    let mut matches: Vec<(&str, u16, bool)> = ENGLISH_DICT
        .iter()
        .filter_map(|&(word, rank)| {
            if word == lower {
                Some((word, rank, true))
            } else if word.starts_with(&lower) {
                Some((word, rank, false))
            } else {
                None
            }
        })
        .collect();

    matches.sort_by(|a, b| b.2.cmp(&a.2).then_with(|| b.1.cmp(&a.1)));
    matches
        .into_iter()
        .take(max)
        .map(|(w, _, _)| w.to_string())
        .collect()
}

/// Returns the exact dictionary Sinhala word for a Singlish token, if one exists.
pub fn exact_sinhala(singlish: &str) -> Option<&'static str> {
    let lower = singlish.to_ascii_lowercase();
    SINGLISH_DICT
        .iter()
        .filter(|&&(k, _, _)| k == lower)
        .max_by_key(|&&(_, _, rank)| rank)
        .map(|&(_, w, _)| w)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn sinhala_dictionary_matches() {
        assert_eq!(exact_sinhala("kohomada"), Some("කොහොමද"));
        assert_eq!(exact_sinhala("sinhala"), Some("සිංහල"));
        assert_eq!(exact_sinhala("lanka"), Some("ලංකා"));
        assert_eq!(exact_sinhala("sri"), Some("ශ්‍රී"));
        assert_eq!(exact_sinhala("amma"), Some("අම්මා"));

        let prefs = lookup_sinhala("koho", 5);
        assert!(prefs.contains(&"කොහොමද".to_string()));
    }

    #[test]
    fn english_dictionary_matches() {
        let prefs = lookup_english("mor", 3);
        assert_eq!(prefs.first().map(String::as_str), Some("morning"));
    }
}
