//! Server side of one phone connection, without networking (see docs/protocol.md).

use std::sync::Arc;
use std::time::Instant;

use crate::CloseCode;
use crate::crypto::{FrameOpener, FrameSealer, Identity, SessionKeys};
use crate::encoding::{base64url_decode, base64url_encode};
use crate::messages::{Clip, Hello, SecureMessage, Welcome, WelcomeStatus};
use crate::srp::{ELEMENT_LENGTH, SrpServer, Transcript};
use crate::trusted::{Registry, TrustedDevice};

/// What the network layer must do after the session processed an input.
#[derive(Debug, Clone, PartialEq, Eq)]
pub enum Action {
    SendText(String),
    SendBinary(Vec<u8>),
    Close(CloseCode),
    Paired(TrustedDevice),
    Authenticated(TrustedDevice),
    Received(Clip),
}

struct Channel {
    sealer: FrameSealer,
    opener: FrameOpener,
}

/// An unknown phone, before it proved it holds the QR token or the code.
struct Pending {
    channel: Channel,
    public_key: [u8; 32],
    name: String,
    client_nonce: Vec<u8>,
    server_nonce: [u8; crate::NONCE_LENGTH],
}

/// SRP exchange in progress (short-code pairing).
struct Proof {
    pending: Pending,
    public_a: Vec<u8>,
    srp: SrpServer,
    generation: u64,
}

enum State {
    AwaitingHello,
    AwaitingPair(Pending),
    AwaitingProof(Box<Proof>),
    Ready(Channel, TrustedDevice),
    Closed,
}

pub struct ServerSession {
    identity: Arc<Identity>,
    server_name: String,
    registry: Arc<Registry>,
    make_nonce: fn() -> [u8; crate::NONCE_LENGTH],
    state: State,
}

fn now_seconds() -> u64 {
    std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .map(|duration| duration.as_secs())
        .unwrap_or_default()
}

impl ServerSession {
    pub fn new(
        identity: Arc<Identity>,
        server_name: impl Into<String>,
        registry: Arc<Registry>,
    ) -> Self {
        Self {
            identity,
            server_name: server_name.into(),
            registry,
            make_nonce: crate::random_bytes,
            state: State::AwaitingHello,
        }
    }

    pub fn device(&self) -> Option<&TrustedDevice> {
        match &self.state {
            State::Ready(_, device) => Some(device),
            _ => None,
        }
    }

    pub fn is_closed(&self) -> bool {
        matches!(self.state, State::Closed)
    }

    pub fn receive_text(&mut self, text: &str) -> Vec<Action> {
        match std::mem::replace(&mut self.state, State::Closed) {
            State::AwaitingHello => self.hello(text),
            State::AwaitingPair(pending) => self.srp_start(pending, text),
            State::AwaitingProof(proof) => self.srp_proof(*proof, text),
            State::Ready(..) | State::Closed => self.fail(CloseCode::InvalidFrame),
        }
    }

