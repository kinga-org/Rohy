//! QR code payload, single-use pairing token and short pairing code.

use std::time::{Duration, Instant};

use crate::crypto::constant_time_eq;
use crate::encoding::{base64url_decode, base64url_encode, percent_decode, percent_encode};
use crate::srp;

/// Content of the QR code shown by the computer.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct PairingPayload {
    pub public_key: [u8; 32],
    pub token: Vec<u8>,
    pub name: String,
    pub hosts: Vec<String>,
    pub port: u16,
}

impl PairingPayload {
    pub fn uri(&self) -> String {
        format!(
            "rohy://pair?v={}&pk={}&t={}&n={}&h={}&p={}",
            crate::VERSION,
            base64url_encode(&self.public_key),
            base64url_encode(&self.token),
            percent_encode(&self.name),
            self.hosts.join(","),
            self.port
        )
    }

    pub fn parse(uri: &str) -> Option<Self> {
        let query = uri.strip_prefix("rohy://pair?")?;
        let mut fields = std::collections::HashMap::new();
        for part in query.split('&') {
            let (key, value) = part.split_once('=')?;
            fields.insert(key, percent_decode(value)?);
        }
        if fields.get("v")? != &crate::VERSION.to_string() {
            return None;
        }
        let public_key: [u8; 32] = base64url_decode(fields.get("pk")?)?.try_into().ok()?;
        let token = base64url_decode(fields.get("t")?)?;
        let name = fields.get("n")?.clone();
        let port: u16 = fields.get("p")?.parse().ok()?;
        if token.len() != crate::TOKEN_LENGTH || name.is_empty() || port == 0 {
            return None;
        }
        let hosts = fields
            .get("h")
            .map(|h| {
                h.split(',')
                    .filter(|s| !s.is_empty())
                    .map(String::from)
                    .collect()
            })
            .unwrap_or_default();
        Some(Self {
            public_key,
            token,
            name,
            hosts,
            port,
        })
    }
}

/// How long a pairing code stays valid.
pub const CODE_LIFETIME: Duration = Duration::from_secs(120);
/// SRP challenges allowed per code before a new one is drawn.
pub const CODE_TRIES: u32 = 3;

#[derive(Debug)]
struct CurrentCode {
    code: String,
    salt: Vec<u8>,
    verifier: Vec<u8>,
    expires: Instant,
    challenges: u32,
    generation: u64,
}

/// Short pairing code shown by the computer (phase 16): 6 digits, valid 120 s, single use, 3 tries.
#[derive(Debug, Default)]
pub struct CodePairing {
    current: Option<CurrentCode>,
    generation: u64,
}

/// What a session needs to run one SRP exchange against the current code.
#[derive(Debug, Clone)]
pub struct CodeChallenge {
    pub generation: u64,
    pub salt: Vec<u8>,
    pub verifier: Vec<u8>,
}

impl CodePairing {
    pub fn is_open(&self) -> bool {
        self.current.is_some()
    }

    pub fn open(&mut self, now: Instant) {
        self.open_with(&srp::new_code(), now);
    }

    /// Opens with a given code (tests and the interoperability harness).
    pub fn open_with(&mut self, code: &str, now: Instant) {
        let salt = crate::random_bytes::<{ srp::SALT_LENGTH }>().to_vec();
        self.generation += 1;
        self.current = Some(CurrentCode {
            code: code.to_owned(),
            verifier: srp::verifier(code, &salt),
            salt,
            expires: now + CODE_LIFETIME,
            challenges: 0,
            generation: self.generation,
        });
    }

    pub fn close(&mut self) {
        self.current = None;
    }

    /// Draws a new code when the current one expired or used its tries.
    fn refresh(&mut self, now: Instant) {
        if let Some(current) = &self.current
            && (now >= current.expires || current.challenges >= CODE_TRIES)
        {
            self.open(now);
        }
    }

    /// Code to show and when it expires; None when closed.
    pub fn current(&mut self, now: Instant) -> Option<(String, Instant)> {
        self.refresh(now);
        self.current
            .as_ref()
            .map(|current| (current.code.clone(), current.expires))
    }

    /// Starts one SRP exchange: counts a try.
    pub fn challenge(&mut self, now: Instant) -> Option<CodeChallenge> {
        self.refresh(now);
        let current = self.current.as_mut()?;
        current.challenges += 1;
        Some(CodeChallenge {
            generation: current.generation,
            salt: current.salt.clone(),
            verifier: current.verifier.clone(),
        })
    }

    /// True while the code a challenge was issued for is still the one shown.
    pub fn is_current(&self, generation: u64) -> bool {
        self.current
            .as_ref()
            .is_some_and(|current| current.generation == generation)
    }

    /// A phone paired with this code: it cannot be used again.
    pub fn succeeded(&mut self, generation: u64, now: Instant) {
        if self.is_current(generation) {
            self.open(now);
        }
    }
}

