//! SRP-6a for short-code pairing (docs/phases/16-association-par-code.md, docs/protocol.md).
//!
//! RFC 5054 3072-bit group, g = 5, SHA-256, identity "rohy", password = the 6-digit code.
//! The confirmation values M1 and M2 are Rohy's own: HMAC-SHA256 keyed by K over the X25519 keys and
//! session nonces, so a man in the middle cannot swap in its own key.

use hmac::{Hmac, KeyInit, Mac};
use num_bigint::BigUint;
use sha2::{Digest, Sha256};
use std::sync::OnceLock;

/// Length of every padded group element (3072 bits).
pub const ELEMENT_LENGTH: usize = 384;
pub const SALT_LENGTH: usize = 16;
pub const CODE_DIGITS: usize = 6;
const IDENTITY: &str = "rohy";
const CLIENT_LABEL: &[u8] = b"rohy/v1 srp client";
const SERVER_LABEL: &[u8] = b"rohy/v1 srp server";

/// RFC 5054 appendix A, 3072-bit group (same prime as RFC 3526 group 15).
const N_HEX: [&str; 12] = [
    "FFFFFFFFFFFFFFFFC90FDAA22168C234C4C6628B80DC1CD129024E088A67CC74",
    "020BBEA63B139B22514A08798E3404DDEF9519B3CD3A431B302B0A6DF25F1437",
    "4FE1356D6D51C245E485B576625E7EC6F44C42E9A637ED6B0BFF5CB6F406B7ED",
    "EE386BFB5A899FA5AE9F24117C4B1FE649286651ECE45B3DC2007CB8A163BF05",
    "98DA48361C55D39A69163FA8FD24CF5F83655D23DCA3AD961C62F356208552BB",
    "9ED529077096966D670C354E4ABC9804F1746C08CA18217C32905E462E36CE3B",
    "E39E772C180E86039B2783A2EC07A28FB5C55DF06F4C52C9DE2BCBF695581718",
    "3995497CEA956AE515D2261898FA051015728E5A8AAAC42DAD33170D04507A33",
    "A85521ABDF1CBA64ECFB850458DBEF0A8AEA71575D060C7DB3970F85A6E1E4C7",
    "ABF5AE8CDB0933D71E8C94E04A25619DCEE3D2261AD2EE6BF12FFA06D98A0864",
    "D87602733EC86A64521F2B18177B200CBBE117577A615D6C770988C0BAD946E2",
    "08E24FA074E5AB3143DB5BFCE0FD108E4B82D120A93AD2CAFFFFFFFFFFFFFFFF",
];

fn n() -> &'static BigUint {
    static N: OnceLock<BigUint> = OnceLock::new();
    N.get_or_init(|| BigUint::parse_bytes(N_HEX.concat().as_bytes(), 16).expect("valid prime"))
}

fn g() -> BigUint {
    BigUint::from(5u32)
}

fn pad(value: &BigUint) -> Vec<u8> {
    let bytes = value.to_bytes_be();
    let mut out = vec![0u8; ELEMENT_LENGTH - bytes.len()];
    out.extend_from_slice(&bytes);
    out
}

fn hash(parts: &[&[u8]]) -> Vec<u8> {
    let mut digest = Sha256::new();
    for part in parts {
        digest.update(part);
    }
    digest.finalize().to_vec()
}

fn k() -> BigUint {
    BigUint::from_bytes_be(&hash(&[&pad(n()), &pad(&g())]))
}

fn x(code: &str, salt: &[u8]) -> BigUint {
    let inner = hash(&[format!("{IDENTITY}:{code}").as_bytes()]);
    BigUint::from_bytes_be(&hash(&[salt, &inner]))
}

/// Parses a padded group element; refuses wrong lengths and values that are 0 mod N.
fn element(bytes: &[u8]) -> Option<BigUint> {
    if bytes.len() != ELEMENT_LENGTH {
        return None;
    }
    let value = BigUint::from_bytes_be(bytes);
    if &value >= n() || value == BigUint::ZERO {
        return None;
    }
    Some(value)
}