    fn hello(&mut self, text: &str) -> Vec<Action> {
        let Some(hello) = serde_json::from_str::<Hello>(text)
            .ok()
            .filter(|h| h.t == "hello")
        else {
            return self.fail(CloseCode::InvalidFrame);
        };
        if hello.v != crate::VERSION {
            return self.fail(CloseCode::UnsupportedVersion);
        }
        let client_key: Option<[u8; 32]> =
            base64url_decode(&hello.pk).and_then(|k| k.try_into().ok());
        let client_nonce = base64url_decode(&hello.n).filter(|n| n.len() == crate::NONCE_LENGTH);
        let (Some(client_key), Some(client_nonce)) = (client_key, client_nonce) else {
            return self.fail(CloseCode::InvalidFrame);
        };

        let known = self
            .registry
            .store
            .lock()
            .expect("store lock")
            .find(&client_key);
        if known.is_none()
            && !self
                .registry
                .pairing
                .lock()
                .expect("pairing lock")
                .is_open()
        {
            return self.fail(CloseCode::Forbidden);
        }

        let server_nonce = (self.make_nonce)();
        let keys = SessionKeys::derive(&self.identity, &client_key, &client_nonce, &server_nonce);
        let channel = Channel {
            sealer: FrameSealer::new(&keys.server_to_client),
            opener: FrameOpener::new(&keys.client_to_server),
        };
        let welcome = Welcome {
            t: "welcome".into(),
            v: crate::VERSION,
            pk: base64url_encode(&self.identity.public_key()),
            n: base64url_encode(&server_nonce),
            status: if known.is_some() {
                WelcomeStatus::Trusted
            } else {
                WelcomeStatus::Pairing
            },
            name: Some(self.server_name.clone()),
        };
        let reply = Action::SendText(serde_json::to_string(&welcome).expect("welcome serializes"));
        match known {
            Some(device) => {
                self.state = State::Ready(channel, device.clone());
                vec![reply, Action::Authenticated(device)]
            }
            None => {
                self.state = State::AwaitingPair(Pending {
                    channel,
                    public_key: client_key,
                    name: hello.name,
                    client_nonce,
                    server_nonce,
                });
                vec![reply]
            }
        }
    }

    pub fn receive_binary(&mut self, frame: &[u8]) -> Vec<Action> {
        match std::mem::replace(&mut self.state, State::Closed) {
            State::AwaitingHello | State::AwaitingProof(_) | State::Closed => {
                self.fail(CloseCode::InvalidFrame)
            }
            State::AwaitingPair(Pending {
                mut channel,
                public_key,
                name,
                ..
            }) => {
                let Some(message) = open(&mut channel, frame) else {
                    return self.fail(CloseCode::InvalidFrame);
                };
                let SecureMessage::Pair { token } = message else {
                    return self.fail(CloseCode::Forbidden);
                };
                if !self
                    .registry
                    .pairing
                    .lock()
                    .expect("pairing lock")
                    .consume(&token)
                {
                    return self.fail(CloseCode::Forbidden);
                }
                self.trust(channel, public_key, name)
            }
            State::Ready(mut channel, device) => {
                let Some(message) = open(&mut channel, frame) else {
                    return self.fail(CloseCode::InvalidFrame);
                };
                self.state = State::Ready(channel, device);
                match message {
                    SecureMessage::Clip(clip) => vec![Action::Received(clip)],
                    SecureMessage::Ping => self.send(&SecureMessage::Pong),
                    SecureMessage::Pong => vec![],
                    SecureMessage::Pair { .. } | SecureMessage::Paired { .. } => {
                        self.fail(CloseCode::InvalidFrame)
                    }
                }
            }
        }
    }

    /// Saves the phone as trusted and confirms the pairing to it.
    fn trust(&mut self, channel: Channel, public_key: [u8; 32], name: String) -> Vec<Action> {
        let device = TrustedDevice {
            public_key,
            name,
            paired_at: now_seconds(),
        };
        self.registry
            .store
            .lock()
            .expect("store lock")
            .save(device.clone());
        self.state = State::Ready(channel, device.clone());
        let mut actions = vec![Action::Paired(device)];
        actions.extend(self.send(&SecureMessage::Paired {
            name: self.server_name.clone(),
        }));
        actions
    }

    /// `srp-start`: counts a try against the current code and sends `srp-challenge`.
    fn srp_start(&mut self, pending: Pending, text: &str) -> Vec<Action> {
        let Some(public_a) =
            srp_field(text, "srp-start", "A").filter(|a| a.len() == ELEMENT_LENGTH)
        else {
            return self.fail(CloseCode::InvalidFrame);
        };
        let challenge = self
            .registry
            .pairing
            .lock()
            .expect("pairing lock")
            .code
            .challenge(Instant::now());
        let Some(challenge) = challenge else {
            return self.fail(CloseCode::Forbidden);
        };
        let srp = SrpServer::new(&challenge.verifier, crate::random_bytes());
        let reply = serde_json::json!({
            "t": "srp-challenge",
            "s": base64url_encode(&challenge.salt),
            "B": base64url_encode(&srp.public_b()),
        });
        self.state = State::AwaitingProof(Box::new(Proof {
            pending,
            public_a,
            srp,
            generation: challenge.generation,
        }));
        vec![Action::SendText(reply.to_string())]
    }

