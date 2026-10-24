use super::*;

async fn next(wire:&mut mpsc::Receiver<Message>)->Message {
    tokio::time::timeout(Duration::from_secs(5),wire.recv()).await.unwrap().unwrap()
}
fn control(hub:&Hub,c:Control){hub.route("s",Message::Text(c.text().into())).unwrap();}
fn root()->PathBuf {let p=std::env::temp_dir().join(format!("linkos-window-{}",crate::peripheral_protocol::random_id()));std::fs::create_dir_all(&p).unwrap();p}

#[tokio::test]
async fn stream_sends_beyond_window_and_finish_without_ack_but_requires_complete(){
    let dir=root();let source=dir.join("stream.bin");let size=CHUNK*49+17;std::fs::write(&source,vec![7;size]).unwrap();
    let hub=Hub::new(dir.join("state"),dir.join("received"));let(guard,mut wire)=hub.attach_stream("s".into(),"phone".into(),"Phone".into(),true,false,false,true);
    let handle=hub.send_tracked("phone",source).unwrap();next(&mut wire).await;
    assert!(tokio::time::timeout(Duration::from_millis(30),wire.recv()).await.is_err());control(&hub,Control::Accept{v:1,id:handle.id.clone()});
    let mut offset=0;while offset<size {let frame=next(&mut wire).await;let bytes=frame.into_data();let(_,at,payload)=protocol::decode(&bytes).unwrap();assert_eq!(at,offset as u64);offset+=payload.len();}
    assert!(matches!(Control::parse(next(&mut wire).await.to_text().unwrap()).unwrap(),Control::Finish{..}));
    assert_eq!(handle.snapshot().unwrap().phase,"verifying");control(&hub,Control::Ack{v:1,id:handle.id.clone(),offset:size as u64});
    tokio::time::sleep(Duration::from_millis(20)).await;assert_eq!(handle.snapshot().unwrap().phase,"verifying");
    control(&hub,Control::Complete{v:1,id:handle.id.clone()});tokio::time::timeout(Duration::from_secs(3),async{while handle.snapshot().unwrap().phase!="completed"{tokio::time::sleep(Duration::from_millis(2)).await;}}).await.unwrap();
    drop(handle);drop(guard);std::fs::remove_dir_all(dir).unwrap();
}

#[tokio::test]
async fn stream_bounded_queues_do_not_drop_a_burst_or_depend_on_ack_delivery(){
    let dir=root();let a=Hub::new(dir.join("a"),dir.join("a-in"));let b=Hub::new(dir.join("b"),dir.join("b-in"));
    let(ga,mut wa)=a.attach_stream("s".into(),"phone".into(),"Phone".into(),true,false,false,true);let(gb,mut wb)=b.attach_stream("s".into(),"pc".into(),"PC".into(),true,false,false,true);
    let receiver=b.clone();let forward=tokio::spawn(async move{while let Some(m)=wa.recv().await{tokio::time::sleep(Duration::from_millis(1)).await;receiver.route_wait("s",m).await.unwrap();}});
    let sender=a.clone();let backwards=tokio::spawn(async move{while let Some(m)=wb.recv().await {if let Message::Text(t)=&m{if matches!(Control::parse(t).unwrap(),Control::Ack{..}){continue}}sender.route_wait("s",m).await.unwrap();}});
    for size in [0,7,CHUNK*100+13]{let data:Vec<_>=(0..size).map(|n|(n%251) as u8).collect();let path=dir.join("file.bin");std::fs::write(&path,&data).unwrap();let h=a.send_tracked("phone",path).unwrap();
        tokio::time::timeout(Duration::from_secs(10),async{loop{let p=h.snapshot().unwrap();assert_ne!(p.phase,"failed","{}",p.detail);if p.phase=="completed"{break}tokio::time::sleep(Duration::from_millis(2)).await;}}).await.unwrap();
        let path=b.snapshot().tasks.iter().find(|p|p.id==h.id).map(|p|b.received_location("pc",&p.id).unwrap()).unwrap();assert_eq!(std::fs::read(path).unwrap(),data);drop(h);
    }
    drop(ga);drop(gb);forward.await.unwrap();backwards.await.unwrap();std::fs::remove_dir_all(dir).unwrap();
}

