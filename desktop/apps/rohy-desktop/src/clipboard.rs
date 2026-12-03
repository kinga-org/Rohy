//! Decides which clipboard contents leave the computer (policy + echo suppression).

use std::time::{Duration, Instant};

use rohy_core::policy::{EchoGuard, should_sync};

pub struct ClipboardLogic {
    guard: EchoGuard,
}

impl ClipboardLogic {
    /// `current` is the clipboard content at startup: it is not sent.
    pub fn new(current: Option<String>) -> Self {
        Self {
            guard: EchoGuard::new(current),
        }
    }

    /// Text to send to the phone after a poll, if any.
    pub fn on_poll(&mut self, formats: &[String], text: Option<String>) -> Option<String> {
        let text = text?;
        if !self.guard.is_new(&text) || !should_sync(formats, Some(&text)) {
            return None;
        }
        Some(text)
    }

    /// Call after writing text received from the phone, so it is not sent back.
    pub fn mark_written(&mut self, text: &str) {
        self.guard.mark_written(text);
    }
}

/// Remembers the last sensitive clip written and says when to clear it (60 s, if still there).
#[derive(Default)]
pub struct SensitiveExpiry {
    pending: Option<(String, Instant)>,
}

impl SensitiveExpiry {
    const LIFETIME: Duration = Duration::from_secs(60);

    pub fn written(&mut self, text: &str, at: Instant) {
        self.pending = Some((text.to_string(), at));
    }

    /// True when a secret is waiting and its lifetime has passed (read the clipboard only then).
    pub fn expired(&self, now: Instant) -> bool {
        self.pending
            .as_ref()
            .is_some_and(|(_, at)| now.saturating_duration_since(*at) >= Self::LIFETIME)
    }

    /// True once, when the lifetime has passed: the clipboard is cleared only if it still holds the secret.
    pub fn due(&mut self, now: Instant, current: Option<&str>) -> bool {
        let Some((text, at)) = &self.pending else {
            return false;
        };
        if now.saturating_duration_since(*at) < Self::LIFETIME {
            return false;
        }
        let same = current == Some(text.as_str());
        self.pending = None;
        same
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn sends_new_text_once_and_never_secrets_or_echoes() {
        let mut logic = ClipboardLogic::new(Some("au démarrage".into()));
        assert_eq!(logic.on_poll(&[], Some("au démarrage".into())), None);
        assert_eq!(logic.on_poll(&[], None), None);
        assert_eq!(
            logic.on_poll(&[], Some("copié".into())).as_deref(),
            Some("copié")
        );
        assert_eq!(logic.on_poll(&[], Some("copié".into())), None);
        let secret = vec!["ExcludeClipboardContentFromMonitorProcessing".to_string()];
        assert_eq!(logic.on_poll(&secret, Some("mot de passe".into())), None);
        logic.mark_written("du téléphone");
        assert_eq!(logic.on_poll(&[], Some("du téléphone".into())), None);
    }

    const MINUTE: Duration = Duration::from_secs(60);

    #[test]
    fn sensitive_expiry_waits_a_minute() {
        let t0 = Instant::now();
        let mut expiry = SensitiveExpiry::default();
        assert!(!expiry.due(t0, Some("123456")));
        expiry.written("123456", t0);
        assert!(!expiry.due(t0 + Duration::from_secs(59), Some("123456")));
        assert!(!expiry.expired(t0 + Duration::from_secs(59)));
        assert!(expiry.expired(t0 + MINUTE));
        assert!(expiry.due(t0 + MINUTE, Some("123456")));
        assert!(!expiry.expired(t0 + MINUTE));
        assert!(!expiry.due(t0 + MINUTE * 2, Some("123456")));
    }

    #[test]
    fn sensitive_expiry_leaves_other_content_alone() {
        let t0 = Instant::now();
        let mut expiry = SensitiveExpiry::default();
        expiry.written("123456", t0);
        assert!(!expiry.due(t0 + MINUTE, Some("autre chose")));
        assert!(!expiry.due(t0 + MINUTE, None));
        assert!(!expiry.due(t0 + MINUTE * 2, Some("123456")));
    }

    #[test]
    fn sensitive_expiry_latest_write_wins() {
        let t0 = Instant::now();
        let mut expiry = SensitiveExpiry::default();
        expiry.written("111111", t0);
        expiry.written("222222", t0 + Duration::from_secs(30));
        assert!(!expiry.due(t0 + MINUTE, Some("222222")));
        assert!(!expiry.due(t0 + MINUTE, Some("111111")));
        assert!(expiry.due(t0 + Duration::from_secs(90), Some("222222")));
    }
}