    /// `srp-proof`: a right proof for the code still shown pairs the phone; anything else is 4401.
    fn srp_proof(&mut self, proof: Proof, text: &str) -> Vec<Action> {
        let Some(m1) = srp_field(text, "srp-proof", "m") else {
            return self.fail(CloseCode::InvalidFrame);
        };
        let Proof {
            pending,
            public_a,
            srp,
            generation,
        } = proof;
        let server_key = self.identity.public_key();
        let transcript = Transcript {
            client_key: &pending.public_key,
            server_key: &server_key,
            client_nonce: &pending.client_nonce,
            server_nonce: &pending.server_nonce,
        };
        let m2 = srp.verify(&public_a, &m1, &transcript);
        let mut pairing = self.registry.pairing.lock().expect("pairing lock");
        let (Some(m2), true) = (m2, pairing.code.is_current(generation)) else {
            drop(pairing);
            return self.fail(CloseCode::WrongCode);
        };
        pairing.code.succeeded(generation, Instant::now());
        drop(pairing);
        let ok = serde_json::json!({ "t": "srp-ok", "m": base64url_encode(&m2) });
        let mut actions = vec![Action::SendText(ok.to_string())];
        actions.extend(self.trust(pending.channel, pending.public_key, pending.name));
        actions
    }

    /// Encrypts a message for the phone. Returns nothing when the session is not authenticated.
    pub fn send(&mut self, message: &SecureMessage) -> Vec<Action> {
        match &mut self.state {
            State::Ready(channel, _) => {
                vec![Action::SendBinary(channel.sealer.seal(&message.encode()))]
            }
            _ => vec![],
        }
    }

    fn fail(&mut self, code: CloseCode) -> Vec<Action> {
        self.state = State::Closed;
        vec![Action::Close(code)]
    }
}

/// Reads a base64url field of an SRP text message of the given type.
fn srp_field(text: &str, tag: &str, name: &str) -> Option<Vec<u8>> {
    let value: serde_json::Value = serde_json::from_str(text).ok()?;
    if value.get("t")?.as_str()? != tag {
        return None;
    }
    base64url_decode(value.get(name)?.as_str()?)
}

fn open(channel: &mut Channel, frame: &[u8]) -> Option<SecureMessage> {
    SecureMessage::decode(&channel.opener.open(frame).ok()?)
}

#[cfg(test)]
pub(crate) mod tests {
    use super::*;
    use crate::trusted::MemoryStore;

    /// Minimal phone-side implementation used to drive the server session.
    pub(crate) struct TestPhone {
        pub identity: Identity,
        nonce: [u8; 16],
        server_key: [u8; 32],
        server_nonce: Vec<u8>,
        sealer: Option<FrameSealer>,
        opener: Option<FrameOpener>,
    }

    impl TestPhone {
        pub fn new() -> Self {
            Self {
                identity: Identity::generate(),
                nonce: crate::random_bytes(),
                server_key: [0; 32],
                server_nonce: vec![],
                sealer: None,
                opener: None,
            }
        }

        pub fn hello(&self, version: u32) -> String {
            format!(
                r#"{{"t":"hello","v":{version},"pk":"{}","n":"{}","name":"Galaxy"}}"#,
                base64url_encode(&self.identity.public_key()),
                base64url_encode(&self.nonce)
            )
        }

        pub fn accept(&mut self, welcome: &str) -> Welcome {
            let welcome: Welcome = serde_json::from_str(welcome).unwrap();
            let server: [u8; 32] = base64url_decode(&welcome.pk).unwrap().try_into().unwrap();
            let keys = SessionKeys::derive(
                &self.identity,
                &server,
                &self.nonce,
                &base64url_decode(&welcome.n).unwrap(),
            );
            self.sealer = Some(FrameSealer::new(&keys.client_to_server));
            self.opener = Some(FrameOpener::new(&keys.server_to_client));
            self.server_key = server;
            self.server_nonce = base64url_decode(&welcome.n).unwrap();
            welcome
        }

