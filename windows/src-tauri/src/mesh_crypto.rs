use crate::session_protocol::fingerprint;
use base64::{Engine, engine::general_purpose::STANDARD as BASE64};
use p256::{ecdsa::{Signature, VerifyingKey, signature::Verifier}, pkcs8::DecodePublicKey};
use ring::{aead, agreement, digest, hmac, rand::SystemRandom};

type Result<T> = std::result::Result<T, &'static str>;
const MAX_CONTROL: usize = 4096;
pub(crate) const OPEN: &str = "mesh_open_android";
pub(crate) const READY_ANDROID: &str = "mesh_ready_android";
pub(crate) const READY_DESKTOP: &str = "mesh_ready_desktop";
pub(crate) const CLOSE: &str = "mesh_close";
pub(crate) const HEARTBEAT: &str = "mesh_heartbeat";
pub(crate) const OPEN_AUDIO: &str = "linkos.mesh.audio.open.v1";
pub(crate) const READY_AUDIO: &str = "linkos.mesh.audio.ready.v1";
pub(crate) const OPEN_GROUP: &str = "mesh_open_group";
pub(crate) const READY_GROUP: &str = "mesh_ready_group";
const INVALID: &str = "无效中继密文或握手";

pub(crate) struct Handshake {
    pub key: String,
    pub signature: String,
}

pub(crate) struct Initiator {
    private: agreement::EphemeralPrivateKey,
    offer: Vec<u8>,
    destination: String,
    pub hello: Handshake,
}

fn offer_bytes(origin: &str, destination: &str, key: &str) -> Result<Vec<u8>> {
    fn valid_id(id: &str) -> bool {
        id.len() == 64 && id.bytes().all(|b| b.is_ascii_digit() || (b'a'..=b'f').contains(&b))
    }
    if !valid_id(origin) || !valid_id(destination) || origin == destination {
        return Err(INVALID);
    }
    Ok(format!("LinkOS/mesh/offer/v1\n{origin}\n{destination}\n{key}\n").into_bytes())
}

fn answer_bytes(offer: &[u8], key: &str) -> Vec<u8> {
    [b"LinkOS/mesh/answer/v1\n", offer, key.as_bytes(), b"\n"].concat()
}

fn new_key() -> Result<(agreement::EphemeralPrivateKey, String)> {
    let private = agreement::EphemeralPrivateKey::generate(&agreement::ECDH_P256, &SystemRandom::new())
        .map_err(|_| INVALID)?;
    let public = private.compute_public_key().map_err(|_| INVALID)?;
    Ok((private, BASE64.encode(public.as_ref())))
}

fn checked_key(encoded: &str) -> Result<Vec<u8>> {
    if encoded.len() != 88 {
        return Err(INVALID);
    }
    let point = BASE64.decode(encoded).map_err(|_| INVALID)?;
    if point.len() != 65 || point[0] != 4 {
        return Err(INVALID);
    }
    Ok(point)
}

fn verify(remote: &[u8], data: &[u8], encoded: &str) -> Result<()> {
    if !(12..=96).contains(&encoded.len()) {
        return Err(INVALID);
    }
    let key = VerifyingKey::from_public_key_der(remote).map_err(|_| INVALID)?;
    let signature = BASE64.decode(encoded).map_err(|_| INVALID)?;
    let signature = Signature::from_der(&signature).map_err(|_| INVALID)?;
    key.verify(data, &signature).map_err(|_| INVALID)
}

pub(crate) fn initiate(
    local: &str, destination: &str, sign: impl FnOnce(&[u8]) -> Result<Vec<u8>>,
) -> Result<Initiator> {
    let (private, key) = new_key()?;
    let offer = offer_bytes(local, destination, &key)?;
    let signature = BASE64.encode(sign(&offer)?);
    Ok(Initiator { private, offer, destination: destination.into(), hello: Handshake { key, signature } })
}

impl Initiator {
    pub(crate) fn finish(self, remote: &[u8], answer: &Handshake) -> Result<Channel> {
        if fingerprint(remote) != self.destination {
            return Err(INVALID);
        }
        let point = checked_key(&answer.key)?;
        let transcript = answer_bytes(&self.offer, &answer.key);
        verify(remote, &transcript, &answer.signature)?;
        derive(self.private, point, &transcript, true)
    }
}

pub(crate) fn accept(
    local: &str, remote: &[u8], hello: &Handshake, sign: impl FnOnce(&[u8]) -> Result<Vec<u8>>,
) -> Result<(Handshake, Channel)> {
    let point = checked_key(&hello.key)?;
    let offer = offer_bytes(&fingerprint(remote), local, &hello.key)?;
    verify(remote, &offer, &hello.signature)?;
    let (private, key) = new_key()?;
    let transcript = answer_bytes(&offer, &key);
    let signature = BASE64.encode(sign(&transcript)?);
    Ok((Handshake { key, signature }, derive(private, point, &transcript, false)?))
}

