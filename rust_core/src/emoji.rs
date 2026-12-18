//! Categorized emoji dataset served directly from Rust to the Android IME grid.

use crate::json;

#[derive(Debug, Clone)]
pub struct EmojiCategory {
    pub name: &'static str,
    pub icon: &'static str,
    pub emojis: &'static [&'static str],
}

impl EmojiCategory {
    pub fn to_json(&self) -> String {
        format!(
            "{{\"name\":{},\"icon\":{},\"emojis\":{}}}",
            json::escape(self.name),
            json::escape(self.icon),
            json::static_str_array(self.emojis),
        )
    }
}

pub fn emoji_categories_json() -> String {
    let cats = emoji_categories();
    let mut out = String::from("[");
    for (i, cat) in cats.iter().enumerate() {
        if i > 0 {
            out.push(',');
        }
        out.push_str(&cat.to_json());
    }
    out.push(']');
    out
}

pub fn emoji_categories() -> Vec<EmojiCategory> {
    vec![
        EmojiCategory {
            name: "Smileys",
            icon: "😀",
            emojis: &[
                "😀", "😃", "😄", "😁", "😆", "😅", "🤣", "😂", "🙂", "🙃", "😉", "😊",
                "😇", "🥰", "😍", "🤩", "😘", "😗", "😚", "😋", "😛", "😜", "🤪", "😝",
                "🤗", "🤭", "🤫", "🤔", "🤐", "😐", "😑", "😶", "😏", "😒", "🙄", "😬",
                "😌", "😔", "😪", "😴", "😷", "🤒", "🤕", "🥳", "😎", "🤓", "🧐", "😕",
                "😟", "🙁", "😮", "😲", "😳", "🥺", "😢", "😭", "😱", "😖", "😞", "😓",
                "😩", "😫", "😤", "😡", "😠", "🤬", "🤡", "👻", "💀", "👽",
            ],
        },
        EmojiCategory {
            name: "Gestures",
            icon: "🙏",
            emojis: &[
                "🙏", "👍", "👎", "👏", "🙌", "👐", "🤲", "🤝", "✌️", "🤞", "🤟", "🤘",
                "👌", "🤌", "🤏", "👈", "👉", "👆", "👇", "☝️", "✋", "🤚", "🖐️", "🖖",
                "👋", "🤙", "💪", "✍️", "🤳", "🫶", "🫡", "🥹",
            ],
        },
        EmojiCategory {
            name: "Hearts",
            icon: "❤️",
            emojis: &[
                "❤️", "🧡", "💛", "💚", "💙", "💜", "🖤", "🤍", "🤎", "💔", "❤️‍🔥", "💕",
                "💞", "💓", "💗", "💖", "💘", "💝", "💟", "✨", "⭐", "🌟", "💫", "🔥",
                "💯", "🎉", "🎊", "🎁", "🎈", "💐", "🌹", "🌺", "🌸", "🌼", "🌻", "🪷",
            ],
        },
        EmojiCategory {
            name: "Sri Lanka",
            icon: "🇱🇰",
            emojis: &[
                "🇱🇰", "🐘", "🦚", "🦁", "🌴", "🥥", "🍵", "🍛", "🍌", "🥭", "🍍", "🌊",
                "🏖️", "⛰️", "🛕", "🕉️", "☸️", "☪️", "✝️", "🪔", "🕯️", "🥁", "🏏", "🚌",
                "🚂", "☀️", "🌈", "🌧️", "🌙", "🌏",
            ],
        },
        EmojiCategory {
            name: "Objects",
            icon: "📱",
            emojis: &[
                "📱", "💻", "⌨️", "🖥️", "📷", "🎧", "🎵", "🎶", "📚", "📖", "✏️", "📝",
                "📌", "📎", "🔔", "⏰", "💡", "🔑", "🔒", "❤️", "✅", "❌", "⚠️", "ℹ️",
                "❓", "❗", "💬", "📢", "🚀", "🚗", "✈️", "🏠",
            ],
        },
    ]
}