        pub fn seal(&mut self, message: &SecureMessage) -> Vec<u8> {
            self.sealer.as_mut().unwrap().seal(&message.encode())
        }

        pub fn open(&mut self, frame: &[u8]) -> SecureMessage {
            SecureMessage::decode(&self.opener.as_mut().unwrap().open(frame).unwrap()).unwrap()
        }
    }

    fn text(actions: &[Action]) -> String {
        actions
            .iter()
            .find_map(|a| {
                if let Action::SendText(t) = a {
                    Some(t.clone())
                } else {
                    None
                }
            })
            .unwrap()
    }

    fn binary(actions: &[Action]) -> Vec<u8> {
        actions
            .iter()
            .find_map(|a| {
                if let Action::SendBinary(b) = a {
                    Some(b.clone())
                } else {
                    None
                }
            })
            .unwrap()
    }

    fn setup() -> (Arc<Identity>, Arc<Registry>) {
        (
            Arc::new(Identity::generate()),
            Arc::new(Registry::new(MemoryStore::default())),
        )
    }

    fn session(identity: &Arc<Identity>, registry: &Arc<Registry>) -> ServerSession {
        ServerSession::new(identity.clone(), "PC", registry.clone())
    }

    #[test]
    fn pairs_with_valid_token_then_exchanges_clips() {
        let (identity, registry) = setup();
        registry.pairing.lock().unwrap().open_with(vec![42; 32]);
        let mut server = session(&identity, &registry);
        let mut phone = TestPhone::new();
        let welcome = phone.accept(&text(&server.receive_text(&phone.hello(1))));
        assert_eq!(welcome.status, WelcomeStatus::Pairing);
        assert_eq!(
            base64url_decode(&welcome.pk).unwrap(),
            identity.public_key()
        );
        assert_eq!(server.device(), None);

        let actions = server.receive_binary(&phone.seal(&SecureMessage::Pair {
            token: vec![42; 32],
        }));
        let Action::Paired(device) = &actions[0] else {
            panic!("not paired: {actions:?}")
        };
        assert_eq!(device.name, "Galaxy");
        assert!(
            registry
                .store
                .lock()
                .unwrap()
                .find(&phone.identity.public_key())
                .is_some()
        );
        assert_eq!(
            phone.open(&binary(&actions)),
            SecureMessage::Paired { name: "PC".into() }
        );
        assert!(!registry.pairing.lock().unwrap().is_open());
        assert_eq!(server.device(), Some(device));

        let clip = Clip::new("depuis le téléphone");
        assert_eq!(
            server.receive_binary(&phone.seal(&SecureMessage::Clip(clip.clone()))),
            vec![Action::Received(clip)]
        );
        let outgoing = Clip {
            sensitive: true,
            ..Clip::new("depuis le PC")
        };
        assert_eq!(
            phone.open(&binary(
                &server.send(&SecureMessage::Clip(outgoing.clone()))
            )),
            SecureMessage::Clip(outgoing)
        );
        let pong = server.receive_binary(&phone.seal(&SecureMessage::Ping));
        assert_eq!(phone.open(&binary(&pong)), SecureMessage::Pong);
        assert!(
            server
                .receive_binary(&phone.seal(&SecureMessage::Pong))
                .is_empty()
        );
    }

    #[test]
    fn known_device_is_authenticated_without_pairing() {
        let (identity, registry) = setup();
        let mut phone = TestPhone::new();
        let device = TrustedDevice {
            public_key: phone.identity.public_key(),
            name: "Galaxy".into(),
            paired_at: 1,
        };
        registry.store.lock().unwrap().save(device.clone());
        let mut server = session(&identity, &registry);
        let actions = server.receive_text(&phone.hello(1));
        assert_eq!(actions.last(), Some(&Action::Authenticated(device)));
        assert_eq!(phone.accept(&text(&actions)).status, WelcomeStatus::Trusted);
        let clip = Clip::new("x");
        assert_eq!(
            server.receive_binary(&phone.seal(&SecureMessage::Clip(clip.clone()))),
            vec![Action::Received(clip)]
        );
    }