fn derive(private: agreement::EphemeralPrivateKey, point: Vec<u8>, transcript: &[u8], initiator: bool) -> Result<Channel> {
    agreement::agree_ephemeral(private, &agreement::UnparsedPublicKey::new(&agreement::ECDH_P256, point),
        |secret| from_secret(secret, transcript, initiator)).map_err(|_| INVALID)?
}

fn from_secret(secret: &[u8], transcript: &[u8], initiator: bool) -> Result<Channel> {
    let id: [u8; 32] = digest::digest(&digest::SHA256, transcript).as_ref().try_into().map_err(|_| INVALID)?;
    let prk = hmac::sign(&hmac::Key::new(hmac::HMAC_SHA256, &id), secret);
    let key = hmac::Key::new(hmac::HMAC_SHA256, prk.as_ref());
    let (send_label, receive_label): (&[u8], &[u8]) = if initiator {
        (b"LinkOS/mesh/i2r/v1\x01", b"LinkOS/mesh/r2i/v1\x01")
    } else {
        (b"LinkOS/mesh/r2i/v1\x01", b"LinkOS/mesh/i2r/v1\x01")
    };
    let expand = |label| {
        aead::UnboundKey::new(&aead::AES_256_GCM, hmac::sign(&key, label).as_ref())
            .map(aead::LessSafeKey::new).map_err(|_| INVALID)
    };
    Ok(Channel { id, send_key: expand(send_label)?, receive_key: expand(receive_label)?, sent: 0, received: 0 })
}

pub(crate) struct Channel {
    id: [u8; 32],
    send_key: aead::LessSafeKey,
    receive_key: aead::LessSafeKey,
    sent: u64,
    received: u64,
}

fn nonce(serial: u64) -> aead::Nonce {
    let mut bytes = [0; 12];
    bytes[4..].copy_from_slice(&serial.to_be_bytes());
    aead::Nonce::assume_unique_for_key(bytes)
}

// Endpoint adapter. The caller gets the channel only after verifying the
// original peer, and applies that peer's business settings on delivery.
fn validate_control(raw: &str) -> Result<()> {
    if matches!(raw, OPEN | READY_ANDROID | READY_DESKTOP | CLOSE | HEARTBEAT | OPEN_GROUP | READY_GROUP | OPEN_AUDIO | READY_AUDIO) {
        Ok(())
    } else if crate::clipboard::handles(raw) {
        crate::clipboard::Control::parse(raw).map(|_| ()).map_err(|_| INVALID)
    } else if crate::notifications::handles(raw) {
        crate::notifications::Control::parse(raw).map(|_| ()).map_err(|_| INVALID)
    } else if crate::chat::handles(raw) {
        crate::chat::Control::parse(raw).map(|_| ()).map_err(|_| INVALID)
    } else {
        Err(INVALID)
    }
}

impl Channel {
    pub(crate) fn seal_control(&mut self, raw: &str) -> Result<Vec<u8>> {
        if raw.is_empty() || raw.len() > MAX_CONTROL {
            return Err(INVALID);
        }
        validate_control(raw)?;
        self.seal(raw.as_bytes())
    }

    pub(crate) fn open_control(&mut self, record: &[u8]) -> Result<String> {
        let raw = String::from_utf8(self.open(record)?).map_err(|_| INVALID)?;
        validate_control(&raw)?;
        Ok(raw)
    }

    pub(crate) fn session_id(&self) -> String {
        BASE64.encode(self.id)
    }

    pub(crate) fn seal(&mut self, bytes: &[u8]) -> Result<Vec<u8>> {
        self.seal_bounded(bytes,MAX_CONTROL)
    }
    pub(crate) fn seal_bounded(&mut self,bytes:&[u8],limit:usize)->Result<Vec<u8>>{
        if bytes.is_empty() || bytes.len() > limit || self.sent >= i64::MAX as u64 {
            return Err(INVALID);
        }
        self.sent += 1;
        let mut record = self.sent.to_be_bytes().to_vec();
        let mut ciphertext = bytes.to_vec();
        self.send_key.seal_in_place_append_tag(nonce(self.sent), aead::Aad::from(self.id), &mut ciphertext)
            .map_err(|_| INVALID)?;
        record.extend(ciphertext);
        Ok(record)
    }

