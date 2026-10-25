use super::*;
use base64::Engine;

#[tokio::test]
#[ignore="First-stage API36 AlbumThumbnailBridgeDeviceTest; queue and owned fixtures required"]
async fn android_album_thumbnail_host(){
    let root=bridge_root("album-thumbnail-device");std::fs::create_dir_all(root.join("received")).unwrap();
    let mut service=SessionService::isolated(root.join("state"),root.join("received"));service.port=bridge_port();service.start("127.0.0.1".into()).await.unwrap();service.qr("Album Thumbnail Test PC".into()).unwrap();
    let mut qr=service.shared.as_ref().unwrap().lock().unwrap().ticket.as_ref().unwrap().qr.clone();qr.endpoint=qr.endpoint.replace("127.0.0.1","10.0.2.2");
    crate::trust::atomic_write(&root.join("qr.json"),&serde_json::to_vec(&qr).unwrap()).unwrap();println!("ANDROID_ALBUM_THUMBNAIL_READY");
    let result=tokio::time::timeout(Duration::from_secs(120),async{
        let device=loop{if let Some(d)=service.snapshot().devices.into_iter().find(|d|d.connected){break d.device.device_id}tokio::time::sleep(Duration::from_millis(100)).await;};
        let batch=service.album.scan(device.clone()).unwrap();
        loop{let s=service.album.snapshot();if s.phase=="selecting"{break}assert_ne!(s.phase,"failed","{}",s.detail);tokio::time::sleep(Duration::from_millis(50)).await;}
        let page=service.album.catalog(&crate::album_backup::CatalogQuery{id:batch.clone(),offset:0,from:None,to:None}).unwrap();
        let rows=page.entries.iter().filter(|r|r.entry.name.starts_with("LinkOSAlbumThumb-")).collect::<Vec<_>>();assert_eq!(rows.len(),2);
        let mut timings=vec![];
        for row in rows {
            let query=crate::album_backup::ThumbnailQuery{id:batch.clone(),entry:row.entry.id.clone()};
            let started=std::time::Instant::now();let data=service.album.thumbnail(&query).await.unwrap().expect("phone must advertise thumbnails");let first_ms=started.elapsed().as_secs_f64()*1000.0;
            let jpeg=base64::engine::general_purpose::STANDARD.decode(data.strip_prefix("data:image/jpeg;base64,").unwrap()).unwrap();assert!(jpeg.len()<=32768);
            let image=image::load_from_memory(&jpeg).unwrap();assert!(image.width()<=160 && image.height()<=160);
            let started=std::time::Instant::now();assert_eq!(service.album.thumbnail(&query).await.unwrap().unwrap(),data);let cached_ms=started.elapsed().as_secs_f64()*1000.0;
            timings.push(serde_json::json!({"mime":row.entry.mime,"bytes":jpeg.len(),"width":image.width(),"height":image.height(),"first_ms":first_ms,"cached_ms":cached_ms}));
        }
        assert_eq!(service.album.snapshot().completed,0);assert_eq!(service.album.snapshot().selected,0);assert!(!service.album.snapshot().can_cleanup);assert!(service.album.prepare(&batch).is_err());
        assert!(service.peripherals.snapshot().requests.iter().all(|r|r.op!="album_fetch" && r.op!="album_thumbnail"));
        service.chat.send(&device,"album-thumbnail-done".into()).unwrap();
        loop{if service.chat.snapshot().iter().any(|m|m.text=="album-thumbnail-originals-preserved"){break}tokio::time::sleep(Duration::from_millis(50)).await;}
        crate::trust::atomic_write(&root.join("result.json"),&serde_json::to_vec_pretty(&serde_json::json!({"real_tls":true,"originals_preserved":true,"transfers":0,"timings":timings})).unwrap()).unwrap();
        println!("ALBUM_THUMBNAIL_RESULT {}",serde_json::to_string(&timings).unwrap());
    }).await;service.stop().await;assert!(result.is_ok(),"thumbnail bridge timed out");
}