/// The X25519 keys and nonces of the connection, bound into M1 and M2.
pub struct Transcript<'a> {
    pub client_key: &'a [u8],
    pub server_key: &'a [u8],
    pub client_nonce: &'a [u8],
    pub server_nonce: &'a [u8],
}

fn confirm(
    label: &[u8],
    key: &[u8],
    t: &Transcript,
    a: &[u8],
    b: &[u8],
    m1: Option<&[u8]>,
) -> Hmac<Sha256> {
    let mut mac = <Hmac<Sha256> as KeyInit>::new_from_slice(key).expect("any key length");
    for part in [
        label,
        t.client_key,
        t.server_key,
        t.client_nonce,
        t.server_nonce,
        a,
        b,
    ] {
        mac.update(part);
    }
    if let Some(m1) = m1 {
        mac.update(m1);
    }
    mac
}

/// u = H(PAD(A) | PAD(B)); refused when 0.
fn scrambler(a: &[u8], b: &[u8]) -> Option<BigUint> {
    let u = BigUint::from_bytes_be(&hash(&[a, b]));
    (u != BigUint::ZERO).then_some(u)
}

/// v = g^x mod N, padded to 384 bytes.
pub fn verifier(code: &str, salt: &[u8]) -> Vec<u8> {
    pad(&g().modpow(&x(code, salt), n()))
}

/// Six decimal digits from the OS random source, without modulo bias.
pub fn new_code() -> String {
    const LIMIT: u32 = u32::MAX - (u32::MAX % 1_000_000) - 1;
    loop {
        let value = u32::from_be_bytes(crate::random_bytes::<4>());
        if value <= LIMIT {
            return format!("{:06}", value % 1_000_000);
        }
    }
}

/// Phone side.
pub struct SrpClient {
    code: String,
    a: BigUint,
    public_a: Vec<u8>,
}

impl SrpClient {
    pub fn new(code: &str, a: [u8; 32]) -> Self {
        let a = BigUint::from_bytes_be(&a);
        let public_a = pad(&g().modpow(&a, n()));
        Self {
            code: code.to_owned(),
            a,
            public_a,
        }
    }

    pub fn public_a(&self) -> Vec<u8> {
        self.public_a.clone()
    }

    /// Returns (M1 to send, M2 expected from the computer), or None for an invalid B.
    pub fn proof(&self, salt: &[u8], b: &[u8], t: &Transcript) -> Option<(Vec<u8>, Vec<u8>)> {
        let big_b = element(b)?;
        let u = scrambler(&self.public_a, b)?;
        let x = x(&self.code, salt);
        let n = n();
        let gx = g().modpow(&x, n);
        let kgx = (k() * gx) % n;
        let base = ((big_b + n) - kgx) % n;
        let s = base.modpow(&(&self.a + u * x), n);
        let key = hash(&[&pad(&s)]);
        let m1 = confirm(CLIENT_LABEL, &key, t, &self.public_a, b, None)
            .finalize()
            .into_bytes()
            .to_vec();
        let m2 = confirm(SERVER_LABEL, &key, t, &self.public_a, b, Some(&m1))
            .finalize()
            .into_bytes()
            .to_vec();
        Some((m1, m2))
    }
}

/// Computer side.
pub struct SrpServer {
    v: BigUint,
    b: BigUint,
    public_b: Vec<u8>,
}

impl SrpServer {
    pub fn new(verifier: &[u8], b: [u8; 32]) -> Self {
        let n = n();
        let v = BigUint::from_bytes_be(verifier);
        let b = BigUint::from_bytes_be(&b);
        let public_b = pad(&((k() * &v + g().modpow(&b, n)) % n));
        Self { v, b, public_b }
    }

    pub fn public_b(&self) -> Vec<u8> {
        self.public_b.clone()
    }