    #[test]
    fn unknown_device_is_rejected_when_pairing_is_closed() {
        let (identity, registry) = setup();
        let mut server = session(&identity, &registry);
        assert_eq!(
            server.receive_text(&TestPhone::new().hello(1)),
            vec![Action::Close(CloseCode::Forbidden)]
        );
        assert!(server.is_closed());
        assert!(server.send(&SecureMessage::Ping).is_empty());
    }

    #[test]
    fn wrong_token_and_early_clip_are_forbidden() {
        for message in [
            SecureMessage::Pair { token: vec![1; 32] },
            SecureMessage::Clip(Clip::new("x")),
        ] {
            let (identity, registry) = setup();
            registry.pairing.lock().unwrap().open_with(vec![42; 32]);
            let mut server = session(&identity, &registry);
            let mut phone = TestPhone::new();
            phone.accept(&text(&server.receive_text(&phone.hello(1))));
            assert_eq!(
                server.receive_binary(&phone.seal(&message)),
                vec![Action::Close(CloseCode::Forbidden)]
            );
            assert!(registry.store.lock().unwrap().all().is_empty());
        }
    }

    #[test]
    fn replayed_or_invalid_frames_close_the_session() {
        let (identity, registry) = setup();
        let mut phone = TestPhone::new();
        registry.store.lock().unwrap().save(TrustedDevice {
            public_key: phone.identity.public_key(),
            name: "G".into(),
            paired_at: 1,
        });
        let mut server = session(&identity, &registry);
        phone.accept(&text(&server.receive_text(&phone.hello(1))));
        let frame = phone.seal(&SecureMessage::Ping);
        assert!(!server.receive_binary(&frame).is_empty());
        assert_eq!(
            server.receive_binary(&frame),
            vec![Action::Close(CloseCode::InvalidFrame)]
        );

        let mut other = session(&identity, &registry);
        let mut phone2 = TestPhone {
            identity: phone.identity.clone(),
            ..TestPhone::new()
        };
        phone2.accept(&text(&other.receive_text(&phone2.hello(1))));
        assert_eq!(
            other.receive_binary(&phone2.seal(&SecureMessage::Paired { name: "x".into() })),
            vec![Action::Close(CloseCode::InvalidFrame)]
        );

        registry.pairing.lock().unwrap().open_with(vec![1; 32]);
        let mut pairing = session(&identity, &registry);
        let mut stranger = TestPhone::new();
        stranger.accept(&text(&pairing.receive_text(&stranger.hello(1))));
        assert_eq!(
            pairing.receive_binary(&[0; 40]),
            vec![Action::Close(CloseCode::InvalidFrame)]
        );
    }

    #[test]
    fn rejects_invalid_hellos_and_wrong_states() {
        let (identity, registry) = setup();
        registry.pairing.lock().unwrap().open_with(vec![1; 32]);
        let phone = TestPhone::new();
        for (hello, code) in [
            ("not json".to_string(), CloseCode::InvalidFrame),
            (
                r#"{"t":"welcome","pk":"","n":"","name":""}"#.to_string(),
                CloseCode::InvalidFrame,
            ),
            (phone.hello(2), CloseCode::UnsupportedVersion),
            (
                r#"{"pk":"AAAA","n":"AAAAAAAAAAAAAAAAAAAAAA","name":"x"}"#.to_string(),
                CloseCode::InvalidFrame,
            ),
        ] {
            assert_eq!(
                session(&identity, &registry).receive_text(&hello),
                vec![Action::Close(code)],
                "{hello}"
            );
        }
        let mut fresh = session(&identity, &registry);
        assert_eq!(
            fresh.receive_binary(&[0; 40]),
            vec![Action::Close(CloseCode::InvalidFrame)]
        );
        assert_eq!(
            fresh.receive_binary(&[0; 40]),
            vec![Action::Close(CloseCode::InvalidFrame)]
        );
        let mut twice = session(&identity, &registry);
        twice.receive_text(&phone.hello(1));
        assert_eq!(
            twice.receive_text(&phone.hello(1)),
            vec![Action::Close(CloseCode::InvalidFrame)]
        );
    }

