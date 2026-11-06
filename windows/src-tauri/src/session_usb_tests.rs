use super::*;

#[tokio::test]async fn usb_reuses_identity_authentication_and_stops_independently(){
    let dir=temp_dir("usb-tls");let mut service=SessionService::isolated(dir.clone(),dir.join("received"));
    service.start("127.0.0.1".into()).await.unwrap();let original=service.snapshot().server_id;
    let port=service.start_usb().await.unwrap();service.usb_qr().unwrap();
    let ticket=service.shared.as_ref().unwrap().lock().unwrap().ticket.as_ref().unwrap().qr.clone();
    assert_eq!(ticket.endpoint,protocol::USB_ENDPOINT);assert_eq!(original,ticket.server_id);
    let cert=Identity::load(&dir,vec!["127.0.0.1".into()]).unwrap().certificate;
    let mut ws=connect(port,cert).await;let key=SigningKey::random(&mut p256::elliptic_curve::rand_core::OsRng);
    authenticate(&mut ws,&key,&ticket.token).await;
    let ready=ws.next().await.unwrap().unwrap().into_text().unwrap();assert!(ready.contains("ready"));
    let device=service.snapshot().devices.into_iter().find(|d|d.connected).unwrap();assert_eq!(device.transport.as_deref(),Some("USB"));
    assert!(service.snapshot().wifi_running);
    service.stop_usb().await;assert!(service.snapshot().wifi_running);assert!(!service.snapshot().usb_running);
    assert!(service.snapshot().devices.iter().all(|d|!d.connected));assert!(service.usb_qr().is_err());
    service.stop().await;std::fs::remove_dir_all(dir).unwrap();
}