/// Single-use pairing token and short code, valid while the pairing window is open on the computer.
#[derive(Debug, Default)]
pub struct PairingWindow {
    token: Option<Vec<u8>>,
    pub code: CodePairing,
}

impl PairingWindow {
    pub fn is_open(&self) -> bool {
        self.token.is_some() || self.code.is_open()
    }

    /// Opens the window: a new QR token (returned) and a new code.
    pub fn open(&mut self) -> Vec<u8> {
        let token = crate::random_bytes::<{ crate::TOKEN_LENGTH }>().to_vec();
        self.token = Some(token.clone());
        self.code.open(Instant::now());
        token
    }

    pub fn open_with(&mut self, token: Vec<u8>) {
        self.token = Some(token);
    }

    pub fn close(&mut self) {
        self.token = None;
        self.code.close();
    }

    /// True when the candidate matches. The token is consumed either way.
    pub fn consume(&mut self, candidate: &[u8]) -> bool {
        self.token
            .take()
            .is_some_and(|token| constant_time_eq(&token, candidate))
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::encoding::base64url_encode as b64;

    fn payload() -> PairingPayload {
        PairingPayload {
            public_key: [1; 32],
            token: vec![2; 32],
            name: "Mac de test & co + plus".into(),
            hosts: vec!["192.168.1.10".into(), "10.0.0.2".into()],
            port: 47823,
        }
    }

    #[test]
    fn round_trips_and_parses_swift_encoding() {
        let payload = payload();
        assert!(payload.uri().starts_with("rohy://pair?v=1&"));
        assert_eq!(PairingPayload::parse(&payload.uri()), Some(payload.clone()));
        let swift = format!(
            "rohy://pair?v=1&pk={}&t={}&n=Mac%20de%20test%20%26%20co%20+%20plus&h=192.168.1.10,10.0.0.2&p=47823",
            b64(&[1; 32]),
            b64(&[2; 32])
        );
        assert_eq!(PairingPayload::parse(&swift), Some(payload));
    }

    #[test]
    fn rejects_invalid_uris() {
        let pk = b64(&[1; 32]);
        let t = b64(&[2; 32]);
        for uri in [
            "https://pair?v=1".to_string(),
            "rohy://pair?v".into(),
            format!("rohy://pair?v=2&pk={pk}&t={t}&n=M&p=1"),
            format!("rohy://pair?v=1&pk=AAAA&t={t}&n=M&p=1"),
            format!("rohy://pair?v=1&pk={pk}&t=AAAA&n=M&p=1"),
            format!("rohy://pair?v=1&pk={pk}&t={t}&n=&p=1"),
            format!("rohy://pair?v=1&pk={pk}&t={t}&n=M&p=0"),
            format!("rohy://pair?v=1&pk={pk}&t={t}&n=M&p=99999"),
            format!("rohy://pair?v=1&pk={pk}&t={t}&n=%zz&p=1"),
            format!("rohy://pair?v=1&pk={pk}&t={t}&n=M"),
        ] {
            assert_eq!(PairingPayload::parse(&uri), None, "{uri}");
        }
        let no_hosts =
            PairingPayload::parse(&format!("rohy://pair?v=1&pk={pk}&t={t}&n=M&p=1")).unwrap();
        assert!(no_hosts.hosts.is_empty());
    }

    #[test]
    fn window_token_is_single_use() {
        let mut window = PairingWindow::default();
        assert!(!window.is_open());
        assert!(!window.consume(&[9; 32]));
        window.open_with(vec![9; 32]);
        assert!(window.is_open());
        assert!(window.consume(&[9; 32]));
        assert!(!window.is_open());
        window.open_with(vec![9; 32]);
        assert!(!window.consume(&[8; 32]));
        assert!(!window.is_open());
        assert_eq!(window.open().len(), 32);
        window.close();
        assert!(!window.is_open());
    }

    #[test]
    fn expired_code_is_replaced() {
        let start = Instant::now();
        let mut code = CodePairing::default();
        code.open_with("482913", start);
        let (shown, expires) = code.current(start + Duration::from_secs(119)).unwrap();
        assert_eq!(shown, "482913");
        assert_eq!(expires, start + CODE_LIFETIME);
        let later = start + Duration::from_secs(121);
        let (_, renewed) = code.current(later).unwrap();
        assert_eq!(renewed, later + CODE_LIFETIME);
    }

    #[test]
    fn closing_the_window_closes_the_code() {
        let mut window = PairingWindow::default();
        window.open();
        assert!(window.code.is_open());
        window.close();
        assert!(!window.is_open());
        assert!(window.code.challenge(Instant::now()).is_none());
        assert!(window.code.current(Instant::now()).is_none());
    }

    #[test]
    fn code_alone_keeps_the_window_open() {
        let mut window = PairingWindow::default();
        window.open();
        assert!(!window.consume(&[0; 32]));
        assert!(
            window.is_open(),
            "a wrong QR token does not close code pairing"
        );
    }
}
