//! AVC contract, independent of platform capture, session routing and UI.
use serde::de::{MapAccess, Visitor};
use serde::{Deserialize, Deserializer};
use serde_json::Value;
use std::collections::BTreeMap;

pub const HEADER: usize = 64;
pub const MAX_AU: usize = 2_097_152;
pub const MAX_CHUNK: usize = 60_000;
pub const TIMEOUT_MS: u64 = 500;
pub const MAX_TIME_US: u64 = 9_007_199_254_740_991;
type Result<T> = std::result::Result<T, &'static str>;

#[derive(Clone, Debug, Default, PartialEq)]
pub struct Control {
    pub kind: String,
    pub id: String,
    pub binding: String,
    pub codec: String,
    pub max_au: usize,
    pub max_chunk: usize,
    pub long_edge: u32,
    pub short_edge: u32,
    pub max_fps: u32,
    pub generation: u32,
    pub width: u32,
    pub height: u32,
    pub rotation: u32,
    pub sps: String,
    pub pps: String,
    pub max_b_frames: u32,
    pub queue_ms: u32,
}
struct Fields(BTreeMap<String, Value>);
impl<'de> Deserialize<'de> for Fields {
    fn deserialize<D: Deserializer<'de>>(d: D) -> std::result::Result<Self, D::Error> {
        struct Flat;
        impl<'de> Visitor<'de> for Flat {
            type Value = Fields;
            fn expecting(&self, f: &mut std::fmt::Formatter) -> std::fmt::Result {
                f.write_str("unique scalar fields")
            }
            fn visit_map<M: MapAccess<'de>>(
                self,
                mut m: M,
            ) -> std::result::Result<Fields, M::Error> {
                let mut fields = BTreeMap::new();
                while let Some((k, v)) = m.next_entry::<String, Value>()? {
                    if fields.insert(k, v).is_some() {
                        return Err(serde::de::Error::custom("duplicate field"));
                    }
                }
                Ok(Fields(fields))
            }
        }
        d.deserialize_map(Flat)
    }
}
fn ensure(ok: bool) -> Result<()> {
    if ok {
        Ok(())
    } else {
        Err("invalid screen media contract")
    }
}
fn valid_id(s: &str) -> bool {
    s.len() == 32
        && s.bytes()
            .all(|b| b.is_ascii_digit() || (b'a'..=b'f').contains(&b))
}
pub fn parse(text: &str) -> Result<Control> {
    ensure(text.len() <= 24_576)?;
    let f = serde_json::from_str::<Fields>(text)
        .map_err(|_| "invalid JSON")?
        .0;
    let s = |k: &str| -> Result<String> {
        f.get(k)
            .and_then(Value::as_str)
            .map(str::to_owned)
            .ok_or("invalid string")
    };
    let n = |k: &str| -> Result<u32> {
        match f.get(k) {
            None => Ok(0),
            Some(v) => v
                .as_u64()
                .filter(|n| *n <= i32::MAX as u64)
                .map(|n| n as u32)
                .ok_or("invalid integer"),
        }
    };
    let kind = s("type")?;
    let extra: &[&str] = match kind.as_str() {
        "video_offer" | "video_accept" => &[
            "codec",
            "max_au",
            "max_chunk",
            "long_edge",
            "short_edge",
            "max_fps",
        ],
        "video_config" => &[
            "codec",
            "generation",
            "width",
            "height",
            "rotation",
            "sps",
            "pps",
            "max_b_frames",
        ],
        "video_stop" | "video_keyframe" => &["generation"],
        "video_feedback" => &["generation", "queue_ms"],
        _ => return Err("unknown video control"),
    };
    let keys: std::collections::BTreeSet<&str> = ["v", "type", "id", "binding"]
        .into_iter()
        .chain(extra.iter().copied())
        .collect();
    ensure(
        f.keys()
            .map(String::as_str)
            .collect::<std::collections::BTreeSet<_>>()
            == keys
            && n("v")? == 1,
    )?;
    let c = Control {
        kind,
        id: s("id")?,
        binding: s("binding")?,
        codec: if f.contains_key("codec") {
            s("codec")?
        } else {
            "avc-annexb".into()
        },
        max_au: n("max_au")? as usize,
        max_chunk: n("max_chunk")? as usize,
        long_edge: n("long_edge")?,
        short_edge: n("short_edge")?,
        max_fps: n("max_fps")?,
        generation: n("generation")?,
        width: n("width")?,
        height: n("height")?,
        rotation: n("rotation")?,
        sps: if f.contains_key("sps") {
            s("sps")?
        } else {
            String::new()
        },
        pps: if f.contains_key("pps") {
            s("pps")?
        } else {
            String::new()
        },
        max_b_frames: n("max_b_frames")?,
        queue_ms: n("queue_ms")?,
    };
    validate(&c)?;
    Ok(c)
}
pub fn validate(c: &Control) -> Result<()> {
    ensure(valid_id(&c.id) && valid_id(&c.binding) && c.codec == "avc-annexb")?;
    match c.kind.as_str() {
        "video_offer" | "video_accept" => ensure(
            (1..=MAX_AU).contains(&c.max_au)
                && (1..=MAX_CHUNK).contains(&c.max_chunk)
                && c.max_chunk <= c.max_au
                && (16..=1920).contains(&c.long_edge)
                && (16..=1080).contains(&c.short_edge)
                && c.short_edge <= c.long_edge
                && (1..=60).contains(&c.max_fps),
        ),
        "video_config" => {
            ensure(
                (1..=i32::MAX as u32).contains(&c.generation)
                    && (16..=1920).contains(&c.width)
                    && (16..=1920).contains(&c.height)
                    && c.width.min(c.height) <= 1080
                    && [0, 90, 180, 270].contains(&c.rotation)
                    && c.max_b_frames == 0,
            )?;
            let sps = hex(&c.sps)?;
            let pps = hex(&c.pps)?;
            ensure(sps.len() >= 8 && nals(&sps)? == [7] && pps.len() >= 6 && nals(&pps)? == [8])
        }
        "video_stop" | "video_keyframe" => ensure((1..=i32::MAX as u32).contains(&c.generation)),
        "video_feedback" => ensure((1..=i32::MAX as u32).contains(&c.generation) && c.queue_ms <= 15000),
        _ => Err("unknown video control"),
    }
}
pub fn negotiate(offer: &Control, accept: &Control) -> Result<Control> {
    validate(offer)?;
    validate(accept)?;
    ensure(
        offer.kind == "video_offer"
            && accept.kind == "video_accept"
            && offer.id == accept.id
            && offer.binding == accept.binding
            && offer.codec == accept.codec,
    )?;
    ensure(
        accept.max_au <= offer.max_au
            && accept.max_chunk <= offer.max_chunk
            && accept.long_edge <= offer.long_edge
            && accept.short_edge <= offer.short_edge
            && accept.max_fps <= offer.max_fps,
    )?;
    Ok(accept.clone())
}
pub fn hex(s: &str) -> Result<Vec<u8>> {
    ensure(
        (2..=8192).contains(&s.len())
            && s.len() % 2 == 0
            && s.bytes()
                .all(|b| b.is_ascii_digit() || (b'a'..=b'f').contains(&b)),
    )?;
    (0..s.len())
        .step_by(2)
        .map(|i| u8::from_str_radix(&s[i..i + 2], 16).map_err(|_| "invalid hex"))
        .collect()
}
/// Checks Annex B boundaries and NAL headers, never claims to validate coded slices.
pub fn nals(data: &[u8]) -> Result<Vec<u8>> {
    ensure((5..=MAX_AU).contains(&data.len()))?;
    let mut starts = Vec::new();
    let mut i = 0;
    while i + 3 <= data.len() {
        let size = if data[i..i + 3] == [0, 0, 1] {
            3
        } else if i + 4 <= data.len() && data[i..i + 4] == [0, 0, 0, 1] {
            4
        } else {
            0
        };
        if size > 0 {
            starts.push((i, i + size));
            ensure(starts.len() <= 256)?;
            i += size;
        } else {
            i += 1;
        }
    }
    ensure(starts.first().map(|p| p.0) == Some(0))?;
    starts
        .iter()
        .enumerate()
        .map(|(i, (_, start))| {
            let end = starts.get(i + 1).map_or(data.len(), |p| p.0);
            ensure(end > *start && data[*start] & 128 == 0)?;
            let kind = data[*start] & 31;
            ensure((1..=23).contains(&kind))?;
            Ok(kind)
        })
        .collect()
}
#[derive(Clone, Debug)]
pub struct Packet<'a> {
    pub generation: u32,
    pub sequence: u32,
    pub time_us: u64,
    pub key: bool,
    pub total: usize,
    pub offset: usize,
    pub payload: &'a [u8],
}
pub fn packet<'a>(bytes: &'a [u8], c: &Control) -> Result<Packet<'a>> {
    validate(c)?;
    ensure(c.kind == "video_accept")?;
    ensure((HEADER + 1..=HEADER + c.max_chunk).contains(&bytes.len()))?;
    ensure(bytes[..6] == *b"LPSV\x01\x01" && bytes[6] <= 1 && bytes[7] == 0)?;
    ensure(bytes[8..24] == hex(&c.binding)? && bytes[24..40] == hex(&c.id)?)?;
    let u32_at = |i| u32::from_be_bytes(bytes[i..i + 4].try_into().unwrap());
    let p = Packet {
        generation: u32_at(40),
        sequence: u32_at(44),
        time_us: u64::from_be_bytes(bytes[48..56].try_into().unwrap()),
        key: bytes[6] == 1,
        total: u32_at(56) as usize,
        offset: u32_at(60) as usize,
        payload: &bytes[HEADER..],
    };
    ensure(
        (1..=i32::MAX as u32).contains(&p.generation)
            && p.sequence <= i32::MAX as u32
            && p.time_us <= MAX_TIME_US
            && (1..=c.max_au).contains(&p.total)
            && p.offset < p.total,
    )?;
    ensure(p.payload.len() == c.max_chunk.min(p.total - p.offset))?;
    Ok(p)
}
pub fn encode_packet(c: &Control, p: &Packet<'_>) -> Result<Vec<u8>> {
    validate(c)?;
    ensure(c.kind == "video_accept" && (1..=c.max_chunk).contains(&p.payload.len()))?;
    ensure(p.total <= c.max_au && p.offset < p.total)?;
    let mut bytes = b"LPSV\x01\x01".to_vec();
    bytes.push(u8::from(p.key));
    bytes.push(0);
    bytes.extend(hex(&c.binding)?);
    bytes.extend(hex(&c.id)?);
    bytes.extend(p.generation.to_be_bytes());
    bytes.extend(p.sequence.to_be_bytes());
    bytes.extend(p.time_us.to_be_bytes());
    bytes.extend((p.total as u32).to_be_bytes());
    bytes.extend((p.offset as u32).to_be_bytes());
    bytes.extend(p.payload);
    packet(&bytes, c)?;
    Ok(bytes)
}
#[derive(Debug)]
pub struct Unit {
    pub generation: u32,
    pub sequence: u32,
    pub time_us: u64,
    pub key: bool,
    pub data: Vec<u8>,
}
struct Pending {
    sequence: u32,
    time_us: u64,
    key: bool,
    total: usize,
    started: u64,
    data: Vec<u8>,
}
/// Single-owner state. Transport authentication is the adapter's responsibility.
pub struct Assembler {
    transport: String,
    selected: Control,
    generation: u32,
    sequence: u64,
    last_time: Option<u64>,
    first_key: bool,
    failed: bool,
    pending: Option<Pending>,
}
impl Assembler {
    pub fn new(transport: String, selected: Control) -> Result<Self> {
        validate(&selected)?;
        ensure(!transport.is_empty() && selected.kind == "video_accept")?;
        Ok(Self {
            transport,
            selected,
            generation: 0,
            sequence: 0,
            last_time: None,
            first_key: true,
            failed: true,
            pending: None,
        })
    }
    pub fn buffered_bytes(&self) -> usize {
        self.pending.as_ref().map_or(0, |p| p.total)
    }
    pub fn close(&mut self) {
        self.pending = None;
        self.failed = true;
    }
    pub fn configure(&mut self, handle: &str, c: &Control) -> Result<()> {
        ensure(handle == self.transport)?;
        let result = (|| {
            validate(c)?;
            ensure(
                c.kind == "video_config"
                    && c.id == self.selected.id
                    && c.binding == self.selected.binding
                    && c.generation as u64 == self.generation as u64 + 1
                    && c.width.max(c.height) <= self.selected.long_edge
                    && c.width.min(c.height) <= self.selected.short_edge,
            )?;
            self.pending = None;
            self.generation = c.generation;
            self.sequence = 0;
            self.last_time = None;
            self.first_key = true;
            self.failed = false;
            Ok(())
        })();
        if result.is_err() {
            self.close();
        }
        result
    }
    pub fn expire(&mut self, now_ms: u64) -> bool {
        if self
            .pending
            .as_ref()
            .is_some_and(|p| now_ms < p.started || now_ms - p.started >= TIMEOUT_MS)
        {
            self.close();
            true
        } else {
            false
        }
    }
    pub fn accept(&mut self, handle: &str, bytes: &[u8], now_ms: u64) -> Result<Option<Unit>> {
        ensure(handle == self.transport)?;
        let result = self.push(bytes, now_ms);
        if result.is_err() {
            self.close();
        }
        result
    }
    fn push(&mut self, bytes: &[u8], now_ms: u64) -> Result<Option<Unit>> {
        ensure(!self.expire(now_ms) && !self.failed)?;
        let p = packet(bytes, &self.selected)?;
        ensure(
            p.generation == self.generation
                && p.sequence as u64 == self.sequence
                && self.last_time.is_none_or(|t| p.time_us > t),
        )?;
        if self.pending.is_none() {
            ensure(p.offset == 0 && (!self.first_key || p.key))?;
            self.pending = Some(Pending {
                sequence: p.sequence,
                time_us: p.time_us,
                key: p.key,
                total: p.total,
                started: now_ms,
                data: Vec::with_capacity(p.total),
            });
        }
        let old = self.pending.as_mut().unwrap();
        ensure(
            old.sequence == p.sequence
                && old.time_us == p.time_us
                && old.key == p.key
                && old.total == p.total
                && p.offset == old.data.len(),
        )?;
        old.data.extend_from_slice(p.payload);
        if old.data.len() < p.total {
            return Ok(None);
        }
        let data = self.pending.take().unwrap().data;
        let kinds = nals(&data)?;
        ensure(
            kinds.iter().all(|k| [1, 5, 6, 9, 12].contains(k))
                && kinds.iter().any(|k| [1, 5].contains(k))
                && p.key == kinds.contains(&5)
                && !(kinds.contains(&1) && kinds.contains(&5)),
        )?;
        self.last_time = Some(p.time_us);
        self.sequence += 1;
        self.first_key = false;
        Ok(Some(Unit {
            generation: p.generation,
            sequence: p.sequence,
            time_us: p.time_us,
            key: p.key,
            data,
        }))
    }
}

#[cfg(test)]
#[path = "screen_media_tests.rs"]
mod tests;