#[tokio::test]
async fn sender_window_is_bounded_refills_after_cumulative_ack_and_cancel_stops_it(){
    for window in [false,true] {
        let dir=root();let source=dir.join("source.bin");std::fs::write(&source,vec![7;CHUNK*40]).unwrap();
        let hub=Hub::new(dir.join("state"),dir.join("received"));let(guard,mut wire)=hub.attach_window("s".into(),"phone".into(),"Phone".into(),true,false,window);
        let handle=hub.send_tracked("phone",source).unwrap();let offer=next(&mut wire).await;assert_eq!(Control::parse(offer.to_text().unwrap()).unwrap().id(),handle.id);
        control(&hub,Control::Accept{v:1,id:handle.id.clone()});
        let chunks=if window {16}else{1};
        for n in 0..chunks {let frame=next(&mut wire).await;let(_,offset,data)=protocol::decode(frame.into_data().as_ref()).map(|(id,o,b)|(id.to_owned(),o,b.len())).unwrap();assert_eq!(offset,n*CHUNK as u64);assert_eq!(data,CHUNK);}
        assert!(tokio::time::timeout(Duration::from_millis(50),wire.recv()).await.is_err());
        let ack=if window {protocol::ACK_BYTES}else{CHUNK as u64};control(&hub,Control::Ack{v:1,id:handle.id.clone(),offset:ack});
        for n in 0..if window {4}else{1} {let frame=next(&mut wire).await;let bytes=frame.into_data();assert_eq!(protocol::decode(&bytes).unwrap().1,(chunks+n)*CHUNK as u64);}
        assert_eq!(handle.snapshot().unwrap().bytes,ack);assert!(tokio::time::timeout(Duration::from_millis(50),wire.recv()).await.is_err());
        hub.request("phone",Input::Cancel(handle.id.clone())).unwrap();assert!(matches!(Control::parse(next(&mut wire).await.to_text().unwrap()).unwrap(),Control::Cancel{..}));
        assert_eq!(handle.snapshot().unwrap().phase,"cancelled");drop(handle);drop(guard);std::fs::remove_dir_all(dir).unwrap();
    }
}

#[tokio::test]
async fn forged_ack_cannot_finish_a_windowed_send(){
    for offset in [1,0,protocol::WINDOW_BYTES+CHUNK as u64] {
        let dir=root();let source=dir.join("source.bin");std::fs::write(&source,vec![7;CHUNK*40]).unwrap();let hub=Hub::new(dir.join("state"),dir.join("received"));
        let(guard,mut wire)=hub.attach_window("s".into(),"phone".into(),"Phone".into(),true,false,true);let handle=hub.send_tracked("phone",source).unwrap();next(&mut wire).await;
        control(&hub,Control::Accept{v:1,id:handle.id.clone()});for _ in 0..16 {assert!(next(&mut wire).await.is_binary());}
        control(&hub,Control::Ack{v:1,id:handle.id.clone(),offset});assert!(matches!(Control::parse(next(&mut wire).await.to_text().unwrap()).unwrap(),Control::Error{..}));
        assert_eq!(handle.snapshot().unwrap().phase,"failed");drop(handle);drop(guard);std::fs::remove_dir_all(dir).unwrap();
    }
}

async fn transfer(window:bool,size:usize,delay_ack:bool)->(Duration,usize){
    let dir=root();let a=Hub::new(dir.join("a"),dir.join("a-in"));let b=Hub::new(dir.join("b"),dir.join("b-in"));
    let(ga,mut wa)=a.attach_window("s".into(),"phone".into(),"Phone".into(),true,false,window);let(gb,mut wb)=b.attach_window("s".into(),"pc".into(),"PC".into(),true,false,window);
    let data:Vec<u8>=(0..size).map(|n|(n%251) as u8).collect();let source=dir.join("file.bin");std::fs::write(&source,&data).unwrap();
    let receiver=b.clone();let forward=tokio::spawn(async move {while let Some(m)=wa.recv().await {receiver.route("s",m).unwrap();}});
    let sender=a.clone();let backwards=tokio::spawn(async move {let mut acks=0;while let Some(m)=wb.recv().await {
        if let Message::Text(text)=&m {if matches!(Control::parse(text).unwrap(),Control::Ack{..}) {acks+=1;if delay_ack {tokio::time::sleep(Duration::from_millis(10)).await;}}}
        sender.route("s",m).unwrap();
    }acks});
    let start=Instant::now();let handle=a.send_tracked("phone",source).unwrap();
    tokio::time::timeout(Duration::from_secs(20),async {loop{let p=handle.snapshot().unwrap();assert_ne!(p.phase,"failed","{}",p.detail);if p.phase=="completed"{break}tokio::time::sleep(Duration::from_millis(2)).await;}}).await.unwrap();
    let elapsed=start.elapsed();assert_eq!(std::fs::read(dir.join("b-in/file.bin")).unwrap(),data);assert!(b.snapshot().tasks.iter().any(|p|p.phase=="completed"));
    drop(handle);drop(ga);drop(gb);forward.await.unwrap();let acks=backwards.await.unwrap();std::fs::remove_dir_all(dir).unwrap();(elapsed,acks)
}

#[tokio::test]
async fn cumulative_ack_tail_empty_short_and_multiple_windows_keep_exact_content(){
    for window in [false,true] {for size in [0,1,CHUNK*3+7,CHUNK*49+19] {
        let(_,acks)=transfer(window,size,false).await;
        let step=if window {protocol::ACK_BYTES as usize}else{CHUNK};assert_eq!(acks,size.div_ceil(step));
    }}
}

#[tokio::test]
async fn controlled_ack_delay_demonstrates_throughput_gain(){
    let(old,old_acks)=transfer(false,CHUNK*64,true).await;let(new,new_acks)=transfer(true,CHUNK*64,true).await;
    println!("4MiB with 10ms ACK handling delay: legacy={}ms/{old_acks} ACKs, window={}ms/{new_acks} ACKs",old.as_millis(),new.as_millis());
    assert_eq!(old_acks,64);assert_eq!(new_acks,16);assert!(new*2<old,"window must beat legacy by >2x under controlled ACK delay");
}
