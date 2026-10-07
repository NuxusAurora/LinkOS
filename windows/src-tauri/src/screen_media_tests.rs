use super::*;
fn vectors() -> Value {
    serde_json::from_str::<Value>(include_str!("../../../protocol/screen-media-v1.json")).unwrap()
        ["vectors"]
        .clone()
}
fn bytes(s: &str) -> Vec<u8> {
    (0..s.len())
        .step_by(2)
        .map(|i| u8::from_str_radix(&s[i..i + 2], 16).unwrap())
        .collect()
}
fn selected(v: &Value) -> Control {
    parse(v["selected"].as_str().unwrap()).unwrap()
}
#[test]
fn shared_controls_and_negotiation() {
    let v = vectors();
    for c in v["validControls"].as_array().unwrap() {
        parse(c.as_str().unwrap()).unwrap();
    }
    for c in v["invalidControls"].as_array().unwrap() {
        assert!(parse(c.as_str().unwrap()).is_err(), "{c}");
    }
    for n in v["negotiations"].as_array().unwrap() {
        let result = parse(n["offer"].as_str().unwrap())
            .and_then(|o| parse(n["accept"].as_str().unwrap()).and_then(|a| negotiate(&o, &a)));
        assert_eq!(result.is_ok(), n["valid"].as_bool().unwrap(), "{n}");
    }
}
#[test]
fn shared_packets_round_trip() {
    let v = vectors();
    let c = selected(&v);
    for row in v["packets"].as_array().unwrap() {
        let data = bytes(row["hex"].as_str().unwrap());
        let p = packet(&data, &c);
        assert_eq!(p.is_ok(), row["valid"].as_bool().unwrap(), "{row}");
        if let Ok(p) = p {
            assert_eq!(encode_packet(&c, &p).unwrap(), data);
        }
    }
}
#[test]
fn shared_state_transitions_and_cleanup() {
    let v = vectors();
    for row in v["streams"].as_array().unwrap() {
        let mut a = Assembler::new("authenticated-a".into(), selected(&v)).unwrap();
        for step in row["steps"].as_array().unwrap() {
            let handle = step["handle"].as_str().unwrap_or("");
            let result: Result<&str> = match step["action"].as_str().unwrap() {
                "config" => parse(step["control"].as_str().unwrap())
                    .and_then(|c| a.configure(handle, &c))
                    .map(|_| "ok"),
                "packet" => a
                    .accept(
                        handle,
                        &bytes(step["hex"].as_str().unwrap()),
                        step["now"].as_u64().unwrap(),
                    )
                    .map(|u| if u.is_some() { "unit" } else { "pending" }),
                "expire" => Ok(if a.expire(step["now"].as_u64().unwrap()) {
                    "true"
                } else {
                    "false"
                }),
                "close" => {
                    a.close();
                    Ok("ok")
                }
                _ => panic!("unknown fixture action"),
            };
            assert_eq!(
                result.unwrap_or("error"),
                step["expect"].as_str().unwrap(),
                "{} {step}",
                row["name"]
            );
            assert_eq!(
                a.buffered_bytes(),
                step["buffer"].as_u64().unwrap() as usize,
                "{} {step}",
                row["name"]
            );
        }
    }
}
#[test]
fn two_mib_keyframe_is_bounded_and_reassembled_without_per_fragment_ack() {
    let v = vectors();
    let c = Control {
        max_au: MAX_AU,
        max_chunk: MAX_CHUNK,
        ..selected(&v)
    };
    let mut a = Assembler::new("authenticated-a".into(), c.clone()).unwrap();
    a.configure(
        "authenticated-a",
        &parse(v["config"].as_str().unwrap()).unwrap(),
    )
    .unwrap();
    let mut data = vec![0x88; MAX_AU];
    data[..5].copy_from_slice(&[0, 0, 0, 1, 0x65]);
    let mut result = None;
    for offset in (0..data.len()).step_by(MAX_CHUNK) {
        let p = Packet {
            generation: 1,
            sequence: 0,
            time_us: 0,
            key: true,
            total: data.len(),
            offset,
            payload: &data[offset..(offset + MAX_CHUNK).min(data.len())],
        };
        result = a
            .accept("authenticated-a", &encode_packet(&c, &p).unwrap(), 0)
            .unwrap();
        assert!(a.buffered_bytes() <= MAX_AU);
    }
    assert_eq!(result.unwrap().data, data);
    assert_eq!(a.buffered_bytes(), 0);
    let p = Packet {
        generation: 1,
        sequence: 1,
        time_us: 1,
        key: true,
        total: MAX_AU + 1,
        offset: 0,
        payload: &data[..MAX_CHUNK],
    };
    assert!(encode_packet(&c, &p).is_err());
}
#[test]
fn malformed_nal_budgets_and_direct_api_limits() {
    assert!(nals(&bytes("0000000165000001")).is_err());
    assert!(nals(&bytes("000000016588").repeat(257)).is_err());
    let c = selected(&vectors());
    assert!(Assembler::new(
        "a".into(),
        Control {
            max_au: 0,
            ..c.clone()
        }
    )
    .is_err());
    assert!(packet(
        &[0; 65],
        &Control {
            max_chunk: usize::MAX,
            ..c
        }
    )
    .is_err());
}