    // Short-code pairing (phase 16).

    use crate::srp::{SrpClient, Transcript};
    use std::time::{Duration, Instant};

    const CODE: &str = "482913";

    fn open_code(registry: &Arc<Registry>) {
        registry
            .pairing
            .lock()
            .unwrap()
            .code
            .open_with(CODE, Instant::now());
    }

    fn current_code(registry: &Arc<Registry>) -> String {
        registry
            .pairing
            .lock()
            .unwrap()
            .code
            .current(Instant::now())
            .unwrap()
            .0
    }

    fn field(text: &str, name: &str) -> Vec<u8> {
        let value: serde_json::Value = serde_json::from_str(text).unwrap();
        base64url_decode(value[name].as_str().unwrap()).unwrap()
    }

    /// hello, welcome, srp-start; returns the phone, its SRP client and the srp-challenge text.
    fn start(server: &mut ServerSession, code: &str) -> (TestPhone, SrpClient, String) {
        let mut phone = TestPhone::new();
        phone.accept(&text(&server.receive_text(&phone.hello(1))));
        let client = SrpClient::new(code, crate::random_bytes());
        let start = format!(
            r#"{{"t":"srp-start","A":"{}"}}"#,
            base64url_encode(&client.public_a())
        );
        let challenge = text(&server.receive_text(&start));
        (phone, client, challenge)
    }