    pub(crate) fn open(&mut self, record: &[u8]) -> Result<Vec<u8>> {
        self.open_bounded(record,MAX_CONTROL)
    }
    pub(crate) fn open_bounded(&mut self,record:&[u8],limit:usize)->Result<Vec<u8>>{
        if !(25..=limit + 24).contains(&record.len()) {
            return Err(INVALID);
        }
        let serial = u64::from_be_bytes(record[..8].try_into().map_err(|_| INVALID)?);
        if serial <= self.received || serial > i64::MAX as u64 {
            return Err(INVALID);
        }
        let mut ciphertext = record[8..].to_vec();
        let plaintext = self.receive_key.open_in_place(nonce(serial), aead::Aad::from(self.id), &mut ciphertext)
            .map_err(|_| INVALID)?.to_vec();
        self.received = serial;
        Ok(plaintext)
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use p256::{ecdsa::{SigningKey, signature::Signer}, pkcs8::EncodePublicKey};

    fn identity(value: u8) -> (SigningKey, Vec<u8>) {
        let key = SigningKey::from_slice(&[value; 32]).unwrap();
        let public = key.verifying_key().to_public_key_der().unwrap().as_bytes().to_vec();
        (key, public)
    }

    fn sign(identity: &SigningKey, bytes: &[u8]) -> Result<Vec<u8>> {
        let signature: Signature = identity.sign(bytes);
        Ok(signature.to_der().as_bytes().to_vec())
    }

    #[test]
    fn signed_handshake_rejects_wrong_identity_old_answer_and_replayed_records() {
        let (sender, sender_public) = identity(1);
        let (receiver, receiver_public) = identity(2);
        let (_, third_public) = identity(3);
        let sender_id = fingerprint(&sender_public);
        let receiver_id = fingerprint(&receiver_public);
        let pending = initiate(&sender_id, &receiver_id, |data| sign(&sender, data)).unwrap();
        assert!(accept(&receiver_id, &third_public, &pending.hello, |data| sign(&receiver, data)).is_err());
        let (answer, mut receive) = accept(&receiver_id, &sender_public, &pending.hello, |data| sign(&receiver, data)).unwrap();
        let mut send = pending.finish(&receiver_public, &answer).unwrap();
        assert_eq!(send.session_id(), receive.session_id());
        let packet = send.seal(b"notification").unwrap();
        let mut tampered = packet.clone();
        *tampered.last_mut().unwrap() ^= 1;
        assert!(receive.open(&tampered).is_err());
        assert!(send.open(&packet).is_err());
        assert_eq!(receive.open(&packet).unwrap(), b"notification");
        assert!(receive.open(&packet).is_err());
        let next = initiate(&sender_id, &receiver_id, |data| sign(&sender, data)).unwrap();
        assert!(next.finish(&receiver_public, &answer).is_err());
    }

    #[test]
    fn chat_and_ack_use_the_existing_business_contract() {
        let mut source = from_secret(&[7; 32], b"test chat", true).unwrap();
        let mut recipient = from_secret(&[7; 32], b"test chat", false).unwrap();
        let chat = r#"{"v":1,"type":"chat","id":"00112233445566778899aabbccddeeff","text":"Hello"}"#;
        let ack = r#"{"v":1,"type":"chat_ack","id":"00112233445566778899aabbccddeeff"}"#;
        let encrypted = source.seal_control(chat).unwrap();
        assert_eq!(recipient.open_control(&encrypted).unwrap(), chat);
        assert!(recipient.open_control(&encrypted).is_err());
        assert_eq!(source.open_control(&recipient.seal_control(ack).unwrap()).unwrap(), ack);
        assert!(source.seal_control(r#"{"type":"revoke"}"#).is_err());
        let invalid = chat.replace(r#""text":"Hello""#, r#""text":1"#);
        assert!(recipient.open_control(&source.seal(invalid.as_bytes()).unwrap()).is_err());
    }

    #[test]
    fn shared_vector_matches_signatures_and_both_directions() {
        let json: serde_json::Value = serde_json::from_str(include_str!("../../../protocol/mesh-crypto-v1.json")).unwrap();
        let get = |name: &str| json["vector"][name].as_str().unwrap();
        let sender = BASE64.decode(get("initiator_identity")).unwrap();
        let receiver = BASE64.decode(get("responder_identity")).unwrap();
        let offer = offer_bytes(&fingerprint(&sender), &fingerprint(&receiver), get("initiator_point")).unwrap();
        let answer = answer_bytes(&offer, get("responder_point"));
        verify(&sender, &offer, get("offer_signature")).unwrap();
        verify(&receiver, &answer, get("answer_signature")).unwrap();
        let secret = BASE64.decode(get("ecdh_secret")).unwrap();
        let mut initiator = from_secret(&secret, &answer, true).unwrap();
        let mut responder = from_secret(&secret, &answer, false).unwrap();
        assert_eq!(get("session_id"), initiator.session_id());
        assert_eq!(get("i2r_record"), BASE64.encode(initiator.seal(get("i2r_message").as_bytes()).unwrap()));
        assert_eq!(get("r2i_record"), BASE64.encode(responder.seal(get("r2i_message").as_bytes()).unwrap()));
        assert_eq!(get("i2r_message").as_bytes(), responder.open(&BASE64.decode(get("i2r_record")).unwrap()).unwrap());
        assert_eq!(get("r2i_message").as_bytes(), initiator.open(&BASE64.decode(get("r2i_record")).unwrap()).unwrap());
    }
}