    /// Checks the phone's M1 (constant time) and returns M2, or None for a wrong code or invalid A.
    pub fn verify(&self, a: &[u8], m1: &[u8], t: &Transcript) -> Option<Vec<u8>> {
        let big_a = element(a)?;
        let u = scrambler(a, &self.public_b)?;
        let n = n();
        let s = (big_a * self.v.modpow(&u, n)).modpow(&self.b, n);
        let key = hash(&[&pad(&s)]);
        confirm(CLIENT_LABEL, &key, t, a, &self.public_b, None)
            .verify_slice(m1)
            .ok()?;
        Some(
            confirm(SERVER_LABEL, &key, t, a, &self.public_b, Some(m1))
                .finalize()
                .into_bytes()
                .to_vec(),
        )
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    const KC: [u8; 32] = [1; 32];
    const KS: [u8; 32] = [2; 32];
    const NC: [u8; 16] = [3; 16];
    const NS: [u8; 16] = [4; 16];

    fn transcript() -> Transcript<'static> {
        Transcript {
            client_key: &KC,
            server_key: &KS,
            client_nonce: &NC,
            server_nonce: &NS,
        }
    }

    fn server(code: &str) -> (Vec<u8>, SrpServer) {
        let salt = vec![9u8; SALT_LENGTH];
        let server = SrpServer::new(&verifier(code, &salt), [0x22; 32]);
        (salt, server)
    }

    #[test]
    fn group_prime_matches_rfc() {
        let bytes = n().to_bytes_be();
        assert_eq!(bytes.len(), ELEMENT_LENGTH);
        assert_eq!(&bytes[..8], &[0xff; 8]);
        assert_eq!(&bytes[8..12], &[0xc9, 0x0f, 0xda, 0xa2]);
        assert_eq!(&bytes[ELEMENT_LENGTH - 8..], &[0xff; 8]);
    }

    #[test]
    fn right_code_pairs() {
        let (salt, server) = server("482913");
        let client = SrpClient::new("482913", [0x11; 32]);
        let (m1, m2) = client
            .proof(&salt, &server.public_b(), &transcript())
            .unwrap();
        assert_eq!(
            server.verify(&client.public_a(), &m1, &transcript()),
            Some(m2)
        );
    }

    #[test]
    fn wrong_code_fails() {
        let (salt, server) = server("482913");
        let client = SrpClient::new("482914", [0x11; 32]);
        let (m1, _) = client
            .proof(&salt, &server.public_b(), &transcript())
            .unwrap();
        assert_eq!(server.verify(&client.public_a(), &m1, &transcript()), None);
    }

    #[test]
    fn transcript_bound() {
        let (salt, server) = server("482913");
        let client = SrpClient::new("482913", [0x11; 32]);
        let (m1, _) = client
            .proof(&salt, &server.public_b(), &transcript())
            .unwrap();
        let other = [7u8; 32];
        let swapped = Transcript {
            server_key: &other,
            ..transcript()
        };
        assert_eq!(server.verify(&client.public_a(), &m1, &swapped), None);
    }

    #[test]
    fn rejects_zero_a() {
        let (_, server) = server("482913");
        let m1 = [0u8; 32];
        assert_eq!(
            server.verify(&vec![0u8; ELEMENT_LENGTH], &m1, &transcript()),
            None
        );
        assert_eq!(server.verify(&pad(n()), &m1, &transcript()), None);
    }

    #[test]
    fn rejects_zero_b() {
        let client = SrpClient::new("482913", [0x11; 32]);
        assert!(
            client
                .proof(&[9; 16], &vec![0u8; ELEMENT_LENGTH], &transcript())
                .is_none()
        );
        assert!(client.proof(&[9; 16], &pad(n()), &transcript()).is_none());
    }

    #[test]
    fn rejects_short_values() {
        let (salt, server) = server("482913");
        let client = SrpClient::new("482913", [0x11; 32]);
        let short_b = &server.public_b()[1..];
        assert!(client.proof(&salt, short_b, &transcript()).is_none());
        assert_eq!(
            server.verify(&client.public_a()[1..], &[0; 32], &transcript()),
            None
        );
    }

    #[test]
    fn new_code_is_six_digits() {
        for _ in 0..1000 {
            let code = new_code();
            assert_eq!(code.len(), CODE_DIGITS);
            assert!(code.bytes().all(|c| c.is_ascii_digit()));
        }
    }
}