    /// Sends srp-proof; returns the server actions and the M2 the phone expects.
    fn prove(
        server: &mut ServerSession,
        phone: &TestPhone,
        client: &SrpClient,
        challenge: &str,
    ) -> (Vec<Action>, Vec<u8>) {
        let client_key = phone.identity.public_key();
        let t = Transcript {
            client_key: &client_key,
            server_key: &phone.server_key,
            client_nonce: &phone.nonce,
            server_nonce: &phone.server_nonce,
        };
        let (m1, m2) = client
            .proof(&field(challenge, "s"), &field(challenge, "B"), &t)
            .unwrap();
        let proof = format!(r#"{{"t":"srp-proof","m":"{}"}}"#, base64url_encode(&m1));
        (server.receive_text(&proof), m2)
    }

    #[test]
    fn pairs_with_the_right_code() {
        let (identity, registry) = setup();
        open_code(&registry);
        let mut server = session(&identity, &registry);
        let (mut phone, client, challenge) = start(&mut server, CODE);
        assert_eq!(field(&challenge, "s").len(), crate::srp::SALT_LENGTH);
        let (actions, m2) = prove(&mut server, &phone, &client, &challenge);

        assert_eq!(field(&text(&actions), "m"), m2);
        assert!(text(&actions).contains(r#""t":"srp-ok""#));
        let Some(Action::Paired(device)) = actions.iter().find(|a| matches!(a, Action::Paired(_)))
        else {
            panic!("not paired: {actions:?}")
        };
        assert_eq!(device.public_key, phone.identity.public_key());
        assert_eq!(
            phone.open(&binary(&actions)),
            SecureMessage::Paired { name: "PC".into() }
        );
        assert!(server.device().is_some());
        assert!(
            registry
                .store
                .lock()
                .unwrap()
                .find(&phone.identity.public_key())
                .is_some()
        );
        assert_ne!(current_code(&registry), CODE, "a code is single use");
    }

    #[test]
    fn wrong_code_closes_4401() {
        let (identity, registry) = setup();
        open_code(&registry);
        let mut server = session(&identity, &registry);
        let (phone, client, challenge) = start(&mut server, "482914");
        let (actions, _) = prove(&mut server, &phone, &client, &challenge);
        assert_eq!(actions, vec![Action::Close(CloseCode::WrongCode)]);
        assert!(
            registry
                .store
                .lock()
                .unwrap()
                .find(&phone.identity.public_key())
                .is_none()
        );
    }

    #[test]
    fn three_challenges_then_new_code() {
        let (identity, registry) = setup();
        open_code(&registry);
        for _ in 0..2 {
            start(&mut session(&identity, &registry), "000000");
        }
        assert_eq!(current_code(&registry), CODE);
        start(&mut session(&identity, &registry), "000000");
        assert_ne!(current_code(&registry), CODE);
    }

    #[test]
    fn a_challenge_for_a_replaced_code_fails() {
        let (identity, registry) = setup();
        open_code(&registry);
        let mut late = session(&identity, &registry);
        let (late_phone, late_client, late_challenge) = start(&mut late, CODE);
        let mut first = session(&identity, &registry);
        let (phone, client, challenge) = start(&mut first, CODE);
        prove(&mut first, &phone, &client, &challenge);
        let (actions, _) = prove(&mut late, &late_phone, &late_client, &late_challenge);
        assert_eq!(actions, vec![Action::Close(CloseCode::WrongCode)]);
    }

    #[test]
    fn code_refused_when_window_closed() {
        let (identity, registry) = setup();
        let mut phone = TestPhone::new();
        assert_eq!(
            session(&identity, &registry).receive_text(&phone.hello(1)),
            vec![Action::Close(CloseCode::Forbidden)]
        );
        // QR token open but no code: srp-start is refused.
        registry.pairing.lock().unwrap().open_with(vec![42; 32]);
        let mut server = session(&identity, &registry);
        phone.accept(&text(&server.receive_text(&phone.hello(1))));
        let client = SrpClient::new(CODE, crate::random_bytes());
        let start = format!(
            r#"{{"t":"srp-start","A":"{}"}}"#,
            base64url_encode(&client.public_a())
        );
        assert_eq!(
            server.receive_text(&start),
            vec![Action::Close(CloseCode::Forbidden)]
        );
    }

    #[test]
    fn probe_consumes_nothing() {
        let (identity, registry) = setup();
        registry.pairing.lock().unwrap().open_with(vec![42; 32]);
        open_code(&registry);
        for _ in 0..5 {
            let welcome = TestPhone::new().accept(&text(
                &session(&identity, &registry).receive_text(&TestPhone::new().hello(1)),
            ));
            assert_eq!(welcome.status, WelcomeStatus::Pairing);
            assert_eq!(welcome.name.as_deref(), Some("PC"));
        }
        assert_eq!(current_code(&registry), CODE);
        assert!(registry.pairing.lock().unwrap().consume(&[42; 32]));
    }

    #[test]
    fn invalid_srp_messages_close() {
        let (identity, registry) = setup();
        open_code(&registry);
        for bad in [
            r#"{"t":"srp-start","A":"AAAA"}"#,
            r#"{"t":"srp-start"}"#,
            r#"{"t":"srp-proof","m":"AAAA"}"#,
            "not json",
        ] {
            let mut server = session(&identity, &registry);
            let mut phone = TestPhone::new();
            phone.accept(&text(&server.receive_text(&phone.hello(1))));
            assert_eq!(
                server.receive_text(bad),
                vec![Action::Close(CloseCode::InvalidFrame)],
                "{bad}"
            );
        }
        let mut server = session(&identity, &registry);
        let (_, _, _) = start(&mut server, CODE);
        assert_eq!(
            server.receive_binary(&[0; 40]),
            vec![Action::Close(CloseCode::InvalidFrame)]
        );
    }

    #[test]
    fn welcome_without_name_still_parses() {
        let welcome: Welcome =
            serde_json::from_str(r#"{"t":"welcome","v":1,"pk":"AA","n":"AA","status":"pairing"}"#)
                .unwrap();
        assert_eq!(welcome.name, None);
        let _ = Duration::ZERO;
    }
}
